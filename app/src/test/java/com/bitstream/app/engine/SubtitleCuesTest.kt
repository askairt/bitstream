package com.bitstream.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The timing rule the Compose subtitle overlay uses.
 *
 * The media3 parse path itself is not covered here: the parsers initialise
 * Android framework classes, which a plain JVM unit test does not have, so
 * `SubtitleCues.parse` is still checked by hand on a device. What is pinned here
 * is the rule around it: the side-loaded delay is applied at render time, and a
 * positive delay shows the line earlier.
 */
class SubtitleCuesTest {

    private val cues = listOf(
        SubtitleCue(startMs = 2_000L, durationMs = 2_000L, text = "A"),
        SubtitleCue(startMs = 6_000L, durationMs = 2_000L, text = "B")
    )

    @Test
    fun `the per title offset is added to the position`() {
        // Without an offset the first cue has not started yet.
        assertNull(subtitleLineAt(cues, positionMs = 1_500L, offsetMs = 0L))
        // A positive delay moves the whole track earlier, which is what the sync
        // screen means by a positive offset.
        assertEquals("A", subtitleLineAt(cues, positionMs = 1_500L, offsetMs = 1_000L)?.text)
        // A negative delay holds the track back.
        assertNull(subtitleLineAt(cues, positionMs = 2_500L, offsetMs = -1_000L))
    }

    @Test
    fun `a cue covers its start and not its end`() {
        val one = listOf(SubtitleCue(startMs = 1_000L, durationMs = 1_000L, text = "A"))
        assertEquals("A", subtitleLineAt(one, positionMs = 1_000L, offsetMs = 0L)?.text)
        assertNull(subtitleLineAt(one, positionMs = 2_000L, offsetMs = 0L))
    }

    @Test
    fun `a cue without a duration stays up until the next one`() {
        val open = listOf(
            SubtitleCue(startMs = 1_000L, durationMs = 0L, text = "A"),
            SubtitleCue(startMs = 5_000L, durationMs = 1_000L, text = "B")
        )
        assertEquals("A", subtitleLineAt(open, positionMs = 3_000L, offsetMs = 0L)?.text)
        assertEquals("B", subtitleLineAt(open, positionMs = 5_500L, offsetMs = 0L)?.text)
    }

    @Test
    fun `the last cue that started wins when they overlap`() {
        val overlapping = listOf(
            SubtitleCue(startMs = 1_000L, durationMs = 5_000L, text = "A"),
            SubtitleCue(startMs = 2_000L, durationMs = 1_000L, text = "B")
        )
        assertEquals("B", subtitleLineAt(overlapping, positionMs = 2_500L, offsetMs = 0L)?.text)
    }

    @Test
    fun `a gap between cues shows nothing`() {
        assertNull(subtitleLineAt(cues, positionMs = 5_000L, offsetMs = 0L))
    }

    @Test
    fun `no cues means no line`() {
        assertNull(subtitleLineAt(emptyList(), positionMs = 1_000L, offsetMs = 0L))
    }
}