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
import android.os.Process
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
import kotlin.math.sqrt

internal object PcmCodec {
    fun bytesPerSample(encoding: Int): Int = when (encoding) {
        AudioFormat.ENCODING_PCM_8BIT -> 1
        AudioFormat.ENCODING_PCM_16BIT -> 2
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 4
        else -> 2
    }

    fun decodeInto(source: ByteBuffer, encoding: Int, reuse: DoubleArray): Pair<DoubleArray, Int> {
        val buf = source.slice().order(ByteOrder.LITTLE_ENDIAN)
        val width = bytesPerSample(encoding)
        val count = (buf.remaining() / width).coerceAtLeast(0)
        val out = if (reuse.size >= count) reuse else DoubleArray(count)
        when (encoding) {
            AudioFormat.ENCODING_PCM_8BIT -> for (i in 0 until count) {
                out[i] = ((buf.get().toInt() and 0xFF) - 128) / 128.0
            }
            AudioFormat.ENCODING_PCM_16BIT -> for (i in 0 until count) {
                out[i] = buf.short / 32768.0
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> for (i in 0 until count) {
                val b0 = buf.get().toInt() and 0xFF
                val b1 = buf.get().toInt() and 0xFF
                val b2 = buf.get().toInt()
                out[i] = ((b2 shl 16) or (b1 shl 8) or b0) / 8388608.0
            }
            AudioFormat.ENCODING_PCM_32BIT -> for (i in 0 until count) {
                out[i] = buf.int / 2147483648.0
            }
            else -> for (i in 0 until count) {
                out[i] = safe(buf.float.toDouble())
            }
        }
        return out to count
    }

    private fun safe(sample: Double): Double = if (sample.isFinite()) sample.coerceIn(-1.0, 1.0) else 0.0

    fun toFloat(sample: Double): Float = safe(sample).toFloat()

    fun to16(sample: Double): Int {
        val s = safe(sample)
        val scaled = s * 32768.0
        return if (scaled.isFinite()) scaled.roundToInt().coerceIn(-32768, 32767) else 0
    }

    fun to24(sample: Double): Int {
        val s = safe(sample)
        val scaled = s * 8388608.0
        return if (scaled.isFinite()) scaled.roundToInt().coerceIn(-8388608, 8388607) else 0
    }

    fun to32(sample: Double): Int {
        val s = safe(sample)
        val scaled = s * 2147483648.0
        return if (scaled.isFinite()) {
            scaled.roundToLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        } else {
            0
        }
    }
}

internal class PeakLimiter(private val channels: Int, sampleRate: Int) {
    private val safeRate = sampleRate.coerceAtLeast(1)
    private val window = (safeRate * 0.0015).toInt().coerceAtLeast(2)
    private val release = 1.0 - exp(-1.0 / (safeRate * 0.12))
    private val gainStep = 1.0 - exp(-1.0 / (safeRate * 0.008))

    private val delay = DoubleArray(window * channels)
    private val history = DoubleArray(window)
    private val minValues = DoubleArray(window)
    private val minFrames = LongArray(window)
    private var minHead = 0
    private var minSize = 0
    private var frameIndex = 0L
    private var historySum = 0.0
    private var envelope = 1.0
    private var currentGain = -1.0
    private var output = DoubleArray(8192)

    init {
        reset()
    }

