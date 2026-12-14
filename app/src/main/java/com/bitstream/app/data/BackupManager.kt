package com.bitstream.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Export and import of the user's local state as a single JSON document, so a
 * new device can be set up from a previous one.
 *
 * Covers settings, subtitle style, language, recent searches, the watchlist,
 * watch history, per-episode progress, enabled providers, the interface layout
 * and the network/DNS-proxy choice. Subtitle provider credentials are
 * deliberately excluded: they hold personal API keys and accounts and should not
 * travel inside a shareable file.
 */
object BackupManager {
    private const val FORMAT = 1

    private val FILES = listOf(
        "bitstream_settings",
        "bitstream_subtitle",
        "bitstream_language",
        "bitstream_recent",
        "bitstream_watchlist",
        "bitstream_watch",
        "bitstream_episode_progress",
        "bitstream_providers",
        "bitstream_interface",
        "bitstream_network"
    )

    fun export(ctx: Context): String {
        val files = JSONObject()
        FILES.forEach { name ->
            val obj = JSONObject()
            ctx.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                obj.put(key, encode(value))
            }
            files.put(name, obj)
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("app", "BitStream")
            .put("exportedAt", System.currentTimeMillis())
            .put("prefs", files)
            .toString(2)
    }

    /** Restores the document; returns the number of preference files written. */
    fun import(ctx: Context, json: String): Int {
        val root = JSONObject(json)
        require(root.optInt("format", 0) == FORMAT) { "Unsupported backup format" }
        val files = root.getJSONObject("prefs")

        // Parse and validate the whole document before writing anything. The old
        // per-file apply left the device half-restored when a later entry was
        // malformed.
        val staged = LinkedHashMap<String, List<StagedEntry>>()
        FILES.forEach { name ->
            val obj = files.optJSONObject(name) ?: return@forEach
            val list = mutableListOf<StagedEntry>()
            obj.keys().forEach { key ->
                val entry = obj.getJSONObject(key)
                val type = entry.getString("t")
                val value: Any = when (type) {
                    "b" -> entry.getBoolean("v")
                    "i" -> entry.getInt("v")
                    "l" -> entry.getLong("v")
                    "f" -> entry.getDouble("v").toFloat()
                    "S" -> entry.getJSONArray("v").toStringSet()
                    else -> entry.opt("v")?.toString().orEmpty()
                }
                list += StagedEntry(key, type, value)
            }
            staged[name] = list
        }

        var restored = 0
        staged.forEach { (name, entries) ->
            val editor = ctx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            entries.forEach { (key, type, value) ->
                when (type) {
                    "b" -> editor.putBoolean(key, value as Boolean)
                    "i" -> editor.putInt(key, value as Int)
                    "l" -> editor.putLong(key, value as Long)
                    "f" -> editor.putFloat(key, value as Float)
                    "S" -> {
                        @Suppress("UNCHECKED_CAST")
                        editor.putStringSet(key, value as Set<String>)
                    }
                    else -> editor.putString(key, value as String)
                }
            }
            editor.apply()
            restored++
        }
        return restored
    }

    private data class StagedEntry(val key: String, val type: String, val value: Any)

    private fun encode(value: Any?): JSONObject = JSONObject().apply {
        when (value) {
            is Boolean -> { put("t", "b"); put("v", value) }
            is Int -> { put("t", "i"); put("v", value) }
            is Long -> { put("t", "l"); put("v", value) }
            is Float -> { put("t", "f"); put("v", value.toDouble()) }
            is String -> { put("t", "s"); put("v", value) }
            is Set<*> -> {
                put("t", "S")
                put("v", JSONArray(value.map { it.toString() }))
            }
            else -> { put("t", "s"); put("v", value.toString()) }
        }
    }

    private fun JSONArray.toStringSet(): Set<String> =
        (0 until length()).mapNotNull { optString(it, null) }.toSet()
}
