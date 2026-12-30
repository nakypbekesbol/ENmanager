package com.enmanager.app.ui

import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateDpAsState
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.HdrOn
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.composed
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Rational
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

// Общие режимы аудио-движка (и для музыки, и для видео)
enum class AudioBitDepth(val label: String, val locksDolby: Boolean) {
    BIT_16("16 бит", false),
    BIT_24("24 бит", false),
    BIT_32("32 бит", true),
    FLOAT_32("32 Float", false)
}

// Постоянное хранилище настроек плеера (SharedPreferences) — не сбрасывается при выходе!
private object MediaPrefs {
    private const val NAME = "enmanager_media_prefs"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun loadBitDepth(ctx: Context): AudioBitDepth {
        val raw = prefs(ctx).getString("bit_depth", AudioBitDepth.BIT_24.name)
        return AudioBitDepth.entries.firstOrNull { it.name == raw } ?: AudioBitDepth.BIT_24
    }
    fun saveBitDepth(ctx: Context, mode: AudioBitDepth) {
        prefs(ctx).edit().putString("bit_depth", mode.name).apply()
    }

    fun loadBool(ctx: Context, key: String, def: Boolean) = prefs(ctx).getBoolean(key, def)
    fun saveBool(ctx: Context, key: String, value: Boolean) {
        prefs(ctx).edit().putBoolean(key, value).apply()
    }

    fun loadFloat(ctx: Context, key: String, def: Float): Float =
        prefs(ctx).getFloat(key, def).let { if (it.isFinite()) it else def }
    fun saveFloat(ctx: Context, key: String, value: Float) {
        prefs(ctx).edit().putFloat(key, value).apply()
    }

    fun loadInt(ctx: Context, key: String, def: Int) = prefs(ctx).getInt(key, def)
    fun saveInt(ctx: Context, key: String, value: Int) {
        prefs(ctx).edit().putInt(key, value).apply()
    }
}

private val SAMPLE_RATE_OPTIONS = listOf(
    0 to "Исх.",
    44100 to "44.1 кГц",
    48000 to "48 кГц",
    88200 to "88.2 кГц",
    96000 to "96 кГц",
    192000 to "192 кГц"
)

private fun formatSampleRateChip(hz: Int): String = when (hz) {
    0 -> "Исх."
    44100 -> "44.1 кГц"
    88200 -> "88.2 кГц"
    else -> "${hz / 1000} кГц"
}

private fun detectOutputSampleRates(context: Context): Pair<Boolean, List<Pair<Int, String>>> {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return false to SAMPLE_RATE_OPTIONS
    val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val btTypes = buildSet {
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(AudioDeviceInfo.TYPE_BLE_HEADSET)
            add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            add(AudioDeviceInfo.TYPE_BLE_BROADCAST)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            add(AudioDeviceInfo.TYPE_HEARING_AID)
        }
    }
    if (outputs.any { it.type in btTypes }) {
        // На Bluetooth 192 кГц не поддерживается (макс. LDAC — 96 кГц)
        return true to SAMPLE_RATE_OPTIONS.filter { (hz, _) -> hz <= 96000 }
    }
    return false to SAMPLE_RATE_OPTIONS
}

private fun openDeveloperOptions(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

private fun getSystemVolumeFraction(context: Context): Float {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 1f
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
    return curVol.toFloat() / maxVol.toFloat()
}

private fun setSystemVolumeFraction(context: Context, fraction: Float) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    if (!fraction.isFinite()) return
    val target = (fraction.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
}

private object SyncRemoteVolumeSession {
    private val owners = mutableSetOf<String>()
    private var appContext: Context? = null
    private var session: MediaSession? = null
    private var provider: VolumeProvider? = null
    private var maxVolume = 0
    private val handler = Handler(Looper.getMainLooper())
    private var pendingCreate: Runnable? = null
    private var pollTask: Runnable? = null

    // Сначала должен появиться локальный STREAM_MUSIC (🎵), и только потом удалённый ползунок (🖥)
    private const val POLL_MS = 100L
    private const val SETTLE_MS = 600L
    private const val PENDING_MS = 450L
    private var pendingVolume = -1
    private var pendingAt = 0L

    fun setOwner(context: Context, owner: String, present: Boolean) {
        if (present) owners.add(owner) else owners.remove(owner)
        refresh(context)
    }

    fun refresh(context: Context) {
        appContext = context.applicationContext
        val wanted = owners.isNotEmpty() && MediaPrefs.loadBool(context, "volume_control_enabled", false)
        if (!wanted) {
            release()
        } else if (session == null) {
            createWhenMusicActive(context.applicationContext)
        } else {
            sync()
        }
    }

    fun sync() {
        val context = appContext ?: return
        val current = provider ?: return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) != maxVolume) {
            release()
            create(context)
            return
        }
        val volume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (pendingVolume >= 0) {
            val expired = android.os.SystemClock.elapsedRealtime() - pendingAt > PENDING_MS
            if (volume != pendingVolume && !expired) return
            pendingVolume = -1
        }
        if (current.currentVolume != volume) current.currentVolume = volume
    }

    /** Повторный переход в PLAYING возвращает этой сессии приоритет кнопок громкости. */
    fun bringToFront() {
        val current = session ?: return
        val playing = current.controller.playbackState ?: return
        runCatching {
            current.setPlaybackState(
                PlaybackState.Builder(playing)
                    .setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                    .build()
            )
            current.setPlaybackState(playing)
        }
    }

    private fun createWhenMusicActive(context: Context) {
        if (pendingCreate != null) return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val task = object : Runnable {
            private var musicSeen = false

            override fun run() {
                if (!musicSeen) {
                    musicSeen = am.isMusicActive
                    handler.postDelayed(this, if (musicSeen) SETTLE_MS else POLL_MS)
                    return
                }
                pendingCreate = null
                if (session == null && owners.isNotEmpty()) create(context)
            }
        }
        pendingCreate = task
        handler.post(task)
    }

    private fun create(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val start = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
            val volumeProvider = object : VolumeProvider(VOLUME_CONTROL_ABSOLUTE, max, start) {
                override fun onSetVolumeTo(volume: Int) {
                    val target = volume.coerceIn(0, max)
                    pendingVolume = target
                    pendingAt = android.os.SystemClock.elapsedRealtime()
                    currentVolume = target
                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                        .onFailure { pendingVolume = -1 }
                    handler.postDelayed({ sync() }, PENDING_MS + 50L)
                }

                override fun onAdjustVolume(direction: Int) {
                    if (direction == 1 || direction == -1) {
                        val base = if (pendingVolume >= 0) pendingVolume else am.getStreamVolume(AudioManager.STREAM_MUSIC)
                        onSetVolumeTo(base + direction)
                    }
                }
            }
            val mediaSession = MediaSession(context, "ENmanagerVolume")
            // Кнопки гарнитуры могут прийти в эту сессию: передаём их музыкальному плееру
            mediaSession.setCallback(object : MediaSession.Callback() {
                private val music get() = PlaybackService.audio.takeIf { owners == setOf("audio") }

                override fun onPlay() {
                    music?.let { if (!it.isPlaying) it.togglePlayPause() }
                }

                override fun onPause() {
                    music?.let { if (it.isPlaying) it.togglePlayPause() }
                }

                override fun onSkipToNext() {
                    music?.next()
                }

                override fun onSkipToPrevious() {
                    music?.prev()
                }
            }, handler)
            mediaSession.setPlaybackToRemote(volumeProvider)
            mediaSession.setPlaybackState(
                PlaybackState.Builder()
                    .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                    .setActions(
                        PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    )
                    .build()
            )
            mediaSession.isActive = true
            session = mediaSession
            provider = volumeProvider
            maxVolume = max
            pollTask?.let { handler.removeCallbacks(it) }
            val task = object : Runnable {
                override fun run() {
                    if (session == null) return
                    sync()
                    handler.postDelayed(this, 200L)
                }
            }
            pollTask = task
            handler.postDelayed(task, 200L)
        }
    }

    private fun release() {
        pendingCreate?.let { handler.removeCallbacks(it) }
        pendingCreate = null
        pollTask?.let { handler.removeCallbacks(it) }
        pollTask = null
        runCatching {
            session?.isActive = false
            session?.release()
        }
        session = null
        provider = null
        pendingVolume = -1
    }
}

internal fun keepRemoteVolumeOnTop() = SyncRemoteVolumeSession.bringToFront()

@Composable
private fun BindHardwareKeysToMusic() {
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val previous = activity?.volumeControlStream ?: AudioManager.USE_DEFAULT_STREAM_TYPE
        activity?.volumeControlStream = AudioManager.STREAM_MUSIC
        onDispose { activity?.volumeControlStream = previous }
    }
}

private fun applyAgslOrColorMatrix(
    view: android.view.View,
    sharpness: Float,
    saturation: Float,
    contrast: Float,
    hdrPlus: Boolean,
    dolbyVision: Boolean = false
) {
    val effSat = (if (hdrPlus) saturation * 1.18f else saturation) * (if (dolbyVision) 1.08f else 1.0f)
    val effContrast = contrast * (if (hdrPlus) 1.10f else 1.0f) * (if (dolbyVision) 1.06f else 1.0f)
    val effSharp = (sharpness + if (hdrPlus) 0.25f else 0f).coerceIn(0f, 1.2f)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && effSharp > 0.01f) {
        runCatching {
            val shader = RuntimeShader(AGSL_SHARPEN_SHADER).apply {
                setFloatUniform("amount", effSharp)
                setFloatUniform("saturation", effSat.coerceIn(0.2f, 2.2f))
                setFloatUniform("contrast", effContrast.coerceIn(0.7f, 1.8f))
            }
            view.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
            return
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val cm = ColorMatrix().apply { setSaturation(effSat.coerceIn(0.2f, 2.2f)) }
        val c = effContrast.coerceIn(0.7f, 1.8f)
        val t = (-0.5f * c + 0.5f) * 255f
        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        view.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)))
    }
}


private fun buildAudioAttributes(isMovie: Boolean, lockDolby: Boolean): AudioAttributes {
    val builder = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(if (isMovie) AudioAttributes.CONTENT_TYPE_MOVIE else AudioAttributes.CONTENT_TYPE_MUSIC)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
        builder.setSpatializationBehavior(
            if (lockDolby) AudioAttributes.SPATIALIZATION_BEHAVIOR_NEVER
            else AudioAttributes.SPATIALIZATION_BEHAVIOR_AUTO
        )
    }
    return builder.build()
}

