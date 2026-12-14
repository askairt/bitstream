package com.bitstream.app.data

import android.content.Context
import org.json.JSONArray

object RecentSearches {
    private const val PREFS = "bitstream_recent"
    private const val KEY = "queries"
    private const val MAX = 10

    /**
     * The query the Search tab was last showing. Kept in memory only, so
     * switching tabs and coming back restores what the user typed instead of an
     * empty field, without re-populating a search after a cold start.
     */
    @Volatile
    var lastQuery: String = ""

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(ctx: Context): List<String> {
        val raw = prefs(ctx).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).ifBlank { null } }
        }.getOrDefault(emptyList())
    }

    fun add(ctx: Context, query: String) {
        val q = query.trim()
        if (q.length < 2) return
        runCatching {
            val list = (listOf(q) + all(ctx).filterNot { it.equals(q, ignoreCase = true) }).take(MAX)
            val arr = JSONArray().apply { list.forEach { put(it) } }
            prefs(ctx).edit().putString(KEY, arr.toString()).apply()
        }
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY).apply()
    }
}