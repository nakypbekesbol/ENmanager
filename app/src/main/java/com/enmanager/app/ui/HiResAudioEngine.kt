package com.enmanager.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

internal object PcmCodec {
    fun bytesPerSample(encoding: Int): Int = when (encoding) {
        AudioFormat.ENCODING_PCM_8BIT -> 1
        AudioFormat.ENCODING_PCM_16BIT -> 2
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 4
        else -> throw IllegalArgumentException("Unsupported PCM encoding $encoding")
    }

    fun decode(source: ByteBuffer, encoding: Int): FloatArray {
        val buf = source.slice().order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(buf.remaining() / bytesPerSample(encoding))
        when (encoding) {
            AudioFormat.ENCODING_PCM_8BIT -> for (i in out.indices) {
                out[i] = ((buf.get().toInt() and 0xFF) - 128) / 128f
            }
            AudioFormat.ENCODING_PCM_16BIT -> for (i in out.indices) {
                out[i] = buf.short / 32768f
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> for (i in out.indices) {
                val b0 = buf.get().toInt() and 0xFF
                val b1 = buf.get().toInt() and 0xFF
                val b2 = buf.get().toInt()
                out[i] = ((b2 shl 16) or (b1 shl 8) or b0) / 8388608f
            }
            AudioFormat.ENCODING_PCM_32BIT -> for (i in out.indices) {
                out[i] = (buf.int / 2147483648.0).toFloat()
            }
            else -> for (i in out.indices) {
                val value = buf.float
                out[i] = if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f
            }
        }
        return out
    }

    private fun safe(sample: Float): Float = if (sample.isFinite()) sample.coerceIn(-1f, 1f) else 0f

    fun to16(sample: Float): Short = (safe(sample) * 32768f).roundToInt().coerceIn(-32768, 32767).toShort()

    fun to24(sample: Float): Int = (safe(sample) * 8388608f).roundToInt().coerceIn(-8388608, 8388607)

    fun to32(sample: Float): Int =
        (safe(sample) * 2147483648.0).roundToLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
}

internal class PeakLimiter(private val channels: Int, sampleRate: Int) {
    private val release = (1.0 - exp(-1.0 / (sampleRate.coerceAtLeast(1) * 0.12))).toFloat()
    private val ceiling = 0.989f
    private var envelope = 1f

    fun process(samples: FloatArray, gain: Float) {
        if (!gain.isFinite() || channels <= 0) return
        if (!envelope.isFinite()) envelope = 1f
        var frame = 0
        while (frame + channels <= samples.size) {
            var peak = 0f
            for (c in 0 until channels) peak = maxOf(peak, abs(samples[frame + c] * gain))
            val target = if (peak > ceiling) ceiling / peak else 1f
            envelope = if (target < envelope) target else envelope + (target - envelope) * release
            for (c in 0 until channels) samples[frame + c] = samples[frame + c] * gain * envelope
            frame += channels
        }
    }

    fun reset() {
        envelope = 1f
    }
}

internal class SincResampler(private val channels: Int, srcRate: Int, dstRate: Int) {
    private val divisor = gcd(srcRate, dstRate)
    private val step = srcRate / divisor
    private val den = dstRate / divisor
    private val bandwidth = min(1.0, dstRate.toDouble() / srcRate.toDouble())
    private val half = ceil(16.0 / bandwidth).toInt()
    private val taps = half * 2
    private val phases = min(den, 4096)
    private val table = Array(phases) { phase -> buildKernel(phase.toDouble() / phases) }
    private var buffer = FloatArray(taps * channels * 4)
    private var frames = half - 1
    private var position = half - 1
    private var fraction = 0L

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    private fun buildKernel(offset: Double): FloatArray {
        val cutoff = bandwidth * 0.95
        val raw = DoubleArray(taps)
        var sum = 0.0
        for (k in 0 until taps) {
            val x = (k - half + 1) - offset
            val angle = PI * cutoff * x
            val sinc = if (abs(angle) < 1e-9) 1.0 else sin(angle) / angle
            val w = x / half
            val window = if (abs(w) >= 1.0) 0.0 else 0.42 + 0.5 * cos(PI * w) + 0.08 * cos(2.0 * PI * w)
            raw[k] = cutoff * sinc * window
            sum += raw[k]
        }
        val norm = if (sum.isFinite() && abs(sum) > 1e-12) sum else 1.0
        return FloatArray(taps) {
            val value = (raw[it] / norm).toFloat()
            if (value.isFinite()) value else 0f
        }
    }