    fun process(samples: DoubleArray, count: Int, gain: Double, ceiling: Double): Pair<DoubleArray, Int> {
        if (channels <= 0 || count <= 0) return output to 0
        if (count > output.size) output = DoubleArray(count * 2)
        val wanted = if (gain.isFinite()) gain.coerceIn(0.0, 4.0) else 1.0
        if (currentGain < 0.0) currentGain = wanted

        var written = 0
        var frame = 0
        while (frame + channels <= count) {
            if (currentGain != wanted) {
                currentGain += (wanted - currentGain) * gainStep
                if (abs(wanted - currentGain) < 1e-6) currentGain = wanted
            }
            val slot = (frameIndex % window).toInt()
            var peak = 0.0
            for (c in 0 until channels) {
                val raw = samples[frame + c]
                val v = if (raw.isFinite()) raw * currentGain else 0.0
                delay[slot * channels + c] = v
                val level = abs(v)
                if (level > peak) peak = level
            }
            val target = if (peak > ceiling) ceiling / peak else 1.0

            while (minSize > 0 && minValues[(minHead + minSize - 1) % window] >= target) minSize--
            if (minSize > 0 && minFrames[minHead] <= frameIndex - window) {
                minHead = (minHead + 1) % window
                minSize--
            }
            val tail = (minHead + minSize) % window
            minValues[tail] = target
            minFrames[tail] = frameIndex
            minSize++

            val held = minValues[minHead]
            envelope = if (held < envelope) held else envelope + (held - envelope) * release
            if (held == 1.0 && envelope > 0.999999) envelope = 1.0

            historySum += envelope - history[slot]
            history[slot] = envelope
            if (slot == 0) historySum = history.sum()
            val applied = min(1.0, historySum / window)

            if (frameIndex >= window - 1) {
                val oldest = ((frameIndex + 1) % window).toInt() * channels
                for (c in 0 until channels) {
                    output[written++] = (delay[oldest + c] * applied).coerceIn(-1.0, 1.0)
                }
            }
            frameIndex++
            frame += channels
        }
        return output to written
    }

    fun drain(ceiling: Double): Pair<DoubleArray, Int> {
        val pending = min(frameIndex, (window - 1).toLong()).toInt()
        if (pending <= 0) return output to 0
        val silence = DoubleArray((window - 1) * channels)
        return process(silence, silence.size, currentGain.coerceAtLeast(0.0), ceiling)
    }

    fun reset() {
        delay.fill(0.0)
        history.fill(1.0)
        historySum = window.toDouble()
        minHead = 0
        minSize = 0
        frameIndex = 0L
        envelope = 1.0
        currentGain = -1.0
    }
}

private const val KAISER_BETA = 10.0

internal class SincResampler(private val channels: Int, srcRate: Int, dstRate: Int) {
    private val divisor = gcd(srcRate.coerceAtLeast(1), dstRate.coerceAtLeast(1)).coerceAtLeast(1)
    private val step = (srcRate / divisor).coerceAtLeast(1)
    private val den = (dstRate / divisor).coerceAtLeast(1)
    private val bandwidth = min(1.0, dstRate.toDouble() / srcRate.toDouble().coerceAtLeast(1.0))
    private val half = ceil(32.0 / bandwidth).toInt().coerceIn(32, 96)
    private val taps = half * 2
    private val phases = min(den, 1024).coerceAtLeast(1)
    private val table = Array(phases) { phase -> buildKernel(phase.toDouble() / phases.toDouble()) }
    private var buffer = DoubleArray(taps * channels * 8)
    private var outBuffer = DoubleArray(taps * channels * 8)
    private var frames = half - 1
    private var position = half - 1
    private var fraction = 0L

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    private fun besselI0(x: Double): Double {
        var sum = 1.0
        var term = 1.0
        var k = 1
        while (k < 60 && term > sum * 1e-12) {
            val half = x / (2.0 * k)
            term *= half * half
            sum += term
            k++
        }
        return sum
    }

    private fun buildKernel(offset: Double): DoubleArray {
        val cutoff = bandwidth * 0.955
        val raw = DoubleArray(taps)
        var sum = 0.0
        for (k in 0 until taps) {
            val x = (k - half + 1) - offset
            val angle = PI * cutoff * x
            val sinc = if (abs(angle) < 1e-9) 1.0 else sin(angle) / angle
            val w = x / half.toDouble()
            val window = if (abs(w) >= 1.0) 0.0 else besselI0(KAISER_BETA * sqrt(1.0 - w * w)) / besselI0(KAISER_BETA)
            val v = cutoff * sinc * window
            raw[k] = if (v.isFinite()) v else 0.0
            sum += raw[k]
        }
        val norm = if (sum.isFinite() && abs(sum) > 1e-12) sum else 1.0
        return DoubleArray(taps) {
            val value = raw[it] / norm
            if (value.isFinite()) value else 0.0
        }
    }

