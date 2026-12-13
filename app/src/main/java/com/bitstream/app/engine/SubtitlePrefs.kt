package com.bitstream.app.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Visual + timing settings for subtitles, persisted across sessions. */
data class SubtitleStyle(
    val fontSizeSp: Float = 20f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = false,
    val uppercase: Boolean = false,
    val outline: Boolean = true,
    val background: Boolean = false,
    val elevationDp: Int = 20
)

/** A side-loaded subtitle file (ours) remembered for a title. */
data class SubtitleFileRef(val url: String, val lang: String)

/**
 * The subtitle the user chose for one title: either "off", or the chosen track
 * identity plus the side-loaded files that were attached, so the same track can
 * be re-attached on the next play. [episode] is the resolve data of the episode
 * the files belong to, so a downloaded file is not re-attached to another one.
 */
data class SubtitleTitleState(
    val off: Boolean = false,
    val key: String? = null,
    val label: String? = null,
    val lang: String? = null,
    val episode: String? = null,
    val files: List<SubtitleFileRef> = emptyList()
)

object SubtitlePrefs {
    private const val PREFS = "bitstream_subtitle"
    private const val KEY_SIZE = "size"
    private const val KEY_COLOR = "color"
    private const val KEY_BOLD = "bold"
    private const val KEY_UPPER = "upper"
    private const val KEY_OUTLINE = "outline"
    private const val KEY_BG = "bg"
    private const val KEY_ELEVATION = "elevation"
    private const val KEY_OFFSETS = "offset_ms_map"
    private const val KEY_STATES = "title_state_map"

    /** Cap on how many per-title delays to remember. */
    private const val MAX_OFFSETS = 200

    /** Cap on how many per-title subtitle choices to remember. */
    private const val MAX_STATES = 200

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun style(ctx: Context): SubtitleStyle {
        val p = prefs(ctx)
        val defaults = SubtitleStyle()
        return SubtitleStyle(
            fontSizeSp = p.getFloat(KEY_SIZE, defaults.fontSizeSp),
            textColor = p.getInt(KEY_COLOR, defaults.textColor),
            bold = p.getBoolean(KEY_BOLD, defaults.bold),
            uppercase = p.getBoolean(KEY_UPPER, defaults.uppercase),
            outline = p.getBoolean(KEY_OUTLINE, defaults.outline),
            background = p.getBoolean(KEY_BG, defaults.background),
            elevationDp = p.getInt(KEY_ELEVATION, defaults.elevationDp)
        )
    }

    fun saveStyle(ctx: Context, style: SubtitleStyle) {
        prefs(ctx).edit()
            .putFloat(KEY_SIZE, style.fontSizeSp)
            .putInt(KEY_COLOR, style.textColor)
            .putBoolean(KEY_BOLD, style.bold)
            .putBoolean(KEY_UPPER, style.uppercase)
            .putBoolean(KEY_OUTLINE, style.outline)
            .putBoolean(KEY_BG, style.background)
            .putInt(KEY_ELEVATION, style.elevationDp)
            .apply()
    }

    /**
     * Subtitle delay in milliseconds for one title (keyed by its watch key;
     * positive = subtitles appear earlier).
     *
     * It used to be a single global value, so syncing one title shifted the
     * subtitles of every other title and forced a manual re-sync each time.
     */
    fun offsetMs(ctx: Context, key: String): Long = allOffsets(ctx)[key] ?: 0L

    fun saveOffset(ctx: Context, key: String, value: Long) {
        val map = allOffsets(ctx).toMutableMap()
        map.remove(key)
        if (value != 0L) map[key] = value
        val trimmed = if (map.size > MAX_OFFSETS) {
            map.entries.drop(map.size - MAX_OFFSETS).associate { it.key to it.value }
        } else {
            map
        }
        persistOffsets(ctx, trimmed)
    }

    private fun allOffsets(ctx: Context): Map<String, Long> {
        val raw = prefs(ctx).getString(KEY_OFFSETS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { obj.optLong(it) }
        }.getOrDefault(emptyMap())
    }

    private fun persistOffsets(ctx: Context, map: Map<String, Long>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs(ctx).edit().putString(KEY_OFFSETS, obj.toString()).apply()
    }

    /**
     * Subtitle the user picked for one title, plus the side-loaded files that
     * were attached for it. Remembered per watch key so Continue watching (and
     * any re-open) resumes with the same track instead of asking again. The
     * provider's signed subtitle URLs change between sessions, so the label and
     * language are kept too and used as a fallback when matching.
     */
    fun titleState(ctx: Context, watchKey: String): SubtitleTitleState? = allStates(ctx)[watchKey]

    fun saveTitleState(ctx: Context, watchKey: String, state: SubtitleTitleState) {
        val map = allStates(ctx).toMutableMap()
        map.remove(watchKey) // re-insert so the newest stays last for trimming
        map[watchKey] = state
        val trimmed = if (map.size > MAX_STATES) {
            map.entries.drop(map.size - MAX_STATES).associate { it.key to it.value }
        } else {
            map
        }
        persistStates(ctx, trimmed)
    }

    private fun allStates(ctx: Context): Map<String, SubtitleTitleState> {
        val raw = prefs(ctx).getString(KEY_STATES, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { obj.getJSONObject(it).toTitleState() }
        }.getOrDefault(emptyMap())
    }

    private fun persistStates(ctx: Context, map: Map<String, SubtitleTitleState>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.toJson()) }
        prefs(ctx).edit().putString(KEY_STATES, obj.toString()).apply()
    }

    private fun SubtitleTitleState.toJson(): JSONObject = JSONObject().apply {
        put("off", off)
        put("k", key ?: "")
        put("l", label ?: "")
        put("g", lang ?: "")
        put("e", episode ?: "")
        put(
            "f",
            JSONArray().apply {
                files.forEach { put(JSONObject().put("u", it.url).put("n", it.lang)) }
            }
        )
    }

    private fun JSONObject.toTitleState(): SubtitleTitleState {
        val rawFiles = optJSONArray("f")
        val files = buildList {
            if (rawFiles != null) {
                for (i in 0 until rawFiles.length()) {
                    val o = rawFiles.optJSONObject(i) ?: continue
                    val url = o.optString("u")
                    if (url.isNotBlank()) add(SubtitleFileRef(url, o.optString("n")))
                }
            }
        }
        return SubtitleTitleState(
            off = optBoolean("off"),
            key = optString("k").ifBlank { null },
            label = optString("l").ifBlank { null },
            lang = optString("g").ifBlank { null },
            episode = optString("e").ifBlank { null },
            files = files
        )
    }
}
