package com.enmanager.app.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image as ImageIcon
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class SendItem(
    val key: String,
    val name: String,
    val path: String,
    val size: Long,
    val time: Long = 0L,
    val splits: List<String> = emptyList(),
    val packageName: String? = null
)

internal fun FileEntry.toSendItem() = SendItem(path, name, path, sizeBytes, lastModified)

internal enum class PickerTab(val title: String, val icon: ImageVector) {
    HISTORY("История", Icons.Rounded.History),
    FILES("Файлы", Icons.Rounded.Folder),
    VIDEO("Видео", Icons.Rounded.PlayCircle),
    PHOTO("Фото", Icons.Rounded.ImageIcon),
    APPS("Приложения", Icons.Rounded.Apps),
    MUSIC("Музыка", Icons.Rounded.MusicNote)
}

/** В историю попадает только то, что действительно было отправлено. */
internal object SendHistory {
    private fun prefs(context: Context) = context.getSharedPreferences("send_history", Context.MODE_PRIVATE)

    fun load(context: Context): List<SendItem> = runCatching {
        val array = JSONArray(prefs(context).getString("items", "[]"))
        List(array.length()) {
            val o = array.getJSONObject(it)
            SendItem(
                "history:$it", o.getString("name"), o.getString("path"), o.getLong("size"), o.getLong("time"),
                splits = o.optString("splits").split('\n').filter { s -> s.isNotEmpty() },
                packageName = o.optString("package").ifEmpty { null }
            )
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun add(context: Context, item: SendItem) {
        val old = runCatching { JSONArray(prefs(context).getString("items", "[]")) }.getOrDefault(JSONArray())
        val result = JSONArray().put(
            JSONObject().put("name", item.name).put("path", item.path).put("size", item.size)
                .put("time", System.currentTimeMillis()).put("package", item.packageName ?: "")
                .put("splits", item.splits.joinToString("\n"))
        )
        for (i in 0 until minOf(old.length(), 199)) result.put(old.getJSONObject(i))
        prefs(context).edit().putString("items", result.toString()).apply()
    }
}

@Composable
internal fun TransferPicker(
    repo: StorageRepository,
    startTab: PickerTab,
    selected: MutableMap<String, SendItem>,
    modifier: Modifier,
    onSend: () -> Unit
) {
    var tab by remember { mutableStateOf(startTab) }
    var query by remember { mutableStateOf("") }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).clip(CircleShape).background(ENColors.Input)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, null, tint = ENColors.Text2, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(start = 8.dp)) {
                if (query.isEmpty()) Text("Поиск", color = ENColors.Text2, fontSize = 14.sp)
                BasicTextField(
                    query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp), cursorBrush = SolidColor(ENColors.Blue)
                )
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            PickerTab.entries.forEach {
                val color = if (it == tab) ENColors.Blue else ENColors.Text2
                Column(
                    Modifier.clip(RoundedCornerShape(14.dp)).clickable { tab = it; query = "" }.padding(horizontal = 11.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(it.icon, null, tint = color, modifier = Modifier.size(24.dp))
                    Text(it.title, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Box(Modifier.weight(1f)) {
            when (tab) {
                PickerTab.HISTORY -> HistoryTab(query, selected)
                PickerTab.FILES -> FilesTab(repo, query, selected)
                PickerTab.PHOTO -> MediaTab(repo, FileCategory.PHOTO, query, selected)
                PickerTab.VIDEO -> MediaTab(repo, FileCategory.VIDEO, query, selected)
                PickerTab.APPS -> AppsTab(query, selected)
                PickerTab.MUSIC -> MusicTab(repo, query, selected)
            }
        }

        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(ENColors.Input).clickable { selected.clear() }, contentAlignment = Alignment.Center) {
                Text("${selected.size}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                Modifier.weight(1f).padding(start = 12.dp).height(48.dp).clip(CircleShape)
                    .background(if (selected.isEmpty()) ENColors.Input else ENColors.Blue)
                    .clickable(enabled = selected.isNotEmpty()) { onSend() },
                contentAlignment = Alignment.Center
            ) {
                Text("Отправить", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun MutableMap<String, SendItem>.toggle(item: SendItem) {
    if (containsKey(item.key)) remove(item.key) else put(item.key, item)
}

private fun MutableMap<String, SendItem>.toggleAll(items: List<SendItem>) {
    if (items.all { containsKey(it.key) }) items.forEach { remove(it.key) }
    else items.forEach { put(it.key, it) }
}

@Composable
private fun Check(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Icon(
        if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
        tint = if (on) ENColors.Blue else Color.White.copy(alpha = 0.7f),
        modifier = modifier.size(26.dp).clip(CircleShape).clickable { onClick() }
    )
}

@Composable
private fun Empty(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = ENColors.Text2, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ListRow(item: SendItem, detail: String, on: Boolean, onClick: () -> Unit, onCheck: () -> Unit, leading: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = ENColors.Text2, fontSize = 11.sp, maxLines = 1)
        }
        Check(on, onCheck)
    }
}

@Composable
private fun HistoryTab(query: String, selected: MutableMap<String, SendItem>) {
    val context = LocalContext.current
    val all = remember { SendHistory.load(context) }
    val items = all.filter { it.name.contains(query, true) && (listOf(it.path) + it.splits).all { p -> File(p).exists() } }
    if (items.isEmpty()) {
        Empty("История пуста.\nЗдесь появятся отправленные файлы.")
        return
    }
    val format = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale("ru")) }
    LazyColumn(Modifier.fillMaxSize()) {
        items(items, key = { it.key }) { item ->
            ListRow(
                item, "${StorageRepository.formatSize(item.size)}  •  ${format.format(Date(item.time))}",
                item.key in selected, { selected.toggle(item) }, { selected.toggle(item) }
            ) { Thumb(item, Modifier.size(48.dp)) }
        }
    }
}

@Composable
private fun FilesTab(repo: StorageRepository, query: String, selected: MutableMap<String, SendItem>) {
    if (!repo.hasAllFilesPermission()) {
        val context = LocalContext.current
        Box(Modifier.fillMaxSize().clickable { context.startActivity(repo.buildManageAllFilesIntent()) }) {
            Empty("Нет доступа к файлам.\nНажмите, чтобы разрешить.")
        }
        return
    }
    val root = remember { Environment.getExternalStorageDirectory() }
    var folder by remember { mutableStateOf(root) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(folder) {
        files = withContext(Dispatchers.IO) {
            folder.listFiles()?.filter { !it.name.startsWith(".") }
                ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
        }
    }
    BackHandler(enabled = folder != root) { folder = folder.parentFile ?: root }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Память устройства" + folder.path.removePrefix(root.path).replace("/", "  ›  "),
            color = ENColors.Blue, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable { if (folder != root) folder = folder.parentFile ?: root }.padding(16.dp, 10.dp)
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(files.filter { it.name.contains(query, true) }, key = { it.path }) { file ->
                val directory = file.isDirectory
                val item = SendItem(file.path, file.name, file.path, if (directory) 0L else file.length())
                ListRow(
                    item, if (directory) "Папка" else StorageRepository.formatSize(item.size), item.key in selected,
                    { if (directory) folder = file else selected.toggle(item) }, { selected.toggle(item) }
                ) {
                    if (directory) Icon(Icons.Rounded.Folder, null, tint = ENColors.BlueBright, modifier = Modifier.size(48.dp))
                    else Thumb(item, Modifier.size(48.dp))
                }
            }
        }
    }
}

@Composable
private fun MediaTab(repo: StorageRepository, category: FileCategory, query: String, selected: MutableMap<String, SendItem>) {
    var items by remember(category) { mutableStateOf<List<SendItem>?>(null) }
    var albums by remember(category) { mutableStateOf(false) }
    var opened by remember(category) { mutableStateOf<String?>(null) }
    LaunchedEffect(category) { items = repo.loadCategoryFiles(category).map { it.toSendItem() } }

    val loaded = items
    Column(Modifier.fillMaxSize()) {
        Segments(listOf(category.label, "Альбомы"), if (albums) 1 else 0) { albums = it == 1 }
        if (loaded == null) {
            Empty("Загрузка…")
            return@Column
        }
        val format = remember { SimpleDateFormat("d MMMM yyyy", Locale("ru")) }
        val visible = loaded.filter { it.name.contains(query, true) }
        if (visible.isEmpty()) {
            Empty("Ничего не найдено")
            return@Column
        }
        val groups = remember(visible, albums) {
            visible.groupBy {
                if (albums) File(it.path).parent ?: "" else format.format(Date(it.time))
            }
        }
        LazyVerticalGrid(
            GridCells.Fixed(4), Modifier.fillMaxSize().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            groups.forEach { (group, list) ->
                val expanded = !albums || opened == group
                item(key = "header:$group", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = albums) { opened = if (opened == group) null else group }.padding(6.dp, 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (albums) Thumb(list.first(), Modifier.size(44.dp))
                        Text(
                            "${if (albums) File(group).name else group}  (${list.size})",
                            color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f).padding(start = if (albums) 10.dp else 0.dp)
                        )
                        Check(list.all { it.key in selected }, { selected.toggleAll(list) })
                    }
                }
                if (expanded) items(list, key = { it.key }) { item ->
                    Box(Modifier.aspectRatio(1f).clickable { selected.toggle(item) }) {
                        Thumb(item, Modifier.fillMaxSize())
                        if (category == FileCategory.VIDEO) {
                            Icon(Icons.Rounded.PlayCircle, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(28.dp))
                        }
                        Check(item.key in selected, { selected.toggle(item) }, Modifier.align(Alignment.BottomEnd).padding(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Segments(titles: List<String>, index: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(14.dp, 8.dp).clip(RoundedCornerShape(10.dp)).background(ENColors.Input).padding(2.dp)) {
        titles.forEachIndexed { i, title ->
            Text(
                title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .background(if (i == index) Color(0xFF636366) else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 7.dp)
            )
        }
    }
}

/** Приложения, реально установленные на телефоне (без системных). */
private fun loadApps(context: Context): List<SendItem> {
    val pm = context.packageManager
    return pm.getInstalledApplications(0)
        .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.sourceDir != null }
        .map { info ->
            val splits = info.splitSourceDirs?.toList() ?: emptyList()
            val label = pm.getApplicationLabel(info).toString()
            SendItem(
                "app:${info.packageName}", "${label.replace('/', ' ')}.apk", info.sourceDir,
                (listOf(info.sourceDir) + splits).sumOf { File(it).length() },
                splits = splits, packageName = info.packageName
            )
        }
        .sortedBy { it.name.lowercase() }
}

@Composable
private fun AppsTab(query: String, selected: MutableMap<String, SendItem>) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<SendItem>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { runCatching { loadApps(context) }.getOrDefault(emptyList()) }
    }
    val loaded = apps
    if (loaded == null) {
        Empty("Загрузка…")
        return
    }
    val visible = loaded.filter { it.name.contains(query, true) }
    LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(6.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Сторонние приложения  (${visible.size})", color = ENColors.Text2, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Check(visible.isNotEmpty() && visible.all { it.key in selected }, { selected.toggleAll(visible) })
            }
        }
        items(visible, key = { it.key }) { app ->
            Column(Modifier.clickable { selected.toggle(app) }.padding(4.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Thumb(app, Modifier.size(56.dp))
                    if (app.key in selected) Check(true, { selected.toggle(app) }, Modifier.align(Alignment.BottomEnd))
                }
                Text(app.name.removeSuffix(".apk"), color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(StorageRepository.formatSize(app.size), color = ENColors.Text2, fontSize = 10.sp)
            }
        }
    }
}

/** Частота, разрядность и битрейт читаются из самого файла. */
private fun audioInfo(path: String): String {
    var rate = 0
    var bits = 0
    var bitrate = 0
    runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(path)
            val format = extractor.getTrackFormat(0)
            if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } finally {
            extractor.release()
        }
    }
    runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            if (Build.VERSION.SDK_INT >= 31) {
                bits = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull() ?: 0
            }
        } finally {
            retriever.release()
        }
    }
    return listOfNotNull(
        if (rate > 0) "${(rate / 1000f).toString().removeSuffix(".0").replace('.', ',')} кГц" else null,
        if (bits > 0) "$bits бит" else null,
        if (bitrate > 0) "${bitrate / 1000} кбит/с" else null
    ).joinToString("  •  ")
}

