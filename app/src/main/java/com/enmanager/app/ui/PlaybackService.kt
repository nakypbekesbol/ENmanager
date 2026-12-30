package com.enmanager.app.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaMetadataRetriever
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.enmanager.app.data.StorageRepository
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Foreground service: держит звук в фоне и показывает системное медиа-уведомление. */
class PlaybackService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = MainScope()
    private var wakeLock: PowerManager.WakeLock? = null
    private var session: MediaSession? = null

    private var trackPath: String? = null
    private var artist = ""
    private var cover: Bitmap? = null
    private var coverJob: Job? = null

    // Последнее отправленное в систему состояние
    private var sentKey: String? = null
    private var sentPositionMs = 0
    private var sentAt = 0L
    private var sentPlaying = false

    // Процессор не засыпает, только пока идёт звук
    private val keepAwake = object : Runnable {
        override fun run() {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (audio.isPlaying || am.isMusicActive) wakeLock?.acquire(10_000L)
            handler.postDelayed(this, 1_000L)
        }
    }

    // Следим за треком, паузой и перемоткой, даже когда экран приложения закрыт
    private val watchState = object : Runnable {
        override fun run() {
            if (audio.currentTrack != null) audio.syncProgress()
            publish(force = false)
            handler.postDelayed(this, 500L)
        }
    }

    private val sessionCallback = object : MediaSession.Callback() {
        override fun onPlay() = control(ACTION_PLAY)
        override fun onPause() = control(ACTION_PAUSE)
        override fun onSkipToNext() = control(ACTION_NEXT)
        override fun onSkipToPrevious() = control(ACTION_PREV)
        override fun onStop() = control(ACTION_PAUSE)
        override fun onSeekTo(pos: Long) {
            if (audio.currentTrack == null) return
            audio.seekTo(pos.coerceIn(0L, audio.durationMs.toLong()).toInt())
            publish(force = true)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ENmanager:playback")
            .apply { setReferenceCounted(false) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("playback", "Воспроизведение", NotificationManager.IMPORTANCE_LOW)
            )
        }
        session = MediaSession(this, "ENmanagerMusic").apply { setCallback(sessionCallback, handler) }
        handler.post(keepAwake)
        handler.post(watchState)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        }
        intent?.action?.let { control(it) }
        publish(force = false)
        return START_NOT_STICKY
    }

    private fun control(action: String) {
        if (audio.currentTrack == null) return
        when (action) {
            ACTION_PLAY -> if (!audio.isPlaying) audio.togglePlayPause()
            ACTION_PAUSE -> if (audio.isPlaying) audio.togglePlayPause()
            ACTION_NEXT -> audio.next()
            ACTION_PREV -> audio.prev()
            else -> return
        }
        if (audio.isPlaying) wakeLock?.acquire(10_000L)
        publish(force = true)
    }

    /** Отправляет в систему метаданные, состояние и уведомление, если что-то изменилось. */
    private fun publish(force: Boolean) {
        val media = session ?: return
        val track = audio.currentTrack
        if (track?.path != trackPath) loadTrackInfo(track?.path)

        val playing = audio.isPlaying
        val position = audio.positionMs
        val duration = audio.durationMs
        val key = "${track?.path}|$playing|$duration|${cover?.generationId}|$artist"
        val expected = sentPositionMs + if (sentPlaying) (SystemClock.elapsedRealtime() - sentAt).toInt() else 0
        val jumped = track != null && abs(position - expected) > 1_500
        if (!force && !jumped && key == sentKey) return
        sentKey = key
        sentPositionMs = position
        sentAt = SystemClock.elapsedRealtime()
        sentPlaying = playing

        if (track == null) {
            media.isActive = false
        } else {
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title(track.name))
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, if (duration > 1) duration.toLong() else -1L)
            cover?.let { metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) }
            media.setMetadata(metadata.build())
            media.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO or
                            PlaybackState.ACTION_STOP
                    )
                    .setState(
                        if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                        position.toLong(),
                        if (playing) 1f else 0f
                    )
                    .build()
            )
            media.isActive = true
            // Системный ползунок громкости приложения должен остаться главным
            if (playing) keepRemoteVolumeOnTop()
        }
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun loadTrackInfo(path: String?) {
        coverJob?.cancel()
        trackPath = path
        cover = null
        artist = ""
        if (path == null) return
        coverJob = scope.launch {
            artist = withContext(Dispatchers.IO) {
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(path)
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    } finally {
                        mmr.release()
                    }
                }.getOrNull().orEmpty()
            }
            val full = StorageRepository(applicationContext).loadFullCover(path)
            // Системе передаётся копия до 640 px: большие картинки не проходят через Binder
            cover = full?.let { withContext(Dispatchers.Default) { shrink(it, 640) } }
            publish(force = true)
        }
    }

    private fun shrink(source: Bitmap, maxSide: Int): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxSide) return source
        val scale = maxSide.toFloat() / largest
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).roundToInt().coerceAtLeast(1),
            (source.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }

    private fun title(name: String): String = name.substringBeforeLast('.').ifBlank { name }

    private fun action(icon: Int, label: String, command: String): Notification.Action {
        val intent = PendingIntent.getService(
            this,
            command.hashCode(),
            Intent(this, PlaybackService::class.java).setAction(command),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Action.Builder(Icon.createWithResource(this, icon), label, intent).build()
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "playback")
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val open = packageManager.getLaunchIntentForPackage(packageName)
        builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        val track = audio.currentTrack
        val media = session
        if (track == null || media == null) {
            return builder
                .setContentTitle("ENmanager")
                .setContentText("Воспроизведение в фоне")
                .build()
        }
        val playing = audio.isPlaying
        builder
            .setContentTitle(title(track.name))
            .setContentText(artist.ifBlank { "ENmanager" })
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setShowWhen(false)
            .addAction(action(android.R.drawable.ic_media_previous, "Предыдущий", ACTION_PREV))
            .addAction(
                if (playing) action(android.R.drawable.ic_media_pause, "Пауза", ACTION_PAUSE)
                else action(android.R.drawable.ic_media_play, "Играть", ACTION_PLAY)
            )
            .addAction(action(android.R.drawable.ic_media_next, "Следующий", ACTION_NEXT))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(media.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        cover?.let { builder.setLargeIcon(it) }
        return builder.build()
    }

    // Если смахнуть приложение из списка недавних, музыка останавливается
    override fun onTaskRemoved(rootIntent: Intent?) {
        audio.stopAndClose()
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(keepAwake)
        handler.removeCallbacks(watchState)
        scope.cancel()
        session?.isActive = false
        session?.release()
        session = null
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val ACTION_PLAY = "com.enmanager.app.music.PLAY"
        private const val ACTION_PAUSE = "com.enmanager.app.music.PAUSE"
        private const val ACTION_NEXT = "com.enmanager.app.music.NEXT"
        private const val ACTION_PREV = "com.enmanager.app.music.PREV"

        val audio = GlobalAudioController()

        fun start(context: Context) {
            runCatching { context.startService(Intent(context, PlaybackService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
