package com.enmanager.app.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/** Қолданба фонда тұрғанда дыбыс тоқтамауы үшін керек foreground service. */
class PlaybackService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null

    // Тек дыбыс шығып жатқанда процессорды ұйықтатпаймыз
    private val keepAwake = object : Runnable {
        override fun run() {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (audio.isPlaying || am.isMusicActive) wakeLock?.acquire(10_000L)
            handler.postDelayed(this, 1_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ENmanager:playback")
            .apply { setReferenceCounted(false) }
        handler.post(keepAwake)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(1, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(1, buildNotification())
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("playback", "Воспроизведение", NotificationManager.IMPORTANCE_LOW)
            )
            Notification.Builder(this, "playback")
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val open = packageManager.getLaunchIntentForPackage(packageName)
        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("ENmanager")
            .setContentText("Воспроизведение в фоне")
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .build()
    }

    // Қолданбаны соңғылар тізімінен сырғытып жапса, музыка да тоқтайды
    override fun onTaskRemoved(rootIntent: Intent?) {
        audio.stopAndClose()
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(keepAwake)
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        val audio = GlobalAudioController()

        fun start(context: Context) {
            runCatching { context.startService(Intent(context, PlaybackService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
