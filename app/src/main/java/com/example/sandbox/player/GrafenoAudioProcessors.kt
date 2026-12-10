package com.example.sandbox.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.core.model.AudioChannelMixMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Thread-safe circular buffer holding 16 kHz / 16-bit / Mono PCM audio samples
 * tapped directly from Media3's decoded audio pipeline (zero microphone permission required).
 */
class PcmAudioRingBuffer(
    private val capacityBytes: Int = 160_000, // ~5 seconds at 16kHz 16-bit mono (32 KB/s)
) {
    private val buffer = ByteArray(capacityBytes.coerceAtLeast(32_000))
    private val lock = Any()
    private var head = 0
    private var tail = 0
    private var count = 0

    fun write(data: ByteArray, offset: Int = 0, length: Int) {
        if (length <= 0) return
        synchronized(lock) {
            val len = min(length, buffer.size)
            val srcStart = offset + (length - len)
            for (i in 0 until len) {
                buffer[tail] = data[srcStart + i]
                tail = (tail + 1) % buffer.size
                if (count == buffer.size) {
                    head = (head + 1) % buffer.size
                } else {
                    count++
                }
            }
        }
    }

    fun read(dest: ByteArray, offset: Int = 0, maxLength: Int): Int {
        if (maxLength <= 0) return 0
        synchronized(lock) {
            val toRead = min(maxLength, count)
            for (i in 0 until toRead) {
                dest[offset + i] = buffer[head]
                head = (head + 1) % buffer.size
            }
            count -= toRead
            return toRead
        }
    }

    fun availableBytes(): Int = synchronized(lock) { count }

    fun clear() {
        synchronized(lock) {
            head = 0
            tail = 0
            count = 0
        }
    }
}

/**
 * Real-time PCM mixer that adapts incoming 16-bit audio (1ch..8ch) according to
 * [AudioChannelMixMode]:
 * - [AudioChannelMixMode.ORIGINAL]: passes audio through unmodified.
 * - [AudioChannelMixMode.STEREO]: applies ITU-R BS.775 downmix for 5.1/7.1/quad tracks into balanced L/R.
 * - [AudioChannelMixMode.MONO]: folds all channels cleanly into unified dual-mono (L = R) for single-ear listening or speech clarity.
 */
