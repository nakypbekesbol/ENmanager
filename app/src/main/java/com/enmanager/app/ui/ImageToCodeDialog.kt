package com.enmanager.app.ui

import android.os.Environment
import android.util.Base64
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class ImageCodeFormat(val label: String, val ext: String) {
    BASE64("Base64", "txt"),
    DATA_URI("Data URI", "txt"),
    HTML_IMG("HTML <img>", "html"),
    CSS_BG("CSS", "css"),
    MARKDOWN("Markdown", "md"),
    KOTLIN_HEX("Kotlin Hex", "kt")
}

private const val MAX_IMAGE_CODE_BYTES = 2L * 1024L * 1024L
private const val PREVIEW_CHAR_LIMIT = 1400

@Composable
fun ImageToCodeDialog(
    entry: FileEntry,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedFormat by remember { mutableStateOf(ImageCodeFormat.DATA_URI) }
    var fullCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(entry.path, selectedFormat) {
        isLoading = true
        errorMessage = null
        val result = withContext(Dispatchers.IO) {
            val file = File(entry.path)
            if (!file.exists() || !file.isFile) {
                return@withContext Result.failure<String>(IllegalStateException("Файл не найден"))
            }
            if (file.length() > MAX_IMAGE_CODE_BYTES) {
                return@withContext Result.failure<String>(
                    IllegalStateException("Изображение больше 2 МБ (${StorageRepository.formatSize(file.length())})")
                )
            }
            runCatching {
                val bytes = file.readBytes()
                val mime = guessImageMime(file.name)
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                when (selectedFormat) {
                    ImageCodeFormat.BASE64 -> b64
                    ImageCodeFormat.DATA_URI -> "data:$mime;base64,$b64"
                    ImageCodeFormat.HTML_IMG -> "<img src=\"data:$mime;base64,$b64\" alt=\"${file.nameWithoutExtension}\" />"
                    ImageCodeFormat.CSS_BG -> "background-image: url(\"data:$mime;base64,$b64\");"
                    ImageCodeFormat.MARKDOWN -> "[data:$mime;base64,$b64]"
                    ImageCodeFormat.KOTLIN_HEX -> buildKotlinByteArray(bytes, file.nameWithoutExtension)
                }
            }
        }
        result.onSuccess { code ->
            fullCode = code
        }.onFailure { err ->
            fullCode = ""
            errorMessage = err.message ?: "Не удалось преобразовать изображение"
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF141416))
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Фото в код", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        entry.name,
                        color = ENColors.Text2,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImageCodeFormat.entries.forEach { fmt ->
                    val active = fmt == selectedFormat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) ENColors.Blue else ENColors.Input)
                            .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(999.dp))
                            .clickable { selectedFormat = fmt }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            fmt.label,
                            color = if (active) Color.White else ENColors.Text2,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 280.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A0A0C))
                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(
                            color = ENColors.BlueBright,
                            modifier = Modifier.size(28.dp).align(Alignment.Center),
                            strokeWidth = 2.5.dp
                        )
                    }
                    errorMessage != null -> {
                        Text(
                            errorMessage ?: "",
                            color = ENColors.Danger,
                            fontSize = 12.5.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        val preview = if (fullCode.length > PREVIEW_CHAR_LIMIT) {
                            fullCode.take(PREVIEW_CHAR_LIMIT) + "\n\n... (всего ${fullCode.length} символов)"
                        } else {
                            fullCode
                        }
                        Text(
                            text = preview,
                            color = Color(0xFFD6E4FF),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                }
            }

            if (!isLoading && errorMessage == null && fullCode.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Символов: ${fullCode.length} • При копировании и сохранении используется полный код",
                    color = ENColors.Text2,
                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (fullCode.isNotEmpty()) ENColors.Blue else ENColors.Input)
                        .clickable(enabled = fullCode.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(fullCode))
                            Toast.makeText(context, "Код скопирован (${fullCode.length} симв.)", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Копировать", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ENColors.Input)
                        .border(0.5.dp, ENColors.BorderBright, RoundedCornerShape(12.dp))
                        .clickable(enabled = fullCode.isNotEmpty()) {
                            val saved = saveCodeToDownload(entry.name, selectedFormat, fullCode)
                            if (saved != null) {
                                Toast.makeText(context, "Сохранено в Download/${saved.name}", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Не удалось сохранить файл", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Save, null, tint = ENColors.Text, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("В Download", color = ENColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun guessImageMime(name: String): String {
    return when (name.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        else -> "image/jpeg"
    }
}

private fun buildKotlinByteArray(bytes: ByteArray, rawName: String): String {
    val safeName = rawName.replace(Regex("[^a-zA-Z0-9_]"), "_").ifEmpty { "image" }
    val sb = StringBuilder()
    sb.append("val image_").append(safeName).append(" = byteArrayOf(\n    ")
    val previewLimit = minOf(bytes.size, 4096)
    for (i in 0 until previewLimit) {
        val hex = String.format("0x%02X", bytes[i].toInt() and 0xFF)
        sb.append(hex).append(".toByte()")
        if (i != previewLimit - 1) {
            sb.append(if ((i + 1) % 6 == 0) ",\n    " else ", ")
        }
    }
    if (bytes.size > previewLimit) {
        sb.append("\n    // показано первых $previewLimit из ${bytes.size} байт")
    }
    sb.append("\n)")
    return sb.toString()
}

private fun saveCodeToDownload(originalName: String, format: ImageCodeFormat, code: String): File? {
    return runCatching {
        val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dl.exists()) dl.mkdirs()
        val base = originalName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ._-]"), "_")
        var out = File(dl, "${base}_${format.name.lowercase()}.${format.ext}")
        var i = 1
        while (out.exists()) {
            out = File(dl, "${base}_${format.name.lowercase()}_$i.${format.ext}")
            i++
        }
        out.writeText(code)
        out
    }.getOrNull()
}
