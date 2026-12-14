package com.bitstream.app.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Captures a loudness envelope of the audio being played, so subtitle timing can
 * be checked against where speech actually is.
 *
 * It runs as an [AudioProcessor] inside the player's audio sink, which means it
 * sees decoded PCM for free: no second decode pass, no extra network. The energy
 * of each 50 ms window is appended to a bounded ring buffer. A "session" ties the
 * buffer's first bin to a media position; the player starts a new one on open,
 * media change and seek, which is what makes the bins map back to media time.
 *
 * The envelope is only a hint, so it is best effort throughout: any error just
 * means the auto-sync button reports that it has no data yet.
 */
object AudioEnvelope {
    /** Bin size in milliseconds. 50 ms is fine for a global offset and cheap. */
    const val BIN_MS = 50

    /** About 12 minutes at 20 bins per second, roughly 57 KB. */
    private const val MAX_BINS = 12 * 60 * 20

    private val lock = Any()
    private val bins = FloatArray(MAX_BINS)
    private var count = 0
    private var writeIndex = 0
    private var droppedBins = 0
    private var baseMediaMs = 0L
    private var sessionActive = false

    // Bumped on every session start; the processor resets its partial bin when it
    // notices, which avoids a cross-thread call into the audio thread.
    @Volatile
    private var generation = 0

    private val processor = EnvelopeProcessor()

    val audioProcessor: AudioProcessor get() = processor

    internal fun currentGeneration(): Int = generation

    /** Starts a fresh session whose first bin is the sample at [mediaPositionMs]. */
    fun beginSession(mediaPositionMs: Long) {
        synchronized(lock) {
            count = 0
            writeIndex = 0
            droppedBins = 0
            baseMediaMs = mediaPositionMs.coerceAtLeast(0L)
            sessionActive = true
        }
        generation++
    }

    fun clear() {
        synchronized(lock) {
            count = 0
            writeIndex = 0
            droppedBins = 0
            sessionActive = false
        }
        generation++
    }

    /** Called from the audio thread once per complete bin. */
    internal fun append(level: Float) {
        synchronized(lock) {
            if (!sessionActive) return
            if (count == MAX_BINS) droppedBins++
            bins[writeIndex] = level
            writeIndex = (writeIndex + 1) % MAX_BINS
            if (count < MAX_BINS) count++
        }
    }

    /**
     * A copy of the captured envelope, oldest bin first, or null when less than
     * [minMs] of audio has been captured. Reading it is cheap and safe to call
     * from any thread.
     */
    fun snapshot(minMs: Long = 20_000L): Snapshot? {
        synchronized(lock) {
            val n = count
            if (n < (minMs / BIN_MS).toInt()) return null
            val out = FloatArray(n)
            val start = if (n < MAX_BINS) 0 else writeIndex
            for (i in 0 until n) out[i] = bins[(start + i) % MAX_BINS]
            // The oldest surviving bin is that many bins past the session start.
            return Snapshot(out, BIN_MS, baseMediaMs + droppedBins.toLong() * BIN_MS)
        }
    }

    data class Snapshot(val levels: FloatArray, val binMs: Int, val baseMediaMs: Long) {
        val durationMs: Long get() = levels.size.toLong() * binMs
    }
}

/**
 * A pass-through [AudioProcessor] that computes the RMS of each 50 ms window and
 * hands it to [AudioEnvelope]. It never changes the audio, so it can sit in the
 * chain next to the volume boost.
 */
@OptIn(UnstableApi::class)
internal class EnvelopeProcessor : AudioProcessor {

    private var format = AudioFormat.NOT_SET
    private var encoding = C.ENCODING_INVALID
    private var channelCount = 2
    private var samplesPerBin = 1
    private var accum = 0.0
    private var accumCount = 0
    private var seenGeneration = -1
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        format = inputAudioFormat
        encoding = inputAudioFormat.encoding
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        samplesPerBin = (inputAudioFormat.sampleRate.toLong() * AudioEnvelope.BIN_MS / 1000)
            .toInt()
            .coerceAtLeast(1)
        accum = 0.0
        accumCount = 0
        return inputAudioFormat
    }

    override fun isActive(): Boolean = format != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        // A new session (open, media change, seek) restarts the partial bin, so a
        // stale half-bin never bleeds into the fresh mapping.
        val generation = AudioEnvelope.currentGeneration()
        if (generation != seenGeneration) {
            seenGeneration = generation
            accum = 0.0
            accumCount = 0
        }

        val supported = encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT
        if (supported) {
            val samplesPerEmit = samplesPerBin.toLong() * channelCount
            val read = inputBuffer.duplicate()
            if (encoding == C.ENCODING_PCM_FLOAT) {
                while (read.remaining() >= 4) {
                    val v = read.float
                    accum += (v * v).toDouble()
                    if (++accumCount >= samplesPerEmit) emitBin()
                }
            } else {
                while (read.remaining() >= 2) {
                    val v = read.short / 32768f
                    accum += (v * v).toDouble()
                    if (++accumCount >= samplesPerEmit) emitBin()
                }
            }
        }

        // Unchanged pass-through.
        val out = replaceOutputBuffer(inputBuffer.remaining())
        out.put(inputBuffer)
        out.flip()
    }

    private fun emitBin() {
        val rms = if (accumCount > 0) sqrt(accum / accumCount).toFloat() else 0f
        AudioEnvelope.append(rms.coerceIn(0f, 1f))
        accum = 0.0
        accumCount = 0
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean =
        inputEnded && outputBuffer === AudioProcessor.EMPTY_BUFFER

    @Suppress("DEPRECATION")
    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
    }

    override fun reset() {
        flush()
        format = AudioFormat.NOT_SET
        encoding = C.ENCODING_INVALID
        accum = 0.0
        accumCount = 0
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (outputBuffer.capacity() < size) {
            outputBuffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }
        return outputBuffer
    }
}
