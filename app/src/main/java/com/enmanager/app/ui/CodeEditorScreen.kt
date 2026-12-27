package com.enmanager.app.ui

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_EDIT_BYTES = 512L * 1024L

@Composable
fun CodeEditorScreen(entry: FileEntry, repo: StorageRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHtml = remember(entry.name) {
        val lower = entry.name.lowercase()
        lower.endsWith(".html") || lower.endsWith(".htm")
    }

    var text by remember(entry.path) { mutableStateOf("") }
    var loading by remember(entry.path) { mutableStateOf(true) }
    var dirty by remember(entry.path) { mutableStateOf(false) }
    var readOnly by remember(entry.path) { mutableStateOf(false) }
    var truncated by remember(entry.path) { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var htmlPreview by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(entry.path) {
        loading = true
        val (loaded, isTrunc) = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(entry.path)
                if (f.length() > MAX_EDIT_BYTES) {
                    f.readText().take(MAX_EDIT_BYTES.toInt()) to true
                } else {
                    f.readText() to false
                }
            }.getOrElse { "Не удалось прочитать файл" to true }
        }
        text = loaded
        truncated = isTrunc
        if (isTrunc) readOnly = true
        dirty = false
        loading = false
    }

    val matchCount = remember(text, searchQuery) {
        if (searchQuery.isBlank()) 0
        else {
            val q = searchQuery.lowercase()
            val src = text.lowercase()
            var count = 0
            var idx = src.indexOf(q)
            while (idx >= 0) {
                count++
                idx = src.indexOf(q, idx + q.length)
            }
            count
        }
    }

    val lineCount = remember(text) {
        text.count { it == '\n' } + 1
    }

    fun printHtmlToPdf() {
        val wv = webViewRef ?: WebView(context).apply {
            settings.javaScriptEnabled = false
            loadDataWithBaseURL(null, text, "text/html", "UTF-8", null)
        }
        runCatching {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val jobName = entry.name.substringBeforeLast('.', "document")
            val adapter = wv.createPrintDocumentAdapter(jobName)
            pm.print(
                jobName,
                adapter,
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        }.onFailure {
            Toast.makeText(context, "Не удалось открыть печать в PDF", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Панель инструментов редактора
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ENColors.TopBar)
                .border(0.5.dp, ENColors.Border)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dirty) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ENColors.BlueBright)
                )
            }

            SmallToolbarBtn(
                icon = Icons.Outlined.Search,
                active = searchOpen,
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) searchQuery = ""
                }
            )

            SmallToolbarBtn(
                icon = if (readOnly) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                active = readOnly,
                onClick = {
                    if (truncated) {
                        Toast.makeText(context, "Файл слишком большой — только чтение", Toast.LENGTH_SHORT).show()
                    } else {
                        readOnly = !readOnly
                        Toast.makeText(
                            context,
                            if (readOnly) "Только чтение" else "Редактирование включено",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            SmallToolbarBtn(
                icon = Icons.Outlined.Info,
                active = false,
                onClick = {
                    val words = text.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+"))?.size ?: 0
                    Toast.makeText(
                        context,
                        "Строк: $lineCount • Слов: $words • Симв.: ${text.length}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )

            if (isHtml) {
                SmallToolbarBtn(
                    icon = if (htmlPreview) Icons.Outlined.Code else Icons.Outlined.Visibility,
                    active = htmlPreview,
                    onClick = { htmlPreview = !htmlPreview }
                )
                SmallToolbarBtn(
                    icon = Icons.Outlined.PictureAsPdf,
                    active = false,
                    onClick = { printHtmlToPdf() }
                )
            }

            Spacer(Modifier.weight(1f))

            SmallToolbarBtn(
                icon = Icons.Outlined.OpenInNew,
                active = false,
                onClick = { repo.openExternal(entry) }
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!readOnly && dirty) ENColors.Blue else ENColors.Input)
                    .border(
                        0.5.dp,
                        if (!readOnly && dirty) ENColors.BlueBright else ENColors.Border,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = !readOnly && !loading) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    File(entry.path).writeText(text)
                                    true
                                }.getOrDefault(false)
                            }
                            if (ok) {
                                dirty = false
                                Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Ошибка сохранения", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        Icons.Outlined.Save,
                        null,
                        tint = if (!readOnly && dirty) Color.White else ENColors.Text2,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "Сохранить",
                        color = if (!readOnly && dirty) Color.White else ENColors.Text2,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Поиск внутри кода
        if (searchOpen && !htmlPreview) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E131D))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = ENColors.Text, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(ENColors.BlueBright),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ENColors.Input)
                        .border(0.5.dp, ENColors.Border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) {
                            Text("Поиск в коде...", color = ENColors.Text3, fontSize = 12.5.sp)
                        }
                        inner()
                    }
                )
                if (searchQuery.isNotEmpty()) {
                    Text(
                        "$matchCount совп.",
                        color = if (matchCount > 0) ENColors.BlueBright else ENColors.Text3,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    Icons.Outlined.Close,
                    null,
                    tint = ENColors.Text2,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { searchQuery = ""; searchOpen = false }
                        .padding(3.dp)
                )
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Загрузка...", color = ENColors.Text2, fontSize = 13.5.sp)
            }
        } else if (htmlPreview && isHtml) {
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.White),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewClient = WebViewClient()
                        settings.javaScriptEnabled = false
                        webViewRef = this
                        loadDataWithBaseURL(null, text, "text/html", "UTF-8", null)
                    }
                },
                update = { wv ->
                    webViewRef = wv
                    wv.loadDataWithBaseURL(null, text, "text/html", "UTF-8", null)
                }
            )
        } else {
            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF070A10))
                    .verticalScroll(vScroll)
            ) {
                // Колонка номеров строк
                val linesText = remember(lineCount) {
                    (1..lineCount).joinToString("\n")
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(Color(0xFF0C1018))
                        .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 24.dp)
                ) {
                    Text(
                        text = linesText,
                        color = ENColors.Text3,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Box(modifier = Modifier.width(0.5.dp).fillMaxHeight().background(ENColors.Border))

                // Поле кода
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll)
                        .padding(start = 10.dp, end = 14.dp, top = 12.dp, bottom = 24.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = {
                            if (!readOnly) {
                                text = it
                                dirty = true
                            }
                        },
                        readOnly = readOnly,
                        textStyle = TextStyle(
                            color = ENColors.Text,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(ENColors.BlueBright)
                    )
                }
            }
        }

        // Нижняя строка статуса
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ENColors.TopBar)
                .border(0.5.dp, ENColors.Border)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (truncated) "Обрезано до 512 КБ (только чтение)" else "Строк: $lineCount",
                color = ENColors.Text2,
                fontSize = 11.sp
            )
            Text(
                StorageRepository.formatSize(entry.sizeBytes),
                color = ENColors.Text2,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SmallToolbarBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) Color(0x280A84FF) else Color.Transparent)
            .border(0.5.dp, if (active) Color(0x66409CFF) else Color.Transparent, RoundedCornerShape(9.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            null,
            tint = if (active) ENColors.BlueBright else ENColors.Text,
            modifier = Modifier.size(19.dp)
        )
    }
}
