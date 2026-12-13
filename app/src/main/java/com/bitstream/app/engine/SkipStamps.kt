package com.bitstream.app.engine

import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Intro / recap / credits timestamps for the "Skip intro" and "Skip credits"
 * buttons, fetched from TheIntroDB (https://theintrodb.org), the same keyless API
 * CloudStream uses. Best effort: anything that fails simply yields no stamps, and
 * the player falls back to its manual "Skip intro" seconds.
 */
object SkipStamps {
    enum class Kind { Intro, Recap, Credits, Preview }

    data class Stamp(val kind: Kind, val startMs: Long, val endMs: Long)

    private const val HOST = "https://api.theintrodb.org"
    private const val MAX_CACHE = 200
    private val cache = ConcurrentHashMap<String, List<Stamp>>()

    suspend fun load(
        tmdbId: Int,
        isTv: Boolean,
        season: Int?,
        episode: Int?
    ): List<Stamp> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext emptyList()
        val query = if (isTv) {
            if (season == null || episode == null) return@withContext emptyList()
            "tmdb_id=$tmdbId&season=$season&episode=$episode"
        } else {
            "tmdb_id=$tmdbId"
        }
        cache[query]?.let { return@withContext it }

        val stamps = runCatching {
            val root = JSONObject(app.get("$HOST/v4/media?$query").text)
            fun read(key: String, kind: Kind): List<Stamp> {
                val arr = root.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    val start = obj.optLong("start_ms", -1)
                    val end = obj.optLong("end_ms", -1)
                    if (start < 0 || end <= start) null else Stamp(kind, start, end)
                }
            }
            buildList {
                addAll(read("intro", Kind.Intro))
                addAll(read("recap", Kind.Recap))
                addAll(read("credits", Kind.Credits))
                addAll(read("preview", Kind.Preview))
            }.sortedBy { it.startMs }
        }.getOrDefault(emptyList())

        // Bound the in-memory cache; a long session across many episodes would
        // otherwise keep every result until the process dies.
        if (cache.size >= MAX_CACHE && !cache.containsKey(query)) cache.clear()
        cache[query] = stamps
        stamps
    }
}
