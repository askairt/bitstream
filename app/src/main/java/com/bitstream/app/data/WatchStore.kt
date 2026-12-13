package com.bitstream.app.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject

data class WatchEntry(
    val key: String,
    val title: String,
    val url: String,
    val referer: String?,
    val headers: String?,
    val posterUrl: String?,
    val apiName: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val source: String? = null,
    val type: String? = null,
    val subtitles: String? = null,
    val resolveData: String? = null,
    val detailUrl: String? = null,
    val episodes: String? = null,
    val episodeIndex: Int = 0,
    val season: Int? = null,
    val episode: Int? = null
) {
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    /** Nearly at the end: treat as finished so it leaves "continue watching". */
    val isFinished: Boolean
        get() = durationMs > 0 && progress >= 0.95f

    val remainingMs: Long
        get() = (durationMs - positionMs).coerceAtLeast(0L)

    /** True when the player can still list/switch sources for this entry. */
    val canReResolve: Boolean
        get() = !resolveData.isNullOrBlank() || !detailUrl.isNullOrBlank()

    fun toPlayRequest(): PlayRequest = PlayRequest(
        title = title,
        url = url,
        referer = referer,
        headers = headers,
        subtitles = subtitles,
        key = key,
        posterUrl = posterUrl,
        apiName = apiName,
        source = source,
        type = type,
        resolveData = resolveData,
        detailUrl = detailUrl,
        episodes = episodes,
        episodeIndex = episodeIndex,
        // Keep the exact season/episode so a resumed title still auto-matches
        // subtitles by position instead of falling back to the title text.
        season = season,
        episode = episode
    )
}

/** Local "continue watching" store, backed by SharedPreferences (JSON). */
object WatchStore {
    private const val PREFS = "bitstream_watch"
    private const val KEY = "entries"
    private const val MAX = 20

    /** Below this, a title is considered "not really started". */
    private const val MIN_PROGRESS_MS = 10_000L

    private val revisionState = mutableIntStateOf(0)

    /** Read this in Compose to recompose when progress changes. */
    val revision: Int get() = revisionState.intValue

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(ctx: Context): List<WatchEntry> {
        val raw = prefs(ctx).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.toEntry() }
        }.getOrDefault(emptyList())
    }

    /** Entries worth showing in Continue watching: started, unfinished, one per title. */
    fun continueWatching(ctx: Context): List<WatchEntry> =
        all(ctx)
            .filter { it.positionMs >= MIN_PROGRESS_MS && !it.isFinished }
            .distinctBy { it.title.trim().lowercase() }

    fun get(ctx: Context, key: String): WatchEntry? = all(ctx).firstOrNull { it.key == key }

    fun save(ctx: Context, entry: WatchEntry) {
        runCatching {
            // Finished titles should not linger in Continue watching.
            if (entry.isFinished) {
                remove(ctx, entry.key)
                return
            }
            val trimmed = (all(ctx).filterNot { it.key == entry.key } + entry)
                .sortedByDescending { it.updatedAt }
                .take(MAX)
            persist(ctx, trimmed)
        }
    }

    fun remove(ctx: Context, key: String) {
        runCatching {
            val current = all(ctx)
            if (current.none { it.key == key }) return
            persist(ctx, current.filterNot { it.key == key })
        }
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY).apply()
        revisionState.intValue++
    }

    private fun persist(ctx: Context, list: List<WatchEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
        revisionState.intValue++
    }

    private fun WatchEntry.toJson(): JSONObject = JSONObject().apply {
        put("key", key)
        put("title", title)
        put("url", url)
        put("referer", referer ?: "")
        put("headers", headers ?: "")
        put("posterUrl", posterUrl ?: "")
        put("apiName", apiName ?: "")
        put("positionMs", positionMs)
        put("durationMs", durationMs)
        put("updatedAt", updatedAt)
        put("source", source ?: "")
        put("type", type ?: "")
        put("subtitles", subtitles ?: "")
        put("resolveData", resolveData ?: "")
        put("detailUrl", detailUrl ?: "")
        put("episodes", episodes ?: "")
        put("episodeIndex", episodeIndex)
        put("season", season ?: -1)
        put("episode", episode ?: -1)
    }

    private fun JSONObject.toEntry(): WatchEntry = WatchEntry(
        key = optString("key"),
        title = optString("title"),
        url = optString("url"),
        referer = optString("referer").ifBlank { null },
        headers = optString("headers").ifBlank { null },
        posterUrl = optString("posterUrl").ifBlank { null },
        apiName = optString("apiName").ifBlank { null },
        positionMs = optLong("positionMs"),
        durationMs = optLong("durationMs"),
        updatedAt = optLong("updatedAt"),
        source = optString("source").ifBlank { null },
        type = optString("type").ifBlank { null },
        subtitles = optString("subtitles").ifBlank { null },
        resolveData = optString("resolveData").ifBlank { null },
        detailUrl = optString("detailUrl").ifBlank { null },
        episodes = optString("episodes").ifBlank { null },
        episodeIndex = optInt("episodeIndex"),
        season = optInt("season", -1).takeIf { it > 0 },
        episode = optInt("episode", -1).takeIf { it > 0 }
    )
}