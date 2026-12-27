package com.enmanager.app.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.MediaMetadataRetriever
import android.media.PlaybackParams
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import android.provider.Settings
import android.util.Rational
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// Глобальный контроллер аудио — трек не останавливается при выходе с экрана!
class GlobalAudioController {
    private var player: MediaPlayer? = null
    var playlist by mutableStateOf<List<FileEntry>>(emptyList())
    var currentIndex by mutableIntStateOf(-1)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableIntStateOf(0)
    var durationMs by mutableIntStateOf(1)

    val currentTrack: FileEntry?
        get() = playlist.getOrNull(currentIndex)

    fun playList(tracks: List<FileEntry>, startIndex: Int) {
        if (tracks.isEmpty()) return
        playlist = tracks
        playIndex(startIndex.coerceIn(0, tracks.lastIndex))
    }

    fun playIndex(index: Int) {
        val track = playlist.getOrNull(index) ?: return
        currentIndex = index
        releasePlayer()
        runCatching {
            player = MediaPlayer().apply {
                setDataSource(track.path)
                setOnCompletionListener { next() }
                prepare()
                start()
            }
            durationMs = player?.duration?.coerceAtLeast(1) ?: 1
            positionMs = 0
            isPlaying = true
        }.onFailure {
            isPlaying = false
        }
    }

    fun togglePlayPause() {
        val p = player ?: return
        runCatching {
            if (p.isPlaying) {
                p.pause()
                isPlaying = false
            } else {
                p.start()
                isPlaying = true
            }
        }
    }

    fun seekTo(ms: Int) {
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
        currentIndex = -1
        isPlaying = false
        positionMs = 0
    }

    private fun releasePlayer() {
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
fun PhotoViewerScreen(entry: FileEntry, repo: StorageRepository) {
    var bmp by remember(entry.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.path) {
        bmp = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(entry.path) }.getOrNull() }
    }
    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (bmp != null) {
                Image(bitmap = bmp!!.asImageBitmap(), contentDescription = entry.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            } else {
                CircularProgressIndicator(color = ENColors.BlueBright)
            }
        }
        ViewerBottomBar(
            meta = StorageRepository.formatSize(entry.sizeBytes) + (bmp?.let { " • ${it.width}×${it.height}" } ?: ""),
            onOpenExternal = { repo.openExternal(entry) }
        )
    }
}

