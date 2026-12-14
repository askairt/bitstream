package com.bitstream.app.engine

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Helpers shared by the subtitle downloaders and the player for the side-loaded
 * files kept in `cache/subs`.
 *
 * Downloads used to be written without looking at the payload, so an HTML error
 * page or an empty body was saved as `.srt`; media3 then disabled the track with
 * "Disabling track due to error" on every playback. The format is detected now
 * so a VTT or ASS payload gets the extension its parser expects, and the same
 * helpers drop bad files from the cache and keep the player from restoring one.
 */
object SubtitleFiles {
    private const val SNIFF_BYTES = 8 * 1024
    private const val MAX_CACHED = 20

    fun dir(context: Context): File = File(context.cacheDir, "subs").apply { mkdirs() }

    /**
     * Extension for the payload, or null when it is not a subtitle media3 can
     * parse. The order matters: VTT and ASS payloads also contain "-->" and
     * "<tt" markers elsewhere.
     */
    fun extensionFor(text: String): String? {
        if (text.isBlank()) return null
        val head = text.take(SNIFF_BYTES).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when {
            head.startsWith("WEBVTT", ignoreCase = true) -> "vtt"
            head.contains("[Script Info]", ignoreCase = true) ||
                head.contains("[Events]", ignoreCase = true) -> "ass"
            head.contains("<tt", ignoreCase = true) -> "ttml"
            head.contains("-->") -> "srt"
            else -> null
        }
    }

    fun looksLikeSubtitle(text: String): Boolean = extensionFor(text) != null

    /** Checks a side-loaded ref. Remote URLs are assumed to be fine. */
    fun isUsableRef(context: Context, ref: String): Boolean {
        if (!ref.startsWith("content://") && !ref.startsWith("file://")) return true
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(ref))?.use { input ->
                val buffer = ByteArray(SNIFF_BYTES)
                val read = input.read(buffer)
                read > 0 && looksLikeSubtitle(String(buffer, 0, read, Charsets.UTF_8))
            } ?: false
        }.getOrDefault(false)
    }

    /** Keeps only the newest [MAX_CACHED] files, matching the downloaders. */
    fun prune(context: Context) {        dir(context).listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_CACHED)
            ?.forEach { runCatching { it.delete() } }
    }

    /**
     * Deletes cached files that are empty, not a subtitle, or whose content no
     * longer matches their extension (for example a VTT body saved as `.srt` by
     * an older build). The player calls this at startup.
     */
    fun sanitizeCache(context: Context) {
        dir(context).listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val payload = runCatching {
                file.inputStream().use { input ->
                    val buffer = ByteArray(SNIFF_BYTES)
                    val read = input.read(buffer)
                    if (read <= 0) "" else String(buffer, 0, read, Charsets.UTF_8)
                }
            }.getOrDefault("")
            val detected = extensionFor(payload)
            val fileExt = file.extension.lowercase()
            val compatible = detected != null &&
                (detected == fileExt || (detected == "ass" && fileExt == "ssa"))
            if (!compatible) runCatching { file.delete() }
        }
    }

    /**
     * Saves a downloaded payload (raw subtitle text, or a zip that contains one)
     * as a cached subtitle file, or null when it is not a subtitle media3 can
     * parse. Shared by the online providers so they all get the same format
     * detection, naming and cache pruning.
     */
    fun savePayload(context: Context, prefix: String, language: String, bytes: ByteArray?): File? {
        if (bytes == null || bytes.isEmpty()) return null
        val text = if (bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            OpenSubtitles.unzipFirstSubtitle(bytes)
        } else {
            bytes.toString(Charsets.UTF_8)
        } ?: return null
        if (text.isBlank()) return null
        val extension = extensionFor(text) ?: return null
        val file = File(
            dir(context),
            "${prefix}_${System.currentTimeMillis()}_${language.ifBlank { "xx" }}.$extension"
        )
        return runCatching {
            file.writeText(text)
            prune(context)
            file
        }.getOrNull()
    }
}