// Глобальный контроллер аудио — трек не останавливается при выходе с экрана!
class GlobalAudioController {
    private var hiRes: HiResAudioEngine? = null
    private var usingHiRes: Boolean = false
    private var player: MediaPlayer? = null
    private var loudness: LoudnessEnhancer? = null
    var playlist by mutableStateOf<List<FileEntry>>(emptyList())
    var currentIndex by mutableIntStateOf(-1)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableIntStateOf(0)
    var durationMs by mutableIntStateOf(1)
    var bitDepth by mutableStateOf(AudioBitDepth.BIT_24)
    var sampleRateHz by mutableIntStateOf(0)
    var volumeControlEnabled by mutableStateOf(false)
    var softwareVolume by mutableFloatStateOf(1.0f)
    var volumeBoost by mutableFloatStateOf(1.0f)
    var activeEngineLabel by mutableStateOf("")
    private var appContext: Context? = null
    private var prefsLoaded = false
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                if (isPlaying) togglePlayPause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isPlaying) {
                    togglePlayPause()
                    resumeOnFocusGain = true
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeOnFocusGain && !isPlaying) togglePlayPause()
                resumeOnFocusGain = false
            }
        }
    }

    private fun requestFocus() {
        val am = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(buildAudioAttributes(isMovie = false, lockDolby = bitDepth.locksDolby))
                    .setOnAudioFocusChangeListener(focusListener, Handler(Looper.getMainLooper()))
                    .build()
                    .also { focusRequest = it }
                am.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    private fun abandonFocus() {
        resumeOnFocusGain = false
        val am = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusListener)
            }
        }
    }

    fun loadPrefs(ctx: Context) {
        appContext = ctx.applicationContext
        AAudioMode.load(ctx)
        volumeControlEnabled = MediaPrefs.loadBool(ctx, "volume_control_enabled", false)
        softwareVolume = getSystemVolumeFraction(ctx)
        val savedDepth = MediaPrefs.loadBitDepth(ctx)
        if (!prefsLoaded) {
            prefsLoaded = true
            bitDepth = savedDepth
            sampleRateHz = MediaPrefs.loadInt(ctx, "output_sample_rate_v2", 0)
        } else if (savedDepth != bitDepth) {
            bitDepth = savedDepth
            restartCurrentAtSamePos()
        }
        SyncRemoteVolumeSession.setOwner(ctx, "audio", currentTrack != null)
    }

    private val effectiveGainDb: Float
        get() = if (volumeControlEnabled) (volumeBoost.coerceIn(1f, 2f) - 1f) * 6f else 0f

    val volumeMax: Float
        get() = 2f

    val shownVolume: Float
        get() = if (volumeBoost > 1f) volumeBoost else softwareVolume

    private fun applyGain() {
        hiRes?.setGainDb(effectiveGainDb)
        if (!usingHiRes) applyLoudness()
    }

    private val effectiveVolume: Float
        get() = 1.0f

    val currentTrack: FileEntry?
        get() = playlist.getOrNull(currentIndex)

    val audioSessionId: Int
        get() = if (usingHiRes) (hiRes?.audioSessionId ?: 0) else runCatching { player?.audioSessionId ?: 0 }.getOrDefault(0)

    fun setBitDepthMode(ctx: Context, mode: AudioBitDepth) {
        appContext = ctx.applicationContext
        bitDepth = mode
        MediaPrefs.saveBitDepth(ctx, mode)
        restartCurrentAtSamePos()
    }

    fun setSampleRate(ctx: Context, hz: Int) {
        appContext = ctx.applicationContext
        sampleRateHz = hz
        MediaPrefs.saveInt(ctx, "output_sample_rate_v2", hz)
        restartCurrentAtSamePos()
    }

    fun setVolumeControlEnabled(ctx: Context, enabled: Boolean) {
        appContext = ctx.applicationContext
        volumeControlEnabled = enabled
        MediaPrefs.saveBool(ctx, "volume_control_enabled", enabled)
        softwareVolume = getSystemVolumeFraction(ctx)
        if (!enabled) volumeBoost = 1f
        SyncRemoteVolumeSession.setOwner(ctx, "audio", currentTrack != null)
        hiRes?.setVolume(1.0f)
        runCatching { player?.setVolume(1.0f, 1.0f) }
        applyGain()
    }

    fun setSoftwareVolume(ctx: Context, vol: Float) {
        appContext = ctx.applicationContext
        setSystemVolumeFraction(ctx, vol.coerceAtMost(1f))
        SyncRemoteVolumeSession.sync()
        softwareVolume = getSystemVolumeFraction(ctx)
        volumeBoost = if (vol > 1f && softwareVolume >= 0.99f) vol.coerceAtMost(volumeMax) else 1f
        hiRes?.setVolume(1.0f)
        runCatching { player?.setVolume(1.0f, 1.0f) }
        applyGain()
    }

    private fun restartCurrentAtSamePos() {
        val pos = positionMs
        val wasPlaying = isPlaying
        if (currentTrack != null && (hiRes != null || player != null)) {
            playIndex(currentIndex, startPosMs = pos, autoPlay = wasPlaying, keepStatus = true)
        }
    }

    private fun applyLoudness() {
        val session = runCatching { player?.audioSessionId ?: 0 }.getOrDefault(0)
        if (session <= 0) return
        runCatching {
            if (loudness == null) loudness = LoudnessEnhancer(session)
            val gainMb = (effectiveGainDb * 100f).toInt().coerceIn(0, 1200)
            loudness?.setTargetGain(gainMb)
            loudness?.enabled = gainMb > 0
        }
    }

    fun playList(tracks: List<FileEntry>, startIndex: Int) {
        if (tracks.isEmpty()) return
        playlist = tracks
        playIndex(startIndex.coerceIn(0, tracks.lastIndex))
    }

    fun playIndex(index: Int, startPosMs: Int = 0, autoPlay: Boolean = true, keepStatus: Boolean = false) {
        val track = playlist.getOrNull(index) ?: return
        val previousLabel = if (keepStatus) activeEngineLabel else ""
        currentIndex = index
        releasePlayer()
        if (keepStatus) activeEngineLabel = previousLabel
        appContext?.let {
            bitDepth = MediaPrefs.loadBitDepth(it)
            sampleRateHz = MediaPrefs.loadInt(it, "output_sample_rate_v2", 0)
        }
        if (autoPlay) requestFocus()
        appContext?.let { SyncRemoteVolumeSession.setOwner(it, "audio", true) }

        // Основной путь: настоящий Hi-Res PCM движок (MediaCodec + AudioTrack)
        usingHiRes = true
        val engine = HiResAudioEngine()
        hiRes = engine
        positionMs = startPosMs
        isPlaying = autoPlay
        if (!keepStatus) activeEngineLabel = ""
        engine.start(
            path = track.path,
            bitDepth = bitDepth,
            sampleRateHz = sampleRateHz,
            gainDb = effectiveGainDb,
            volume = effectiveVolume,
            startPosMs = startPosMs,
            autoPlay = autoPlay,
            onError = {
                // Откат на MediaPlayer для редких кодеков
                val reason = engine.lastError
                usingHiRes = false
                hiRes = null
                startFallbackMediaPlayer(track.path, startPosMs, autoPlay)
                if (reason.isNotEmpty()) activeEngineLabel += "\nПричина: $reason"
            },
            onComplete = { next() }
        )
    }

    private fun startFallbackMediaPlayer(path: String, startPosMs: Int, autoPlay: Boolean) {
        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(buildAudioAttributes(isMovie = false, lockDolby = bitDepth.locksDolby))
                setDataSource(path)
                setOnCompletionListener { next() }
                prepare()
                setVolume(effectiveVolume, effectiveVolume)
                if (startPosMs > 0) seekTo(startPosMs)
                if (autoPlay) start()
            }
            durationMs = player?.duration?.coerceAtLeast(1) ?: 1
            positionMs = startPosMs
            isPlaying = autoPlay
            activeEngineLabel = "MediaPlayer (совместимый)"
            applyLoudness()
        }.onFailure {
            isPlaying = false
        }
    }

    fun togglePlayPause() {
        if (usingHiRes) {
            val h = hiRes ?: return
            if (h.isPlaying) {
                h.pause()
                isPlaying = false
            } else {
                requestFocus()
                h.resume()
                isPlaying = true
            }
            return
        }
        val p = player ?: return
        runCatching {
            if (p.isPlaying) {
                p.pause()
                isPlaying = false
            } else {
                requestFocus()
                p.start()
                isPlaying = true
            }
        }
    }

    fun seekTo(ms: Int) {
        if (usingHiRes) {
            hiRes?.seekTo(ms)
            positionMs = ms
            return
        }
        runCatching {
            player?.seekTo(ms)
            positionMs = ms
        }
    }

    fun prev() {
        if (playlist.isEmpty()) return
        val nextIdx = if (currentIndex > 0) currentIndex - 1 else playlist.lastIndex
        playIndex(nextIdx)
    }

    fun next() {
        if (playlist.isEmpty()) return
        val nextIdx = if (currentIndex < playlist.lastIndex) currentIndex + 1 else 0
        playIndex(nextIdx)
    }

    fun syncProgress() {
        appContext?.let { ctx ->
            SyncRemoteVolumeSession.sync()
            val sysFrac = getSystemVolumeFraction(ctx)
            if (kotlin.math.abs(sysFrac - softwareVolume) > 0.005f) {
                softwareVolume = sysFrac
            }
            if (volumeBoost > 1f && sysFrac < 0.99f) {
                volumeBoost = 1f
                applyGain()
            }
        }
        if (usingHiRes) {
            val h = hiRes ?: return
            isPlaying = h.isPlaying
            positionMs = h.currentPositionMs
            durationMs = h.durationMs.coerceAtLeast(1)
            if (h.activeFormatLabel.isNotEmpty()) activeEngineLabel = h.activeFormatLabel
            return
        }
        val p = player ?: return
        runCatching {
            isPlaying = p.isPlaying
            positionMs = p.currentPosition
            val d = p.duration
            if (d > 0) durationMs = d
        }
    }

    fun stopAndClose() {
        releasePlayer()
        abandonFocus()
        currentIndex = -1
        appContext?.let { SyncRemoteVolumeSession.setOwner(it, "audio", false) }
        isPlaying = false
        positionMs = 0
        activeEngineLabel = ""
    }

    private fun releasePlayer() {
        runCatching { hiRes?.stop() }
        hiRes = null
        usingHiRes = false
        runCatching { loudness?.release() }
        loudness = null
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
    }
}

