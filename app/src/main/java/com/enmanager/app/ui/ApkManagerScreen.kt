package com.enmanager.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.InstalledAppInfo
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ApkManagerScreen(
    repo: StorageRepository
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = APK-файлы, 1 = Приложения
    var apkFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var showSystem by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var inspectingPath by remember { mutableStateOf<Pair<String, String>?>(null) } // title to path

    LaunchedEffect(Unit) {
        loading = true
        apkFiles = repo.loadApkFiles()
        apps = repo.loadInstalledAppsBySize()
        loading = false
    }

    val inspecting = inspectingPath
    if (inspecting != null) {
        ApkInspectorDialog(
            repo = repo,
            title = inspecting.first,
            apkPath = inspecting.second,
            onDismiss = { inspectingPath = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("APK-файлы (${apkFiles.size})", "Приложения").forEachIndexed { idx, label ->
                val active = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) ENColors.Blue else ENColors.Card)
                        .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(12.dp))
                        .clickable { activeTab = idx }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (active) Color.White else ENColors.Text2,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (activeTab == 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Сортировка: по размеру APK", color = ENColors.Text2, fontSize = 11.5.sp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (showSystem) Color(0x330A84FF) else ENColors.Input)
                        .clickable { showSystem = !showSystem }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        if (showSystem) "Системные: вкл" else "Только мои",
                        color = if (showSystem) ENColors.BlueBright else ENColors.Text2,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ENColors.BlueBright)
            }
        } else if (activeTab == 0) {
            if (apkFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("APK-файлы не найдены", color = ENColors.Text2, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(apkFiles, key = { it.path }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ENColors.Card)
                                .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                                .clickable { inspectingPath = entry.name to entry.path }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0x2430D158))
                                    .border(0.5.dp, Color(0x4430D158), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Android, null, tint = ENColors.Success, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name, color = ENColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 11.5.sp)
                            }
                            Text("Открыть", color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            val filtered = apps.filter { showSystem || !it.isSystem }
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ENColors.Card)
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                            .clickable { inspectingPath = app.appName to app.sourceDir }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0x260A84FF))
                                .border(0.5.dp, Color(0x40409CFF), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Apps, null, tint = ENColors.BlueBright, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, color = ENColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, color = ENColors.Text3, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            StorageRepository.formatSize(app.apkSizeBytes),
                            color = ENColors.BlueBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkInspectorDialog(
    repo: StorageRepository,
    title: String,
    apkPath: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<Triple<String, Long, Boolean>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    var busy by remember { mutableStateOf(false) }
    var previewTitle by remember { mutableStateOf<String?>(null) }
    var previewText by remember { mutableStateOf("") }

    LaunchedEffect(apkPath) {
        loading = true
        entries = repo.listZipContents(apkPath)
        loading = false
    }

    val folderName = remember(title) { title.removeSuffix(".apk") + "_unpacked" }

    val filtered = entries.filter { (name, _, isDir) ->
        if (isDir) return@filter false
        val matchesQuery = query.isBlank() || name.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            "Ресурсы" -> name.startsWith("res/") || name.startsWith("assets/")
            "DEX" -> name.endsWith(".dex")
            "Manifest" -> name.contains("Manifest", ignoreCase = true) || name.startsWith("META-INF/")
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 28.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF101012))
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Редактор / Обзор APK", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(title, color = ENColors.Text2, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ENColors.Input)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, null, tint = ENColors.Text, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            // Кнопка полной распаковки в Download
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ENColors.Blue)
                    .clickable(enabled = !busy) {
                        scope.launch {
                            busy = true
                            val dir = repo.extractAllZipToDownload(apkPath, folderName)
                            busy = false
                            if (dir != null) {
                                Toast.makeText(context, "Извлечено в Download/${dir.name}", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Не удалось распаковать APK", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (busy) "Извлечение..." else "Распаковать всё в Download",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "Изменённые файлы сохраняются в Download (для переустановки APK требуется подпись).",
                color = ENColors.Text3,
                fontSize = 10.5.sp
            )

            Spacer(Modifier.height(8.dp))

            // Поиск внутри APK
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ENColors.Input)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Search, null, tint = ENColors.Text2, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = TextStyle(color = ENColors.Text, fontSize = 13.sp),
                    cursorBrush = SolidColor(ENColors.BlueBright),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Поиск внутри APK...", color = ENColors.Text3, fontSize = 13.sp)
                        inner()
                    }
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Все", "Ресурсы", "DEX", "Manifest").forEach { tab ->
                    val active = filter == tab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) ENColors.Blue else ENColors.Input)
                            .clickable { filter = tab }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(tab, color = if (active) Color.White else ENColors.Text2, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (loading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ENColors.BlueBright)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.first }) { (name, size, _) ->
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val isTextLike = ext in setOf("txt", "json", "xml", "mf", "sf", "properties", "pro", "kotlin_module", "version", "html", "js", "css")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ENColors.Card)
                                .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isTextLike) {
                                        scope.launch {
                                            previewTitle = name
                                            previewText = repo.readZipEntryText(apkPath, name) ?: "Не удалось прочитать файл"
                                        }
                                    } else {
                                        scope.launch {
                                            val out = repo.extractZipEntryToDownload(apkPath, name, folderName)
                                            if (out != null) {
                                                Toast.makeText(context, "Сохранено: Download/$folderName/${out.name}", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Ошибка извлечения", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (isTextLike) Icons.Outlined.Description else Icons.Outlined.FolderZip,
                                null,
                                tint = if (isTextLike) ENColors.BlueBright else ENColors.Text2,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, color = ENColors.Text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(StorageRepository.formatSize(size), color = ENColors.Text3, fontSize = 10.5.sp)
                            }
                            Icon(
                                Icons.Outlined.Download,
                                null,
                                tint = ENColors.BlueBright,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        scope.launch {
                                            val out = repo.extractZipEntryToDownload(apkPath, name, folderName)
                                            if (out != null) {
                                                Toast.makeText(context, "В Download/$folderName", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Ошибка извлечения", Toast.LENGTH_SHORT).show()
                                            }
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

    val pTitle = previewTitle
    if (pTitle != null) {
        Dialog(onDismissRequest = { previewTitle = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF141416))
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(File(pTitle).name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0A0C))
                        .padding(10.dp)
                ) {
                    Text(
                        previewText,
                        color = Color(0xFFD6E4FF),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ENColors.Blue)
                            .clickable { previewTitle = null }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("Закрыть", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
