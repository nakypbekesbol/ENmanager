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
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Настоящий PCM аудио-движок (MediaExtractor + MediaCodec + AudioTrack).
 * - Поддерживает вывод 16 бит / 24 бит / 32 бит / 32 Float (с откатом по API).
 * - Ресемплинг в 48 000 Гц (линейная интерполяция по каждому каналу).
 * - Усиление "Без DVC" с мягким лимитером (tanh) для чистого диапазона без хрипа.
 * - Программная громкость (setVolume) для раздела "Управление громкостью".
 * - Блокировка Dolby / Spatializer через SPATIALIZATION_BEHAVIOR_NEVER только для 32 бит.
 */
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

    @Volatile private var gainLinear: Float = 1.0f
    @Volatile private var volumeLinear: Float = 1.0f
    @Volatile private var bitDepthMode: AudioBitDepth = AudioBitDepth.BIT_24
    @Volatile private var target48kHz: Boolean = true
    private var onCompleteCallback: (() -> Unit)? = null

    fun setGainDb(db: Float) {
        val clamped = db.coerceIn(0f, 12f)
        gainLinear = 10f.pow(clamped / 20f)
    }

    fun setVolume(volume: Float) {
        volumeLinear = volume.coerceIn(0f, 1f)
    }

    fun start(
        path: String,
        bitDepth: AudioBitDepth,
        force48kHz: Boolean,
        gainDb: Float,
        volume: Float = 1.0f,
        startPosMs: Int = 0,
        autoPlay: Boolean = true,
        onError: () -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        stop()
        bitDepthMode = bitDepth
        target48kHz = force48kHz
        setGainDb(gainDb)
        setVolume(volume)
        onCompleteCallback = onComplete
        running.set(true)
        paused.set(!autoPlay)
        isFinished = false
        currentPositionMs = startPosMs.coerceAtLeast(0)
        isPlaying = autoPlay

        workerThread = Thread({
            var extractor: MediaExtractor? = null
            var codec: MediaCodec? = null
            var audioTrack: AudioTrack? = null
            var completedNormally = false

            try {
                extractor = MediaExtractor().apply { setDataSource(path) }
                var audioTrackIndex = -1
                var inputFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        inputFormat = fmt
                        break
                    }
                }
                if (audioTrackIndex == -1 || inputFormat == null) {
                    if (running.get()) mainHandler.post { onError() }
                    return@Thread
                }

                extractor.selectTrack(audioTrackIndex)
                val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: run {
                    if (running.get()) mainHandler.post { onError() }
                    return@Thread
                }
                val durUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    inputFormat.getLong(MediaFormat.KEY_DURATION)
                } else 0L
                durationMs = (durUs / 1000L).toInt().coerceAtLeast(1)

                if (startPosMs > 0) {
                    extractor.seekTo(startPosMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(inputFormat, null, null, 0)
                    start()
                }

                val info = MediaCodec.BufferInfo()
                var srcSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else 44100
                var srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else 2
                var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

                fun initAudioTrack(sr: Int, ch: Int): AudioTrack {
                    val outRate = if (target48kHz) 48000 else sr
                    val outEncoding = resolveOutputEncoding(bitDepthMode)
                    val chMask = when (ch) {
                        1 -> AudioFormat.CHANNEL_OUT_MONO
                        6 -> AudioFormat.CHANNEL_OUT_5POINT1
                        8 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) AudioFormat.CHANNEL_OUT_7POINT1_SURROUND else AudioFormat.CHANNEL_OUT_5POINT1
                        else -> AudioFormat.CHANNEL_OUT_STEREO
                    }
                    val minBuf = AudioTrack.getMinBufferSize(outRate, chMask, outEncoding)
                        .coerceAtLeast(8192) * 2
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .apply {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                                setSpatializationBehavior(
                                    if (bitDepthMode.locksDolby) AudioAttributes.SPATIALIZATION_BEHAVIOR_NEVER
                                    else AudioAttributes.SPATIALIZATION_BEHAVIOR_AUTO
                                )
                            }
                        }
                        .build()
                    val format = AudioFormat.Builder()
                        .setEncoding(outEncoding)
                        .setSampleRate(outRate)
                        .setChannelMask(chMask)
                        .build()

                    val track = AudioTrack.Builder()
                        .setAudioAttributes(attrs)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(minBuf)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    audioSessionId = track.audioSessionId
                    activeFormatLabel = "${encodingName(outEncoding)} • ${outRate / 1000.0} кГц • ${ch} кан.".replace(".0 ", " ")
                    track.play()
                    return track
                }

                var inputEos = false
                var outputEos = false
                var prevFrame: FloatArray? = null

                while (running.get() && !outputEos) {
                    if (paused.get()) {
                        isPlaying = false
                        try {
                            audioTrack?.pause()
                            Thread.sleep(40)
                        } catch (_: InterruptedException) {
                            break
                        }
                        continue
                    } else {
                        isPlaying = true
                        if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            runCatching { audioTrack?.play() }
                        }
                    }

                    val pendingSeek = seekTargetUs.getAndSet(-1L)
                    if (pendingSeek >= 0L) {
                        extractor.seekTo(pendingSeek, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        codec.flush()
                        inputEos = false
                        outputEos = false
                        prevFrame = null
                        currentPositionMs = (pendingSeek / 1000L).toInt().coerceAtLeast(0)
                    }

                    if (!inputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val size = extractor.readSampleData(inBuf, 0)
                                if (size < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputEos = true
                                } else {
                                    val pts = extractor.sampleTime
                                    codec.queueInputBuffer(inIdx, 0, size, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            srcSampleRate = if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            } else srcSampleRate
                            srcChannels = if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            } else srcChannels
                            pcmEncoding = if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            } else AudioFormat.ENCODING_PCM_16BIT

                            runCatching { audioTrack?.stop(); audioTrack?.release() }
                            audioTrack = initAudioTrack(srcSampleRate, srcChannels)
                        }

                        outIdx >= 0 -> {
                            if (audioTrack == null) {
                                audioTrack = initAudioTrack(srcSampleRate, srcChannels)
                            }
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0 && !paused.get()) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)

                                val floatSamples = decodeToNormalizedFloats(outBuf, pcmEncoding)
                                val outRate = if (target48kHz) 48000 else srcSampleRate
                                val resampled = if (outRate != srcSampleRate && srcChannels > 0) {
                                    val pair = resampleLinear(floatSamples, srcChannels, srcSampleRate, outRate, prevFrame)
                                    prevFrame = pair.second
                                    pair.first
                                } else {
                                    floatSamples
                                }

                                // Применяем "Без DVC" усиление с мягким лимитером (tanh) + программную громкость
                                val gain = gainLinear
                                val vol = volumeLinear
                                if (gain > 1.001f || vol < 0.999f) {
                                    for (i in resampled.indices) {
                                        val boosted = if (gain > 1.001f) {
                                            tanh((resampled[i] * gain).toDouble()).toFloat()
                                        } else {
                                            resampled[i]
                                        }
                                        resampled[i] = boosted * vol
                                    }
                                }

                                val track = audioTrack
                                if (track != null) {
                                    writeSamples(track, resampled, resolveOutputEncoding(bitDepthMode))
                                }

                                currentPositionMs = (info.presentationTimeUs / 1000L).toInt().coerceAtLeast(0)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputEos = true
                                completedNormally = true
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                if (running.get()) {
                    mainHandler.post { onError() }
                }
            } finally {
                isPlaying = false
                isFinished = true
                val shouldNotifyComplete = completedNormally && running.get()
                running.set(false)
                runCatching { audioTrack?.stop() }
                runCatching { audioTrack?.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor?.release() }
                if (shouldNotifyComplete) {
                    val cb = onCompleteCallback
                    if (cb != null) {
                        mainHandler.post { cb() }
                    }
                }
            }
        }, "ENmanager-HiResAudio").apply {
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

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
        running.set(false)
        paused.set(false)
        isPlaying = false
        val t = workerThread
        workerThread = null
        if (t != null && t !== Thread.currentThread()) {
            t.interrupt()
            runCatching { t.join(250) }
        }
    }

    private fun resolveOutputEncoding(mode: AudioBitDepth): Int = when (mode) {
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

    private fun encodingName(enc: Int): String = when (enc) {
        AudioFormat.ENCODING_PCM_FLOAT -> "32 Float"
        AudioFormat.ENCODING_PCM_32BIT -> "32 бит"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24 бит"
        else -> "16 бит"
    }

    private fun decodeToNormalizedFloats(buf: ByteBuffer, encoding: Int): FloatArray {
        val dup = buf.slice().order(ByteOrder.LITTLE_ENDIAN)
        return when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val count = dup.remaining() / 4
                val out = FloatArray(count)
                for (i in 0 until count) out[i] = dup.float.coerceIn(-1f, 1f)
                out
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val count = dup.remaining() / 4
                val out = FloatArray(count)
                for (i in 0 until count) out[i] = (dup.int / 2147483648.0).toFloat()
                out
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val count = dup.remaining() / 3
                val out = FloatArray(count)
                for (i in 0 until count) {
                    val b0 = dup.get().toInt() and 0xFF
                    val b1 = dup.get().toInt() and 0xFF
                    val b2 = dup.get().toInt()
                    val v = (b2 shl 16) or (b1 shl 8) or b0
                    out[i] = (v / 8388608.0).toFloat()
                }
                out
            }
            else -> {
                val count = dup.remaining() / 2
                val out = FloatArray(count)
                for (i in 0 until count) out[i] = dup.short / 32768f
                out
            }
        }
    }

    private fun resampleLinear(
        input: FloatArray,
        channels: Int,
        srcRate: Int,
        dstRate: Int,
        prevFrame: FloatArray?
    ): Pair<FloatArray, FloatArray> {
        val srcFrames = input.size / channels
        if (srcFrames <= 0) return input to (prevFrame ?: FloatArray(channels))
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val dstFrames = ((srcFrames.toDouble() * dstRate.toDouble()) / srcRate.toDouble()).toInt().coerceAtLeast(1)
        val out = FloatArray(dstFrames * channels)
        for (df in 0 until dstFrames) {
            val srcPos = df * ratio
            val i0 = srcPos.toInt()
            val frac = (srcPos - i0).toFloat()
            val i1 = (i0 + 1).coerceAtMost(srcFrames - 1)
            for (c in 0 until channels) {
                val s0 = if (i0 < srcFrames) input[i0 * channels + c] else (prevFrame?.get(c) ?: 0f)
                val s1 = input[i1 * channels + c]
                out[df * channels + c] = s0 + (s1 - s0) * frac
            }
        }
        val last = FloatArray(channels) { c -> input[(srcFrames - 1) * channels + c] }
        return out to last
    }

    private fun writeSamples(track: AudioTrack, samples: FloatArray, encoding: Int) {
        when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val bytes = ByteBuffer.allocate(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (s in samples) {
                    bytes.putInt((s.coerceIn(-1f, 1f) * 2147483647.0).toInt())
                }
                val arr = bytes.array()
                track.write(arr, 0, arr.size, AudioTrack.WRITE_BLOCKING)
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val bytes = ByteArray(samples.size * 3)
                var j = 0
                for (s in samples) {
                    val v = (s.coerceIn(-1f, 1f) * 8388607.0).toInt()
                    bytes[j++] = (v and 0xFF).toByte()
                    bytes[j++] = ((v shr 8) and 0xFF).toByte()
                    bytes[j++] = ((v shr 16) and 0xFF).toByte()
                }
                track.write(bytes, 0, bytes.size, AudioTrack.WRITE_BLOCKING)
            }
            else -> {
                val shorts = ShortArray(samples.size)
                for (i in samples.indices) {
                    shorts[i] = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                }
                track.write(shorts, 0, shorts.size, AudioTrack.WRITE_BLOCKING)
            }
        }
    }
}
