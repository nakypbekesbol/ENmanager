package com.enmanager.app.ui

import android.media.MediaPlayer
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

internal class VideoAudioBridge {
    private var engine: HiResAudioEngine? = null
    private var activeKey = ""
    private var failedKey = ""
    private var lastSyncAt = 0L

    var label by mutableStateOf("")
        private set

    fun tick(
        player: MediaPlayer,
        path: String,
        bitDepth: AudioBitDepth,
        sampleRateHz: Int,
        trackOrdinal: Int,
        speed: Float,
        boost: Float
    ) {
        val key = "$path|${bitDepth.name}|$sampleRateHz|$trackOrdinal"
        val position = runCatching { player.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
        val playing = runCatching { player.isPlaying }.getOrDefault(false)
        val duration = runCatching { player.duration.coerceAtLeast(1) }.getOrDefault(1)

        if (abs(speed - 1.0f) > 0.01f) {
            fallback(player, "MediaPlayer (${speed}x)")
            return
        }
        if (key == failedKey) {
            fallback(player, "MediaPlayer (совместимый)")
            return
        }

        runCatching { player.setVolume(0f, 0f) }
        val gainDb = (boost.coerceIn(1f, 2f) - 1f) * 6f
        val current = engine
        val ended = current != null && current.isFinished && playing && position < duration - 1000
        if (current == null || key != activeKey || ended) {
            current?.stop()
            val created = HiResAudioEngine()
            engine = created
            activeKey = key
            lastSyncAt = SystemClock.elapsedRealtime()
            created.start(
                path = path,
                bitDepth = bitDepth,
                sampleRateHz = sampleRateHz,
                gainDb = gainDb,
                startPosMs = position,
                autoPlay = playing,
                trackOrdinal = trackOrdinal,
                onError = {
                    if (engine === created) failedKey = key
                }
            )
            return
        }

        current.setGainDb(gainDb)
        if (playing && !current.isPlaying && !current.isFinished) current.resume()
        if (!playing && current.isPlaying) current.pause()

        val now = SystemClock.elapsedRealtime()
        val drift = abs(current.currentPositionMs - position)
        val limit = if (playing) 450 else 80
        if (drift > limit && now - lastSyncAt > 2200L && !current.isFinished) {
            current.seekTo(position)
            lastSyncAt = now
        }
        if (current.activeFormatLabel.isNotEmpty()) label = current.activeFormatLabel
    }

    fun pause() {
        engine?.pause()
    }

    fun release() {
        engine?.stop()
        engine = null
        activeKey = ""
    }

    private fun fallback(player: MediaPlayer, reason: String) {
        release()
        runCatching { player.setVolume(1f, 1f) }
        label = reason
    }
}
