package com.enmanager.app.ui

import android.content.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.enmanager.app.ui.theme.ENColors
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository

private data class Node(val path: String, val name: String, val dir: Boolean, val size: Long, val depth: Int)

@Composable
fun ArchiveViewerScreen(entry: FileEntry, repo: StorageRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var all by remember(entry.path) { mutableStateOf<List<Node>>(emptyList()) }
    var open by remember(entry.path) { mutableStateOf(setOf<String>()) }
    var code by remember(entry.path) { mutableStateOf<Pair<String, String>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(entry.path) {
        val map = HashMap<String, Node>()
        repo.listZipContents(entry.path).forEach { (raw, size, isDir) ->
            val parts = raw.trimEnd('/').split('/')
            parts.indices.forEach { i ->
                val path = parts.take(i + 1).joinToString("/")
                val dir = i < parts.lastIndex || isDir
                if (path !in map) map[path] = Node(if (dir) path else raw, parts[i], dir, if (dir) 0L else size, i)
            }
        }
        val kids = map.entries.groupBy { it.key.substringBeforeLast('/', "") }
        val out = ArrayList<Node>()
        fun walk(parent: String) {
            kids[parent].orEmpty().sortedWith(compareBy({ !it.value.dir }, { it.value.name.lowercase() })).forEach {
                out.add(it.value)
                if (it.value.dir) walk(it.key)
            }
        }
        walk("")
        all = out
    }

    fun tap(n: Node) {
        if (n.dir) { open = if (n.path in open) open - n.path else open + n.path; return }
        scope.launch {
            if (n.name.substringAfterLast('.').lowercase() in setOf("apk", "xapk", "apks", "apkm")) {
                busy = true
                val f = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = File(context.cacheDir, "zip_" + n.name)
                        ZipFile(entry.path).use { zf ->
                            zf.getInputStream(zf.getEntry(n.path)).use { i -> out.outputStream().use { i.copyTo(it) } }
                        }
                        out
                    }.getOrNull()
                }
                busy = false
                if (f != null) InstallRequest.file = f
                else Toast.makeText(context, "Не удалось открыть APK", Toast.LENGTH_SHORT).show()
            } else {
                val text: String? = repo.readZipEntryText(entry.path, n.path)
                if (text == null || text.contains(0.toChar()))
                    Toast.makeText(context, "Этот файл нельзя показать как текст", Toast.LENGTH_SHORT).show()
                else code = n.name to text
            }
        }
    }

    code?.let { (name, text) ->
        androidx.activity.compose.BackHandler { code = null }
        Column(Modifier.fillMaxSize()) {
            Text("‹  $name", color = ENColors.BlueBright, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().clickable { code = null }.padding(14.dp))
            val lines = remember(text) { text.lines() }
            val scroll = rememberScrollState()
            LazyColumn(Modifier.weight(1f).horizontalScroll(scroll).padding(horizontal = 10.dp)) {
                items(lines.size) { i ->
                    Row {
                        Text("${i + 1}", color = ENColors.Text3, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(40.dp))
                        Text(lines[i], color = ENColors.Text, fontSize = 11.sp, fontFamily = FontFamily.Monospace, softWrap = false)
                    }
                }
            }
        }
        return
    }

    val visible = all.filter { n ->
        val parts = n.path.trimEnd('/').split('/')
        (1 until parts.size).all { parts.take(it).joinToString("/") in open }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(if (busy) "Подождите..." else "Файлов: ${all.count { !it.dir }}", color = ENColors.Text2, fontSize = 12.5.sp)
            Box(Modifier.clip(RoundedCornerShape(999.dp)).background(ENColors.Blue).clickable(enabled = !busy) {
                busy = true
                scope.launch {
                    val ok = repo.extractZip(entry.path)
                    busy = false
                    Toast.makeText(context, if (ok) "Всё распаковано" else "Ошибка распаковки", Toast.LENGTH_SHORT).show()
                }
            }.padding(horizontal = 14.dp, vertical = 8.dp)) { Text("Распаковать всё", color = Color.White, fontSize = 12.sp) }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 14.dp).liquidPanel(RoundedCornerShape(18.dp))) {
            items(visible) { n ->
                val ext = n.name.substringAfterLast('.', "").uppercase()
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !busy) { tap(n) }
                        .padding(start = (10 + n.depth * 14).dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (n.dir) (if (n.path in open) "▾ 📂" else "▸ 📁") else ext.take(4).ifEmpty { "?" },
                        color = if (ext == "APK") ENColors.Success else ENColors.BlueBright,
                        fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp)
                    )
                    Text(n.name, color = ENColors.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (!n.dir) Text(StorageRepository.formatSize(n.size), color = ENColors.Text2, fontSize = 10.sp)
                }
            }
        }
    }
}
