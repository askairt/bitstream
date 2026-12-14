package com.bitstream.app.engine

import kotlin.math.abs

/**
 * Estimates one global offset that lines a side-loaded subtitle up with the
 * audio, using the loudness envelope captured during playback.
 *
 * The idea, the same one behind ffsubsync and friends: subtitles mostly appear
 * while someone is speaking, so a subtitle signal (1 while a cue is on screen)
 * correlates best with the audio energy once the two are aligned. Sliding the
 * subtitle signal across the envelope and taking the lag with the highest
 * correlation gives the offset.
 *
 * This fixes the common case of a subtitle that is uniformly early or late. It
 * cannot fix a release that was cut differently from the source, where the drift
 * is not constant.
 */
object SubtitleAutoSync {

    /** How far each way to look for the offset. */
    private const val MAX_SHIFT_MS = 30_000

    /** A rival peak closer than this to the winner does not count as a rival. */
    private const val MIN_PEAK_SEPARATION_MS = 2_000

    /** Below this the result is reported as weak instead of being applied. */
    const val MIN_CONFIDENCE = 0.15f

    data class Result(
        /** Delay to apply, in this app's convention (positive = subtitles earlier). */
        val offsetMs: Long,
        /** 0..1; higher means the winning lag clearly beat every other candidate. */
        val confidence: Float,
        /** How much audio the estimate looked at. */
        val sampledMs: Long
    )

    fun estimate(
        levels: FloatArray,
        binMs: Int,
        baseMediaMs: Long,
        cues: List<SubtitleCue>
    ): Result? {
        if (levels.size < 8 || binMs <= 0 || cues.isEmpty()) return null

        // Only the most recent stretch matters for alignment, and capping it keeps
        // the correlation quick however long the user has been watching.
        val capBins = (5 * 60 * 1000) / binMs
        val start = if (levels.size > capBins) levels.size - capBins else 0
        val samples = if (start == 0) levels else levels.copyOfRange(start, levels.size)
        val sampleBaseMs = baseMediaMs + start.toLong() * binMs

        val n = samples.size

        // Subtitle indicator over the same time grid.
        val sub = FloatArray(n)
        for (cue in cues) {
            val from = ((cue.startMs - sampleBaseMs) / binMs).toInt()
            val to = ((cue.endMs - sampleBaseMs) / binMs).toInt()
            val a = maxOf(0, from)
            val b = minOf(n - 1, to)
            for (i in a..b) sub[i] = 1f
        }

        var meanLevel = 0.0
        for (v in samples) meanLevel += v
        meanLevel /= n
        var meanSub = 0.0
        for (v in sub) meanSub += v
        meanSub /= n

        val env = FloatArray(n) { samples[it] - meanLevel.toFloat() }
        val sig = FloatArray(n) { sub[it] - meanSub.toFloat() }

        var envEnergy = 0.0
        for (v in env) envEnergy += v.toDouble() * v
        var sigEnergy = 0.0
        for (v in sig) sigEnergy += v.toDouble() * v
        if (envEnergy < 1e-6 || sigEnergy < 1e-6) return null

        val maxShift = (MAX_SHIFT_MS / binMs).coerceAtLeast(1)

        // Cross-correlation of envelope and subtitle signal at one lag.
        fun scoreAt(shift: Int): Double {
            var acc = 0.0
            if (shift >= 0) {
                var i = shift
                while (i < n) {
                    acc += env[i].toDouble() * sig[i - shift]
                    i++
                }
            } else {
                var i = 0
                val limit = n + shift
                while (i < limit) {
                    acc += env[i].toDouble() * sig[i - shift]
                    i++
                }
            }
            return acc
        }

        var bestScore = Double.NEGATIVE_INFINITY
        var bestShift = 0
        for (shift in -maxShift..maxShift) {
            val acc = scoreAt(shift)
            if (acc > bestScore) {
                bestScore = acc
                bestShift = shift
            }
        }
        if (bestScore <= 0.0) return null

        // The strongest score far enough from the winner is the confidence base.
        val separation = (MIN_PEAK_SEPARATION_MS / binMs).coerceAtLeast(1)
        var rival = 0.0
        for (shift in -maxShift..maxShift) {
            if (abs(shift - bestShift) < separation) continue
            val acc = scoreAt(shift)
            if (acc > rival) rival = acc
        }

        val ratio = if (rival <= 0.0) 1.0 else bestScore / rival
        val confidence = ((ratio - 1.0) / 2.0).coerceIn(0.0, 1.0).toFloat()

        // The subtitle bin at (i - bestShift) lines up with the audio at bin i, so
        // a cue at C lines up with audio at C + bestShift*bins. A positive shift
        // means the subtitle is early, which is a negative delay in this app.
        val offsetMs = -bestShift.toLong() * binMs
        return Result(offsetMs, confidence, n.toLong() * binMs)
    }
}