@Composable
fun AudioPlayerScreen(audio: GlobalAudioController, repo: StorageRepository) {
    val track = audio.currentTrack ?: return
    var art by remember(track.path) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(track.path) {
        art = repo.loadThumbnail(track.path)
    }
    LaunchedEffect(Unit) {
        while (true) {
            audio.syncProgress()
            delay(250)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(230.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (art != null) {
                Image(bitmap = art!!.asImageBitmap(), contentDescription = track.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Outlined.AudioFile, null, tint = ENColors.CatAudio, modifier = Modifier.size(68.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(track.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(
            "${StorageRepository.formatSize(track.sizeBytes)} • ${audio.currentIndex + 1} / ${audio.playlist.size}",
            color = ENColors.Text2,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(22.dp))

        // Тонкий Apple Dark Mode слайдер (без белого блока)
        Slider(
            value = audio.positionMs.toFloat().coerceIn(0f, audio.durationMs.toFloat()),
            onValueChange = { audio.seekTo(it.toInt()) },
            valueRange = 0f..audio.durationMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = ENColors.BlueBright,
                inactiveTrackColor = Color(0x28FFFFFF),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(audio.positionMs), color = ENColors.Text2, fontSize = 11.5.sp)
            Text(formatTime(audio.durationMs), color = ENColors.Text2, fontSize = 11.5.sp)
        }
        Spacer(Modifier.height(18.dp))

        // Пред / Пауза / След
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, CircleShape)
                    .clickable { audio.prev() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ENColors.Blue)
                    .clickable { audio.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (audio.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(34.dp))
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, CircleShape)
                    .clickable { audio.next() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.SkipNext, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        ExternalOpenChip { repo.openExternal(track) }
    }
}

@Composable
fun MiniAudioPlayerBar(audio: GlobalAudioController, onOpen: () -> Unit) {
    val track = audio.currentTrack ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xEA1C1C1E))
            .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(16.dp))
            .clickable { onOpen() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.AudioFile, null, tint = ENColors.CatAudio, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(track.name, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.SkipPrevious, null, tint = ENColors.Text, modifier = Modifier.size(26.dp).clickable { audio.prev() }.padding(2.dp))
        Icon(if (audio.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp).clickable { audio.togglePlayPause() }.padding(2.dp))
        Icon(Icons.Outlined.SkipNext, null, tint = ENColors.Text, modifier = Modifier.size(26.dp).clickable { audio.next() }.padding(2.dp))
        Icon(Icons.Outlined.Close, null, tint = ENColors.Text2, modifier = Modifier.size(24.dp).clickable { audio.stopAndClose() }.padding(3.dp))
    }
}

private enum class VideoAspectMode(val label: String) {
    FIT("Вписать"),
    FILL("Заполнить"),
    STRETCH("Растянуть"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

private enum class VideoQualityPreset(val label: String, val scale: Float, val contrastBoost: Float) {
    MAX("Максимально возможное", 1.0f, 1.0f),
    FHD("Full HD (1080p)", 1.0f, 1.06f),
    HD("HD (720p)", 0.92f, 1.02f),
    SD("SD (480p)", 0.80f, 0.98f),
    LD("LD (360p)", 0.68f, 0.95f),
    LOW("Очень низкое (240p)", 0.55f, 0.92f)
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

private fun openDolbyOrEqualizer(context: android.content.Context, audioSessionId: Int) {
    val panelIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MOVIE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val openedPanel = runCatching {
        context.startActivity(panelIntent)
        true
    }.getOrDefault(false)
    if (openedPanel) return

    val samsungDolby = runCatching {
        context.packageManager.getLaunchIntentForPackage("com.samsung.android.app.soundalive")
            ?: context.packageManager.getLaunchIntentForPackage("com.samsung.android.app.dolby")
    }.getOrNull()
    if (samsungDolby != null) {
        runCatching {
            samsungDolby.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(samsungDolby)
            return
        }
    }

    runCatching {
        val soundSettings = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(soundSettings)
    }.onFailure {
        Toast.makeText(context, "Не удалось открыть настройки Dolby / звука", Toast.LENGTH_SHORT).show()
    }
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
    val matchedMode = display?.supportedModes
        ?.minByOrNull { kotlin.math.abs(it.refreshRate - targetHz) }
    if (matchedMode != null && kotlin.math.abs(matchedMode.refreshRate - targetHz) <= 6f) {
        lp.preferredDisplayModeId = matchedMode.modeId
    } else {
        lp.preferredDisplayModeId = 0
        lp.preferredRefreshRate = targetHz
    }
    win.attributes = lp
}

@Composable
fun VideoPlayerScreen(entry: FileEntry, repo: StorageRepository) {
    val context = LocalContext.current
    val activity = context as? Activity

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var loudnessRef by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    var isPlaying by remember { mutableStateOf(false) }
    var isPrepared by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    var videoWidth by remember { mutableIntStateOf(16) }
    var videoHeight by remember { mutableIntStateOf(9) }
    var videoFpsLabel by remember { mutableStateOf("") }

    // UI overlay state
    var showControls by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var controlsTick by remember { mutableIntStateOf(0) }

    // Picture / HDR+
    var brightness by remember { mutableFloatStateOf(0.75f) }
    var saturation by remember { mutableFloatStateOf(1.0f) }
    var contrast by remember { mutableFloatStateOf(1.0f) }
    var hdrPlus by remember { mutableStateOf(false) }
    var qualityPreset by remember { mutableStateOf(VideoQualityPreset.MAX) }

    // Playback / Screen
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var refreshMode by remember { mutableStateOf(RefreshRateMode.AUTO) }
    var isLandscape by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    // Audio tracks & Dolby / Boost
    var audioTracks by remember { mutableStateOf<List<VideoTrackItem>>(emptyList()) }
    var selectedAudioTrackIdx by remember { mutableIntStateOf(-1) }
    var loudnessBoostDb by remember { mutableFloatStateOf(0f) }
    var audioSessionId by remember { mutableIntStateOf(0) }

    // Subtitles
    var sidecarSubName by remember(entry.path) { mutableStateOf<String?>(null) }
    var sidecarCues by remember(entry.path) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var embeddedSubTracks by remember { mutableStateOf<List<VideoTrackItem>>(emptyList()) }
    var subtitlesEnabled by remember { mutableStateOf(false) }
    var selectedEmbeddedSubIdx by remember { mutableIntStateOf(-1) }

    // Load sidecar .srt/.vtt + basic video metadata
    LaunchedEffect(entry.path) {
        val (name, cues) = withContext(Dispatchers.IO) { loadSidecarSubtitles(entry.path) }
        sidecarSubName = name
        sidecarCues = cues
        if (cues.isNotEmpty()) subtitlesEnabled = true

        val fps = withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(entry.path)
                val frameRate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                mmr.release()
                frameRate?.toFloatOrNull()?.roundToInt()?.takeIf { it > 0 }?.let { "$it FPS" } ?: ""
            }.getOrDefault("")
        }
        videoFpsLabel = fps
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
        }
    }

    // Apply brightness / HDR+
    LaunchedEffect(brightness, hdrPlus) {
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = if (hdrPlus) maxOf(brightness, 0.96f) else brightness
            win.attributes = lp
        }
    }

    // Apply refresh rate (24 Hz / 60 Hz / 120 Hz / Auto)
    LaunchedEffect(refreshMode) {
        applyRefreshRate(activity, refreshMode)
    }

    // Apply loudness enhancer
    LaunchedEffect(loudnessBoostDb, audioSessionId) {
        if (audioSessionId > 0) {
            runCatching {
                if (loudnessRef == null) {
                    loudnessRef = LoudnessEnhancer(audioSessionId)
                }
                val gainMb = (loudnessBoostDb * 100f).toInt().coerceIn(0, 1200)
                loudnessRef?.setTargetGain(gainMb)
                loudnessRef?.enabled = gainMb > 0
            }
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

    // Progress sync loop
    LaunchedEffect(isPrepared) {
        while (true) {
            videoViewRef?.let { vv ->
                runCatching {
                    isPlaying = vv.isPlaying
                    positionMs = vv.currentPosition.coerceAtLeast(0)
                    val d = vv.duration
                    if (d > 0) durationMs = d
                }
            }
            delay(250)
        }
    }

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(showControls, controlsTick, isPlaying, showSettingsSheet, showQualityDialog) {
        if (showControls && isPlaying && !showSettingsSheet && !showQualityDialog) {
            delay(4000)
            showControls = false
        }
    }

    val currentSubtitleText = remember(positionMs, subtitlesEnabled, sidecarCues) {
        if (!subtitlesEnabled || sidecarCues.isEmpty()) ""
        else {
            val pos = positionMs.toLong()
            sidecarCues.firstOrNull { pos in it.startMs..it.endMs }?.text ?: ""
        }
    }

    val videoScale = remember(aspectMode, qualityPreset, videoWidth, videoHeight) {
        val qScale = qualityPreset.scale
        when (aspectMode) {
            VideoAspectMode.FIT -> qScale to qScale
            VideoAspectMode.FILL -> (1.18f * qScale) to (1.18f * qScale)
            VideoAspectMode.STRETCH -> (1.35f * qScale) to qScale
            VideoAspectMode.RATIO_16_9 -> (1.12f * qScale) to qScale
            VideoAspectMode.RATIO_4_3 -> qScale to (1.12f * qScale)
        }
    }

    val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        activity?.isInPictureInPictureMode == true
    } else false

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        showControls = !showControls
                        controlsTick++
                    },
                    onDoubleTap = {
                        val vv = videoViewRef ?: return@detectTapGestures
                        runCatching {
                            if (vv.isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                isPlaying = true
                            }
                            showControls = true
                            controlsTick++
                        }
                    }
                )
            }
    ) {
        // Video surface
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = videoScale.first
                    scaleY = videoScale.second
                },
            factory = { ctx ->
                VideoView(ctx).apply {
                    setMediaController(null)
                    setVideoURI(Uri.fromFile(File(entry.path)))
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        isPrepared = true
                        videoWidth = mp.videoWidth.coerceAtLeast(1)
                        videoHeight = mp.videoHeight.coerceAtLeast(1)
                        durationMs = mp.duration.coerceAtLeast(1)
                        audioSessionId = mp.audioSessionId

                        // Parse audio and embedded subtitle tracks
                        runCatching {
                            val tracks = mp.trackInfo ?: emptyArray()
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

                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        showControls = true
                    }
                    videoViewRef = this
                }
            },
            update = { view ->
                videoViewRef = view
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val sat = if (hdrPlus) (saturation * 1.28f).coerceAtMost(2f) else saturation
                    val cm = ColorMatrix().apply { setSaturation(sat) }
                    val c = contrast * qualityPreset.contrastBoost * (if (hdrPlus) 1.08f else 1.0f)
                    val t = (-0.5f * c + 0.5f) * 255f + (if (hdrPlus) 6f else 0f)
                    val contrastMatrix = ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, t,
                            0f, c, 0f, 0f, t,
                            0f, 0f, c, 0f, t,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                    cm.postConcat(contrastMatrix)
                    view.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)))
                }
            }
        )

        // Subtitle overlay
        if (currentSubtitleText.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = if (showControls && !inPip) 118.dp else 28.dp)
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

        // Auto-hiding HUD controls (hidden in PiP)
        AnimatedVisibility(
            visible = showControls && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000))
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color(0xCC0A0A0C))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            entry.name,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            if (videoWidth > 1 && videoHeight > 1) append("${videoWidth}×${videoHeight}")
                            if (videoFpsLabel.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append(videoFpsLabel)
                            }
                            if (hdrPlus) {
                                if (isNotEmpty()) append(" • ")
                                append("HDR+")
                            }
                            if (refreshMode != RefreshRateMode.AUTO) {
                                if (isNotEmpty()) append(" • ")
                                append(refreshMode.label)
                            }
                        }
                        if (meta.isNotEmpty()) {
                            Text(meta, color = ENColors.CyanBar, fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    // Rotate Portrait / Landscape
                    VideoIconButton(
                        icon = Icons.Outlined.ScreenRotation,
                        active = isLandscape,
                        onClick = {
                            isLandscape = !isLandscape
                            activity?.requestedOrientation = if (isLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                            controlsTick++
                        }
                    )

                    // Aspect / Stretch cycle
                    VideoIconButton(
                        icon = Icons.Outlined.AspectRatio,
                        active = aspectMode != VideoAspectMode.FIT,
                        onClick = {
                            val all = VideoAspectMode.entries
                            aspectMode = all[(aspectMode.ordinal + 1) % all.size]
                            Toast.makeText(context, "Формат: ${aspectMode.label}", Toast.LENGTH_SHORT).show()
                            controlsTick++
                        }
                    )

                    // PiP (background compact floating window)
                    VideoIconButton(
                        icon = Icons.Outlined.PictureInPictureAlt,
                        active = false,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                runCatching {
                                    val ratio = Rational(
                                        videoWidth.coerceIn(1, 239),
                                        videoHeight.coerceIn(1, 100)
                                    )
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(ratio)
                                        .build()
                                    showControls = false
                                    activity.enterPictureInPictureMode(params)
                                }.onFailure {
                                    Toast.makeText(context, "Режим PiP недоступен на устройстве", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "PiP требует Android 8.0+", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )

                    // Settings gear
                    VideoIconButton(
                        icon = Icons.Outlined.Settings,
                        active = showSettingsSheet,
                        onClick = {
                            showSettingsSheet = true
                            controlsTick++
                        }
                    )
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0x991C1C1E))
                            .border(0.5.dp, ENColors.BorderHero, CircleShape)
                            .clickable {
                                val target = (positionMs - 10_000).coerceAtLeast(0)
                                videoViewRef?.seekTo(target)
                                positionMs = target
                                controlsTick++
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Replay10, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(ENColors.Blue)
                            .clickable {
                                val vv = videoViewRef ?: return@clickable
                                runCatching {
                                    if (vv.isPlaying) {
                                        vv.pause()
                                        isPlaying = false
                                    } else {
                                        vv.start()
                                        isPlaying = true
                                    }
                                    controlsTick++
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0x991C1C1E))
                            .border(0.5.dp, ENColors.BorderHero, CircleShape)
                            .clickable {
                                val target = (positionMs + 10_000).coerceAtMost(durationMs)
                                videoViewRef?.seekTo(target)
                                positionMs = target
                                controlsTick++
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Forward10, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                // Bottom Bar (Seek + quick chips)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color(0xD80A0A0C))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(formatTime(positionMs), color = Color.White, fontSize = 11.5.sp)
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                            onValueChange = {
                                val ms = it.toInt()
                                videoViewRef?.seekTo(ms)
                                positionMs = ms
                                controlsTick++
                            },
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = ENColors.BlueBright,
                                inactiveTrackColor = Color(0x33FFFFFF)
                            )
                        )
                        Text(formatTime(durationMs), color = ENColors.Text2, fontSize = 11.5.sp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VideoQuickChip(
                            text = if (hdrPlus) "HDR+ Вкл" else "HDR+",
                            active = hdrPlus,
                            onClick = {
                                hdrPlus = !hdrPlus
                                controlsTick++
                            }
                        )
                        VideoQuickChip(
                            text = qualityPreset.label.substringBefore(" "),
                            active = qualityPreset != VideoQualityPreset.MAX,
                            onClick = {
                                showQualityDialog = true
                                controlsTick++
                            }
                        )
                        VideoQuickChip(
                            text = refreshMode.label,
                            active = refreshMode != RefreshRateMode.AUTO,
                            onClick = {
                                val modes = listOf(RefreshRateMode.AUTO, RefreshRateMode.HZ_24, RefreshRateMode.HZ_60, RefreshRateMode.HZ_120)
                                refreshMode = modes[(modes.indexOf(refreshMode) + 1) % modes.size]
                                Toast.makeText(context, "Частота экрана: ${refreshMode.label}", Toast.LENGTH_SHORT).show()
                                controlsTick++
                            }
                        )
                        VideoQuickChip(
                            text = "Субтитры",
                            active = subtitlesEnabled,
                            onClick = {
                                subtitlesEnabled = !subtitlesEnabled
                                if (subtitlesEnabled && sidecarCues.isEmpty() && embeddedSubTracks.isEmpty()) {
                                    Toast.makeText(context, "Файл .srt/.vtt рядом с видео не найден", Toast.LENGTH_SHORT).show()
                                }
                                controlsTick++
                            }
                        )
                        VideoQuickChip(
                            text = "Dolby",
                            active = loudnessBoostDb > 0f,
                            onClick = { openDolbyOrEqualizer(context, audioSessionId) }
                        )
                        VideoQuickChip(
                            text = "${playbackSpeed}x",
                            active = playbackSpeed != 1.0f,
                            onClick = {
                                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                val idx = speeds.indexOf(playbackSpeed).coerceAtLeast(0)
                                playbackSpeed = speeds[(idx + 1) % speeds.size]
                                controlsTick++
                            }
                        )
                        ExternalOpenChip { repo.openExternal(entry) }
                    }
                }
            }
        }
    }

    // Video Settings Dialog (OLED Dark Glass)
    if (showSettingsSheet) {
        Dialog(
            onDismissRequest = { showSettingsSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable { showSettingsSheet = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xF51C1C1E))
                        .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(24.dp))
                        .clickable(enabled = false) {}
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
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
                                .background(ENColors.Input)
                                .clickable { showSettingsSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Close, null, tint = ENColors.Text, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Picture / HDR+
                    SettingsSectionTitle("Картинка и HDR+")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HDR+ усиление", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text("Яркость, контраст и насыщенность", color = ENColors.Text2, fontSize = 11.sp)
                        }
                        Switch(
                            checked = hdrPlus,
                            onCheckedChange = { hdrPlus = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = ENColors.Blue, checkedThumbColor = Color.White)
                        )
                    }
                    SliderRow(Icons.Outlined.BrightnessHigh, "Яркость", brightness, 0.05f..1f, ENColors.BlueBright) { brightness = it }
                    SliderRow(Icons.Outlined.Palette, "Цветность", saturation, 0.2f..2f, ENColors.CatVideo) { saturation = it }
                    SliderRow(Icons.Outlined.GraphicEq, "Контраст", contrast, 0.8f..1.6f, ENColors.CyanBar) { contrast = it }

                    // Quality / Resolution preset
                    SettingsSectionTitle("Качество и разрешение")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ENColors.Input)
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                            .clickable { showQualityDialog = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Предпочитаемое разрешение", color = ENColors.Text2, fontSize = 11.sp)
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
                            VideoQuickChip(
                                text = mode.label,
                                active = refreshMode == mode,
                                onClick = { refreshMode = mode }
                            )
                        }
                    }

                    // Aspect mode
                    SettingsSectionTitle("Формат экрана")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoAspectMode.entries.forEach { mode ->
                            VideoQuickChip(
                                text = mode.label,
                                active = aspectMode == mode,
                                onClick = { aspectMode = mode }
                            )
                        }
                    }

                    // Playback speed
                    SettingsSectionTitle("Скорость воспроизведения")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                            VideoQuickChip(
                                text = "${sp}x",
                                active = playbackSpeed == sp,
                                onClick = { playbackSpeed = sp }
                            )
                        }
                    }

                    // Audio Tracks
                    SettingsSectionTitle("Аудиодорожка")
                    if (audioTracks.isEmpty()) {
                        Text("Встроенная единственная аудиодорожка", color = ENColors.Text2, fontSize = 12.sp)
                    } else {
                        audioTracks.forEach { track ->
                            val selected = selectedAudioTrackIdx == track.index
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ENColors.Blue.copy(alpha = 0.25f) else ENColors.Input)
                                    .border(0.5.dp, if (selected) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        runCatching {
                                            mediaPlayerRef?.selectTrack(track.index)
                                            selectedAudioTrackIdx = track.index
                                            Toast.makeText(context, "Выбрано: ${track.label}", Toast.LENGTH_SHORT).show()
                                        }.onFailure {
                                            Toast.makeText(context, "Не удалось переключить дорожку", Toast.LENGTH_SHORT).show()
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

                    // Dolby Atmos & Sound Boost
                    SettingsSectionTitle("Dolby Atmos и звук")
                    SliderRow(Icons.Outlined.VolumeUp, "Усиление", loudnessBoostDb / 12f, 0f..1f, ENColors.Success) {
                        loudnessBoostDb = it * 12f
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ENColors.Blue)
                            .clickable { openDolbyOrEqualizer(context, audioSessionId) }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.GraphicEq, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Открыть Dolby Atmos / Эквалайзер", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    // Subtitles
                    SettingsSectionTitle("Субтитры")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Показать субтитры", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text(
                                sidecarSubName ?: if (embeddedSubTracks.isNotEmpty()) "Встроенные дорожки: ${embeddedSubTracks.size}" else "Добавьте .srt/.vtt рядом с видео",
                                color = ENColors.Text2,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = subtitlesEnabled,
                            onCheckedChange = { subtitlesEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = ENColors.Blue, checkedThumbColor = Color.White)
                        )
                    }
                    if (embeddedSubTracks.isNotEmpty()) {
                        embeddedSubTracks.forEach { st ->
                            val selected = selectedEmbeddedSubIdx == st.index && subtitlesEnabled
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ENColors.Blue.copy(alpha = 0.25f) else ENColors.Input)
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

    // Quality Preset Dialog (like screenshot 1798401929591.png)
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
                Text(
                    "Предпочитаемое разрешение видео",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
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
                                Toast.makeText(context, "Режим: ${preset.label}", Toast.LENGTH_SHORT).show()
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
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(ENColors.BlueBright)
                                )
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
private fun VideoIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (active) ENColors.Blue.copy(alpha = 0.35f) else Color(0x661C1C1E))
            .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (active) ENColors.BlueBright else Color.White, modifier = Modifier.size(19.dp))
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
private fun SettingsSectionTitle(title: String) {
    Text(title, color = ENColors.CyanBar, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun SliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
fun ArchiveViewerScreen(entry: FileEntry, repo: StorageRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember(entry.path) { mutableStateOf<List<Triple<String, Long, Boolean>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(entry.path) { items = repo.listZipContents(entry.path) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${items.size} объектов в архиве", color = ENColors.Text2, fontSize = 12.5.sp)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(ENColors.Blue)
                    .clickable(enabled = !busy) {
                        busy = true
                        scope.launch {
                            val ok = repo.extractZip(entry.path)
                            busy = false
                            Toast.makeText(context, if (ok) "Всё распаковано" else "Ошибка распаковки", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(if (busy) "Распаковка..." else "Распаковать всё", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items) { (name, size, isDir) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ENColors.Card)
                        .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.FolderZip, null, tint = ENColors.CatVideo, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, color = ENColors.Text, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (isDir) "Папка" else StorageRepository.formatSize(size), color = ENColors.Text2, fontSize = 10.5.sp)
                    }
                    if (!isDir) {
                        Icon(
                            Icons.Outlined.Download,
                            null,
                            tint = ENColors.BlueBright,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable {
                                    scope.launch {
                                        val ok = repo.extractSingleZipEntry(entry.path, name)
                                        Toast.makeText(context, if (ok) "Извлечено: ${File(name).name}" else "Ошибка", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(5.dp)
                        )
                    }
                }
            }
        }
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