    fun process(input: FloatArray): FloatArray {
        val incoming = input.size / channels
        val needed = (frames + incoming) * channels
        if (needed > buffer.size) buffer = buffer.copyOf(needed * 2)
        System.arraycopy(input, 0, buffer, frames * channels, incoming * channels)
        frames += incoming

        val capacity = ((incoming + taps).toLong() * den / step + 2).toInt()
        val out = FloatArray(capacity * channels)
        var written = 0
        while (position + half < frames) {
            val kernel = table[(fraction * phases / den).toInt()]
            val start = (position - half + 1) * channels
            for (c in 0 until channels) {
                var acc = 0f
                var index = start + c
                for (k in 0 until taps) {
                    acc += buffer[index] * kernel[k]
                    index += channels
                }
                out[written++] = if (acc.isFinite()) acc else 0f
            }
            fraction += step
            position += (fraction / den).toInt()
            fraction %= den
        }

        val drop = min(position - (half - 1), frames)
        if (drop > 0) {
            System.arraycopy(buffer, drop * channels, buffer, 0, (frames - drop) * channels)
            frames -= drop
            position -= drop
        }
        return out.copyOf(written)
    }

    fun drain(): FloatArray = process(FloatArray(half * channels))

    fun reset() {
        buffer.fill(0f)
        frames = half - 1
        position = half - 1
        fraction = 0L
    }
}

class HiResAudioEngine {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var workerThread: Thread? = null
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val seekTargetUs = AtomicLong(-1L)

    @Volatile var currentPositionMs: Int = 0
        private set
    @Volatile var durationMs: Int = 1
        private set
    @Volatile var isPlaying: Boolean = false
        private set
    @Volatile var isFinished: Boolean = false
        private set
    @Volatile var activeFormatLabel: String = ""
        private set
    @Volatile var audioSessionId: Int = 0
        private set
    @Volatile var lastError: String = ""
        private set

    @Volatile private var gainLinear: Float = 1.0f
    @Volatile private var volumeLinear: Float = 1.0f
    @Volatile private var cancelled = false

    fun setGainDb(db: Float) {
        val safeDb = if (db.isFinite()) db.coerceIn(0f, 12f) else 0f
        gainLinear = 10f.pow(safeDb / 20f)
    }

    fun setVolume(volume: Float) {
        volumeLinear = if (volume.isFinite()) volume.coerceIn(0f, 2f) else 1f
    }

    fun start(
        path: String,
        bitDepth: AudioBitDepth,
        sampleRateHz: Int,
        gainDb: Float,
        volume: Float = 1.0f,
        startPosMs: Int = 0,
        autoPlay: Boolean = true,
        onError: () -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        stop()
        cancelled = false
        setGainDb(gainDb)
        setVolume(volume)
        running.set(true)
        paused.set(!autoPlay)
        seekTargetUs.set(if (startPosMs > 0) startPosMs * 1000L else -1L)
        isFinished = false
        currentPositionMs = startPosMs.coerceAtLeast(0)
        isPlaying = autoPlay
        lastError = ""

        workerThread = Thread({
            var completed = false
            try {
                completed = try {
                    Session(path, bitDepth, sampleRateHz, bitDepth.locksDolby).play()
                } catch (first: Throwable) {
                    lastError = describe(first)
                    if (!running.get()) throw first
                    seekTargetUs.compareAndSet(-1L, if (currentPositionMs > 0) currentPositionMs * 1000L else -1L)
                    Session(path, AudioBitDepth.BIT_16, 0, bitDepth.locksDolby).play()
                }
            } catch (error: Throwable) {
                lastError = describe(error)
                if (running.get()) mainHandler.post { if (!cancelled) onError() }
            } finally {
                isPlaying = false
                isFinished = true
                val notify = completed && running.get()
                running.set(false)
                if (notify) mainHandler.post { if (!cancelled) onComplete() }
            }
        }, "ENmanager-HiResAudio").apply {
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    private fun describe(error: Throwable): String =
        listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ").take(160)

    fun pause() {
        paused.set(true)
        isPlaying = false
    }

    fun resume() {
        if (isFinished) return
        paused.set(false)
        isPlaying = true
    }

    fun seekTo(ms: Int) {
        seekTargetUs.set(ms.coerceAtLeast(0) * 1000L)
        currentPositionMs = ms.coerceAtLeast(0)
    }

    fun stop() {
        cancelled = true
        running.set(false)
        paused.set(false)
        isPlaying = false
        val thread = workerThread
        workerThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            thread.interrupt()
            runCatching { thread.join(250) }
        }
    }

    private inner class Session(
        private val path: String,
        private val bitDepth: AudioBitDepth,
        private val requestedRateHz: Int,
        private val lockDolby: Boolean
    ) {
        private val extractor = MediaExtractor()
        private var codec: MediaCodec? = null
        private var track: AudioTrack? = null
        private var resampler: SincResampler? = null
        private var limiter: PeakLimiter? = null

        private var sourceRate = 44100
        private var channels = 2
        private var sourceEncoding = AudioFormat.ENCODING_PCM_16BIT
        private var sourceBits = 0

        private var baseUs = 0L
        private var baseKnown = false
        private var framesWritten = 0L
        private var skipUntilUs = -1L

        fun play(): Boolean {
            try {
                extractor.setDataSource(path)
                val format = selectAudioTrack()
                val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    durationMs = (format.getLong(MediaFormat.KEY_DURATION) / 1000L).toInt().coerceAtLeast(1)
                }
                readSourceFormat(format)
                if (format.containsKey("bits-per-sample")) sourceBits = format.getInteger("bits-per-sample")
                applySeek()
                return if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) playRaw(format) else playEncoded(format, mime)
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }

        private fun selectAudioTrack(): MediaFormat {
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                if (format.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    extractor.selectTrack(i)
                    return format
                }
            }
            throw IllegalStateException("No audio track")
        }