@Composable
fun PhotoViewerScreen(
    entry: FileEntry,
    repo: StorageRepository,
    photoList: List<FileEntry> = listOf(entry)
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val gallery = remember(photoList, entry.path) {
        if (photoList.isNotEmpty() && photoList.any { it.path == entry.path }) photoList else listOf(entry)
    }
    val initialPage = remember(gallery, entry.path) {
        gallery.indexOfFirst { it.path == entry.path }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { gallery.size })
    val activeEntry = gallery.getOrNull(pagerState.currentPage) ?: entry
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var currentDims by remember(activeEntry.path) { mutableStateOf("") }
    var backdrop by remember { mutableStateOf<Bitmap?>(null) }
    var showHdrControls by remember { mutableStateOf(true) }
    var hdrTick by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    var hdrPlus by remember { mutableStateOf(MediaPrefs.loadBool(context, "photo_hdr_plus", false)) }
    var brightness by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "photo_brightness", 0.75f)) }
    var saturation by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "photo_saturation", 1.0f)) }
    var contrast by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "photo_contrast", 1.0f)) }
    var sharpness by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "photo_sharpness", 0.0f)) }

    LaunchedEffect(activeEntry.path) {
        backdrop = repo.loadThumbnail(activeEntry.path)
    }

    // Все панели скрываются через 3.5 сек, нажатие на фото возвращает их
    LaunchedEffect(showHdrControls, hdrTick, showSettings) {
        if (showHdrControls && !showSettings) {
            delay(3500)
            showHdrControls = false
        }
    }

    LaunchedEffect(brightness) {
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = brightness.coerceIn(0.05f, 1.0f)
            win.attributes = lp
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = -1f
                win.attributes = lp
            }
        }
    }

    val registry = remember { LiquidGlassRegistry() }
    val densityPx = androidx.compose.ui.platform.LocalDensity.current.density
    val glassVersion = registry.version
    val controlsVisible = showHdrControls || showSettings

    val chromeAlpha by androidx.compose.animation.core.animateFloatAsState(if (controlsVisible) 1f else 0f, label = "chrome")
    val pageLabel = if (gallery.size > 1) " • ${pagerState.currentPage + 1} / ${gallery.size}" else ""
    val dimsLabel = if (currentDims.isNotEmpty()) " • $currentDims" else ""
    val meta = StorageRepository.formatSize(activeEntry.sizeBytes) + dimsLabel + pageLabel

    val pager: @Composable (Modifier) -> Unit = { modifier ->
        HorizontalPager(
            state = pagerState,
            modifier = modifier,
            beyondViewportPageCount = 1
        ) { page ->
            val pageEntry = gallery[page]
            var bmp by remember(pageEntry.path) { mutableStateOf<Bitmap?>(null) }
            var imageViewRef by remember(pageEntry.path) { mutableStateOf<android.widget.ImageView?>(null) }

            LaunchedEffect(pageEntry.path) {
                bmp = withContext(Dispatchers.IO) {
                    runCatching { BitmapFactory.decodeFile(pageEntry.path) }.getOrNull()
                }
            }
            LaunchedEffect(pagerState.currentPage, bmp) {
                val loaded = bmp
                if (page == pagerState.currentPage && loaded != null) {
                    currentDims = "${loaded.width}×${loaded.height}"
                }
            }
            LaunchedEffect(imageViewRef, bmp, hdrPlus, saturation, contrast, sharpness) {
                val iv = imageViewRef ?: return@LaunchedEffect
                applyAgslOrColorMatrix(iv, sharpness, saturation, contrast, hdrPlus)
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (bmp != null) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            android.widget.ImageView(ctx).apply {
                                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                                setImageBitmap(bmp)
                                imageViewRef = this
                            }
                        },
                        update = { iv ->
                            iv.setImageBitmap(bmp)
                            imageViewRef = iv
                            applyAgslOrColorMatrix(iv, sharpness, saturation, contrast, hdrPlus)
                        }
                    )
                } else {
                    CircularProgressIndicator(color = ENColors.BlueBright)
                }
            }
        }
    }

    val hdrButton: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .height(46.dp)
                .widthIn(min = 76.dp)
                .liquidGlass(registry, "photo_hdr", densityPx, GlassKind.PILL)
                .clip(CircleShape)
                .background(if (hdrPlus) Color(0x660A84FF) else Color.Transparent)
                .glassClickable {
                    hdrPlus = !hdrPlus
                    MediaPrefs.saveBool(context, "photo_hdr_plus", hdrPlus)
                    hdrTick++
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (hdrPlus) "HDR+ Вкл" else "HDR+", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }

    val rotateButton: @Composable () -> Unit = {
        PhotoGlassButton(registry, "photo_rotate", densityPx, GlassIcons.Rotate) {
            activity?.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            hdrTick++
        }
    }

    val settingsButton: @Composable () -> Unit = {
        PhotoGlassButton(registry, "photo_settings", densityPx, GlassIcons.Gear) {
            showSettings = true
            hdrTick++
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures {
                    showHdrControls = !showHdrControls
                    hdrTick++
                }
            }
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { registry.rootOffset = it.positionInRoot() },
            factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
            update = { view ->
                @Suppress("UNUSED_VARIABLE")
                val v = glassVersion
                view.registry = registry
                view.setStaticBackdrop(backdrop)
                view.invalidate()
            }
        )

        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    pager(Modifier.weight(1f).fillMaxWidth())
                    Text(
                        "${activeEntry.name} • $meta",
                        color = Color(0xCCFFFFFF),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().alpha(chromeAlpha).padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Box(modifier = Modifier.width(108.dp).fillMaxHeight()) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            settingsButton()
                            hdrButton()
                            rotateButton()
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                    ) {
                        PhotoGlassButton(registry, "photo_open", densityPx, GlassIcons.Open) {
                            repo.openExternal(activeEntry)
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Text(
                    activeEntry.name,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().alpha(chromeAlpha).padding(horizontal = 16.dp, vertical = 10.dp)
                )
                Box(modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp)) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rotateButton()
                            hdrButton()
                            settingsButton()
                        }
                    }
                }
                pager(Modifier.weight(1f).fillMaxWidth())
                Box(modifier = Modifier.fillMaxWidth().height(86.dp)) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth()
                                .height(62.dp)
                                .liquidGlass(registry, "photo_bar", densityPx, GlassKind.PILL)
                                .padding(start = 20.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(meta, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Row(
                                modifier = Modifier
                                    .frostGlass(CircleShape)
                                    .glassClickable { repo.openExternal(activeEntry) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.OpenInNew, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Открыть в другом", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        if (showSettings) {
            GlassSheet(backdrop, { showSettings = false }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Настройки фото", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0x26FFFFFF))
                            .glassClickable { showSettings = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(GlassIcons.Close, null, tint = ENColors.Text, modifier = Modifier.size(18.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SettingsIcon(GlassIcons.Spark, Color(0xFF0A84FF))
                    Text("HDR+", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    AppleSwitch(checked = hdrPlus, onCheckedChange = {
                        hdrPlus = it
                        MediaPrefs.saveBool(context, "photo_hdr_plus", it)
                    })
                }
                GlassSliderRow(Icons.Outlined.BrightnessHigh, "Яркость", brightness, 0.05f..1f, ENColors.BlueBright) {
                    brightness = it; MediaPrefs.saveFloat(context, "photo_brightness", it)
                }
                GlassSliderRow(Icons.Outlined.Palette, "Цветность", saturation, 0.2f..2f, ENColors.CatVideo) {
                    saturation = it; MediaPrefs.saveFloat(context, "photo_saturation", it)
                }
                GlassSliderRow(Icons.Outlined.GraphicEq, "Контраст", contrast, 0.8f..1.6f, ENColors.CyanBar) {
                    contrast = it; MediaPrefs.saveFloat(context, "photo_contrast", it)
                }
                GlassSliderRow(Icons.Outlined.AutoFixHigh, "Резкость", sharpness, 0f..1f, ENColors.Success) {
                    sharpness = it; MediaPrefs.saveFloat(context, "photo_sharpness", it)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "Сброс",
                        color = ENColors.BlueBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.glassClickable {
                            hdrPlus = false; brightness = 0.75f; saturation = 1f; contrast = 1f; sharpness = 0f
                            MediaPrefs.saveBool(context, "photo_hdr_plus", false)
                            MediaPrefs.saveFloat(context, "photo_brightness", 0.75f)
                            MediaPrefs.saveFloat(context, "photo_saturation", 1f)
                            MediaPrefs.saveFloat(context, "photo_contrast", 1f)
                            MediaPrefs.saveFloat(context, "photo_sharpness", 0f)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoGlassButton(
    registry: LiquidGlassRegistry,
    id: String,
    densityPx: Float,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .liquidGlass(registry, id, densityPx, GlassKind.HERO_SUB)
            .clip(CircleShape)
            .glassClickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun AudioFormatBadge(
    fileName: String,
    meta: MediaDetailedMeta
) {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val codec = meta.audioCodec
    val sr = meta.audioSampleRate
    val bits = meta.audioBitDepth
    val kbps = meta.audioBitrateKbps

    val srLabel = if (sr > 0) "${sr / 1000.0} кГц".replace(".0 ", " ") else ""
    val kbpsLabel = if (kbps > 0) "$kbps kbps" else ""

    when {
        meta.isDolbyAudio || codec.contains("Dolby", true) || ext in listOf("ac3", "eac3", "ec3") -> {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xE6141418))
                    .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Canvas(modifier = Modifier.size(width = 18.dp, height = 12.dp)) {
                    drawArc(
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width * 0.56f, size.height)
                    )
                    drawArc(
                        color = Color.White,
                        startAngle = 90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(size.width * 0.44f, 0f),
                        size = Size(size.width * 0.56f, size.height)
                    )
                }
                Text("DOLBY", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                val detail = listOf(if (bits > 0) "$bits бит" else "", srLabel, kbpsLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                if (detail.isNotEmpty()) {
                    Text(detail, color = Color(0xCCFFFFFF), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        ext == "wav" || codec.contains("PCM", true) -> {
            // Красный логотип Hi-Res для WAV
            val red = Color(0xFFEF4444)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x28DC2626))
                    .border(1.dp, red.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(red)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Hi-Res", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black, lineHeight = 10.sp)
                }
                val detail = listOf("WAV", if (bits > 0) "$bits-BIT" else "", srLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                Text(detail, color = Color(0xFFFCA5A5), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        ext == "flac" || codec.contains("FLAC", true) -> {
            val isHiRes = bits >= 24 || sr > 48000
            if (isHiRes) {
                // Жёлтый / золотой Hi-Res логотип для FLAC 24-bit+
                val gold = Color(0xFFFACC15)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x26EAB308))
                        .border(1.dp, gold.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(gold)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Hi-Res", color = Color.Black, fontSize = 9.5.sp, fontWeight = FontWeight.Black, lineHeight = 10.sp)
                    }
                    val detail = listOf("FLAC", "${if (bits > 0) bits else 24}-BIT", srLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                    Text(detail, color = Color(0xFFFEF08A), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                // Синий логотип для FLAC 16-bit
                val blue = Color(0xFF3B82F6)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x290A84FF))
                        .border(1.dp, blue.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ENColors.Blue)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("FLAC", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black, lineHeight = 10.sp)
                    }
                    val detail = listOf("16-BIT", srLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                    Text(detail, color = Color(0xFF93C5FD), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        ext == "mp3" || codec.contains("MP3", true) -> {
            val emerald = Color(0xFF10B981)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x2410B981))
                    .border(0.8.dp, emerald.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(modifier = Modifier.size(width = 14.dp, height = 12.dp)) {
                    val heights = floatArrayOf(0.45f, 0.9f, 0.65f, 1.0f, 0.5f)
                    val step = size.width / (heights.size * 1.4f)
                    heights.forEachIndexed { idx, h ->
                        val x = idx * step * 1.45f + step * 0.5f
                        val barH = size.height * h
                        drawLine(
                            color = emerald,
                            start = Offset(x, (size.height - barH) / 2f),
                            end = Offset(x, (size.height + barH) / 2f),
                            strokeWidth = 2.4f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Text("MP3", color = emerald, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                val detail = listOf(srLabel, kbpsLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                if (detail.isNotEmpty()) {
                    Text(detail, color = Color(0xFFA7F3D0), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        ext == "opus" || codec.contains("Opus", true) -> {
            val purple = Color(0xFFA855F7)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x26A855F7))
                    .border(0.8.dp, purple.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    drawCircle(color = purple, style = Stroke(width = 2.2f))
                    drawCircle(color = Color.White, radius = size.minDimension * 0.18f)
                }
                Text("OPUS", color = Color(0xFFD8B4FE), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                val detail = listOf(srLabel, kbpsLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                if (detail.isNotEmpty()) {
                    Text(detail, color = Color(0xFFE9D5FF), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        ext in listOf("aac", "m4a") || codec.contains("AAC", true) -> {
            val cyan = Color(0xFF06B6D4)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x2606B6D4))
                    .border(0.8.dp, cyan.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    drawArc(
                        color = cyan,
                        startAngle = 210f,
                        sweepAngle = 300f,
                        useCenter = false,
                        style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                    )
                    drawCircle(color = cyan, radius = size.minDimension * 0.16f)
                }
                Text("AAC", color = Color(0xFF67E8F9), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                val detail = listOf(srLabel, kbpsLabel).filter { it.isNotEmpty() }.joinToString(" • ")
                if (detail.isNotEmpty()) {
                    Text(detail, color = Color(0xFFCFFAFE), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        else -> {
            val label = ext.uppercase().ifEmpty { codec.ifEmpty { "AUDIO" } }
            val detail = listOf(if (bits > 0) "$bits бит" else "", srLabel, kbpsLabel).filter { it.isNotEmpty() }.joinToString(" • ")
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.GraphicEq, null, tint = ENColors.CyanBar, modifier = Modifier.size(13.dp))
                Text(label, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                if (detail.isNotEmpty()) {
                    Text(detail, color = ENColors.Text2, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun AudioPlayerScreen(audio: GlobalAudioController, repo: StorageRepository) {
    val context = LocalContext.current
    val track = audio.currentTrack ?: return
    BindHardwareKeysToMusic()
    var art by remember(track.path) { mutableStateOf<Bitmap?>(null) }
    var backdropArt by remember(track.path) { mutableStateOf<Bitmap?>(null) }
    var audioMeta by remember(track.path) { mutableStateOf(MediaDetailedMeta()) }
    var showAudioSettings by remember { mutableStateOf(false) }
    var isBluetoothOutput by remember { mutableStateOf(false) }
    var availableSampleRates by remember { mutableStateOf(SAMPLE_RATE_OPTIONS) }

    LaunchedEffect(showAudioSettings) {
        val (isBt, rates) = detectOutputSampleRates(context)
        isBluetoothOutput = isBt
        availableSampleRates = rates
        if (rates.none { it.first == audio.sampleRateHz }) {
            audio.setSampleRate(context, 0)
        }
    }

    LaunchedEffect(Unit) { audio.loadPrefs(context) }
    LaunchedEffect(track.path) {
        // Сначала быстрая миниатюра, затем она заменяется чёткой обложкой
        val thumb = repo.loadThumbnail(track.path)
        backdropArt = thumb
        art = thumb
        repo.loadFullCover(track.path)?.let { art = it }
        audioMeta = withContext(Dispatchers.IO) { extractMediaMeta(track.path) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            audio.syncProgress()
            delay(250)
        }
    }

    // Альбомный режим отрисовывается отдельно, портретный не меняется
    val isAudioLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Box(modifier = Modifier.fillMaxSize()) {
        if (isAudioLandscape) {
            AudioLandscapeContent(
                art = art,
                title = track.name,
                subtitle = "${StorageRepository.formatSize(track.sizeBytes)} • ${audio.currentIndex + 1} / ${audio.playlist.size}",
                positionMs = audio.positionMs,
                durationMs = audio.durationMs,
                positionText = formatTime(audio.positionMs),
                durationText = formatTime(audio.durationMs),
                isPlaying = audio.isPlaying,
                volume = if (audio.volumeControlEnabled) audio.shownVolume else null,
                volumeMax = audio.volumeMax,
                onSeek = { audio.seekTo(it) },
                onVolume = { audio.setSoftwareVolume(context, it) },
                onPrev = { audio.prev() },
                onPlayPause = { audio.togglePlayPause() },
                onNext = { audio.next() },
                badge = { AudioFormatBadge(fileName = track.name, meta = audioMeta) }
            )
        } else {
            val portraitRegistry = remember { LiquidGlassRegistry() }
            val densityPx = androidx.compose.ui.platform.LocalDensity.current.density
            val pVersion = portraitRegistry.version
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { portraitRegistry.rootOffset = it.positionInRoot() },
                factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = portraitRegistry } },
                update = { view ->
                    @Suppress("UNUSED_VARIABLE")
                    val v = pVersion
                    view.registry = portraitRegistry
                    view.setStaticBackdrop(backdropArt)
                    view.invalidate()
                }
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(start = 24.dp, end = 24.dp, top = 54.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Обложка занимает всё свободное место, поэтому низ не растягивается и не прокручивается
                BoxWithConstraints(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val coverSide = minOf(maxWidth, maxHeight)
                    Box(
                        modifier = Modifier
                            .requiredSize(coverSide)
                            .clip(RoundedCornerShape(28.dp))
                            .background(ENColors.Card)
                            .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (art != null) {
                            Image(bitmap = art!!.asImageBitmap(), contentDescription = track.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
                        } else {
                            Icon(Icons.Outlined.AudioFile, null, tint = ENColors.CatAudio, modifier = Modifier.size(64.dp))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                // Постоянная высота названия: длинное имя не сдвигает кнопки
                Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.Center) {
                    Text(track.name, color = Color.White, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${StorageRepository.formatSize(track.sizeBytes)} • ${audio.currentIndex + 1} / ${audio.playlist.size}",
                    color = ENColors.Text2,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(12.dp))

                LiquidGlassScrubber(
                    value = audio.positionMs.toFloat(),
                    valueRange = 0f..audio.durationMs.coerceAtLeast(1).toFloat(),
                    onValueChange = { audio.seekTo(it.toInt()) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTime(audio.positionMs), color = Color(0xCCFFFFFF), fontSize = 11.5.sp)
                    AudioFormatBadge(fileName = track.name, meta = audioMeta)
                    Text(formatTime(audio.durationMs), color = Color(0xCCFFFFFF), fontSize = 11.5.sp)
                }
                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .liquidGlass(portraitRegistry, "audio_p_prev", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable { audio.prev() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        Modifier
                            .size(78.dp)
                            .liquidGlass(portraitRegistry, "audio_p_play", densityPx, GlassKind.HERO)
                            .clip(CircleShape)
                            .glassClickable { audio.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        OpticalPlayPauseIcon(isPlaying = audio.isPlaying, modifier = Modifier.size(36.dp))
                    }
                    Box(
                        Modifier
                            .size(56.dp)
                            .liquidGlass(portraitRegistry, "audio_p_next", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable { audio.next() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.SkipNext, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                if (audio.volumeControlEnabled) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.VolumeUp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        LiquidGlassScrubber(audio.shownVolume, 0f..audio.volumeMax, { audio.setSoftwareVolume(context, it) }, Modifier.weight(1f))
                        Text("${(audio.shownVolume * 100).roundToInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }

        // Кнопка «Настройки» в правом верхнем углу экрана песни (с безопасным отступом от обложки)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .then(if (isAudioLandscape) Modifier.safeDrawingPadding() else Modifier)
                .padding(top = if (isAudioLandscape) 10.dp else 6.dp, end = if (isAudioLandscape) 14.dp else 8.dp)
        ) {
            Box(Modifier.size(42.dp).frostGlass(CircleShape).glassClickable { showAudioSettings = true }, contentAlignment = Alignment.Center) {
                Icon(GlassIcons.Gear, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }

    // Audio settings: same frosted glass panel as the video player
    if (showAudioSettings) {
        GlassSheet(art, { showAudioSettings = false }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Настройки аудио", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0x26FFFFFF))
                                .clickable { showAudioSettings = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(GlassIcons.Close, null, tint = ENColors.Text, modifier = Modifier.size(18.dp))
                        }
                    }

                    Text("Разрядность и частота", color = ENColors.CyanBar, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioBitDepth.entries.forEach { mode ->
                            VideoQuickChip(
                                text = mode.label,
                                active = audio.bitDepth == mode,
                                onClick = { audio.setBitDepthMode(context, mode) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableSampleRates.forEach { (hz, label) ->
                            VideoQuickChip(
                                text = label,
                                active = audio.sampleRateHz == hz,
                                onClick = { audio.setSampleRate(context, hz) }
                            )
                        }
                    }

                    ProcessingSection(audio.activeEngineLabel)

                    AAudioRow()

                    // Раздел «Управление громкостью»
                    SettingsSectionTitle("Управление громкостью")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SettingsIcon(Icons.Outlined.VolumeUp, Color(0xFFFF375F))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Управление громкостью", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (audio.volumeControlEnabled) "Активно на экране песни" else "Отключено",
                                color = Color(0xCCFFFFFF),
                                fontSize = 10.5.sp
                            )
                        }
                        AppleSwitch(
                            checked = audio.volumeControlEnabled,
                            onCheckedChange = { audio.setVolumeControlEnabled(context, it) }
                        )
                    }
                    if (audio.volumeControlEnabled) {
                        GlassSliderRow(
                            Icons.Outlined.VolumeUp,
                            "Громкость ${(audio.shownVolume * 100).roundToInt()}%",
                            audio.shownVolume,
                            0f..audio.volumeMax,
                            if (audio.shownVolume > 1.01f) Color(0xFFF59E0B) else ENColors.BlueBright
                        ) {
                            audio.setSoftwareVolume(context, it)
                        }
                    }



                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExternalOpenChip { repo.openExternal(track) }
                    }
        }
    }
}

// ---------- ОСТРОВ МУЗЫКИ ВОКРУГ КАМЕРЫ ----------

/** Читает громкость трека шагами по 50 мс, чтобы визуализатор двигался под музыку без разрешений. */
private fun readTrackLevels(path: String, levels: FloatArray, isAlive: () -> Boolean) {
    val extractor = MediaExtractor()
    var codec: android.media.MediaCodec? = null
    try {
        extractor.setDataSource(path)
        val index = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return
        extractor.selectTrack(index)
        val format = extractor.getTrackFormat(index)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return

        fun measure(data: java.nio.ByteBuffer, start: Int, end: Int, width: Int, timeUs: Long) {
            val bucket = (timeUs / 50_000L).toInt()
            if (bucket !in levels.indices) return
            data.order(java.nio.ByteOrder.LITTLE_ENDIAN)
            var peak = 0
            var i = start
            while (i + width <= end) {
                peak = maxOf(peak, kotlin.math.abs(data.getShort(i + width - 2).toInt()))
                i += width * 7
            }
            levels[bucket] = maxOf(levels[bucket], peak / 32768f)
        }

        if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
            val width = if (format.containsKey("bits-per-sample")) format.getInteger("bits-per-sample") / 8 else 2
            val buffer = java.nio.ByteBuffer.allocateDirect(1 shl 18)
            while (isAlive()) {
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                measure(buffer, 0, size, width.coerceAtLeast(2), extractor.sampleTime)
                extractor.advance()
            }
            return
        }

        val decoder = android.media.MediaCodec.createDecoderByType(mime)
        codec = decoder
        decoder.configure(format, null, null, 0)
        decoder.start()
        val info = android.media.MediaCodec.BufferInfo()
        var inputDone = false
        var width = 2
        while (isAlive()) {
            if (!inputDone) {
                val input = decoder.dequeueInputBuffer(5_000)
                if (input >= 0) {
                    val size = extractor.readSampleData(decoder.getInputBuffer(input) ?: break, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(input, 0, 0, 0L, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        decoder.queueInputBuffer(input, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val output = decoder.dequeueOutputBuffer(info, 5_000)
            if (output == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val out = decoder.outputFormat
                if (out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    out.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
                ) width = 4
            } else if (output >= 0) {
                decoder.getOutputBuffer(output)?.let {
                    measure(it, info.offset, info.offset + info.size, width, info.presentationTimeUs)
                }
                decoder.releaseOutputBuffer(output, false)
                if ((info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
    } finally {
        runCatching { codec?.release() }
        extractor.release()
    }
}

@Composable
private fun IslandVisualizer(audio: GlobalAudioController, path: String) {
    val levels = remember(path, audio.durationMs) { FloatArray(audio.durationMs / 50 + 2) { -1f } }
    LaunchedEffect(levels) {
        withContext(Dispatchers.Default) {
            val job = coroutineContext
            if (audio.durationMs > 1) runCatching { readTrackLevels(path, levels) { job[kotlinx.coroutines.Job]?.isActive != false } }
        }
    }
    var frameNanos by remember { mutableStateOf(0L) }
    LaunchedEffect(audio.isPlaying) {
        while (audio.isPlaying) androidx.compose.runtime.withFrameNanos { frameNanos = it }
    }
    val anchor = remember(audio.positionMs) { audio.positionMs to System.nanoTime() }
    Canvas(Modifier.size(28.dp, 20.dp)) {
        val time = frameNanos / 1_000_000_000.0
        val elapsed = ((System.nanoTime() - anchor.second) / 1_000_000L).coerceIn(0L, 300L)
        val level = levels.getOrNull(((anchor.first + elapsed) / 50L).toInt()) ?: -1f
        val loud = if (level >= 0f) level else 0.6f
        val barWidth = size.width / 9f
        for (i in 0 until 5) {
            val wave = 0.55 + 0.45 * kotlin.math.sin(time * (7.0 + i * 1.7) + i * 1.9)
            val part = if (audio.isPlaying) (loud * wave).toFloat().coerceIn(0.12f, 1f) else 0.12f
            val h = maxOf(barWidth, size.height * part)
            drawRoundRect(
                color = Color(0xFFF2F4F7),
                topLeft = androidx.compose.ui.geometry.Offset(i * barWidth * 2f, (size.height - h) / 2f),
                size = androidx.compose.ui.geometry.Size(barWidth, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
            )
        }
    }
}

@Composable
private fun IslandButton(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0x1FFFFFFF))
            .border(0.8.dp, Color(0x55FFFFFF), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

@Composable
fun MusicIsland(audio: GlobalAudioController, onOpen: () -> Unit) {
    val context = LocalContext.current
    val track = audio.currentTrack ?: return
    var expanded by remember { mutableStateOf(false) }
    var cover by remember(track.path) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) {
        audio.loadPrefs(context)
        while (true) {
            audio.syncProgress()
            delay(250)
        }
    }
    LaunchedEffect(track.path) {
        cover = withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(track.path)
                    mmr.embeddedPicture?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                } finally {
                    mmr.release()
                }
            }.getOrNull()
        }
    }
    androidx.activity.compose.BackHandler(enabled = expanded) { expanded = false }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val view = androidx.compose.ui.platform.LocalView.current
    val statusBar = with(density) { WindowInsets.statusBars.getTop(this).toDp() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Положение камеры берётся из выреза экрана
        val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            view.rootWindowInsets?.displayCutout?.boundingRects?.firstOrNull { it.top < view.height / 10 }
        } else null
        val screenWidth = maxWidth
        val cameraX = if (cutout != null) with(density) { cutout.exactCenterX().toDp() } else screenWidth / 2
        val cameraWidth = if (cutout != null) with(density) { cutout.width().toDp() }.coerceIn(20.dp, 48.dp) else 28.dp

        val compactWidth = cameraWidth + 140.dp
        val compactHeight = 34.dp
        val compactTop = (statusBar / 2 - compactHeight / 2).coerceAtLeast(4.dp)
        val cardTop = (statusBar / 2 - 21.dp).coerceAtLeast(4.dp)
        val fullWidth = minOf(screenWidth - 16.dp, 400.dp)
        val fullHeight = 202.dp

        val motion = androidx.compose.animation.core.spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.8f, stiffness = 380f)
        val width by androidx.compose.animation.core.animateDpAsState(if (expanded) fullWidth else compactWidth, motion, label = "islandWidth")
        val height by androidx.compose.animation.core.animateDpAsState(if (expanded) fullHeight else compactHeight, motion, label = "islandHeight")
        val radius by androidx.compose.animation.core.animateDpAsState(if (expanded) 36.dp else 17.dp, motion, label = "islandRadius")
        val centerX by androidx.compose.animation.core.animateDpAsState(if (expanded) screenWidth / 2 else cameraX, motion, label = "islandX")
        val top by androidx.compose.animation.core.animateDpAsState(if (expanded) cardTop else compactTop, motion, label = "islandY")
        // Свёрнутый остров чисто чёрный, стекло проявляется только при раскрытии
        val glassAlpha by androidx.compose.animation.core.animateFloatAsState(if (expanded) 1f else 0f, label = "islandGlass")

        // Нажатие вне раскрытого острова сворачивает его
        if (expanded) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { expanded = false } })
        } else {
            // Строка состояния забирает касания, поэтому зона нажатия продлена ниже неё
            Box(
                Modifier
                    .offset(x = cameraX - compactWidth / 2, y = compactTop)
                    .size(compactWidth, (statusBar + 10.dp - compactTop).coerceAtLeast(compactHeight))
                    .pointerInput(Unit) { detectTapGestures { expanded = true } }
            )
        }

        val registry = remember { LiquidGlassRegistry() }
        val backdrop = remember { neonBackdrop(context) }
        val version = registry.version
        val shape = RoundedCornerShape(radius.coerceAtLeast(0.dp))

        // Контур стекла задаётся в координатах постоянного слоя и совпадает с островом в каждом кадре
        androidx.compose.runtime.SideEffect {
            with(density) {
                val left = (fullWidth - width).toPx() / 2f
                registry.update(
                    "music_island",
                    GlassShapeEntry(
                        rect = androidx.compose.ui.geometry.Rect(left, 0f, left + width.toPx(), height.toPx()),
                        kind = GlassKind.HERO,
                        cornerRadiusPx = radius.toPx()
                    )
                )
            }
        }

        Box(
            Modifier
                .offset(x = centerX - width / 2, y = top)
                .size(width, height)
                .clip(shape)
                .background(Color.Black)
        ) {
            // Стекло того же вида, что и на главном экране. Размер слоя постоянный, анимируется только обрезка
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = glassAlpha }
                    .wrapContentSize(Alignment.TopCenter, unbounded = true)
                    .size(fullWidth, fullHeight),
                factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
                update = { glass ->
                    @Suppress("UNUSED_VARIABLE")
                    val v = version
                    glass.registry = registry
                    glass.crispBackdrop = true
                    glass.setStaticBackdrop(backdrop)
                    glass.invalidate()
                }
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x59000000).copy(alpha = 0.35f * glassAlpha))
                    .border(1.dp, Color.White.copy(alpha = 0.4f * glassAlpha), shape)
                    .pointerInput(Unit) { detectTapGestures { expanded = true } }
            )

            AnimatedVisibility(visible = !expanded, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    Modifier.fillMaxWidth().height(compactHeight).padding(start = 7.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IslandCover(cover, 24.dp, RoundedCornerShape(6.dp))
                    Spacer(Modifier.weight(1f))
                    IslandVisualizer(audio, track.path)
                }
            }

            AnimatedVisibility(visible = expanded, enter = fadeIn(), exit = fadeOut()) {
                Column(
                    Modifier
                        .wrapContentSize(Alignment.TopCenter, unbounded = true)
                        .size(fullWidth, fullHeight)
                        .padding(start = 18.dp, end = 18.dp, top = 36.dp, bottom = 10.dp)
                ) {
                    Row(Modifier.fillMaxWidth().clickable { onOpen() }, verticalAlignment = Alignment.CenterVertically) {
                        IslandCover(cover, 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            track.name.substringBeforeLast('.').ifBlank { track.name },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LiquidGlassScrubber(
                        value = audio.positionMs.toFloat(),
                        valueRange = 0f..audio.durationMs.coerceAtLeast(1).toFloat(),
                        onValueChange = { audio.seekTo(it.toInt()) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(audio.positionMs), color = Color(0xCCFFFFFF), fontSize = 11.sp)
                        Text(formatTime(audio.durationMs), color = Color(0xCCFFFFFF), fontSize = 11.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IslandButton(Icons.Outlined.SkipPrevious, 40.dp) { audio.prev(); expanded = false }
                        IslandButton(if (audio.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, 48.dp) { audio.togglePlayPause() }
                        IslandButton(Icons.Outlined.SkipNext, 40.dp) { audio.next(); expanded = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandCover(cover: Bitmap?, side: androidx.compose.ui.unit.Dp, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    Box(
        Modifier.size(side).clip(shape).background(Color(0x330A84FF)),
        contentAlignment = Alignment.Center
    ) {
        if (cover != null) {
            Image(cover.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Outlined.AudioFile, null, tint = ENColors.BlueBright, modifier = Modifier.size(side * 0.55f))
        }
    }
}

// ---------- ВИДЕОПЛЕЕР (VLC-функционал в стиле OLED ENmanager) ----------

private enum class VideoAspectMode(val label: String) {
    FIT("По размеру"),
    FILL("Заполнить"),
    STRETCH("Растянуть"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    ORIGINAL("Оригинал 100%")
}

private enum class VideoQualityPreset(val label: String, val scale: Float, val contrastBoost: Float) {
    MAX("Максимально возможное", 1.0f, 1.0f),
    FHD("Full HD (1080p)", 1.0f, 1.05f),
    HD("HD (720p)", 0.90f, 1.02f),
    SD("SD (480p)", 0.78f, 0.98f),
    LD("LD (360p)", 0.66f, 0.95f),
    LOW("Очень низкое (240p)", 0.54f, 0.92f)
}

private enum class RefreshRateMode(val label: String, val targetHz: Float?) {
    AUTO("Авто", null),
    HZ_24("24 Гц", 24f),
    HZ_60("60 Гц", 60f),
    HZ_120("120 Гц", 120f)
}

private data class VideoTrackItem(
    val index: Int,
    val label: String,
    val language: String
)

private data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

private data class MediaDetailedMeta(
    val videoCodec: String = "",
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoFps: Float = 0f,
    val videoBitrateKbps: Int = 0,
    val isDolbyVision: Boolean = false,
    val audioCodec: String = "",
    val audioChannels: Int = 0,
    val audioSampleRate: Int = 0,
    val audioBitrateKbps: Int = 0,
    val audioBitDepth: Int = 0,
    val isDolbyAudio: Boolean = false
)

// Настоящий AGSL pixel-шейдер резкости (5-tap Contrast-Adaptive Sharpening, без "ИИ")
private const val AGSL_SHARPEN_SHADER = """
uniform shader content;
uniform float amount;
uniform float saturation;
uniform float contrast;

half4 main(float2 coord) {
    half4 c = content.eval(coord);
    half3 center = c.rgb;
    if (amount > 0.01) {
        half3 n = content.eval(coord + float2(0.0, -1.0)).rgb;
        half3 s = content.eval(coord + float2(0.0,  1.0)).rgb;
        half3 w = content.eval(coord + float2(-1.0, 0.0)).rgb;
        half3 e = content.eval(coord + float2( 1.0, 0.0)).rgb;
        half3 blur = (n + s + w + e) * 0.25;
        half3 detail = center - blur;
        // Ограничение ореолов (halo suppression) как в CAS
        half3 minC = min(center, min(min(n, s), min(w, e)));
        half3 maxC = max(center, max(max(n, s), max(w, e)));
        center = clamp(center + detail * (amount * 1.35), minC - 0.04, maxC + 0.04);
    }
    // Контраст
    center = (center - 0.5) * contrast + 0.5;
    // Насыщенность
    float luma = dot(center, half3(0.2126, 0.7152, 0.0722));
    center = mix(half3(luma), center, saturation);
    return half4(clamp(center, 0.0, 1.0), c.a);
}
"""

private fun readableVideoCodec(mime: String): String = when {
    mime.contains("dolby-vision", true) -> "Dolby Vision"
    mime.contains("hevc", true) || mime.contains("h265", true) -> "MPEG-H Part2 / HEVC (H.265)"
    mime.contains("avc", true) || mime.contains("h264", true) -> "AVC (H.264)"
    mime.contains("av01", true) -> "AV1"
    mime.contains("vp9", true) -> "VP9"
    mime.contains("vp8", true) -> "VP8"
    mime.contains("mp4v", true) -> "MPEG-4"
    else -> mime.substringAfter("/").uppercase()
}

private fun readableAudioCodec(mime: String): String = when {
    mime.contains("eac3-joc", true) -> "Dolby Digital+ (Atmos)"
    mime.contains("eac3", true) -> "Dolby Digital+ (E-AC3)"
    mime.contains("ac3", true) -> "Dolby Digital (AC3)"
    mime.contains("mp4a", true) -> "MPEG AAC Audio"
    mime.contains("opus", true) -> "Opus"
    mime.contains("flac", true) -> "FLAC Lossless"
    mime.contains("raw", true) -> "PCM WAV"
    mime.contains("vorbis", true) -> "Vorbis"
    mime.contains("mpeg", true) -> "MP3"
    else -> mime.substringAfter("/").uppercase()
}

private fun formatChannels(count: Int): String = when (count) {
    1 -> "1 (Моно)"
    2 -> "2 (Стерео)"
    4 -> "4 (Quad)"
    6 -> "6 (5.1)"
    8 -> "8 (7.1)"
    else -> "$count"
}

private fun extractMediaMeta(path: String): MediaDetailedMeta {
    var vCodec = ""
    var vW = 0
    var vH = 0
    var vFps = 0f
    var vBit = 0
    var dv = false
    var aCodec = ""
    var aCh = 0
    var aSr = 0
    var aBit = 0
    var aDepth = 0
    var dolbyAudio = false

    // Точное чтение разрядности (16 / 24 / 32 бит) из заголовков FLAC и WAV
    runCatching {
        val ext = path.substringAfterLast('.', "").lowercase()
        FileInputStream(path).use { fis ->
            val hdr = ByteArray(48)
            val read = fis.read(hdr)
            if (read >= 26 && ext == "flac" &&
                hdr[0] == 'f'.code.toByte() && hdr[1] == 'L'.code.toByte() &&
                hdr[2] == 'a'.code.toByte() && hdr[3] == 'C'.code.toByte()
            ) {
                // STREAMINFO starts at byte 8 (4 bytes magic + 4 bytes block header)
                val b12 = hdr[8 + 12].toInt() and 0xFF
                val b13 = hdr[8 + 13].toInt() and 0xFF
                val bps = ((b12 and 0x01) shl 4) or ((b13 shr 4) and 0x0F)
                if (bps in 7..31) aDepth = bps + 1
            } else if (read >= 36 && ext == "wav" &&
                hdr[0] == 'R'.code.toByte() && hdr[1] == 'I'.code.toByte() &&
                hdr[2] == 'F'.code.toByte() && hdr[3] == 'F'.code.toByte()
            ) {
                // BitsPerSample uint16 LE at offset 34
                val bps = (hdr[34].toInt() and 0xFF) or ((hdr[35].toInt() and 0xFF) shl 8)
                if (bps in 8..32) aDepth = bps
            }
        }
    }

    val extractor = MediaExtractor()
    runCatching {
        extractor.setDataSource(path)
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/") && vCodec.isEmpty()) {
                if (mime.equals(MediaFormat.MIMETYPE_VIDEO_DOLBY_VISION, true)) dv = true
                vCodec = readableVideoCodec(mime)
                if (fmt.containsKey(MediaFormat.KEY_WIDTH)) vW = fmt.getInteger(MediaFormat.KEY_WIDTH)
                if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) vH = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                if (fmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                    vFps = runCatching { fmt.getFloat(MediaFormat.KEY_FRAME_RATE) }
                        .getOrElse { fmt.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                }
                if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) vBit = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
            } else if (mime.startsWith("audio/") && aCodec.isEmpty()) {
                aCodec = readableAudioCodec(mime)
                if (mime.contains("ac3", true) || mime.contains("eac3", true)) dolbyAudio = true
                if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) aCh = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) aSr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) aBit = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                if (aDepth == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    aDepth = when (fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                        android.media.AudioFormat.ENCODING_PCM_16BIT -> 16
                        android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                        android.media.AudioFormat.ENCODING_PCM_32BIT,
                        android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
                        else -> 0
                    }
                }
            }
        }
    }
    runCatching { extractor.release() }

    if (vFps <= 0f || vBit <= 0) {
        val mmr = MediaMetadataRetriever()
        runCatching {
            mmr.setDataSource(path)
            if (vFps <= 0f) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                    ?.toFloatOrNull()?.let { vFps = it }
            }
            if (vBit <= 0) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()?.let { vBit = it / 1000 }
            }
        }
        runCatching { mmr.release() }
    }

    return MediaDetailedMeta(
        videoCodec = vCodec,
        videoWidth = vW,
        videoHeight = vH,
        videoFps = vFps,
        videoBitrateKbps = vBit,
        isDolbyVision = dv,
        audioCodec = aCodec,
        audioChannels = aCh,
        audioSampleRate = aSr,
        audioBitrateKbps = aBit,
        audioBitDepth = aDepth,
        isDolbyAudio = dolbyAudio
    )
}

private fun parseSrtOrVttTime(raw: String): Long {
    val clean = raw.trim().replace(',', '.')
    val parts = clean.split(':')
    if (parts.size < 2) return 0L
    val hours = if (parts.size == 3) parts[0].toLongOrNull() ?: 0L else 0L
    val minutes = if (parts.size == 3) parts[1].toLongOrNull() ?: 0L else parts[0].toLongOrNull() ?: 0L
    val secParts = parts.last().split('.')
    val seconds = secParts[0].toLongOrNull() ?: 0L
    val millisRaw = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3) ?: "0"
    val millis = millisRaw.toLongOrNull() ?: 0L
    return (hours * 3600L + minutes * 60L + seconds) * 1000L + millis
}

private fun loadSidecarSubtitles(videoPath: String): Pair<String?, List<SubtitleCue>> {
    val videoFile = File(videoPath)
    val dir = videoFile.parentFile ?: return null to emptyList()
    val base = videoFile.nameWithoutExtension
    val candidates = listOf("srt", "vtt").map { File(dir, "$base.$it") }
    val subFile = candidates.firstOrNull { it.exists() && it.isFile } ?: return null to emptyList()
    val cues = runCatching {
        val text = subFile.readText(Charsets.UTF_8)
        val blocks = text.replace("\r\n", "\n").split(Regex("\n\n+"))
        blocks.mapNotNull { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val timeLineIdx = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIdx == -1) return@mapNotNull null
            val arrowParts = lines[timeLineIdx].split("-->")
            if (arrowParts.size != 2) return@mapNotNull null
            val start = parseSrtOrVttTime(arrowParts[0])
            val end = parseSrtOrVttTime(arrowParts[1].substringBefore(" "))
            val body = lines.drop(timeLineIdx + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (body.isEmpty() || end <= start) null else SubtitleCue(start, end, body)
        }
    }.getOrDefault(emptyList())
    return subFile.name to cues
}

private fun applyRefreshRate(activity: Activity?, mode: RefreshRateMode) {
    val win = activity?.window ?: return
    val lp = win.attributes
    val targetHz = mode.targetHz
    if (targetHz == null) {
        lp.preferredDisplayModeId = 0
        lp.preferredRefreshRate = 0f
        win.attributes = lp
        return
    }
    val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        activity.display
    } else {
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay
    }
    val current = display?.mode
    val matchedMode = display?.supportedModes
        ?.filter { it.physicalWidth == current?.physicalWidth && it.physicalHeight == current?.physicalHeight }
        ?.minByOrNull { abs(it.refreshRate - targetHz) }
    if (matchedMode != null && abs(matchedMode.refreshRate - targetHz) <= 6f) {
        lp.preferredRefreshRate = matchedMode.refreshRate
        lp.preferredDisplayModeId = matchedMode.modeId
    } else {
        lp.preferredDisplayModeId = 0
        lp.preferredRefreshRate = targetHz
    }
    win.attributes = lp
}

private const val PIP_ACTION = "com.enmanager.app.PIP_CONTROL"

@androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
private fun pipParams(context: Context, width: Int, height: Int, playing: Boolean): PictureInPictureParams {
    fun action(command: Int, icon: Int, title: String) = android.app.RemoteAction(
        android.graphics.drawable.Icon.createWithResource(context, icon),
        title,
        title,
        android.app.PendingIntent.getBroadcast(
            context,
            command,
            android.content.Intent(PIP_ACTION).setPackage(context.packageName).putExtra("command", command),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
    )
    // Собственные пропорции видео в пределах, разрешённых Android
    val ratio = (width.toFloat() / height.coerceAtLeast(1)).coerceIn(0.42f, 2.38f)
    return PictureInPictureParams.Builder()
        .setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        .setActions(
            listOf(
                action(1, android.R.drawable.ic_media_previous, "Предыдущее"),
                action(2, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, "Play"),
                action(3, android.R.drawable.ic_media_next, "Следующее")
            )
        )
        .build()
}

@Composable
fun VideoPlayerScreen(
    entry: FileEntry,
    repo: StorageRepository,
    playlist: List<FileEntry> = emptyList(),
    onOpenVideo: (FileEntry) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val density = LocalDensity.current

    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var effectFrameRef by remember { mutableStateOf<VideoEffectFrame?>(null) }
    var loudnessRef by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    var isPlaying by remember(entry.path) { mutableStateOf(false) }
    var isPrepared by remember(entry.path) { mutableStateOf(false) }
    var isCompleted by remember(entry.path) { mutableStateOf(false) }
    var positionMs by remember(entry.path) { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    var videoWidth by remember { mutableIntStateOf(16) }
    var videoHeight by remember { mutableIntStateOf(9) }
    var detailedMeta by remember(entry.path) { mutableStateOf(MediaDetailedMeta()) }

    // UI overlay state
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showInfoOverlay by remember { mutableStateOf(false) }
    var controlsTick by remember { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusBannerTick by remember { mutableIntStateOf(0) }

    fun showBanner(msg: String) {
        statusBanner = msg
        statusBannerTick++
    }

    // Picture / HDR+ / Pixel Sharpening (AGSL CAS) — сохраняются в SharedPreferences!
    var brightness by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "video_brightness", 0.70f)) }
    var saturation by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "video_saturation", 1.0f)) }
    var contrast by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "video_contrast", 1.0f)) }
    var sharpness by remember { mutableFloatStateOf(MediaPrefs.loadFloat(context, "video_sharpness", 0.0f)) }
    var hdBoost by remember { mutableStateOf(MediaPrefs.loadBool(context, "video_hd_boost", false)) }
    var hdrPlus by remember { mutableStateOf(MediaPrefs.loadBool(context, "video_hdr_plus", false)) }
    var dolbyVisionEnabled by remember { mutableStateOf(false) }
    var clearScreen by remember { mutableStateOf(MediaPrefs.loadBool(context, "video_clear_screen", false)) }
    var qualityPreset by remember { mutableStateOf(VideoQualityPreset.MAX) }

    // Playback / Screen
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var refreshMode by remember { mutableStateOf(RefreshRateMode.AUTO) }
    var isLandscape by remember { mutableStateOf(keepVideoLandscape) }
    LaunchedEffect(Unit) {
        keepVideoLandscape = false
        if (isLandscape) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    val videoIndex = playlist.indexOfFirst { it.path == entry.path }
    fun openSibling(step: Int) {
        val next = playlist.getOrNull(videoIndex + step) ?: return
        if (videoIndex < 0) return
        keepVideoLandscape = isLandscape
        onOpenVideo(next)
    }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    // Audio Engine & Dolby Lock (сохраняются в SharedPreferences!)
    var audioTracks by remember { mutableStateOf<List<VideoTrackItem>>(emptyList()) }
    var selectedAudioTrackIdx by remember { mutableIntStateOf(-1) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var gestureType by remember { mutableStateOf<String?>(null) }
    var gestureValue by remember { mutableFloatStateOf(0f) }
    var gestureTick by remember { mutableIntStateOf(0) }
    var showAudioTrackDialog by remember { mutableStateOf(false) }
    var audioSessionId by remember { mutableIntStateOf(0) }
    var volumeControlEnabled by remember { mutableStateOf(MediaPrefs.loadBool(context, "volume_control_enabled", false)) }
    var videoBoostPercent by remember { mutableFloatStateOf(getSystemVolumeFraction(context)) } // 0.0f..2.0f (0%..200%)

    BindHardwareKeysToMusic()
    DisposableEffect(Unit) {
        SyncRemoteVolumeSession.setOwner(context, "video", true)
        onDispose { SyncRemoteVolumeSession.setOwner(context, "video", false) }
    }
    LaunchedEffect(volumeControlEnabled) {
        SyncRemoteVolumeSession.refresh(context)
    }

    var bitDepth by remember { mutableStateOf(MediaPrefs.loadBitDepth(context)) }
    var resumeMs by remember(entry.path) { mutableIntStateOf(-1) }
    var resumePlaying by remember(entry.path) { mutableStateOf(true) }
    var videoRateHz by remember { mutableIntStateOf(MediaPrefs.loadInt(context, "output_sample_rate_v2", 0)) }
    val audioBridge = remember { VideoAudioBridge() }
    DisposableEffect(audioBridge) {
        onDispose { audioBridge.release() }
    }

    fun applyVideoBoostToPlayer(boostFactor: Float) {
        val factor = if (boostFactor.isFinite()) boostFactor.coerceIn(1f, 2f) else 1f
        if (audioSessionId > 0) {
            runCatching {
                if (loudnessRef == null) {
                    loudnessRef = LoudnessEnhancer(audioSessionId)
                }
                // 100% = 0 mB, 200% = +600 mB (чистое усиление без хрипа)
                val gainMb = ((factor - 1f) * 600f).roundToInt().coerceIn(0, 600)
                loudnessRef?.setTargetGain(gainMb)
                loudnessRef?.enabled = gainMb > 0
            }
        }
    }

    // Subtitles
    var sidecarSubName by remember(entry.path) { mutableStateOf<String?>(null) }
    var sidecarCues by remember(entry.path) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var embeddedSubTracks by remember { mutableStateOf<List<VideoTrackItem>>(emptyList()) }
    var subtitlesEnabled by remember { mutableStateOf(false) }
    var selectedEmbeddedSubIdx by remember { mutableIntStateOf(-1) }

    // Extract detailed metadata & subtitles
    LaunchedEffect(entry.path) {
        val meta = withContext(Dispatchers.IO) { extractMediaMeta(entry.path) }
        detailedMeta = meta
        if (meta.isDolbyVision) dolbyVisionEnabled = true
        val (name, cues) = withContext(Dispatchers.IO) { loadSidecarSubtitles(entry.path) }
        sidecarSubName = name
        sidecarCues = cues
        if (cues.isNotEmpty()) subtitlesEnabled = true
    }

    // Immersive fullscreen mode
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = -1f
                lp.preferredDisplayModeId = 0
                lp.preferredRefreshRate = 0f
                win.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            runCatching { loudnessRef?.release() }
            loudnessRef = null
            runCatching {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            }
            mediaPlayerRef = null
        }
    }

    // FIXED: Brightness slider ALWAYS works even with HDR+ enabled!
    LaunchedEffect(brightness) {
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = brightness.coerceIn(0.05f, 1.0f)
            win.attributes = lp
        }
    }

    // Apply refresh rate (24 / 60 / 120 Hz / Auto)
    LaunchedEffect(refreshMode) {
        applyRefreshRate(activity, refreshMode)
    }

    // Сохраняем параметры картинки видео
    LaunchedEffect(brightness) { MediaPrefs.saveFloat(context, "video_brightness", brightness) }
    LaunchedEffect(saturation) { MediaPrefs.saveFloat(context, "video_saturation", saturation) }
    LaunchedEffect(contrast) { MediaPrefs.saveFloat(context, "video_contrast", contrast) }
    LaunchedEffect(sharpness) { MediaPrefs.saveFloat(context, "video_sharpness", sharpness) }
    LaunchedEffect(hdBoost) { MediaPrefs.saveBool(context, "video_hd_boost", hdBoost) }
    LaunchedEffect(hdrPlus) { MediaPrefs.saveBool(context, "video_hdr_plus", hdrPlus) }
    LaunchedEffect(clearScreen) { MediaPrefs.saveBool(context, "video_clear_screen", clearScreen) }

    val clearScreenAvailable = remember(entry.path, isPrepared, videoWidth, videoHeight, detailedMeta, durationMs) {
        isPrepared && ClearScreenRule.isAvailable(
            width = videoWidth,
            height = videoHeight,
            bitrateKbps = ClearScreenRule.resolveBitrateKbps(entry.path, detailedMeta.videoBitrateKbps, durationMs),
            fps = detailedMeta.videoFps,
            codec = detailedMeta.videoCodec
        )
    }

    LaunchedEffect(volumeControlEnabled, videoBoostPercent, audioSessionId) {
        val boost = videoBoostPercent.coerceIn(1f, 2f)
        applyVideoBoostToPlayer(boost)
    }

    LaunchedEffect(gestureTick) {
        if (gestureType != null) {
            delay(950)
            gestureType = null
        }
    }

    // Apply playback speed
    LaunchedEffect(playbackSpeed, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (isPrepared && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams ?: PlaybackParams()
                params.speed = playbackSpeed
                mp.playbackParams = params
                if (!isPlaying) mp.pause()
            }
        }
    }

    // HDR+ / Sharpness / Clear Screen on the video container
    LaunchedEffect(
        sharpness, saturation, contrast, hdBoost, hdrPlus, dolbyVisionEnabled, qualityPreset,
        clearScreen, clearScreenAvailable, videoWidth, videoHeight, isPrepared, effectFrameRef
    ) {
        val frame = effectFrameRef ?: return@LaunchedEffect
        frame.update(
            VideoEnhanceParams(
                hdBoost = hdBoost,
                hdrPlus = hdrPlus,
                sharpness = sharpness,
                clearScreen = clearScreen && clearScreenAvailable,
                saturation = saturation * (if (dolbyVisionEnabled) 1.08f else 1.0f),
                contrast = contrast * qualityPreset.contrastBoost * (if (dolbyVisionEnabled) 1.06f else 1.0f)
            ),
            if (isPrepared) videoWidth else 0,
            if (isPrepared) videoHeight else 0
        )
        if (frame.status.startsWith("Ошибка")) showBanner(frame.status)
    }

    // Progress sync loop
    LaunchedEffect(isPrepared) {
        while (true) {
            mediaPlayerRef?.let { mp ->
                runCatching {
                    isPlaying = mp.isPlaying
                    positionMs = mp.currentPosition.coerceAtLeast(0)
                    val d = mp.duration
                    if (d > 0) durationMs = d
                }
            }
            SyncRemoteVolumeSession.sync()
            val sysFrac = getSystemVolumeFraction(context)
            if (gestureType != "volume") {
                if (videoBoostPercent <= 1.0f || sysFrac < 0.99f) {
                    videoBoostPercent = sysFrac
                }
            }
            delay(250)
        }
    }

    LaunchedEffect(isPrepared, entry.path) {
        if (!isPrepared) {
            audioBridge.pause()
            return@LaunchedEffect
        }
        while (true) {
            mediaPlayerRef?.let { mp ->
                runCatching {
                    audioBridge.tick(
                        player = mp,
                        path = entry.path,
                        bitDepth = bitDepth,
                        sampleRateHz = videoRateHz,
                        trackOrdinal = audioTracks.indexOfFirst { it.index == selectedAudioTrackIdx }.coerceAtLeast(0),
                        speed = playbackSpeed,
                        boost = if (volumeControlEnabled) videoBoostPercent else 1f
                    )
                }
            }
            delay(100)
        }
    }

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(showControls, controlsTick, isPlaying, showSettingsSheet, showQualityDialog, showInfoOverlay) {
        if (showControls && isPlaying && !showSettingsSheet && !showQualityDialog && !showInfoOverlay) {
            delay(4000)
            showControls = false
        }
    }

    // Auto-hide OLED pill banner (no grey Android Toast!)
    LaunchedEffect(statusBannerTick) {
        if (statusBanner != null) {
            delay(2200)
            statusBanner = null
        }
    }

    val currentSubtitleText = remember(positionMs, subtitlesEnabled, sidecarCues) {
        if (!subtitlesEnabled || sidecarCues.isEmpty()) ""
        else {
            val pos = positionMs.toLong()
            sidecarCues.firstOrNull { pos in it.startMs..it.endMs }?.text ?: ""
        }
    }

    // При изменении размера окна (PiP / дуо) экран перерисовывается
    androidx.compose.ui.platform.LocalConfiguration.current
    val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        activity?.isInPictureInPictureMode == true
    } else false
    val inSplit = !inPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
        activity?.isInMultiWindowMode == true

    fun togglePlay() {
        val mp = mediaPlayerRef ?: return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                isPlaying = false
            } else {
                if (isCompleted) {
                    isCompleted = false
                    mp.seekTo(0)
                    positionMs = 0
                }
                mp.start()
                isPlaying = true
            }
            controlsTick++
        }
    }

    // Одновременно только один звук: при воспроизведении видео музыка и другие плееры останавливаются
    val videoFocusListener = remember {
        AudioManager.OnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                runCatching { mediaPlayerRef?.pause() }
                isPlaying = false
                audioBridge.pause()
            }
        }
    }
    val videoFocusRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(buildAudioAttributes(isMovie = true, lockDolby = false))
                .setOnAudioFocusChangeListener(videoFocusListener, android.os.Handler(android.os.Looper.getMainLooper()))
                .build()
        } else null
    }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val music = PlaybackService.audio
        if (music.isPlaying) music.togglePlayPause()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            videoFocusRequest?.let { audioManager?.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(videoFocusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                videoFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(videoFocusListener)
            }
        }
    }

    // Кнопки окна PiP: предыдущее, play/пауза, следующее
    val onPipCommand by androidx.compose.runtime.rememberUpdatedState<(Int) -> Unit> { command ->
        when (command) {
            1 -> openSibling(-1)
            2 -> togglePlay()
            3 -> openSibling(1)
        }
    }
    DisposableEffect(Unit) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: android.content.Intent?) {
                onPipCommand(intent?.getIntExtra("command", 0) ?: 0)
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, android.content.IntentFilter(PIP_ACTION),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(isPlaying, videoWidth, videoHeight) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            runCatching { activity.setPictureInPictureParams(pipParams(activity, videoWidth, videoHeight, isPlaying)) }
        }
    }
    // Если окно PiP закрыто через ✕, видео останавливается
    DisposableEffect(activity) {
        val host = activity as? androidx.activity.ComponentActivity
        val listener = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { info ->
            if (!info.isInPictureInPictureMode &&
                host?.lifecycle?.currentState == androidx.lifecycle.Lifecycle.State.CREATED
            ) {
                runCatching { mediaPlayerRef?.pause() }
                isPlaying = false
                audioBridge.pause()
            }
        }
        host?.addOnPictureInPictureModeChangedListener(listener)
        onDispose { host?.removeOnPictureInPictureModeChangedListener(listener) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked, audioManager) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        if (isLocked) return@detectVerticalDragGestures
                        val halfW = size.width / 2f
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val delta = -dragAmount / (h * 0.65f)
                        change.consume()
                        if (change.position.x >= halfW) {
                            // Свайп СПРАВА -> яркость (индикатор СЛЕВА)
                            brightness = (brightness + delta).coerceIn(0.05f, 1.0f)
                            gestureType = "brightness"
                            gestureValue = brightness
                            gestureTick++
                        } else {
                            // Свайп СЛЕВА -> громкость 0%–200% (индикатор СПРАВА, как в VLC)
                            val am = audioManager
                            if (am != null) {
                                val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val curFloat = if (gestureType == "volume") gestureValue else {
                                    val sys = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxV.toFloat()
                                    if (sys >= 0.99f && videoBoostPercent > 1f) videoBoostPercent else sys
                                }
                                val rawNext = curFloat + delta * 1.6f
                                if (!rawNext.isFinite()) return@detectVerticalDragGestures
                                val nextFloat = rawNext.coerceIn(0f, 2f)
                                val sysFrac = nextFloat.coerceIn(0f, 1f)
                                val target = (sysFrac * maxV).roundToInt().coerceIn(0, maxV)
                                runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                                SyncRemoteVolumeSession.sync()
                                videoBoostPercent = nextFloat
                                applyVideoBoostToPlayer(nextFloat.coerceAtLeast(1f))
                                gestureType = "volume"
                                gestureValue = nextFloat
                                gestureTick++
                            }
                        }
                    }
                )
            }
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = {
                        showControls = !showControls
                        controlsTick++
                    },
                    onDoubleTap = {
                        if (isLocked) return@detectTapGestures
                        val mp = mediaPlayerRef ?: return@detectTapGestures
                        runCatching {
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                if (isCompleted) {
                                    isCompleted = false
                                    mp.seekTo(0)
                                    positionMs = 0
                                    mp.start()
                                } else {
                                    mp.start()
                                }
                                isPlaying = true
                            }
                            showControls = true
                            controlsTick++
                        }
                    }
                )
            }
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val vw = videoWidth.toFloat().coerceAtLeast(1f)
        val vh = videoHeight.toFloat().coerceAtLeast(1f)
        val vAspect = vw / vh
        val cAspect = containerW / containerH
        val smallWindow = inPip || inSplit
        val qScale = if (smallWindow) 1f else qualityPreset.scale

        val (targetWpx, targetHpx) = when (if (smallWindow) VideoAspectMode.FIT else aspectMode) {
            VideoAspectMode.FIT -> {
                if (vAspect > cAspect) containerW to (containerW / vAspect)
                else (containerH * vAspect) to containerH
            }
            VideoAspectMode.FILL -> {
                if (vAspect > cAspect) (containerH * vAspect) to containerH
                else containerW to (containerW / vAspect)
            }
            VideoAspectMode.STRETCH -> containerW to containerH
            VideoAspectMode.RATIO_16_9 -> {
                val r = 16f / 9f
                if (r > cAspect) containerW to (containerW / r)
                else (containerH * r) to containerH
            }
            VideoAspectMode.RATIO_4_3 -> {
                val r = 4f / 3f
                if (r > cAspect) containerW to (containerW / r)
                else (containerH * r) to containerH
            }
            VideoAspectMode.ORIGINAL -> vw to vh
        }

        val targetWdp = with(density) { (targetWpx * qScale).toDp() }
        val targetHdp = with(density) { (targetHpx * qScale).toDp() }
        val glassRegistry = remember { LiquidGlassRegistry() }
        val densityPx = density.density
        val hudGlassVisible = !inPip && (showControls || statusBanner != null || gestureType != null)

        // TextureView supports real GPU AGSL RuntimeShader pixel sharpening & exact scaling!
        key(entry.path) {
        AndroidView(
            modifier = Modifier
                .width(targetWdp)
                .height(targetHdp)
                .align(Alignment.Center),
            factory = { ctx ->
                val textureView = TextureView(ctx).apply {
                    var ownedPlayer: MediaPlayer? = null
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            val surface = Surface(st)
                            runCatching {
                                mediaPlayerRef?.release()
                                val mp = MediaPlayer().apply {
                                    setAudioAttributes(buildAudioAttributes(isMovie = true, lockDolby = bitDepth.locksDolby))
                                    setSurface(surface)
                                    setDataSource(entry.path)
                                    setVolume(0f, 0f)
                                    setOnPreparedListener { ready ->
                                        isPrepared = true
                                        videoWidth = ready.videoWidth.coerceAtLeast(1)
                                        videoHeight = ready.videoHeight.coerceAtLeast(1)
                                        durationMs = ready.duration.coerceAtLeast(1)
                                        audioSessionId = ready.audioSessionId

                                        runCatching {
                                            val tracks = ready.trackInfo ?: emptyArray()
                                            val aList = mutableListOf<VideoTrackItem>()
                                            val sList = mutableListOf<VideoTrackItem>()
                                            tracks.forEachIndexed { idx, info ->
                                                val lang = info.language?.takeIf { it.isNotBlank() && it != "und" } ?: "неизв."
                                                when (info.trackType) {
                                                    MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO -> {
                                                        aList.add(VideoTrackItem(idx, "Аудиодорожка ${aList.size + 1} ($lang)", lang))
                                                    }
                                                    MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT,
                                                    MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_SUBTITLE -> {
                                                        sList.add(VideoTrackItem(idx, "Субтитры ${sList.size + 1} ($lang)", lang))
                                                    }
                                                }
                                            }
                                            audioTracks = aList
                                            embeddedSubTracks = sList
                                            if (aList.isNotEmpty() && selectedAudioTrackIdx == -1) {
                                                selectedAudioTrackIdx = aList.first().index
                                            }
                                        }
                                        val restoreMs = resumeMs
                                        val shouldPlay = restoreMs < 0 || resumePlaying
                                        if (restoreMs >= 0) {
                                            runCatching {
                                                if (selectedAudioTrackIdx >= 0 && selectedAudioTrackIdx != audioTracks.firstOrNull()?.index) {
                                                    ready.selectTrack(selectedAudioTrackIdx)
                                                }
                                            }
                                            runCatching {
                                                if (subtitlesEnabled && selectedEmbeddedSubIdx >= 0) {
                                                    ready.selectTrack(selectedEmbeddedSubIdx)
                                                }
                                            }
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                ready.seekTo(restoreMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                                            } else {
                                                ready.seekTo(restoreMs)
                                            }
                                            resumeMs = -1
                                        }
                                        if (shouldPlay) ready.start()
                                        isPlaying = shouldPlay
                                    }
                                    setOnCompletionListener {
                                        isPlaying = false
                                        isCompleted = true
                                        showControls = true
                                    }
                                    prepareAsync()
                                }
                                mediaPlayerRef = mp
                                ownedPlayer = mp
                            }.onFailure {
                                showBanner("Не удалось открыть видео")
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            runCatching { ownedPlayer?.release() }
                            if (mediaPlayerRef === ownedPlayer) mediaPlayerRef = null
                            ownedPlayer = null
                            return true
                        }
                    }
                }
                VideoEffectFrame(ctx).also { frame ->
                    frame.addView(textureView)
                    effectFrameRef = frame
                }
            },
            update = { frame -> effectFrameRef = frame }
        )
        }

        // Real-time GPU AGSL SDF Snell's Law Liquid Glass layer (Optical Clear: Refract=18, RGB=24, Blur=6)
        LiquidGlassBackdropHost(
            registry = glassRegistry,
            textureViewProvider = { effectFrameRef?.getChildAt(0) as? TextureView },
            isPlaying = isPlaying,
            controlsVisible = hudGlassVisible,
            refreshTrigger = Triple(positionMs / 250, aspectMode, isLandscape),
            modifier = Modifier.fillMaxSize()
        )

        // Subtitle overlay
        if (currentSubtitleText.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = if (showControls && !inPip && !isLocked) 124.dp else 28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB8000000))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = currentSubtitleText,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            }
        }

        val gestureBarH = if (containerH / densityPx < 480f) 76f else 112f

        // VLC-индикатор яркости (СЛЕВА при свайпе справа)
        AnimatedVisibility(
            visible = gestureType == "brightness" && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp)
                .offset(y = (-24).dp)
        ) {
            Column(
                modifier = Modifier
                    .liquidGlass(glassRegistry, "gesture_brightness", densityPx, GlassKind.CARD, 18.dp)
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.BrightnessHigh, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(gestureBarH.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((gestureBarH * gestureValue.coerceIn(0f, 1f)).dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xE6FFFFFF))
                    )
                }
                Text("${(gestureValue * 100).roundToInt()}%", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // VLC-индикатор громкости (СПРАВА при свайпе слева)
        AnimatedVisibility(
            visible = gestureType == "volume" && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 18.dp)
                .offset(y = (-24).dp)
        ) {
            Column(
                modifier = Modifier
                    .liquidGlass(glassRegistry, "gesture_volume", densityPx, GlassKind.CARD, 18.dp)
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isBoost = gestureValue > 1.01f
                val barColor = if (isBoost) Color(0xFFF59E0B) else Color(0xE6FFFFFF)
                Icon(Icons.Outlined.VolumeUp, null, tint = barColor, modifier = Modifier.size(17.dp))
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(gestureBarH.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((gestureBarH * (gestureValue / 2f).coerceIn(0f, 1f)).dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor)
                    )
                }
                Text("${(gestureValue * 100).roundToInt()}%", color = if (isBoost) Color(0xFFFCD34D) else Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Floating Liquid Glass Status Pill
        AnimatedVisibility(
            visible = statusBanner != null && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp)
        ) {
            Box(
                modifier = Modifier
                    .liquidGlass(glassRegistry, "status_toast", densityPx, GlassKind.PILL)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    statusBanner ?: "",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = Shadow(Color(0xB3000000), Offset(0f, 1.5f), 4f))
                )
            }
        }

        // Screen Lock button (floating Liquid Glass pill when locked)
        AnimatedVisibility(
            visible = isLocked && showControls && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 18.dp, top = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .liquidGlass(glassRegistry, "unlock_pill", densityPx, GlassKind.PILL)
                    .clip(RoundedCornerShape(999.dp))
                    .glassClickable {
                        isLocked = false
                        showControls = true
                        controlsTick++
                        showBanner("Экран разблокирован")
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Outlined.LockOpen, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(
                    "Разблокировать",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = Shadow(Color(0xB3000000), Offset(0f, 1.5f), 4f))
                )
            }
        }

        // Title is shown only when the video is first opened
        var showTitlePill by remember(entry.path) { mutableStateOf(true) }
        LaunchedEffect(showControls) {
            if (!showControls) showTitlePill = false
        }
        LaunchedEffect(entry.path) {
            delay(4000)
            showTitlePill = false
        }

        // Режим дуо: только нужные крупные стеклянные кнопки
        AnimatedVisibility(
            visible = showControls && inSplit && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(64.dp)
                            .liquidGlass(glassRegistry, "split_prev", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable { openSibling(-1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White.copy(alpha = if (videoIndex > 0) 1f else 0.35f), modifier = Modifier.size(32.dp))
                    }
                    Box(
                        Modifier.size(80.dp)
                            .liquidGlass(glassRegistry, "split_play", densityPx, GlassKind.HERO)
                            .clip(CircleShape)
                            .glassClickable { togglePlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        OpticalPlayPauseIcon(isPlaying = isPlaying, modifier = Modifier.size(36.dp))
                    }
                    Box(
                        Modifier.size(64.dp)
                            .liquidGlass(glassRegistry, "split_next", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable { openSibling(1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.SkipNext, null, tint = Color.White.copy(alpha = if (videoIndex >= 0 && videoIndex < playlist.lastIndex) 1f else 0.35f), modifier = Modifier.size(32.dp))
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(formatTime(positionMs), color = Color.White, fontSize = 12.sp)
                    LiquidGlassScrubber(
                        positionMs.toFloat(),
                        0f..durationMs.coerceAtLeast(1).toFloat(),
                        { value ->
                            isCompleted = false
                            mediaPlayerRef?.seekTo(value.toInt())
                            positionMs = value.toInt()
                            controlsTick++
                        },
                        Modifier.weight(1f)
                    )
                    Text(formatTime(durationMs), color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // Auto-hiding HUD controls (hidden in PiP and when Locked)
        AnimatedVisibility(
            visible = showControls && !inPip && !inSplit && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Floating Liquid Glass Top Bar (title-pill + tools-capsule)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (showTitlePill) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .liquidGlass(glassRegistry, "top_title_pill", densityPx, GlassKind.CARD, 22.dp)
                                .padding(horizontal = 15.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                entry.name,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = Shadow(Color(0xA6000000), Offset(0f, 1.5f), 4f))
                            )
                            val meta = buildString {
                                if (videoWidth > 1 && videoHeight > 1) append("${videoWidth}×${videoHeight}")
                                if (detailedMeta.audioChannels > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("${detailedMeta.audioChannels} кан.")
                                }
                                if (detailedMeta.videoFps > 0f) {
                                    if (isNotEmpty()) append(" • ")
                                    append("${detailedMeta.videoFps.roundToInt()} FPS")
                                }
                                if (detailedMeta.isDolbyVision && dolbyVisionEnabled) {
                                    append(" • DV")
                                } else if (hdrPlus) {
                                    append(" • HDR+")
                                }
                                if (clearScreen && clearScreenAvailable) {
                                    append(" • Clear Screen")
                                }
                                if (refreshMode != RefreshRateMode.AUTO) {
                                    append(" • ${refreshMode.label}")
                                }
                            }
                            if (meta.isNotEmpty()) {
                                Text(
                                    meta,
                                    color = Color(0xFABEE4FF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(shadow = Shadow(Color(0xA6000000), Offset(0f, 1f), 3f))
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    Spacer(Modifier.width(10.dp))

                    Row(
                        modifier = Modifier
                            .liquidGlass(glassRegistry, "top_tools_capsule", densityPx, GlassKind.PILL)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        GlassToolIconButton(Icons.Outlined.Info, showInfoOverlay) {
                            showInfoOverlay = !showInfoOverlay
                            controlsTick++
                        }
                        GlassToolIconButton(Icons.Outlined.Lock, false) {
                            isLocked = true
                            showControls = true
                            showBanner("Экран заблокирован")
                        }
                        GlassToolIconButton(GlassIcons.Rotate, isLandscape) {
                            isLandscape = !isLandscape
                            activity?.requestedOrientation = if (isLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                            controlsTick++
                        }
                        GlassToolIconButton(Icons.Outlined.AspectRatio, aspectMode != VideoAspectMode.FIT) {
                            val all = VideoAspectMode.entries
                            aspectMode = all[(aspectMode.ordinal + 1) % all.size]
                            showBanner("${aspectMode.label} (${videoWidth}×${videoHeight})")
                            controlsTick++
                        }
                        GlassToolIconButton(Icons.Outlined.PictureInPictureAlt, false) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                runCatching {
                                                                        val params = pipParams(activity, videoWidth, videoHeight, isPlaying)
                                    showControls = false
                                    activity.enterPictureInPictureMode(params)
                                }.onFailure {
                                    showBanner("Режим PiP недоступен")
                                }
                            } else {
                                showBanner("PiP требует Android 8.0+")
                            }
                        }
                        GlassToolIconButton(GlassIcons.Gear, showSettingsSheet) {
                            showSettingsSheet = true
                            controlsTick++
                        }
                    }
                }

                // VLC-style Video/Audio Info Overlay
                AnimatedVisibility(
                    visible = showInfoOverlay,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 66.dp, start = 12.dp, end = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(glassRegistry, "info_overlay_card", densityPx, GlassKind.CARD, 22.dp)
                            .padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Информация о видео", color = ENColors.CatVideo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Outlined.Close, null, tint = ENColors.Text2, modifier = Modifier.size(18.dp).glassClickable { showInfoOverlay = false })
                        }
                        InfoLine("Кодек видео", detailedMeta.videoCodec.ifEmpty { "—" })
                        InfoLine("Разрешение", "${videoWidth}×${videoHeight}")
                        InfoLine("Частота кадров", if (detailedMeta.videoFps > 0f) String.format("%.3f", detailedMeta.videoFps) else "—")
                        if (detailedMeta.videoBitrateKbps > 0) InfoLine("Битрейт видео", "${detailedMeta.videoBitrateKbps} кбит/с")
                        if (detailedMeta.isDolbyVision) InfoLine("Формат HDR", "Dolby Vision")
                        InfoLine("Улучшение картинки", effectFrameRef?.status ?: "—")
                        Spacer(Modifier.height(4.dp))
                        Text("Аудио", color = ENColors.CyanBar, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        InfoLine("Кодек аудио", detailedMeta.audioCodec.ifEmpty { "—" })
                        InfoLine("Каналы", if (detailedMeta.audioChannels > 0) formatChannels(detailedMeta.audioChannels) else "—")
                        InfoLine("Дискретизация", if (detailedMeta.audioSampleRate > 0) "${detailedMeta.audioSampleRate} Гц" else "—")
                        InfoLine("Режим вывода", "Системный, общие часы с видео")
                    }
                }

                // Center Transport Controls (Optical Liquid Glass: 56dp ±10s, 78dp Play/Pause)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .liquidGlass(glassRegistry, "center_prev", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable { openSibling(-1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White.copy(alpha = if (videoIndex > 0) 1f else 0.35f), modifier = Modifier.size(24.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .liquidGlass(glassRegistry, "center_back10", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable {
                                val target = (positionMs - 10_000).coerceAtLeast(0)
                                isCompleted = false
                                mediaPlayerRef?.seekTo(target)
                                positionMs = target
                                controlsTick++
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        OpticalSkip10Icon(forward = false, modifier = Modifier.size(26.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .liquidGlass(glassRegistry, "center_play", densityPx, GlassKind.HERO)
                            .clip(CircleShape)
                            .glassClickable {
                                val mp = mediaPlayerRef ?: return@glassClickable
                                runCatching {
                                    if (mp.isPlaying) {
                                        mp.pause()
                                        isPlaying = false
                                    } else {
                                        if (isCompleted) {
                                            isCompleted = false
                                            mp.seekTo(0)
                                            positionMs = 0
                                            mp.start()
                                        } else {
                                            mp.start()
                                        }
                                        isPlaying = true
                                    }
                                    controlsTick++
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        OpticalPlayPauseIcon(isPlaying = isPlaying, modifier = Modifier.size(34.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .liquidGlass(glassRegistry, "center_fwd10", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable {
                                val target = (positionMs + 10_000).coerceAtMost(durationMs)
                                isCompleted = false
                                mediaPlayerRef?.seekTo(target)
                                positionMs = target
                                controlsTick++
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        OpticalSkip10Icon(forward = true, modifier = Modifier.size(26.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .liquidGlass(glassRegistry, "center_next", densityPx, GlassKind.HERO_SUB)
                            .clip(CircleShape)
                            .glassClickable { openSibling(1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.SkipNext, null, tint = Color.White.copy(alpha = if (videoIndex >= 0 && videoIndex < playlist.lastIndex) 1f else 0.35f), modifier = Modifier.size(24.dp))
                    }
                }

                // Floating Liquid Glass Bottom Dock (scrub-capsule + independent glass chips, NO glowing dots)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(glassRegistry, "bottom_scrub_capsule", densityPx, GlassKind.PILL)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            formatTime(positionMs),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(shadow = Shadow(Color(0xBF000000), Offset(0f, 1.5f), 4f))
                        )
                        LiquidGlassScrubber(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            onValueChange = {
                                val ms = it.toInt()
                                isCompleted = false
                                mediaPlayerRef?.seekTo(ms)
                                positionMs = ms
                                controlsTick++
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatTime(durationMs),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(shadow = Shadow(Color(0xBF000000), Offset(0f, 1.5f), 4f))
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VideoGlassChip(if (hdBoost) "HD Вкл" else "HD", hdBoost, glassRegistry, "chip_hd", densityPx) {
                            hdBoost = !hdBoost
                            controlsTick++
                        }
                        VideoGlassChip(if (hdrPlus) "HDR+ Вкл" else "HDR+", hdrPlus, glassRegistry, "chip_hdr", densityPx) {
                            hdrPlus = !hdrPlus
                            controlsTick++
                        }
                        if (detailedMeta.isDolbyVision) {
                            VideoGlassChip(if (dolbyVisionEnabled) "Dolby Vision Вкл" else "Dolby Vision", dolbyVisionEnabled, glassRegistry, "chip_dv", densityPx) {
                                dolbyVisionEnabled = !dolbyVisionEnabled
                                showBanner(if (dolbyVisionEnabled) "Dolby Vision включён" else "Dolby Vision выключен")
                                controlsTick++
                            }
                        }
                        VideoGlassChip(if (sharpness > 0.05f) "Чёткость ${(sharpness * 100).roundToInt()}%" else "Чёткость", sharpness > 0.05f, glassRegistry, "chip_sharp", densityPx) {
                            sharpness = when {
                                sharpness < 0.1f -> 0.45f
                                sharpness < 0.6f -> 0.85f
                                else -> 0f
                            }
                            showBanner("Фильтр резкости (CAS): ${(sharpness * 100).roundToInt()}%")
                            controlsTick++
                        }
                        if (clearScreenAvailable) {
                            VideoGlassChip(if (clearScreen) "Clear Screen Вкл" else "Clear Screen", clearScreen, glassRegistry, "chip_clear", densityPx) {
                                clearScreen = !clearScreen
                                showBanner(if (clearScreen) "Clear Screen включён" else "Clear Screen выключен")
                                controlsTick++
                            }
                        }
                        VideoGlassChip(qualityPreset.label.substringBefore(" "), qualityPreset != VideoQualityPreset.MAX, glassRegistry, "chip_quality", densityPx) {
                            showQualityDialog = true
                            controlsTick++
                        }
                        VideoGlassChip(refreshMode.label, refreshMode != RefreshRateMode.AUTO, glassRegistry, "chip_fps", densityPx) {
                            val modes = RefreshRateMode.entries
                            refreshMode = modes[(modes.indexOf(refreshMode) + 1) % modes.size]
                            showBanner("Экран: ${refreshMode.label}")
                            controlsTick++
                        }
                        VideoGlassChip("Субтитры", subtitlesEnabled, glassRegistry, "chip_sub", densityPx) {
                            subtitlesEnabled = !subtitlesEnabled
                            if (subtitlesEnabled && sidecarCues.isEmpty() && embeddedSubTracks.isEmpty()) {
                                showBanner("Субтитры не найдены")
                            } else {
                                showBanner(if (subtitlesEnabled) "Субтитры включены" else "Субтитры выключены")
                            }
                            controlsTick++
                        }
                        val activeAudioLabel = if (audioTracks.size > 1) {
                            val idx = audioTracks.indexOfFirst { it.index == selectedAudioTrackIdx }.coerceAtLeast(0)
                            "Аудио ${idx + 1}/${audioTracks.size}"
                        } else {
                            "Аудио"
                        }
                        VideoGlassChip(activeAudioLabel, audioTracks.size > 1, glassRegistry, "chip_audio", densityPx) {
                            if (audioTracks.isEmpty()) {
                                showBanner("Единственная аудиодорожка")
                            } else {
                                showAudioTrackDialog = true
                            }
                            controlsTick++
                        }
                        VideoGlassChip("${playbackSpeed}x", playbackSpeed != 1.0f, glassRegistry, "chip_speed", densityPx) {
                            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                            playbackSpeed = speeds[(speeds.indexOf(playbackSpeed).coerceAtLeast(0) + 1) % speeds.size]
                            controlsTick++
                        }
                        ExternalOpenGlassChip(glassRegistry, "chip_external", densityPx) { repo.openExternal(entry) }
                    }
                }
            }
        }
    }

    // Video settings: frosted glass panel inside the player window (works in both orientations)
    if (showSettingsSheet) {
        BackHandler { showSettingsSheet = false }
        var backdrop by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(Unit) {
            while (true) {
                // A tiny frame stretched and blurred gives the frosted background
                val tv = effectFrameRef?.getChildAt(0) as? TextureView
                if (tv != null && tv.isAvailable && tv.width > 0 && tv.height > 0) {
                    runCatching { tv.getBitmap(48, (48 * tv.height / tv.width).coerceIn(16, 128)) }
                        .getOrNull()?.let { backdrop = it }
                }
                delay(200)
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x33000000))
                .glassClickable { showSettingsSheet = false }
        ) {
            val landscape = maxWidth > maxHeight
            val shape = RoundedCornerShape(32.dp)
            Box(
                modifier = Modifier
                    .align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(10.dp)
                    .then(
                        if (landscape) Modifier.widthIn(max = 420.dp).fillMaxHeight()
                        else Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.82f)
                    )
                    .clip(shape)
                    .background(Color(0xFF2C2C30))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF), Color(0x55FFFFFF))),
                        shape
                    )
                    .glassClickable { }
            ) {
                backdrop?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize().blur(40.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                // Light matte layer; the dark tint underneath keeps white text readable
                Box(Modifier.matchParentSize().background(Color(0x66101014)))
                Box(Modifier.matchParentSize().background(Color(0x24FFFFFF)))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Настройки видео", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0x26FFFFFF))
                                .clickable { showSettingsSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(GlassIcons.Close, null, tint = ENColors.Text, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Picture / HD / HDR+ / Pixel Sharpening
                    SettingsSectionTitle("Картинка, HD, HDR+ и резкость")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIcon(Icons.Outlined.Hd, Color(0xFF0A84FF))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HD улучшение", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text("Свет, цвет и чистая чёткость", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                        }
                        AppleSwitch(
                            checked = hdBoost,
                            onCheckedChange = { hdBoost = it }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIcon(Icons.Outlined.HdrOn, Color(0xFFFF9F0A))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HDR+ усиление", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text("Тени, блики и динамика (SDR-улучшение)", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                        }
                        AppleSwitch(
                            checked = hdrPlus,
                            onCheckedChange = { hdrPlus = it }
                        )
                    }
                    if (clearScreenAvailable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsIcon(Icons.Outlined.CleaningServices, Color(0xFF30B0C7))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Clear Screen", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                Text("Шумоподавление и чистая детализация", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                            }
                            AppleSwitch(
                                checked = clearScreen,
                                onCheckedChange = { clearScreen = it }
                            )
                        }
                    }
                    if (detailedMeta.isDolbyVision) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsIcon(Icons.Outlined.Theaters, Color(0xFF5E5CE6))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dolby Vision", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                Text("Обнаружена дорожка Dolby Vision", color = ENColors.CyanBar, fontSize = 11.sp)
                            }
                            AppleSwitch(
                                checked = dolbyVisionEnabled,
                                onCheckedChange = { dolbyVisionEnabled = it }
                            )
                        }
                    }
                    GlassSliderRow(Icons.Outlined.BrightnessHigh, "Яркость", brightness, 0.05f..1f, ENColors.BlueBright) { brightness = it }
                    GlassSliderRow(Icons.Outlined.Palette, "Цветность", saturation, 0.2f..2f, ENColors.CatVideo) { saturation = it }
                    GlassSliderRow(Icons.Outlined.GraphicEq, "Контраст", contrast, 0.8f..1.6f, ENColors.CyanBar) { contrast = it }
                    GlassSliderRow(Icons.Outlined.AutoFixHigh, "Резкость", sharpness, 0f..1f, ENColors.Success) { sharpness = it }

                    // Quality / Resolution preset
                    SettingsSectionTitle("Качество и разрешение")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x26FFFFFF))
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                            .clickable { showQualityDialog = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Предпочитаемое разрешение", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                            Text(qualityPreset.label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        }
                        Text("Изменить", color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    // Screen refresh rate (24 / 60 / 120 Hz)
                    SettingsSectionTitle("Частота экрана (герц)")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RefreshRateMode.entries.forEach { mode ->
                            VideoQuickChip(mode.label, refreshMode == mode) { refreshMode = mode }
                        }
                    }
                    Text("Интерполяция до 60 fps не выполняется: меняется только частота экрана", color = Color(0xCCFFFFFF), fontSize = 10.5.sp)

                    // Aspect mode
                    SettingsSectionTitle("Формат экрана (${videoWidth}×${videoHeight})")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoAspectMode.entries.forEach { mode ->
                            VideoQuickChip(mode.label, aspectMode == mode) {
                                aspectMode = mode
                                showBanner("${mode.label} (${videoWidth}×${videoHeight})")
                            }
                        }
                    }

                    SettingsSectionTitle("Звук")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioBitDepth.entries.forEach { mode ->
                            VideoQuickChip(mode.label, bitDepth == mode) {
                                bitDepth = mode
                                MediaPrefs.saveBitDepth(context, mode)
                            }
                        }
                    }
                    val videoRates = remember { detectOutputSampleRates(context).second }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        videoRates.forEach { (hz, label) ->
                            VideoQuickChip(label, videoRateHz == hz) {
                                videoRateHz = hz
                                MediaPrefs.saveInt(context, "output_sample_rate_v2", hz)
                            }
                        }
                    }
                    ProcessingSection(audioBridge.label)
                    AAudioRow()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SettingsIcon(Icons.Outlined.VolumeUp, Color(0xFFFF375F))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Управление громкостью", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(if (!volumeControlEnabled) "Отключено" else "Усиление до 200%", color = Color(0xCCFFFFFF), fontSize = 10.5.sp)
                        }
                        AppleSwitch(
                            checked = volumeControlEnabled,
                            onCheckedChange = {
                                volumeControlEnabled = it
                                MediaPrefs.saveBool(context, "volume_control_enabled", it)
                            }
                        )
                    }
                    if (volumeControlEnabled) {
                        GlassSliderRow(
                            Icons.Outlined.VolumeUp,
                            "Громкость ${(videoBoostPercent * 100).roundToInt()}%",
                            videoBoostPercent,
                            0f..2f,
                            if (videoBoostPercent > 1.01f) Color(0xFFF59E0B) else ENColors.BlueBright
                        ) { v ->
                            setSystemVolumeFraction(context, v.coerceIn(0f, 1f))
                            SyncRemoteVolumeSession.sync()
                            videoBoostPercent = if (v > 1f) v else getSystemVolumeFraction(context)
                            applyVideoBoostToPlayer(v.coerceAtLeast(1f))
                        }
                    }

                    // Audio Tracks
                    SettingsSectionTitle("Аудиодорожка (${formatChannels(detailedMeta.audioChannels.coerceAtLeast(2))})")
                    if (audioTracks.isEmpty()) {
                        Text("Встроенная единственная аудиодорожка", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                    } else {
                        audioTracks.forEach { track ->
                            val selected = selectedAudioTrackIdx == track.index
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ENColors.Blue.copy(alpha = 0.25f) else Color(0x26FFFFFF))
                                    .border(0.5.dp, if (selected) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        runCatching {
                                            mediaPlayerRef?.selectTrack(track.index)
                                            selectedAudioTrackIdx = track.index
                                            showBanner("Выбрано: ${track.label}")
                                        }.onFailure {
                                            showBanner("Не удалось переключить дорожку")
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(track.label, color = Color.White, fontSize = 12.5.sp)
                                if (selected) Text("Активна", color = ENColors.BlueBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Subtitles
                    SettingsSectionTitle("Субтитры")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIcon(Icons.Outlined.ClosedCaption, Color(0xFF34C759))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Показать субтитры", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text(
                                sidecarSubName ?: if (embeddedSubTracks.isNotEmpty()) "Встроенные дорожки: ${embeddedSubTracks.size}" else "Субтитры не найдены",
                                color = Color(0xCCFFFFFF),
                                fontSize = 11.sp
                            )
                        }
                        AppleSwitch(
                            checked = subtitlesEnabled,
                            onCheckedChange = {
                                subtitlesEnabled = it
                                if (it && sidecarCues.isEmpty() && embeddedSubTracks.isEmpty()) {
                                    showBanner("Субтитры не найдены")
                                }
                            }
                        )
                    }
                    if (embeddedSubTracks.isNotEmpty()) {
                        embeddedSubTracks.forEach { st ->
                            val selected = selectedEmbeddedSubIdx == st.index && subtitlesEnabled
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ENColors.Blue.copy(alpha = 0.25f) else Color(0x26FFFFFF))
                                    .clickable {
                                        runCatching {
                                            mediaPlayerRef?.selectTrack(st.index)
                                            selectedEmbeddedSubIdx = st.index
                                            subtitlesEnabled = true
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(st.label, color = Color.White, fontSize = 12.sp)
                                if (selected) Text("Вкл", color = ENColors.BlueBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    ExternalOpenChip { repo.openExternal(entry) }
                }
            }
        }
    }

    // Audio Track Picker Dialog (смена языка / дорожки видео)
    if (showAudioTrackDialog) {
        Dialog(onDismissRequest = { showAudioTrackDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xF5222224))
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Выбор аудиодорожки", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                audioTracks.forEach { track ->
                    val selected = selectedAudioTrackIdx == track.index
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ENColors.Blue.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable {
                                runCatching {
                                    mediaPlayerRef?.selectTrack(track.index)
                                    selectedAudioTrackIdx = track.index
                                    showBanner("Выбрано: ${track.label}")
                                }.onFailure {
                                    showBanner("Не удалось переключить дорожку")
                                }
                                showAudioTrackDialog = false
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .border(2.dp, if (selected) ENColors.BlueBright else ENColors.Text2, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(ENColors.BlueBright))
                            }
                        }
                        Text(track.label, color = Color.White, fontSize = 14.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "ЗАКРЫТЬ",
                        color = ENColors.BlueBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAudioTrackDialog = false }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    // Quality Preset Dialog
    if (showQualityDialog) {
        Dialog(onDismissRequest = { showQualityDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xF5222224))
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Предпочитаемое разрешение видео", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                VideoQualityPreset.entries.forEach { preset ->
                    val selected = qualityPreset == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ENColors.Blue.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable {
                                qualityPreset = preset
                                showQualityDialog = false
                                showBanner("Режим: ${preset.label}")
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .border(2.dp, if (selected) ENColors.BlueBright else ENColors.Text2, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(ENColors.BlueBright))
                            }
                        }
                        Text(preset.label, color = Color.White, fontSize = 14.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "ОТМЕНА",
                        color = ENColors.BlueBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showQualityDialog = false }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = ENColors.Text2, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun VideoIconButton(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) ENColors.Blue.copy(alpha = 0.35f) else Color(0x661C1C1E))
            .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (active) ENColors.BlueBright else Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun GlassToolIconButton(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                if (active) Brush.verticalGradient(listOf(Color(0xF5F8F9FB), Color(0xEBC9CCD2)))
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .then(
                if (active) Modifier.border(1.5.dp, Brush.verticalGradient(listOf(Color.White, Color(0x99A8ACB4))), CircleShape)
                else Modifier
            )
            .glassClickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (active) Color(0xFF14161A) else Color.White, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun VideoGlassChip(
    text: String,
    active: Boolean,
    registry: LiquidGlassRegistry,
    id: String,
    densityPx: Float,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .liquidGlass(registry, id, densityPx, if (active) GlassKind.ACTIVE else GlassKind.PILL)
            .clip(RoundedCornerShape(999.dp))
            .glassClickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) Color(0xFF14161A) else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            style = TextStyle(
                shadow = if (active) Shadow(Color(0x99FFFFFF), Offset(0f, 1f), 1f)
                else Shadow(Color(0xB8000000), Offset(0f, 1.5f), 4f)
            )
        )
    }
}

@Composable
private fun ExternalOpenGlassChip(
    registry: LiquidGlassRegistry,
    id: String,
    densityPx: Float,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .liquidGlass(registry, id, densityPx, GlassKind.PILL)
            .clip(RoundedCornerShape(999.dp))
            .glassClickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(Icons.Outlined.OpenInNew, null, tint = Color.White, modifier = Modifier.size(15.dp))
        Text(
            text = "Открыть в другом",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            style = TextStyle(shadow = Shadow(Color(0xB8000000), Offset(0f, 1.5f), 4f))
        )
    }
}

@Composable
private fun VideoQuickChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) ENColors.Blue else Color(0x992C2C2E))
            .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, color = Color.White, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun ProcessingSection(status: String) {
    SettingsSectionTitle("Обработка")
    Text("64-bit DSP: включено (Double)", color = ENColors.CyanBar, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    Text(
        status.ifEmpty { " " },
        color = ENColors.Success,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        minLines = 3,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.heightIn(min = 50.dp)
    )
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(title, color = ENColors.CyanBar, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun SliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = ENColors.Text2, modifier = Modifier.size(18.dp))
        Text(label, color = ENColors.Text2, fontSize = 11.5.sp, modifier = Modifier.width(74.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = color,
                inactiveTrackColor = Color(0x28FFFFFF)
            )
        )
    }
}

@Composable
fun TextReaderScreen(entry: FileEntry, repo: StorageRepository) {
    var content by remember(entry.path) { mutableStateOf("Загрузка...") }
    LaunchedEffect(entry.path) {
        content = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(entry.path)
                if (f.length() > 512 * 1024) f.readText().take(512 * 1024) + "\n\n[Файл обрезан для предпросмотра]"
                else f.readText()
            }.getOrElse { "Не удалось прочитать файл" }
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.Border, RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(text = content, color = ENColors.Text, fontSize = 12.5.sp, lineHeight = 18.sp, fontFamily = FontFamily.Monospace)
        }
        ViewerBottomBar(meta = StorageRepository.formatSize(entry.sizeBytes), onOpenExternal = { repo.openExternal(entry) })
    }
}

@Composable
private fun ViewerBottomBar(meta: String, onOpenExternal: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(ENColors.TopBar).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(meta, color = ENColors.Text2, fontSize = 12.sp)
        ExternalOpenChip(onOpenExternal)
    }
}

@Composable
private fun ExternalOpenChip(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(ENColors.Input)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.OpenInNew, null, tint = ENColors.Text, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Открыть в другом", color = ENColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

// No ripple flash on glass buttons
private fun Modifier.glassClickable(onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
    )
}

@Composable
private fun GlassSheet(art: Bitmap?, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    BackHandler { onDismiss() }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Color(0x33000000)).glassClickable { onDismiss() }
    ) {
        val landscape = maxWidth > maxHeight
        val shape = RoundedCornerShape(32.dp)
        Box(
            modifier = Modifier
                .align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter)
                .padding(10.dp)
                .then(
                    if (landscape) Modifier.widthIn(max = 420.dp).fillMaxHeight()
                    else Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.9f)
                )
                .clip(shape)
                .background(Color(0xCC1C1C22))
                .border(1.dp, Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF), Color(0x55FFFFFF))), shape)
                .glassClickable { }
        ) {
            art?.let {
                Image(it.asImageBitmap(), null, Modifier.matchParentSize().blur(60.dp), contentScale = ContentScale.Crop)
            }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x40101420), Color(0x8C101420)))))
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) { content() }
        }
    }
}