    fun processInto(input: DoubleArray, inputSize: Int): Pair<DoubleArray, Int> {
        val incoming = inputSize / channels
        if (incoming <= 0) return outBuffer to 0
        val needed = (frames + incoming) * channels
        if (needed > buffer.size) buffer = buffer.copyOf(needed * 2)
        System.arraycopy(input, 0, buffer, frames * channels, incoming * channels)
        frames += incoming

        val estimated = (((incoming + taps).toLong() * den) / step + 4L).toInt().coerceAtLeast(1)
        val outNeeded = estimated * channels
        if (outNeeded > outBuffer.size) outBuffer = DoubleArray(outNeeded * 2)

        var written = 0
        while (position + half < frames) {
            val pIdx = ((fraction * phases) / den).toInt().coerceIn(0, phases - 1)
            val kernel = table[pIdx]
            val start = (position - half + 1) * channels
            for (c in 0 until channels) {
                var acc = 0.0
                var index = start + c
                for (k in 0 until taps) {
                    acc += buffer[index] * kernel[k]
                    index += channels
                }
                if (written < outBuffer.size) {
                    outBuffer[written++] = if (acc.isFinite()) acc else 0.0
                }
            }
            fraction += step
            position += (fraction / den).toInt()
            fraction %= den
        }

        val drop = min(position - (half - 1), frames)
        if (drop > 0) {
            val remain = (frames - drop) * channels
            if (remain > 0) {
                System.arraycopy(buffer, drop * channels, buffer, 0, remain)
            }
            frames -= drop
            position -= drop
        }
        return outBuffer to written
    }

    fun drainInto(): Pair<DoubleArray, Int> {
        val pad = DoubleArray(half * channels)
        return processInto(pad, pad.size)
    }

    fun reset() {
        buffer.fill(0.0)
        frames = half - 1
        position = half - 1
        fraction = 0L
    }
}

class HiResAudioEngine {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var workerThread: Thread? = null
    @Volatile private var currentRun = AtomicBoolean(false)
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

    @Volatile private var gainLinear: Double = 1.0
    @Volatile private var volumeLinear: Double = 1.0
    @Volatile private var cancelled = false

    fun setGainDb(db: Float) {
        val safeDb = if (db.isFinite()) db.toDouble().coerceIn(0.0, 12.0) else 0.0
        val linear = 10.0.pow(safeDb / 20.0)
        gainLinear = if (linear.isFinite()) linear else 1.0
    }

    fun setVolume(volume: Float) {
        volumeLinear = if (volume.isFinite()) volume.toDouble().coerceIn(0.0, 2.0) else 1.0
    }

