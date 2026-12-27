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
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Простой 2-го порядка Biquad фильтр для чистого DSP (без шумов и хрипа).
 */
private class BiquadFilter {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var z1 = DoubleArray(8)
    private var z2 = DoubleArray(8)

    fun reset() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    fun setHighPass(sampleRate: Double, freqHz: Double, q: Double = 0.707) {
        val w0 = 2.0 * PI * (freqHz / sampleRate).coerceIn(0.0001, 0.45)
        val alpha = sin(w0) / (2.0 * q)
        val cosW0 = cos(w0)
        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW0) / 2.0) / a0
        b1 = (-(1.0 + cosW0)) / a0
        b2 = ((1.0 + cosW0) / 2.0) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun setLowShelf(sampleRate: Double, freqHz: Double, gainDb: Double, slope: Double = 0.8) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freqHz / sampleRate).coerceIn(0.0001, 0.45)
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    fun setHighShelf(sampleRate: Double, freqHz: Double, gainDb: Double, slope: Double = 0.8) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freqHz / sampleRate).coerceIn(0.0001, 0.45)
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    fun process(sample: Float, ch: Int): Float {
        if (ch >= z1.size) return sample
        val x = sample.toDouble()
        val y = b0 * x + z1[ch]
        z1[ch] = b1 * x - a1 * y + z2[ch]
        z2[ch] = b2 * x - a2 * y
        return y.toFloat()
    }
}

