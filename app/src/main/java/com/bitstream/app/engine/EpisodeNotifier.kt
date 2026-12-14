package com.bitstream.app.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bitstream.app.MainActivity
import com.bitstream.app.data.WatchlistEntry
import com.bitstream.app.data.WatchlistStore
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Checks the watchlist for episodes that aired since the last check and posts a
 * notification for each, so a series you follow shows up on your phone without
 * opening the app.
 *
 * Backed by TMDB's `last_episode_to_air`, which TMDB only fills in for series
 * that are currently airing. The "already notified" position is kept per entry,
 * so a series that airs weekly pings once per episode, not repeatedly.
 */
object EpisodeNotifier {
    private const val TAG = "EpisodeNotifier"
    const val CHANNEL_ID = "bitstream_episodes"
    private const val PREFS = "bitstream_episode_notify"
    private const val KEY_POS = "last_notified"

    /** TMDB air dates are zero-padded ISO, so a strict pattern makes string compare safe. */
    private val AIR_DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    /** TvType names that represent continuing series (not movies / one-offs). */
    private val SERIES_TYPES = setOf(
        "TvSeries", "Anime", "AsianDrama", "Cartoon", "OVA", "Documentary"
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Last notified "S{season}E{episode}" for a watchlist key, or null. */
    fun lastNotified(ctx: Context, key: String): String? =
        prefs(ctx).getString(KEY_POS + ":$key", null)

    private fun markNotified(ctx: Context, key: String, position: String) {
        prefs(ctx).edit().putString(KEY_POS + ":$key", position).apply()
    }

    /** Drops remembered positions for watchlist keys that are no longer followed. */
    private fun pruneOrphans(context: Context, liveKeys: Set<String>) {
        runCatching {
            val store = prefs(context)
            val prefix = "$KEY_POS:"
            val stale = store.all.keys
                .filter { it.startsWith(prefix) }
                .map { it.removePrefix(prefix) }
                .filterNot { it in liveKeys }
            if (stale.isNotEmpty()) {
                store.edit().apply { stale.forEach { remove("$prefix$it") } }.apply()
            }
        }
    }

    fun createChannel(context: Context) {
        // NotificationChannel only exists on Android 8.0+, and this runs in a
        // background worker on every device, so the API call must be guarded.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "New episodes",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Notifies when a series in your list airs a new episode" }
        )
    }

    /**
     * Scans the watchlist and posts notifications for episodes that aired since
     * the last check. Returns how many notifications were posted (best effort).
     */
    suspend fun check(context: Context): Int = withContext(Dispatchers.IO) {
        createChannel(context)
        val watchlist = WatchlistStore.all(context)
        // Forget the remembered position of titles no longer followed, otherwise the
        // prefs blob grows for every title ever followed.
        pruneOrphans(context, watchlist.map { it.key }.toSet())
        var posted = 0
        watchlist
            .filter { isSeries(it) }
            .forEach { entry ->
                val aired = catchingCancellation { nextEpisode(context, entry) }.getOrNull()
                    ?: return@forEach
                if (aired.season > 0 && aired.episode > 0) {
                    val position = "S${aired.season}E${aired.episode}"
                    if (position != lastNotified(context, entry.key)) {
                        if (postNotification(context, entry, aired)) {
                            markNotified(context, entry.key, position)
                            posted++
                        }
                    }
                }
            }
        posted
    }

    private fun isSeries(entry: WatchlistEntry): Boolean =
        entry.type?.let { it in SERIES_TYPES } ?: false

    private data class Aired(val season: Int, val episode: Int)

    /** TMDB's next-to-air position for a watchlist entry, resolved by title. */
    private suspend fun nextEpisode(context: Context, entry: WatchlistEntry): Aired {
        val id = TmdbMeta.tmdbId(entry.title, null, isTv = true) ?: return Aired(0, 0)
        val body = app.get(
            "https://api.themoviedb.org/3/tv/$id",
            params = mapOf("api_key" to TmdbMeta.API_KEY, "language" to "en-US")
        ).text
        val last = JSONObject(body).optJSONObject("last_episode_to_air") ?: return Aired(0, 0)
        val airDate = last.optString("air_date")
        // TMDB's `next_episode_to_air` is by definition not aired yet, so the old
        // code rejected almost every weekly show. `last_episode_to_air` is the
        // episode that just aired, which is what this notification is about.
        // ISO dates compare correctly as plain strings, and this avoids java.time,
        // which is absent below Android 8.0 (minSdk is 23).
        if (!AIR_DATE.matches(airDate)) return Aired(0, 0)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (airDate > today) return Aired(0, 0)
        return Aired(
            season = last.optInt("season_number", 0),
            episode = last.optInt("episode_number", 0)
        )
    }

    private fun postNotification(
        context: Context,
        entry: WatchlistEntry,
        aired: Aired
    ): Boolean = runCatching {
        val manager = NotificationManagerCompat.from(context)
        // A missing runtime permission (Android 13+) or a disabled channel would
        // silently drop the notification, yet the caller would still mark the
        // episode as notified. Returning false keeps it eligible for the next run.
        val allowed = manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)
        if (!allowed) return@runCatching false
        // Tapping the alert now opens the series itself instead of the bare app,
        // so the user lands on the episode list they just got told about.
        val deepLink = if (!entry.apiName.isNullOrBlank() && entry.url.isNotBlank()) {
            Uri.Builder().scheme("bitstream").authority("detail")
                .appendQueryParameter("api", entry.apiName)
                .appendQueryParameter("url", entry.url)
                .build()
        } else {
            null
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (deepLink != null) data = deepLink
        }
        val pending = PendingIntent.getActivity(
            context,
            episodeNotificationId(entry.key),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = "New episode S${aired.season}E${aired.episode} is available"
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(com.bitstream.app.R.drawable.ic_notification)
            .setContentTitle(entry.title)
            .setContentText(text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        // Best effort: a missing or unreachable poster still posts a text alert.
        loadPoster(entry.posterUrl)?.let { builder.setLargeIcon(it) }
        manager.notify(episodeNotificationId(entry.key), builder.build())
        true
    }.getOrDefault(false)

    /**
     * A stable notification id for a watchlist key, kept out of the ranges used
     * by the playback (0x8B17) and download (0x1E9E) notifications so an episode
     * alert can never replace them.
     */
    private fun episodeNotificationId(key: String): Int =
        0x2000_0000 + (key.hashCode() and 0x0FFF_FFFF)

    /** Downloads a small bitmap for the notification; null on any failure. */
    private fun loadPoster(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val connection = URL(url).openConnection().apply {
                connectTimeout = 4_000
                readTimeout = 4_000
            }
            connection.getInputStream().use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    /** Clears stored positions so a re-run can notify again (used by tests/debug). */
    fun reset(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
