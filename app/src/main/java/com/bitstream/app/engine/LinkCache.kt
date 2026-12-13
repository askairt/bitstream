package com.bitstream.app.engine

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorLink
import java.util.concurrent.ConcurrentHashMap

/**
 * Short-lived in-memory cache of resolved playback links.
 *
 * Providers frequently resolve a dozen embed hosts in sequence, which is the
 * slow part of "finding a link". Caching the result for a few minutes means
 * re-opening the same movie/episode, retrying, or the automatic prefetch that
 * runs as soon as a detail page opens, becomes instant.
 */
object LinkCache {
    data class Entry(
        val links: List<ExtractorLink>,
        val subs: List<SubtitleFile>,
        val at: Long
    )

    private const val TTL_MS = 10 * 60 * 1000L
    /** Hard cap so a long browsing session cannot grow the map without bound. */
    private const val MAX_ENTRIES = 64
    private val map = ConcurrentHashMap<String, Entry>()

    private fun key(apiName: String, data: String): String = "$apiName\u0000$data"

    fun get(apiName: String, data: String): Entry? {
        val entry = map[key(apiName, data)] ?: return null
        if (System.currentTimeMillis() - entry.at > TTL_MS) {
            map.remove(key(apiName, data))
            return null
        }
        return entry
    }

    fun put(apiName: String, data: String, links: List<ExtractorLink>, subs: List<SubtitleFile>) {
        val now = System.currentTimeMillis()
        // Expired entries are only dropped by get() for their own key, so a long
        // session that opened many titles kept every resolved link in memory.
        if (map.size >= MAX_ENTRIES) {
            map.entries.removeAll { now - it.value.at > TTL_MS }
            if (map.size >= MAX_ENTRIES) {
                map.entries.minByOrNull { it.value.at }?.let { map.remove(it.key) }
            }
        }
        map[key(apiName, data)] = Entry(
            links = links.distinctBy { it.url },
            subs = subs.distinctBy { it.url },
            at = now
        )
    }

    fun clear() = map.clear()

    fun invalidate(apiName: String, data: String) {
        map.remove(key(apiName, data))
    }
}
