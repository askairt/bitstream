package com.bitstream.app.engine

import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.Qualities
import kotlinx.coroutines.withTimeoutOrNull

private val DIMENSION_REGEX = Regex("""(2160|1440|1080|720|480|360|240)p""", RegexOption.IGNORE_CASE)
private val HEIGHT_REGEX = Regex("""(\d{3,4})""")

/**
 * Resolution label a link already advertises through its `quality` field, its
 * display name or its URL (e.g. `.../1080p/index.m3u8`).
 */
fun declaredQualityLabel(link: ExtractorLink): String? {
    Qualities.getStringByInt(link.quality).takeIf { it.isNotBlank() }?.let { return it }

    val haystack = "${link.name} ${link.url}"
    DIMENSION_REGEX.find(haystack)?.let { match ->
        val height = match.groupValues[1].toIntOrNull() ?: return@let
        return if (height >= 2160) "4K" else "${height}p"
    }
    if (haystack.contains("4k", true) || haystack.contains("2160", true)) return "4K"
    return null
}

/** Sort key for a source list: higher resolution first. Shared by both pickers. */
fun linkHeight(link: ExtractorLink): Int {
    // Extensions that do not set a quality get Qualities.Unknown (400), which is
    // not a real height; letting it through ranked unknown links above real 360p.
    if (link.quality > 0 && link.quality != Qualities.Unknown.value) return link.quality
    val label = declaredQualityLabel(link) ?: return 0
    if (label.equals("4K", ignoreCase = true)) return 2160
    return HEIGHT_REGEX.find(label)?.groupValues?.get(1)?.toIntOrNull() ?: 0
}

/** Formats a pixel height as a short label ("1080p", "4K"). */
private fun heightToLabel(height: Int): String? = when {
    height <= 0 -> null
    height >= 2160 -> "4K"
    else -> "${height}p"
}

/**
 * Probes an HLS/DASH manifest for its highest declared video height.
 *
 * Adaptive streams usually report `quality = Auto`, so the real resolution is
 * only known once the master playlist is read. The fetch is short and
 * best-effort (returns null on any failure or timeout).
 */
suspend fun probeResolution(link: ExtractorLink): String? {
    if (!link.isM3u8 && !link.isDash) return null

    // Only fetch when the URL clearly points to a manifest; some providers
    // mislabel direct media as HLS and we must not download the whole file.
    val looksLikeManifest = if (link.isM3u8) {
        link.url.contains("m3u8", ignoreCase = true)
    } else {
        link.url.contains(".mpd", ignoreCase = true)
    }
    if (!looksLikeManifest) return null

    val text = withTimeoutOrNull(6_000) {
        runCatching { app.get(link.url, headers = link.getAllHeaders()).text }.getOrNull()
    } ?: return null

    val heights = if (link.isM3u8) {
        Regex("""RESOLUTION=\d+x(\d+)""").findAll(text)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
    } else {
        Regex("""height="(\d+)"""").findAll(text)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
    }.toList()

    return heights.maxOrNull()?.let { heightToLabel(it) }
}