@Composable
private fun MusicTab(repo: StorageRepository, query: String, selected: MutableMap<String, SendItem>) {
    var items by remember { mutableStateOf<List<SendItem>?>(null) }
    LaunchedEffect(Unit) { items = repo.loadCategoryFiles(FileCategory.AUDIO).map { it.toSendItem() } }
    val loaded = items
    if (loaded == null) {
        Empty("Загрузка…")
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(loaded.filter { it.name.contains(query, true) }, key = { it.key }) { item ->
            val info by produceState("", item.path) { value = withContext(Dispatchers.IO) { audioInfo(item.path) } }
            ListRow(
                item, info.ifEmpty { StorageRepository.formatSize(item.size) }, item.key in selected,
                { selected.toggle(item) }, { selected.toggle(item) }
            ) { Thumb(item, Modifier.size(54.dp)) }
        }
    }
}

private val thumbs = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

private val photoTypes = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp")
private val videoTypes = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp")
private val audioTypes = setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus")

@Suppress("DEPRECATION")
private fun loadThumb(context: Context, item: SendItem): Bitmap? = runCatching {
    val ext = item.path.substringAfterLast('.', "").lowercase()
    val file = File(item.path)
    when {
        item.packageName != null -> context.packageManager.getApplicationIcon(item.packageName).toBitmap(128, 128)
        ext in photoTypes -> if (Build.VERSION.SDK_INT >= 29) {
            ThumbnailUtils.createImageThumbnail(file, Size(256, 256), null)
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(item.path, bounds)
            val scale = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / 256)
            BitmapFactory.decodeFile(item.path, BitmapFactory.Options().apply { inSampleSize = scale })
        }
        ext in videoTypes -> if (Build.VERSION.SDK_INT >= 29) {
            ThumbnailUtils.createVideoThumbnail(file, Size(256, 256), null)
        } else {
            ThumbnailUtils.createVideoThumbnail(item.path, MediaStore.Images.Thumbnails.MINI_KIND)
        }
        ext in audioTypes -> {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(item.path)
                retriever.embeddedPicture?.let {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(it, 0, it.size, bounds)
                    val scale = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / 256)
                    BitmapFactory.decodeByteArray(it, 0, it.size, BitmapFactory.Options().apply { inSampleSize = scale })
                }
            } finally {
                retriever.release()
            }
        }
        else -> null
    }
}.getOrNull()

@Composable
internal fun Thumb(item: SendItem, modifier: Modifier) {
    val context = LocalContext.current
    val key = item.packageName ?: item.path
    val bitmap by produceState(thumbs.get(key), key) {
        if (value == null) value = withContext(Dispatchers.IO) { loadThumb(context, item)?.also { thumbs.put(key, it) } }
    }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(ENColors.Input), contentAlignment = Alignment.Center) {
        val current = bitmap
        if (current != null) {
            Image(current.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val ext = item.path.substringAfterLast('.', "").lowercase()
            Icon(if (ext in audioTypes) Icons.Rounded.MusicNote else Icons.Rounded.InsertDriveFile, null, tint = ENColors.Text2)
        }
    }
}
