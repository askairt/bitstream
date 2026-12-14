package com.bitstream.app.engine

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.ssa.SsaParser
import androidx.media3.extractor.text.subrip.SubripParser
import androidx.media3.extractor.text.ttml.TtmlParser
import androidx.media3.extractor.text.webvtt.WebvttParser

private val SUPPORTED_SUBTITLE_MIMES = setOf(
    MimeTypes.TEXT_VTT,
    MimeTypes.TEXT_SSA,
    MimeTypes.APPLICATION_SUBRIP,
    MimeTypes.APPLICATION_TTML,
    MimeTypes.APPLICATION_MP4VTT
)

/**
 * A media3 [SubtitleParser] that applies a user sync offset and text transforms
 * (uppercase) while delegating the actual parsing to the matching built-in
 * parser. The offset is read live so a track re-parse picks up new values.
 */
@OptIn(UnstableApi::class)
class OffsetSubtitleParser(
    private val offsetMs: () -> Long,
    private val uppercase: () -> Boolean
) : SubtitleParser {

    private var delegate: SubtitleParser? = null

    override fun getCueReplacementBehavior(): Int =
        delegate?.cueReplacementBehavior ?: Format.CUE_REPLACEMENT_BEHAVIOR_REPLACE

    override fun parse(
        data: ByteArray,
        offset: Int,
        length: Int,
        outputOptions: SubtitleParser.OutputOptions,
        output: Consumer<CuesWithTiming>
    ) {
        val text = runCatching { String(data, offset, length, Charsets.UTF_8) }.getOrNull() ?: return
        val parser = delegate ?: sniff(text).also { delegate = it } ?: return

        // Uppercase rewriting can corrupt SSA header/style text and the XML of a
        // TTML document (tags and namespaces), so leave both untouched.
        val prepared = if (uppercase() && parser !is SsaParser && parser !is TtmlParser) {
            text.uppercase()
        } else {
            text
        }
        val bytes = prepared.toByteArray(Charsets.UTF_8)
        val shiftUs = offsetMs() * 1000L

        parser.parse(
            bytes,
            0,
            bytes.size,
            outputOptions,
            Consumer { cuesWithTiming ->
                output.accept(
                    CuesWithTiming(
                        cuesWithTiming.cues,
                        cuesWithTiming.startTimeUs - shiftUs,
                        cuesWithTiming.durationUs
                    )
                )
            }
        )
    }

    override fun reset() {
        delegate?.reset()
    }

    private fun sniff(text: String): SubtitleParser? {
        val trimmed = text.trimStart('\uFEFF', '\u200B', ' ', '\n', '\r', '\t')
        return when {
            trimmed.take(16).contains("WEBVTT", ignoreCase = true) -> WebvttParser()
            trimmed.startsWith("<?xml", ignoreCase = true) || trimmed.startsWith("<tt", true) ->
                TtmlParser()
            trimmed.startsWith("[Script Info]", true) ||
                trimmed.startsWith("Title:", true) ||
                trimmed.startsWith("[V4", true) -> SsaParser()
            else -> SubripParser()
        }
    }
}

/** [SubtitleParser.Factory] that always returns an [OffsetSubtitleParser]. */
@OptIn(UnstableApi::class)
class SubtitleParserFactoryImpl(
    private val offsetMs: () -> Long,
    private val uppercase: () -> Boolean
) : SubtitleParser.Factory {

    override fun supportsFormat(format: Format): Boolean =
        SUPPORTED_SUBTITLE_MIMES.contains(format.sampleMimeType)

    override fun getCueReplacementBehavior(format: Format): Int =
        Format.CUE_REPLACEMENT_BEHAVIOR_REPLACE

    override fun create(format: Format): SubtitleParser =
        OffsetSubtitleParser(offsetMs, uppercase)
}
