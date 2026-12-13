package com.bitstream.app.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONObject

/** Playback progress for a single episode, used to mark episodes on the detail page. */
data class EpisodeProgress(val positionMs: Long, val durationMs: Long) {
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    /** Almost at the end: treat as watched. Matches [WatchEntry.isFinished]. */
    val isFinished: Boolean get() = durationMs > 0 && fraction >= 0.95f
}

/**
 * Per-episode progress, so the detail page can show a progress bar on an episode
 * you are partway through and a tick on one you finished.
 *
 * The series-level [WatchStore] only remembers the latest episode; this store
 * keys each episode separately. The key pairs the series watch key with the
 * episode's resolve-data string, which is stable between the detail page and the
 * player, so no season/episode numbering has to line up.
 */
object EpisodeProgressStore {
    private const val PREFS = "bitstream_episode_progress"
    private const val KEY = "entries"
    private const val MAX = 400
    private const val FIELD = "\u0002"

    private val revisionState = mutableIntStateOf(0)

    /** Read this in Compose to recompose when progress changes. */
    val revision: Int get() = revisionState.intValue

    fun key(seriesKey: String, data: String?): String =
        seriesKey + FIELD + data.orEmpty()

    /** Progress for every stored episode of one series, keyed by its resolve data. */
    fun forSeries(ctx: Context, seriesKey: String): Map<String, EpisodeProgress> {
        val prefix = seriesKey + FIELD
        return all(ctx)
            .filterKeys { it.startsWith(prefix) }
            .mapKeys { it.key.removePrefix(prefix) }
    }

    fun save(ctx: Context, key: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L || positionMs <= 0L) return
        runCatching {
            val map = all(ctx).toMutableMap()
            map.remove(key) // re-insert so the newest stays last for trimming
            map[key] = EpisodeProgress(positionMs, durationMs)
            val trimmed = if (map.size > MAX) {
                map.entries.drop(map.size - MAX).associate { it.key to it.value }
            } else {
                map
            }
            persist(ctx, trimmed)
        }
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY).apply()
        revisionState.intValue++
    }

    /** Marks an episode as watched by storing a finished 1:1 progress. */
    fun markWatched(ctx: Context, key: String) {
        save(ctx, key, positionMs = 1L, durationMs = 1L)
    }

    /** Drops an episode's stored progress, so it shows as unwatched again. */
    fun clearEpisode(ctx: Context, key: String) {
        runCatching {
            val map = all(ctx).toMutableMap()
            if (map.remove(key) != null) persist(ctx, map)
        }
    }

    private fun all(ctx: Context): Map<String, EpisodeProgress> {
        val raw = prefs(ctx).getString(KEY, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { k ->
                val entry = obj.getJSONObject(k)
                EpisodeProgress(entry.optLong("p"), entry.optLong("d"))
            }
        }.getOrDefault(emptyMap())
    }

    private fun persist(ctx: Context, map: Map<String, EpisodeProgress>) {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            obj.put(k, JSONObject().put("p", v.positionMs).put("d", v.durationMs))
        }
        prefs(ctx).edit().putString(KEY, obj.toString()).apply()
        revisionState.intValue++
    }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
