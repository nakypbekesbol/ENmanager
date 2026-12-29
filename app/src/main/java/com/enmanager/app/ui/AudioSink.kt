package com.enmanager.app.ui

import android.content.Context
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import java.nio.ByteBuffer

/** Переключатель «Вывод AAudio». По умолчанию выключен. */
internal object AAudioMode {
    private const val PREFS = "aaudio_output"
    private const val KEY = "enabled"

    private val state = mutableStateOf(false)
    val enabled: Boolean get() = state.value

    fun load(ctx: Context) {
        state.value = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(ctx: Context, value: Boolean) {
        state.value = value
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}

internal object NativeAudio {
    val loaded: Boolean by lazy { runCatching { System.loadLibrary("enaudio") }.isSuccess }

    external fun open(rate: Int, channels: Int, format: Int, lockDolby: Boolean, info: IntArray): Long
    external fun start(handle: Long)
    external fun pause(handle: Long)
    external fun flush(handle: Long)
    external fun played(handle: Long): Long
    external fun writeBytes(handle: Long, buffer: ByteBuffer, frames: Int): Int
    external fun writeFloats(handle: Long, samples: FloatArray, frames: Int): Int
    external fun close(handle: Long)
}

/** Общий интерфейс вывода. Методы write возвращают число принятых сэмплов или код ошибки. */
internal interface AudioSink {
    val sampleRate: Int
    val encoding: Int
    val sessionId: Int
    val title: String
    val playing: Boolean
    fun play()
    fun pause()
    fun flush()
    fun playedFrames(): Long
    fun write(samples: FloatArray, count: Int): Int
    fun write(bytes: ByteBuffer): Int
    fun release()
}

internal class TrackSink(private val track: AudioTrack) : AudioSink {
    override val sampleRate: Int get() = track.sampleRate
    override val encoding: Int get() = track.audioFormat
    override val sessionId: Int get() = track.audioSessionId
    override val title = "AudioTrack"
    override val playing: Boolean get() = track.playState == AudioTrack.PLAYSTATE_PLAYING
    override fun play() = track.play()
    override fun pause() = track.pause()
    override fun flush() = track.flush()
    override fun playedFrames(): Long = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
    override fun write(samples: FloatArray, count: Int): Int =
        track.write(samples, 0, count, AudioTrack.WRITE_BLOCKING)
    override fun write(bytes: ByteBuffer): Int {
        val written = track.write(bytes, bytes.remaining(), AudioTrack.WRITE_BLOCKING)
        return if (written < 0) written else written / PcmCodec.bytesPerSample(encoding)
    }
    override fun release() {
        runCatching { track.stop() }
        runCatching { track.release() }
    }
}

internal class AAudioSink private constructor(
    private var handle: Long,
    override val sampleRate: Int,
    override val encoding: Int,
    private val channels: Int,
    exclusive: Boolean
) : AudioSink {
    override val sessionId = 0
    override val title = if (exclusive) "AAudio, прямой режим" else "AAudio, общий режим"
    override var playing = false
        private set

    override fun play() {
        if (handle == 0L) return
        NativeAudio.start(handle)
        playing = true
    }

    override fun pause() {
        if (handle != 0L && playing) NativeAudio.pause(handle)
        playing = false
    }

    override fun flush() {
        if (handle != 0L) NativeAudio.flush(handle)
    }

    override fun playedFrames(): Long = if (handle == 0L) 0L else NativeAudio.played(handle)

    override fun write(samples: FloatArray, count: Int): Int {
        if (handle == 0L) return -1
        val frames = NativeAudio.writeFloats(handle, samples, count / channels)
        return if (frames < 0) frames else frames * channels
    }

    override fun write(bytes: ByteBuffer): Int {
        if (handle == 0L) return -1
        val frameBytes = channels * PcmCodec.bytesPerSample(encoding)
        val frames = NativeAudio.writeBytes(handle, bytes, bytes.remaining() / frameBytes)
        return if (frames < 0) frames else frames * channels
    }

    override fun release() {
        if (handle != 0L) NativeAudio.close(handle)
        handle = 0L
        playing = false
    }

    companion object {
        /** null означает, что AAudio для этого формата недоступен: нужен AudioTrack. */
        fun open(rate: Int, channels: Int, wanted: Int, lockDolby: Boolean): AAudioSink? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || channels !in 1..2) return null
            if (!NativeAudio.loaded) return null
            val format = when (wanted) {
                AudioFormat.ENCODING_PCM_16BIT -> 1
                AudioFormat.ENCODING_PCM_FLOAT -> 2
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
                AudioFormat.ENCODING_PCM_32BIT -> 4
                else -> return null
            }
            val info = IntArray(4)
            val handle = NativeAudio.open(rate, channels, format, lockDolby, info)
            if (handle == 0L) return null
            val actual = when (info[1]) {
                1 -> AudioFormat.ENCODING_PCM_16BIT
                2 -> AudioFormat.ENCODING_PCM_FLOAT
                3 -> AudioFormat.ENCODING_PCM_24BIT_PACKED
                4 -> AudioFormat.ENCODING_PCM_32BIT
                else -> 0
            }
            if (actual == 0 || info[3] != channels || info[0] <= 0) {
                NativeAudio.close(handle)
                return null
            }
            return AAudioSink(handle, info[0], actual, channels, info[2] == 0)
        }
    }
}
