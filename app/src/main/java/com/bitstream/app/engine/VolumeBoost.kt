package com.bitstream.app.engine

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Volume booster.
 *
 * CloudStream ships a dynamic-range compressor but it is easy to end up with no
 * audible change (it only activates for PCM_16BIT/PCM_FLOAT and depends on being
 * wired into the audio sink chain). This is a straightforward, always-on gain
 * stage with a soft-knee limiter so boosting does not just clip:
 *
 *  - it is installed through a custom [DefaultRenderersFactory] so it definitely
 *    runs on the decoded PCM of every stream, and
 *  - the gain is a volatile that the processor reads on every buffer, so moving
 *    the slider changes loudness instantly without reloading the player.
 *
 * Unsupported encodings are passed through untouched.
 */
object VolumeBoost {
    const val MAX_DB = 30f

    @Volatile
    private var gainDbValue = 0f
    private val processor = VolumeBoostProcessor()

    val audioProcessor: AudioProcessor get() = processor

    fun setGainDb(db: Float) {
        gainDbValue = db.coerceIn(0f, MAX_DB)
    }

    fun gainDb(): Float = gainDbValue

    /** Linear gain for the current setting; 1.0 (no-op) when off. */
    fun linearGain(): Float =
        if (gainDbValue <= 0.05f) 1f else 10.0.pow(gainDbValue / 20.0).toFloat()
}

@OptIn(UnstableApi::class)
internal class VolumeBoostProcessor : AudioProcessor {

    private var format = AudioFormat.NOT_SET
    private var encoding = C.ENCODING_INVALID
    private var channelCount = 2
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        format = inputAudioFormat
        encoding = inputAudioFormat.encoding
        channelCount = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    // Always active so the gain can be changed live (isActive is only read at
    // configure time). When the gain is off we simply copy the input through.
    override fun isActive(): Boolean = format != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        val gain = VolumeBoost.linearGain()
        val supported = encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT
        val out = replaceOutputBuffer(inputBuffer.remaining())

        when {
            gain == 1f || !supported -> out.put(inputBuffer)
            encoding == C.ENCODING_PCM_FLOAT -> {
                val frames = inputBuffer.remaining() / (4 * channelCount)
                repeat(frames * channelCount) {
                    out.putFloat(limit(inputBuffer.float * gain))
                }
            }
            else -> { // PCM_16BIT
                val frames = inputBuffer.remaining() / (2 * channelCount)
                repeat(frames * channelCount) {
                    val sample = inputBuffer.short / 32768f
                    val y = limit(sample * gain).coerceIn(-1f, 1f)
                    out.putShort((y * 32767f).toInt().toShort())
                }
            }
        }
        out.flip()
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
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (outputBuffer.capacity() < size) {
            // Native order matters: the sink reads little-endian on Android, so a
            // big-endian buffer here produced garbled audio.
            outputBuffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }
        return outputBuffer
    }

    /** Soft-knee limiter: linear below [SOFT_KNEE], smoothly bounded above it. */
    private fun limit(x: Float): Float {
        val a = abs(x)
        if (a <= SOFT_KNEE) return x
        val over = (a - SOFT_KNEE) / (1f - SOFT_KNEE)
        val limited = SOFT_KNEE + (1f - SOFT_KNEE) * tanh(over)
        return if (x < 0f) -limited else limited
    }

    private companion object {
        const val SOFT_KNEE = 0.70710678f
    }
}

/** Renderers factory that inserts the [VolumeBoost] processor into the audio sink. */
@OptIn(UnstableApi::class)
class BoostRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setAudioProcessorChain(
                DefaultAudioSink.DefaultAudioProcessorChain(
                    // The envelope tap sits before the boost so it always reads the
                    // source level, whatever the gain is set to.
                    AudioEnvelope.audioProcessor,
                    VolumeBoost.audioProcessor
                )
            )
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
    }
}