    fun start(
        path: String,
        bitDepth: AudioBitDepth,
        sampleRateHz: Int,
        gainDb: Float,
        volume: Float = 1.0f,
        startPosMs: Int = 0,
        autoPlay: Boolean = true,
        trackOrdinal: Int = 0,
        onError: () -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        stop()
        cancelled = false
        setGainDb(gainDb)
        setVolume(volume)
        val running = AtomicBoolean(true)
        currentRun = running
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
                    Session(running, path, bitDepth, sampleRateHz, bitDepth.locksDolby, trackOrdinal).play()
                } catch (first: Throwable) {
                    if (!running.get()) throw first
                    lastError = describe(first)
                    seekTargetUs.compareAndSet(-1L, if (currentPositionMs > 0) currentPositionMs * 1000L else -1L)
                    val safeDepth = if (bitDepth == AudioBitDepth.BIT_32) bitDepth else AudioBitDepth.BIT_16
                    Session(running, path, safeDepth, 0, bitDepth.locksDolby, trackOrdinal).play()
                }
            } catch (error: Throwable) {
                if (running.get()) {
                    lastError = describe(error)
                    mainHandler.post { if (!cancelled && currentRun === running) onError() }
                }
            } finally {
                if (currentRun === running) {
                    isPlaying = false
                    isFinished = true
                    val notify = completed && running.get()
                    running.set(false)
                    if (notify) mainHandler.post { if (!cancelled && currentRun === running) onComplete() }
                }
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
        currentRun.set(false)
        paused.set(false)
        isPlaying = false
        val thread = workerThread
        workerThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            thread.interrupt()
            runCatching { thread.join(800) }
        }
    }

    private inner class Session(
        private val running: AtomicBoolean,
        private val path: String,
        private val bitDepth: AudioBitDepth,
        private val requestedRateHz: Int,
        private val lockDolby: Boolean,
        private val trackOrdinal: Int
    ) {
        private val extractor = MediaExtractor()
        private var codec: MediaCodec? = null
        private var track: AudioSink? = null
        private var openedNative = false
        private var nativeFailed = false
        private var resampler: SincResampler? = null
        private var limiter: PeakLimiter? = null

        private var decodeBuf = DoubleArray(8192)
        private var floatWriteBuf = FloatArray(8192)
        private var byteWriteBuf: ByteBuffer? = null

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
                runCatching { track?.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }

        private fun selectAudioTrack(): MediaFormat {
            val audio = (0 until extractor.trackCount).filter {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
            val index = audio.getOrNull(trackOrdinal) ?: audio.firstOrNull()
                ?: throw IllegalStateException("No audio track")
            extractor.selectTrack(index)
            return extractor.getTrackFormat(index)
        }

        private fun readSourceFormat(format: MediaFormat) {
            if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                sourceRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 } ?: sourceRate
            }
            if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).takeIf { it > 0 } ?: channels
            }
            if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                sourceEncoding = format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            }
        }

        private fun createDecoder(format: MediaFormat, mime: String): MediaCodec {
            if (sourceBits > 16) {
                format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_FLOAT)
                val precise = MediaCodec.createDecoderByType(mime)
                try {
                    precise.configure(format, null, null, 0)
                    precise.start()
                    return precise
                } catch (_: Exception) {
                    precise.release()
                }
            }
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()
            return decoder
        }

        private fun applyOutputFormat(format: MediaFormat) {
            val rate = sourceRate
            val count = channels
            val encoding = sourceEncoding
            readSourceFormat(format)
            if (rate != sourceRate || count != channels || encoding != sourceEncoding) releaseTrack()
        }

        private fun playRaw(format: MediaFormat): Boolean {
            val size = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else 0
            val input = ByteBuffer.allocateDirect(size.coerceAtLeast(1 shl 18))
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
                val (decoded, decodedLen) = PcmCodec.decodeInto(input, sourceEncoding, decodeBuf)
                decodeBuf = decoded
                render(decoded, decodedLen, timeUs)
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
                    applyOutputFormat(decoder.outputFormat)
                } else if (outIndex >= 0) {
                    hasOutput = true
                    val output = decoder.getOutputBuffer(outIndex)
                    if (output != null && info.size > 0) {
                        applyOutputFormat(decoder.getOutputFormat(outIndex))
                        output.position(info.offset)
                        output.limit(info.offset + info.size)
                        val (decoded, decodedLen) = PcmCodec.decodeInto(output, sourceEncoding, decodeBuf)
                        decodeBuf = decoded
                        render(decoded, decodedLen, info.presentationTimeUs)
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

        private fun render(decoded: DoubleArray, decodedLen: Int, timeUs: Long) {
            if (decodedLen <= 0 || channels <= 0) return
            var samples = decoded
            var len = decodedLen
            var startUs = timeUs
            if (skipUntilUs >= 0L) {
                val skipFrames = ((skipUntilUs - timeUs) * sourceRate / 1_000_000L).coerceAtLeast(0L)
                if (skipFrames >= len / channels) return
                val offset = skipFrames.toInt() * channels
                samples = samples.copyOfRange(offset, len)
                len = samples.size
                startUs = timeUs + skipFrames * 1_000_000L / sourceRate
                skipUntilUs = -1L
            }
            if (track != null && openedNative != AAudioMode.enabled) {
                nativeFailed = false
                releaseTrack()
            }
            val output = track ?: openTrack()
            if (!baseKnown) {
                baseUs = startUs
                baseKnown = true
            }
            val convertedPair = resampler?.processInto(samples, len)
            val data = convertedPair?.first ?: samples
            val count = convertedPair?.second ?: len
            if (count <= 0) return

            val gain = currentGain()
            val limited = limiter?.process(data, count, gain, ceilingFor(gain))
            if (limited == null) {
                write(output, data, count)
            } else if (limited.second > 0) {
                write(output, limited.first, limited.second)
            }
        }

        private fun currentGain(): Double = gainLinear * volumeLinear

        private fun ceilingFor(gain: Double): Double =
            if (resampler == null && gain <= 1.0) 1.0 else 0.999

        private fun finishOutput(): Boolean {
            val output = track ?: return true
            val gain = currentGain()
            resampler?.let {
                val (tail, len) = it.drainInto()
                val active = limiter
                if (len > 0 && active != null) {
                    val (safeTail, safeLen) = active.process(tail, len, gain, ceilingFor(gain))
                    if (safeLen > 0) write(output, safeTail, safeLen)
                }
            }
            limiter?.drain(ceilingFor(gain))?.let { (rest, len) ->
                if (len > 0) write(output, rest, len)
            }
            val deadline = System.nanoTime() + 1_500_000_000L
            while (running.get() && seekTargetUs.get() < 0L && System.nanoTime() < deadline) {
                if (paused.get()) {
                    waitWhilePaused()
                    continue
                }
                if (!output.playing) output.play()
                updatePosition(output)
                if (output.playedFrames() >= framesWritten) break
                try {
                    Thread.sleep(10)
                } catch (_: InterruptedException) {
                    return false
                }
            }
            return running.get() && seekTargetUs.get() < 0L
        }

        private fun updatePosition(output: AudioSink) {
            if (seekTargetUs.get() >= 0L) return
            val sr = output.sampleRate.coerceAtLeast(1)
            val us = baseUs + output.playedFrames() * 1_000_000L / sr
            currentPositionMs = (us / 1000L).toInt().coerceAtLeast(0)
        }

        /** Плавное нарастание 5 мс после открытия потока и перемотки, только для AAudio. */
        private fun fadeIn(output: AudioSink, samples: DoubleArray, total: Int) {
            val length = (output.sampleRate / 200).toLong()
            var frame = 0
            while (frame < total / channels && framesWritten + frame < length) {
                val ramp = (framesWritten + frame).toDouble() / length
                for (c in 0 until channels) samples[frame * channels + c] *= ramp
                frame++
            }
        }

        private fun write(output: AudioSink, samples: DoubleArray, total: Int) {
            val native = output is AAudioSink
            if (native) fadeIn(output, samples, total)
            // AAudio запускается только после предварительного заполнения буфера (100 мс)
            val primeFrames = if (native) output.sampleRate / 10 else 0
            val chunk = ((output.sampleRate / 40) * channels).coerceAtLeast(channels * 256)
            var offset = 0
            while (offset < total && running.get() && seekTargetUs.get() < 0L) {
                if (waitWhilePaused()) continue
                if (!output.playing && framesWritten >= primeFrames) output.play()
                val count = min(chunk, total - offset)
                val accepted = writeChunk(output, samples, offset, count)
                if (accepted < 0 && output is AAudioSink) {
                    // AAudio отключился (например, сменилось устройство): переходим на AudioTrack
                    nativeFailed = true
                    releaseTrack()
                    return
                }
                check(accepted >= 0) { "AudioTrack write error $accepted" }
                offset += accepted
                framesWritten += (accepted / channels).toLong()
                // Неполная запись до запуска означает, что буфер уже полон
                if (!output.playing && accepted < count) output.play()
                updatePosition(output)
            }
        }

        private fun writeChunk(output: AudioSink, samples: DoubleArray, offset: Int, count: Int): Int {
            val encoding = output.encoding
            if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                if (floatWriteBuf.size < count) floatWriteBuf = FloatArray(count)
                for (i in 0 until count) floatWriteBuf[i] = PcmCodec.toFloat(samples[offset + i])
                return output.write(floatWriteBuf, count)
            }
            val width = PcmCodec.bytesPerSample(encoding)
            val byteLen = count * width
            var bytes = byteWriteBuf
            if (bytes == null || bytes.capacity() < byteLen) {
                bytes = ByteBuffer.allocateDirect(byteLen * 2).order(ByteOrder.nativeOrder())
                byteWriteBuf = bytes
            }
            bytes.clear()
            for (i in offset until offset + count) {
                when (width) {
                    2 -> bytes.putShort(PcmCodec.to16(samples[i]).toShort())
                    3 -> {
                        val value = PcmCodec.to24(samples[i])
                        bytes.put((value and 0xFF).toByte())
                        bytes.put(((value shr 8) and 0xFF).toByte())
                        bytes.put(((value shr 16) and 0xFF).toByte())
                    }
                    else -> bytes.putInt(PcmCodec.to32(samples[i]))
                }
            }
            bytes.flip()
            return output.write(bytes)
        }

        private fun releaseTrack() {
            runCatching { track?.release() }
            track = null
            if (framesWritten > 0L) baseKnown = false
            framesWritten = 0L
        }

        private fun openTrack(): AudioSink {
            val wantedRate = if (requestedRateHz > 0) requestedRateHz else sourceRate
            val wantedEncoding = outputEncoding(bitDepth)
            val rates = listOf(wantedRate, sourceRate, 48000, 44100).distinct()
            openedNative = AAudioMode.enabled
            val native = if (openedNative && !nativeFailed) {
                runCatching { AAudioSink.open(wantedRate, channels, wantedEncoding, lockDolby) }.getOrNull()
            } else null
            val created: AudioSink = native ?: TrackSink(
                rates.firstNotNullOfOrNull { createTrack(it, wantedEncoding) }
                    ?: createTrack(48000, AudioFormat.ENCODING_PCM_16BIT)
                    ?: throw IllegalStateException("AudioTrack unavailable")
            )
            // Поток подачи AAudio получает аудиоприоритет, чтобы буфер не опустошался
            if (native != null) {
                runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            }
            val outRate = created.sampleRate
            resampler = if (outRate != sourceRate) SincResampler(channels, sourceRate, outRate) else null
            limiter = PeakLimiter(channels, outRate)
            track = created
            framesWritten = 0L
            audioSessionId = created.sessionId
            val origin = if (sourceBits > 0) "Файл $sourceBits бит, " else ""
            activeFormatLabel = origin +
                "декодер ${encodingName(sourceEncoding)} ${rateName(sourceRate)} -> " +
                "поток ${encodingName(created.encoding)} ${rateName(outRate)}, 64-bit Double DSP" +
                "\nВывод: ${created.title}" +
                (if (openedNative && native == null) " (AAudio не открылся)" else "") +
                if (lastError.isNotEmpty()) "\nБезопасный режим: $lastError" else ""
            return created
        }

        private fun createTrack(rate: Int, encoding: Int): AudioTrack? {
            val mask = channelMask(channels)
            val minBuffer = AudioTrack.getMinBufferSize(rate, mask, encoding)
            if (minBuffer <= 0) return null
            val width = PcmCodec.bytesPerSample(encoding)
            val targetBuffer = (minBuffer * 4).coerceAtLeast((rate / 10) * channels * width)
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
                    .setBufferSizeInBytes(targetBuffer)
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
