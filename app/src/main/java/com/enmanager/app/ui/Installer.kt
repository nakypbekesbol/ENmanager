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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.enmanager.app.ui.theme.ENColors
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.*

object InstallRequest { var file by mutableStateOf<File?>(null) }

data class PkgInfo(val label: String, val version: String, val icon: Bitmap?, val installed: Boolean)

/** Название и значок APK; для XAPK/APKS/ZIP читается основной APK внутри. */
fun readPkgInfo(context: Context, file: File): PkgInfo? = runCatching {
    var apk = file
    var temp: File? = null
    if (!file.extension.equals("apk", true)) {
        ZipFile(file).use { zf ->
            val apks = zf.entries().toList().filter { it.name.endsWith(".apk", true) }
            val base = apks.firstOrNull { it.name.substringAfterLast('/') == "base.apk" }
                ?: apks.maxByOrNull { it.size } ?: return null
            temp = File.createTempFile("peek", ".apk", context.cacheDir)
            zf.getInputStream(base).use { i -> temp!!.outputStream().use { i.copyTo(it) } }
            apk = temp!!
        }
    }
    try {
        val pm = context.packageManager
        val p = pm.getPackageArchiveInfo(apk.path, 0) ?: return null
        val a = p.applicationInfo ?: return null
        a.sourceDir = apk.path
        a.publicSourceDir = apk.path
        val bmp = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
        a.loadIcon(pm).apply { setBounds(0, 0, 144, 144); draw(Canvas(bmp)) }
        val installed = runCatching { pm.getPackageInfo(p.packageName, 0) }.isSuccess
        PkgInfo(a.loadLabel(pm).toString(), p.versionName ?: "", bmp, installed)
    } finally { temp?.delete() }
}.getOrNull()

@Composable
fun rememberPkgInfo(file: File): PkgInfo? {
    val context = LocalContext.current
    val info by produceState<PkgInfo?>(null, file.path) {
        value = withContext(Dispatchers.IO) { readPkgInfo(context, file) }
    }
    return info
}

fun Modifier.liquidPanel(shape: Shape): Modifier = clip(shape)
    .background(Brush.verticalGradient(listOf(Color(0x38FFFFFF), Color(0x12FFFFFF))))
    .border(1.dp, Brush.linearGradient(listOf(Color(0xAAFFFFFF), Color(0x12FFFFFF), Color(0x55FFFFFF))), shape)

@Composable
fun InstallHost(onClose: () -> Unit = {}) {
    val file = InstallRequest.file ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val info = rememberPkgInfo(file)
    var busy by remember(file.path) { mutableStateOf(false) }
    val close = { InstallRequest.file = null; onClose() }
    Dialog(onDismissRequest = close) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color(0xE616181F))
                .liquidPanel(RoundedCornerShape(30.dp)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            info?.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(72.dp)) }
            Text(info?.label ?: file.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                listOfNotNull(info?.version?.takeIf { it.isNotEmpty() }?.let { "Версия $it" },
                    com.enmanager.app.data.StorageRepository.formatSize(file.length())).joinToString(" · "),
                color = ENColors.Text2, fontSize = 12.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).liquidPanel(RoundedCornerShape(16.dp)).clickable { close() }.padding(13.dp), Alignment.Center) {
                    Text(if (busy) "Закрыть" else "Отмена", color = Color.White)
                }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(ENColors.Blue)
                        .clickable(enabled = !busy) { busy = true; scope.launch { installSession(context, file); busy = false } }
                        .padding(13.dp), Alignment.Center
                ) {
                    Text(
                        if (busy) "Подготовка..." else if (info?.installed == true) "Обновить" else "Установить",
                        color = Color.White, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