/**
 * Настоящий PCM аудио-движок (MediaExtractor + MediaCodec + AudioTrack).
 * - Поддерживает вывод 16 бит / 24 бит / 32 бит / 32 Float.
 * - Выбор частоты дискретизации: Исходная / 44.1 / 48 / 88.2 / 96 / 192 кГц (с безопасным откатом).
 * - Ресемплинг: 4-точечная кубическая интерполяция Catmull-Rom (чище линейной — стиль UHQ).
 * - Режим "Без DVC":
 *   • ВКЛ  -> Оригинальный прямой звук (без DSP, как на смартфоне).
 *   • ВЫКЛ -> Расширенный DSP: срез инфра-шума (28 Гц), глубина баса (75 Гц),
 *             ясность верхов (6.5 кГц), лёгкое расширение стереобазы,
 *             подъём тихих звуков + мягкий лимитер (tanh) без клиппинга.
 * - Блокировка Dolby / Spatializer только для 32 бит.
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
    @Volatile private var enhanceDspEnabled: Boolean = true // true когда Без DVC ВЫКЛ
    @Volatile private var bitDepthMode: AudioBitDepth = AudioBitDepth.BIT_24
    @Volatile private var targetSampleRateHz: Int = 48000 // 0 = исходная
    private var onCompleteCallback: (() -> Unit)? = null

    fun setGainDb(db: Float) {
        val clamped = db.coerceIn(0f, 12f)
        gainLinear = 10f.pow(clamped / 20f)
    }

    fun setVolume(volume: Float) {
        volumeLinear = volume.coerceIn(0f, 1f)
    }

    /**
     * enhanced = true  -> Без DVC ВЫКЛ (расширенный диапазон, бас, ясность, тихие звуки громче)
     * enhanced = false -> Без DVC ВКЛ  (чистый оригинал смартфона без окраски)
     */
    fun setEnhanceDsp(enhanced: Boolean) {
        enhanceDspEnabled = enhanced
    }

    fun start(
        path: String,
        bitDepth: AudioBitDepth,
        sampleRateHz: Int,
        gainDb: Float,
        volume: Float = 1.0f,
        enhanceDsp: Boolean = true,
        startPosMs: Int = 0,
        autoPlay: Boolean = true,
        onError: () -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        stop()
        bitDepthMode = bitDepth
        targetSampleRateHz = sampleRateHz
        setGainDb(gainDb)
        setVolume(volume)
        enhanceDspEnabled = enhanceDsp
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

            val hpFilter = BiquadFilter()
            val bassFilter = BiquadFilter()
            val airFilter = BiquadFilter()
            var dspConfiguredRate = 0

            fun ensureDspFilters(outRate: Int) {
                if (dspConfiguredRate == outRate) return
                dspConfiguredRate = outRate
                val sr = outRate.toDouble().coerceAtLeast(8000.0)
                hpFilter.reset(); hpFilter.setHighPass(sr, 28.0, 0.707)
                bassFilter.reset(); bassFilter.setLowShelf(sr, 75.0, 3.6, 0.85)
                airFilter.reset(); airFilter.setHighShelf(sr, 6500.0, 2.8, 0.85)
            }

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
                var activeOutRate = if (targetSampleRateHz > 0) targetSampleRateHz else srcSampleRate

                fun tryCreateTrack(outRate: Int, ch: Int, outEncoding: Int): AudioTrack? {
                    val chMask = when (ch) {
                        1 -> AudioFormat.CHANNEL_OUT_MONO
                        6 -> AudioFormat.CHANNEL_OUT_5POINT1
                        8 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) AudioFormat.CHANNEL_OUT_7POINT1_SURROUND else AudioFormat.CHANNEL_OUT_5POINT1
                        else -> AudioFormat.CHANNEL_OUT_STEREO
                    }
                    val minBuf = AudioTrack.getMinBufferSize(outRate, chMask, outEncoding)
                    if (minBuf <= 0) return null
                    val bufSize = minBuf.coerceAtLeast(8192) * 2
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
                    return runCatching {
                        AudioTrack.Builder()
                            .setAudioAttributes(attrs)
                            .setAudioFormat(format)
                            .setBufferSizeInBytes(bufSize)
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .build()
                    }.getOrNull()
                }

                fun initAudioTrack(sr: Int, ch: Int): AudioTrack {
                    val requestedRate = if (targetSampleRateHz > 0) targetSampleRateHz else sr
                    val outEncoding = resolveOutputEncoding(bitDepthMode)
                    // Безопасный откат частоты, если аудиовыход/драйвер не поддерживает 192/96/88.2 кГц
                    val candidates = listOf(requestedRate, 96000, 48000, sr, 44100).distinct()
                    var track: AudioTrack? = null
                    var chosenRate = 48000
                    for (rate in candidates) {
                        if (rate > requestedRate && requestedRate > 0) continue
                        val t = tryCreateTrack(rate, ch, outEncoding)
                        if (t != null && t.state == AudioTrack.STATE_INITIALIZED) {
                            track = t
                            chosenRate = rate
                            break
                        } else {
                            runCatching { t?.release() }
                        }
                    }
                    val finalTrack = track ?: tryCreateTrack(48000, ch, AudioFormat.ENCODING_PCM_16BIT)!!
                    activeOutRate = chosenRate
                    ensureDspFilters(chosenRate)
                    audioSessionId = finalTrack.audioSessionId
                    val rateLabel = when (chosenRate) {
                        44100 -> "44.1 кГц"
                        88200 -> "88.2 кГц"
                        else -> "${chosenRate / 1000} кГц"
                    }
                    activeFormatLabel = "${encodingName(finalTrack.audioFormat)} • $rateLabel • ${ch} кан."
                    finalTrack.play()
                    return finalTrack
                }

                var inputEos = false
                var outputEos = false
                var prevFrames: FloatArray? = null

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
                        prevFrames = null
                        hpFilter.reset()
                        bassFilter.reset()
                        airFilter.reset()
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
                                val resampled = if (activeOutRate != srcSampleRate && srcChannels > 0) {
                                    val pair = resampleCubic(floatSamples, srcChannels, srcSampleRate, activeOutRate, prevFrames)
                                    prevFrames = pair.second
                                    pair.first
                                } else {
                                    floatSamples
                                }

                                val enhanced = enhanceDspEnabled
                                val gain = gainLinear
                                val vol = volumeLinear

                                if (enhanced) {
                                    // Без DVC ВЫКЛ: UHQ-стиль обработки
                                    // 1) Срез инфра-шума (28 Гц) -> убирает муть
                                    // 2) Глубина баса (75 Гц, +3.6 дБ)
                                    // 3) Ясность и воздух (6.5 кГц, +2.8 дБ)
                                    // 4) Лёгкое расширение стереобазы (1.18x)
                                    // 5) Мягкий upward-компрессор: тихие звуки заметно громче, громкие лишь чуть-чуть + tanh лимитер
                                    val frames = if (srcChannels > 0) resampled.size / srcChannels else 0
                                    for (f in 0 until frames) {
                                        val base = f * srcChannels
                                        for (c in 0 until srcChannels) {
                                            var s = resampled[base + c]
                                            s = hpFilter.process(s, c)
                                            s = bassFilter.process(s, c)
                                            s = airFilter.process(s, c)
                                            // Upward lift: |x|^0.78 поднимает тихие детали, громкие почти не трогает
                                            val mag = abs(s).coerceIn(0f, 4f)
                                            val lifted = if (mag > 0.0005f) {
                                                sign(s) * (mag.toDouble().pow(0.78).toFloat())
                                            } else 0f
                                            // Плавная смесь оригинала и поднятого сигнала (без шума на тишине)
                                            val blended = s * 0.42f + lifted * 0.58f
                                            resampled[base + c] = tanh((blended * 1.12 * gain)).toFloat() * vol
                                        }
                                        // Расширение стерео (Mid/Side) для 2 каналов
                                        if (srcChannels == 2) {
                                            val l = resampled[base]
                                            val r = resampled[base + 1]
                                            val mid = (l + r) * 0.5f
                                            val side = (l - r) * 0.5f * 1.18f
                                            resampled[base] = (mid + side).coerceIn(-1f, 1f)
                                            resampled[base + 1] = (mid - side).coerceIn(-1f, 1f)
                                        }
                                    }
                                } else if (gain > 1.001f || vol < 0.999f) {
                                    // Без DVC ВКЛ: чистый оригинал смартфона (только выбранная громкость / преамп)
                                    for (i in resampled.indices) {
                                        val v = if (gain > 1.001f) {
                                            tanh((resampled[i] * gain).toDouble()).toFloat()
                                        } else {
                                            resampled[i]
                                        }
                                        resampled[i] = v * vol
                                    }
                                }

                                val track = audioTrack
                                if (track != null) {
                                    writeSamples(track, resampled, track.audioFormat)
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

    /**
     * 4-точечный кубический ресемплинг Catmull-Rom (значительно чище линейного при 88.2/96/192 кГц).
     */
    private fun resampleCubic(
        input: FloatArray,
        channels: Int,
        srcRate: Int,
        dstRate: Int,
        prevTail: FloatArray?
    ): Pair<FloatArray, FloatArray> {
        val srcFrames = input.size / channels
        if (srcFrames <= 0) return input to (prevTail ?: FloatArray(channels * 2))
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val dstFrames = ((srcFrames.toDouble() * dstRate.toDouble()) / srcRate.toDouble()).toInt().coerceAtLeast(1)
        val out = FloatArray(dstFrames * channels)

        fun getSample(frameIdx: Int, ch: Int): Float {
            if (frameIdx < 0) {
                val tailIdx = 2 + frameIdx
                return if (prevTail != null && tailIdx in 0..1) prevTail[tailIdx * channels + ch] else input[ch]
            }
            val clamped = frameIdx.coerceAtMost(srcFrames - 1)
            return input[clamped * channels + ch]
        }

        for (df in 0 until dstFrames) {
            val srcPos = df * ratio
            val i = srcPos.toInt()
            val t = (srcPos - i).toFloat()
            val t2 = t * t
            val t3 = t2 * t
            for (c in 0 until channels) {
                val p0 = getSample(i - 1, c)
                val p1 = getSample(i, c)
                val p2 = getSample(i + 1, c)
                val p3 = getSample(i + 2, c)
                val v = 0.5f * (
                    (2f * p1) +
                        (-p0 + p2) * t +
                        (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                        (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                    )
                out[df * channels + c] = v.coerceIn(-1.2f, 1.2f)
            }
        }

        val tail = FloatArray(channels * 2)
        val f0 = (srcFrames - 2).coerceAtLeast(0)
        val f1 = (srcFrames - 1).coerceAtLeast(0)
        for (c in 0 until channels) {
            tail[c] = input[f0 * channels + c]
            tail[channels + c] = input[f1 * channels + c]
        }
        return out to tail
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
