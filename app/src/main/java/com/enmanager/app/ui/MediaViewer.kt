package com.enmanager.app.ui

import android.app.Activity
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

@Composable
fun VideoPlayerScreen(entry: FileEntry, repo: StorageRepository) {
    val context = LocalContext.current
    val activity = context as? Activity
    var brightness by remember { mutableFloatStateOf(0.75f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var hdrPlus by remember { mutableStateOf(false) }

    LaunchedEffect(brightness, hdrPlus) {
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = if (hdrPlus) maxOf(brightness, 0.95f) else brightness
            win.attributes = lp
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = -1f
                win.attributes = lp
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val mc = MediaController(ctx)
                        mc.setAnchorView(this)
                        setMediaController(mc)
                        setVideoURI(Uri.fromFile(File(entry.path)))
                        setOnPreparedListener { start() }
                    }
                },
                update = { view ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val sat = if (hdrPlus) (saturation * 1.28f).coerceAtMost(2f) else saturation
                        val cm = ColorMatrix().apply { setSaturation(sat) }
                        if (hdrPlus) {
                            val boost = ColorMatrix(
                                floatArrayOf(
                                    1.08f, 0f, 0f, 0f, 6f,
                                    0f, 1.08f, 0f, 0f, 6f,
                                    0f, 0f, 1.08f, 0f, 6f,
                                    0f, 0f, 0f, 1f, 0f
                                )
                            )
                            cm.postConcat(boost)
                        }
                        view.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)))
                    }
                }
            )
        }

        // Панель: Яркость / Насыщенность / HDR+
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xE6141416))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.BrightnessHigh, null, tint = ENColors.Text2, modifier = Modifier.size(18.dp))
                Text("Яркость", color = ENColors.Text2, fontSize = 11.sp, modifier = Modifier.width(86.dp))
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0.05f..1f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = ENColors.BlueBright, inactiveTrackColor = Color(0x28FFFFFF))
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Palette, null, tint = ENColors.Text2, modifier = Modifier.size(18.dp))
                Text("Насыщенность", color = ENColors.Text2, fontSize = 11.sp, modifier = Modifier.width(86.dp))
                Slider(
                    value = saturation,
                    onValueChange = { saturation = it },
                    valueRange = 0.2f..2f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = ENColors.CatVideo, inactiveTrackColor = Color(0x28FFFFFF))
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (hdrPlus) ENColors.Blue else ENColors.Input)
                        .border(0.5.dp, if (hdrPlus) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(999.dp))
                        .clickable { hdrPlus = !hdrPlus }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(if (hdrPlus) "HDR+ Вкл" else "HDR+", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                ExternalOpenChip { repo.openExternal(entry) }
            }
        }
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