private fun Modifier.frostGlass(shape: androidx.compose.ui.graphics.Shape): Modifier =
    clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))))
        .border(1.2.dp, Brush.linearGradient(listOf(Color(0xA6FFFFFF), Color(0x14FFFFFF), Color(0x66FFFFFF))), shape)

@Composable
private fun SettingsIcon(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier.padding(end = 10.dp).size(30.dp).clip(RoundedCornerShape(8.dp)).background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun AAudioRow() {
    val context = LocalContext.current
    remember { AAudioMode.load(context) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SettingsIcon(Icons.Outlined.VolumeUp, Color(0xFF5E5CE6))
        Text("Вывод AAudio", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        AppleSwitch(checked = AAudioMode.enabled, onCheckedChange = { AAudioMode.set(context, it) })
    }
}

@Composable
private fun AppleSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, label = "knob")
    Box(
        modifier = Modifier
            .padding(start = 8.dp)
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(if (checked) Color(0xFF34C759) else Color(0x4DFFFFFF))
            .glassClickable { onCheckedChange(!checked) }
    ) {
        Box(Modifier.offset(x = x, y = 2.dp).size(27.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun GlassSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onValueChange: (Float) -> Unit
) {
    val change by rememberUpdatedState(onValueChange)
    val span = range.endInclusive - range.start
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(20.dp)
    fun send(x: Float, width: Int) = change(range.start + span * (x / width).coerceIn(0f, 1f))
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .frostGlass(shape)
            .pointerInput(range) { detectTapGestures { send(it.x, size.width) } }
            .pointerInput(range) {
                detectHorizontalDragGestures { event, _ ->
                    event.consume()
                    send(event.position.x, size.width)
                }
            }
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fraction)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.8f))))
        )
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(GlassIcons.forSlider(label, icon), null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

// Keeps landscape mode while stepping between videos
private var keepVideoLandscape = false