        private fun readSourceFormat(format: MediaFormat) {
            if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                sourceRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 } ?: sourceRate
            }
            if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).takeIf { it > 0 } ?: channels
            }
            sourceEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
        }

        private fun createDecoder(format: MediaFormat, mime: String): MediaCodec {
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_FLOAT)
            val first = MediaCodec.createDecoderByType(mime)
            try {
                first.configure(format, null, null, 0)
                first.start()
                return first
            } catch (_: Exception) {
                first.release()
            }
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            val second = MediaCodec.createDecoderByType(mime)
            codec = second
            second.configure(format, null, null, 0)
            second.start()
            return second
        }

        private fun playRaw(format: MediaFormat): Boolean {
            val size = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else 0
            val input = ByteBuffer.allocateDirect(size.coerceAtLeast(1 shl 19))
            while (running.get()) {
                applySeek()
                if (waitWhilePaused()) continue
                input.clear()
                val read = extractor.readSampleData(input, 0)
                if (read < 0) {
                    if (finishOutput()) return true
                    continue
                }
                val timeUs = extractor.sampleTime
                input.position(0)
                input.limit(read)
                render(PcmCodec.decode(input, sourceEncoding), timeUs)
                extractor.advance()
            }
            return false
        }

        private fun playEncoded(format: MediaFormat, mime: String): Boolean {
            val decoder = createDecoder(format, mime)
            codec = decoder
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var hasOutput = false
            while (running.get()) {
                if (applySeek() && hasOutput) {
                    decoder.flush()
                    inputDone = false
                }
                if (waitWhilePaused()) continue

                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(5_000)
                    if (inIndex >= 0) {
                        val inBuffer = requireNotNull(decoder.getInputBuffer(inIndex))
                        val read = extractor.readSampleData(inBuffer, 0)
                        if (read < 0) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIndex, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIndex = decoder.dequeueOutputBuffer(info, 5_000)
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    hasOutput = true
                    readSourceFormat(decoder.outputFormat)
                    releaseTrack()
                } else if (outIndex >= 0) {
                    hasOutput = true
                    val output = decoder.getOutputBuffer(outIndex)
                    if (output != null && info.size > 0) {
                        output.position(info.offset)
                        output.limit(info.offset + info.size)
                        render(PcmCodec.decode(output, sourceEncoding), info.presentationTimeUs)
                    }
                    decoder.releaseOutputBuffer(outIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        if (finishOutput()) return true
                        if (seekTargetUs.get() >= 0L) {
                            applySeek()
                            decoder.flush()
                            inputDone = false
                        }
                    }
                }
            }
            return false
        }

        private fun applySeek(): Boolean {
            val target = seekTargetUs.getAndSet(-1L)
            if (target < 0L) return false
            extractor.seekTo(target, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            track?.let {
                it.pause()
                it.flush()
            }
            resampler?.reset()
            limiter?.reset()
            framesWritten = 0L
            baseKnown = false
            skipUntilUs = target
            currentPositionMs = (target / 1000L).toInt()
            return true
        }

        private fun waitWhilePaused(): Boolean {
            if (!paused.get()) {
                isPlaying = true
                return false
            }
            isPlaying = false
            track?.pause()
            try {
                Thread.sleep(30)
            } catch (_: InterruptedException) {
                running.set(false)
            }
            return true
        }

        private fun render(decoded: FloatArray, timeUs: Long) {
            var samples = decoded
            var startUs = timeUs
            if (skipUntilUs >= 0L) {
                val skipFrames = ((skipUntilUs - timeUs) * sourceRate / 1_000_000L).coerceAtLeast(0L)
                if (skipFrames >= samples.size / channels) return
                samples = samples.copyOfRange(skipFrames.toInt() * channels, samples.size)
                startUs = timeUs + skipFrames * 1_000_000L / sourceRate
                skipUntilUs = -1L
            }
            val output = track ?: openTrack()
            if (!baseKnown) {
                baseUs = startUs
                baseKnown = true
            }
            val converted = resampler?.process(samples) ?: samples
            val gain = gainLinear * volumeLinear
            if (gain > 1.001f) {
                limiter?.process(converted, gain)
            } else if (gain < 0.999f) {
                for (i in converted.indices) converted[i] *= gain
            }
            write(output, converted)
        }

        private fun finishOutput(): Boolean {
            val output = track ?: return true
            resampler?.let { write(output, it.drain()) }
            val deadline = System.nanoTime() + 1_500_000_000L
            while (running.get() && seekTargetUs.get() < 0L && System.nanoTime() < deadline) {
                if (paused.get()) {
                    waitWhilePaused()
                    continue
                }
                if (output.playState != AudioTrack.PLAYSTATE_PLAYING) output.play()
                updatePosition(output)
                if (playedFrames(output) >= framesWritten) break
                try {
                    Thread.sleep(10)
                } catch (_: InterruptedException) {
                    return false
                }
            }
            return running.get() && seekTargetUs.get() < 0L
        }

        private fun playedFrames(output: AudioTrack): Long = output.playbackHeadPosition.toLong() and 0xFFFFFFFFL

        private fun updatePosition(output: AudioTrack) {
            if (seekTargetUs.get() >= 0L) return
            val us = baseUs + playedFrames(output) * 1_000_000L / output.sampleRate
            currentPositionMs = (us / 1000L).toInt().coerceAtLeast(0)
        }

        private fun write(output: AudioTrack, samples: FloatArray) {
            val chunk = (output.sampleRate / 50) * channels
            var offset = 0
            while (offset < samples.size && running.get() && seekTargetUs.get() < 0L) {
                if (waitWhilePaused()) continue
                if (output.playState != AudioTrack.PLAYSTATE_PLAYING) output.play()
                val count = min(chunk, samples.size - offset)
                val accepted = writeChunk(output, samples, offset, count)
                check(accepted >= 0) { "AudioTrack write error $accepted" }
                offset += accepted
                framesWritten += (accepted / channels).toLong()
                updatePosition(output)
            }
        }

        private fun writeChunk(output: AudioTrack, samples: FloatArray, offset: Int, count: Int): Int {
            return when (val encoding = output.audioFormat) {
                AudioFormat.ENCODING_PCM_FLOAT -> output.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
                AudioFormat.ENCODING_PCM_16BIT -> {
                    val shorts = ShortArray(count) { PcmCodec.to16(samples[offset + it]) }
                    output.write(shorts, 0, count, AudioTrack.WRITE_BLOCKING)
                }
                else -> {
                    val width = PcmCodec.bytesPerSample(encoding)
                    val bytes = ByteArray(count * width)
                    var j = 0
                    for (i in offset until offset + count) {
                        val value = if (width == 3) PcmCodec.to24(samples[i]) else PcmCodec.to32(samples[i])
                        for (b in 0 until width) bytes[j++] = (value shr (8 * b)).toByte()
                    }
                    val written = output.write(bytes, 0, bytes.size, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) written else written / width
                }
            }
        }

        private fun releaseTrack() {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            track = null
            if (framesWritten > 0L) baseKnown = false
            framesWritten = 0L
        }

        private fun openTrack(): AudioTrack {
            val wantedRate = if (requestedRateHz > 0) requestedRateHz else sourceRate
            val wantedEncoding = outputEncoding(bitDepth)
            val created = listOf(wantedRate, sourceRate, 48000, 44100).distinct()
                .firstNotNullOfOrNull { createTrack(it, wantedEncoding) }
                ?: createTrack(48000, AudioFormat.ENCODING_PCM_16BIT)
                ?: throw IllegalStateException("AudioTrack unavailable")
            val outRate = created.sampleRate
            resampler = if (outRate != sourceRate) SincResampler(channels, sourceRate, outRate) else null
            limiter = PeakLimiter(channels, outRate)
            track = created
            framesWritten = 0L
            audioSessionId = created.audioSessionId
            val origin = if (sourceBits > 0) "Файл $sourceBits бит, " else ""
            activeFormatLabel = origin +
                "декодер ${encodingName(sourceEncoding)} ${rateName(sourceRate)} → " +
                "поток ${encodingName(created.audioFormat)} ${rateName(outRate)}" +
                if (lastError.isNotEmpty()) "\nБезопасный режим: $lastError" else ""
            return created
        }

        private fun createTrack(rate: Int, encoding: Int): AudioTrack? {
            val mask = channelMask(channels)
            val minBuffer = AudioTrack.getMinBufferSize(rate, mask, encoding)
            if (minBuffer <= 0) return null
            val created = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .apply {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                                    setSpatializationBehavior(
                                        if (lockDolby) AudioAttributes.SPATIALIZATION_BEHAVIOR_NEVER
                                        else AudioAttributes.SPATIALIZATION_BEHAVIOR_AUTO
                                    )
                                }
                            }
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(encoding)
                            .setSampleRate(rate)
                            .setChannelMask(mask)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuffer * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return null
            if (created.state == AudioTrack.STATE_INITIALIZED) return created
            created.release()
            return null
        }
    }

    private fun channelMask(count: Int): Int = when (count) {
        1 -> AudioFormat.CHANNEL_OUT_MONO
        2 -> AudioFormat.CHANNEL_OUT_STEREO
        3 -> AudioFormat.CHANNEL_OUT_STEREO or AudioFormat.CHANNEL_OUT_FRONT_CENTER
        4 -> AudioFormat.CHANNEL_OUT_QUAD
        5 -> AudioFormat.CHANNEL_OUT_QUAD or AudioFormat.CHANNEL_OUT_FRONT_CENTER
        6 -> AudioFormat.CHANNEL_OUT_5POINT1
        7 -> AudioFormat.CHANNEL_OUT_5POINT1 or AudioFormat.CHANNEL_OUT_BACK_CENTER
        8 -> AudioFormat.CHANNEL_OUT_7POINT1_SURROUND
        else -> throw IllegalStateException("Unsupported channel count $count")
    }

    private fun outputEncoding(mode: AudioBitDepth): Int = when (mode) {
        AudioBitDepth.BIT_16 -> AudioFormat.ENCODING_PCM_16BIT
        AudioBitDepth.BIT_24 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AudioFormat.ENCODING_PCM_24BIT_PACKED
        } else {
            AudioFormat.ENCODING_PCM_FLOAT
        }
        AudioBitDepth.BIT_32 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AudioFormat.ENCODING_PCM_32BIT
        } else {
            AudioFormat.ENCODING_PCM_FLOAT
        }
        AudioBitDepth.FLOAT_32 -> AudioFormat.ENCODING_PCM_FLOAT
    }

    private fun encodingName(encoding: Int): String = when (encoding) {
        AudioFormat.ENCODING_PCM_8BIT -> "8 бит"
        AudioFormat.ENCODING_PCM_16BIT -> "16 бит"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24 бит"
        AudioFormat.ENCODING_PCM_32BIT -> "32 бит"
        AudioFormat.ENCODING_PCM_FLOAT -> "32 Float"
        else -> "PCM $encoding"
    }

    private fun rateName(hz: Int): String =
        if (hz % 1000 == 0) "${hz / 1000} кГц" else "${hz / 1000.0} кГц"
}
