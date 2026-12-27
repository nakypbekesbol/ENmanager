package com.enmanager.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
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
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

@Composable
fun PhotoViewerScreen(entry: FileEntry, repo: StorageRepository) {
    var bmp by remember(entry.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.path) {
        bmp = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(entry.path) }.getOrNull()
        }
    }
    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (bmp != null) {
                Image(
                    bitmap = bmp!!.asImageBitmap(),
                    contentDescription = entry.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                CircularProgressIndicator(color = ENColors.BlueBright)
            }
        }
        ViewerBottomBar(
            meta = "${StorageRepository.formatSize(entry.sizeBytes)}" +
                (bmp?.let { " • ${it.width}×${it.height}" } ?: ""),
            onOpenExternal = { repo.openExternal(entry) }
        )
    }
}

@Composable
fun AudioPlayerScreen(entry: FileEntry, repo: StorageRepository) {
    var art by remember(entry.path) { mutableStateOf<Bitmap?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var posMs by remember { mutableIntStateOf(0) }

    val player = remember(entry.path) {
        MediaPlayer().apply {
            runCatching {
                setDataSource(entry.path)
                prepare()
                start()
            }
        }
    }

    LaunchedEffect(entry.path) {
        art = repo.loadThumbnail(entry.path)
        durationMs = runCatching { player.duration }.getOrDefault(0).coerceAtLeast(1)
        isPlaying = runCatching { player.isPlaying }.getOrDefault(false)
        while (true) {
            if (runCatching { player.isPlaying }.getOrDefault(false)) {
                posMs = runCatching { player.currentPosition }.getOrDefault(0)
                isPlaying = true
            } else {
                isPlaying = false
            }
            delay(300)
        }
    }

    DisposableEffect(entry.path) {
        onDispose {
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (art != null) {
                Image(
                    bitmap = art!!.asImageBitmap(),
                    contentDescription = entry.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(Icons.Outlined.AudioFile, null, tint = ENColors.CatAudio, modifier = Modifier.size(64.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(entry.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        Slider(
            value = posMs.toFloat().coerceIn(0f, durationMs.toFloat()),
            onValueChange = {
                posMs = it.toInt()
                runCatching { player.seekTo(posMs) }
            },
            valueRange = 0f..durationMs.toFloat(),
            colors = SliderDefaults.colors(thumbColor = ENColors.BlueBright, activeTrackColor = ENColors.Blue)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(posMs), color = ENColors.Text2, fontSize = 11.5.sp)
            Text(formatTime(durationMs), color = ENColors.Text2, fontSize = 11.5.sp)
        }
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(ENColors.Blue)
                .clickable {
                    runCatching {
                        if (player.isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else {
                            player.start()
                            isPlaying = true
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                null,
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        ExternalOpenChip { repo.openExternal(entry) }
    }
}

@Composable
fun VideoPlayerScreen(entry: FileEntry, repo: StorageRepository) {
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
                }
            )
        }
        ViewerBottomBar(
            meta = StorageRepository.formatSize(entry.sizeBytes),
            onOpenExternal = { repo.openExternal(entry) }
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
            Text(
                text = content,
                color = ENColors.Text,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        ViewerBottomBar(
            meta = StorageRepository.formatSize(entry.sizeBytes),
            onOpenExternal = { repo.openExternal(entry) }
        )
    }
}

@Composable
fun ArchiveViewerScreen(entry: FileEntry, repo: StorageRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember(entry.path) { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(entry.path) {
        items = repo.listZipContents(entry.path)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${items.size} файлов в архиве", color = ENColors.Text2, fontSize = 12.5.sp)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(ENColors.Blue)
                    .clickable(enabled = !busy) {
                        busy = true
                        scope.launch {
                            val ok = repo.extractZip(entry.path)
                            busy = false
                            Toast.makeText(context, if (ok) "Архив распакован" else "Ошибка распаковки", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(if (busy) "Распаковка..." else "Распаковать сюда", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(items) { (name, size) ->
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
                    Text(name, color = ENColors.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(StorageRepository.formatSize(size), color = ENColors.Text2, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ViewerBottomBar(meta: String, onOpenExternal: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ENColors.TopBar)
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}