@OptIn(UnstableApi::class)
class GrafenoChannelMixAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var mixMode: AudioChannelMixMode = AudioChannelMixMode.ORIGINAL

    @Volatile
    var activeInputChannels: Int = 0
        private set

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        activeInputChannels = inputAudioFormat.channelCount
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return AudioProcessor.AudioFormat(
            inputAudioFormat.sampleRate,
            inputAudioFormat.channelCount,
            C.ENCODING_PCM_16BIT,
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val frameSize = channels * 2
        val frameCount = remaining / frameSize
        if (frameCount <= 0) return

        val out = replaceOutputBuffer(frameCount * frameSize).order(ByteOrder.LITTLE_ENDIAN)
        val mode = mixMode

        if (mode == AudioChannelMixMode.ORIGINAL || (channels == 1 && mode == AudioChannelMixMode.STEREO)) {
            val dup = inputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN)
            dup.limit(frameCount * frameSize)
            out.put(dup)
            inputBuffer.position(inputBuffer.position() + frameCount * frameSize)
            out.flip()
            return
        }

        val inBuf = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val frameSamples = ShortArray(channels)

        for (f in 0 until frameCount) {
            for (ch in 0 until channels) {
                frameSamples[ch] = inBuf.getShort()
            }
            when (mode) {
                AudioChannelMixMode.STEREO -> {
                    val (l, r) = downmixToStereoSample(frameSamples, channels)
                    out.putShort(l)
                    out.putShort(r)
                    for (extra in 2 until channels) {
                        out.putShort(0)
                    }
                }

                AudioChannelMixMode.MONO -> {
                    val mono = foldToMonoSample(frameSamples, channels)
                    for (ch in 0 until channels) {
                        out.putShort(mono)
                    }
                }

                AudioChannelMixMode.ORIGINAL -> Unit
            }
        }
        out.flip()
    }

    override fun onReset() {
        activeInputChannels = 0
    }

    companion object {
        private const val CENTER_SURROUND_COEFF = 0.70710677f

        fun downmixToStereoSample(samples: ShortArray, channelCount: Int): Pair<Short, Short> {
            return when {
                channelCount <= 0 -> 0.toShort() to 0.toShort()
                channelCount == 1 -> samples[0] to samples[0]
                channelCount == 2 -> samples[0] to samples[1]
                channelCount == 4 -> {
                    // Quad: FL, FR, BL, BR
                    val l = (samples[0] + 0.707f * samples[2]) * 0.62f
                    val r = (samples[1] + 0.707f * samples[3]) * 0.62f
                    clampShort(l) to clampShort(r)
                }
                channelCount >= 6 -> {
                    // 5.1 / 7.1 ITU-R BS.775: FL(0), FR(1), FC(2), LFE(3), BL(4), BR(5), [SL(6), SR(7)]
                    var l = samples[0].toFloat() + CENTER_SURROUND_COEFF * samples[2].toFloat() + CENTER_SURROUND_COEFF * samples[4].toFloat()
                    var r = samples[1].toFloat() + CENTER_SURROUND_COEFF * samples[2].toFloat() + CENTER_SURROUND_COEFF * samples[5].toFloat()
                    if (channelCount >= 8) {
                        l += CENTER_SURROUND_COEFF * samples[6].toFloat()
                        r += CENTER_SURROUND_COEFF * samples[7].toFloat()
                    }
                    // Normalize gently to prevent digital clipping on multi-channel peaks
                    val norm = if (channelCount >= 8) 0.48f else 0.56f
                    clampShort(l * norm) to clampShort(r * norm)
                }
                else -> {
                    // 3ch / 5ch fallback
                    var l = samples[0].toFloat()
                    var r = samples[1].toFloat()
                    val center = samples[2].toFloat() * CENTER_SURROUND_COEFF
                    l += center
                    r += center
                    clampShort(l * 0.62f) to clampShort(r * 0.62f)
                }
            }
        }

        fun foldToMonoSample(samples: ShortArray, channelCount: Int): Short {
            if (channelCount <= 0) return 0
            if (channelCount == 1) return samples[0]
            if (channelCount == 2) {
                val avg = ((samples[0].toInt() + samples[1].toInt()) * 0.5f)
                return clampShort(avg)
            }
            val (l, r) = downmixToStereoSample(samples, channelCount)
            return clampShort((l.toInt() + r.toInt()) * 0.5f)
        }

        private fun clampShort(value: Float): Short {
            return value.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}

/**
 * Zero-permission PCM audio tap attached to Media3's decoded audio sink.
 * Passes audio frames untouched to speakers while downsampling 16-bit PCM in-flight
 * to 16 kHz Mono PCM for real-time offline speech recognition when [tapEnabled] is active.
 */
@OptIn(UnstableApi::class)
class LiveAudioTapProcessor(
    val ringBuffer: PcmAudioRingBuffer,
) : BaseAudioProcessor() {

    @Volatile
    var tapEnabled: Boolean = false

    private var resamplePhase: Double = 0.0
    private var scratchOut = ByteArray(8192)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.sampleRate <= 0 ||
            inputAudioFormat.channelCount <= 0
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val frameSize = channels * 2
        val frameCount = remaining / frameSize
        if (frameCount <= 0) return

        val copyBytes = frameCount * frameSize
        val out = replaceOutputBuffer(copyBytes).order(ByteOrder.LITTLE_ENDIAN)

        if (tapEnabled) {
            val tapView = inputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN)
            tapResampleTo16kMono(
                inBuf = tapView,
                frameCount = frameCount,
                channelCount = channels,
                inputSampleRate = sampleRate,
            )
        }

        val passthrough = inputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        passthrough.limit(copyBytes)
        out.put(passthrough)
        inputBuffer.position(inputBuffer.position() + copyBytes)
        out.flip()
    }

    override fun onFlush() {
        resamplePhase = 0.0
    }

    override fun onReset() {
        resamplePhase = 0.0
    }

    private fun tapResampleTo16kMono(
        inBuf: ByteBuffer,
        frameCount: Int,
        channelCount: Int,
        inputSampleRate: Int,
    ) {
        val step = TARGET_SAMPLE_RATE.toDouble() / inputSampleRate.toDouble()
        val estimatedOutBytes = ((frameCount * step).toInt() + 8) * 2
        if (scratchOut.size < estimatedOutBytes) {
            scratchOut = ByteArray(estimatedOutBytes)
        }
        var outLen = 0
        for (f in 0 until frameCount) {
            var sum = 0
            for (ch in 0 until channelCount) {
                sum += inBuf.getShort().toInt()
            }
            resamplePhase += step
            if (resamplePhase >= 1.0) {
                resamplePhase -= 1.0
                val mono = (sum / channelCount).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                scratchOut[outLen++] = (mono and 0xFF).toByte()
                scratchOut[outLen++] = ((mono shr 8) and 0xFF).toByte()
            }
        }
        if (outLen > 0) {
            ringBuffer.write(scratchOut, 0, outLen)
        }
    }

    companion object {
        const val TARGET_SAMPLE_RATE = 16_000
    }
}
