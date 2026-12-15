package com.bitstream.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The detected extension picks the parser media3 uses and the name the file is
 * cached under. Getting it wrong is what once saved a VTT body as `.srt`: the
 * SubRip parser found no cues, the track was disabled with "Disabling track due
 * to error", and the startup sanitizer then deleted the file as a mismatch.
 */
class SubtitleFilesTest {

    @Test
    fun `detects subrip`() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\nHello\n"
        assertEquals("srt", SubtitleFiles.extensionFor(srt))
    }

    @Test
    fun `a webvtt body is never taken for subrip`() {
        // VTT cues contain the same arrow, so the header has to win.
        val vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHello\n"
        assertEquals("vtt", SubtitleFiles.extensionFor(vtt))
    }

    @Test
    fun `detects advanced substation alpha from either marker`() {
        val withScriptInfo = "[Script Info]\nTitle: t\n\n[Events]\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Hi\n"
        assertEquals("ass", SubtitleFiles.extensionFor(withScriptInfo))

        val eventsOnly = "[Events]\nFormat: Layer, Start, End, Text\nDialogue: 0,0:00:01.00,0:00:02.00,Hi\n"
        assertEquals("ass", SubtitleFiles.extensionFor(eventsOnly))
    }

    @Test
    fun `detects ttml`() {
        val ttml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<tt xmlns=\"http://www.w3.org/ns/ttml\"><body/></tt>"
        assertEquals("ttml", SubtitleFiles.extensionFor(ttml))
    }

    @Test
    fun `tolerates a byte order mark and leading whitespace`() {
        assertEquals("vtt", SubtitleFiles.extensionFor("\uFEFFWEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHi\n"))
        assertEquals("srt", SubtitleFiles.extensionFor("\n\n  1\n00:00:01,000 --> 00:00:02,000\nHi\n"))
    }

    @Test
    fun `refuses anything that is not a subtitle`() {
        assertNull(SubtitleFiles.extensionFor(""))
        assertNull(SubtitleFiles.extensionFor("   \n\t "))
        // The error page a provider returns instead of the file.
        assertNull(SubtitleFiles.extensionFor("<html><head><title>404</title></head><body>Not found</body></html>"))
        assertNull(SubtitleFiles.extensionFor("{\"error\":\"rate limited\"}"))
        assertNull(SubtitleFiles.extensionFor("just some prose without any timing"))
    }

    @Test
    fun `looksLikeSubtitle agrees with the detection`() {
        assertTrue(SubtitleFiles.looksLikeSubtitle("1\n00:00:01,000 --> 00:00:02,000\nHi\n"))
        assertFalse(SubtitleFiles.looksLikeSubtitle("<html><body>404</body></html>"))
    }

    @Test
    fun `only reads the head of the payload`() {
        // Detection sniffs the first 8 KiB, so a timing arrow buried far into a
        // page must not turn it into a subtitle.
        val buried = "x".repeat(9_000) + "\n00:00:01,000 --> 00:00:02,000\n"
        assertNull(SubtitleFiles.extensionFor(buried))
    }
}
