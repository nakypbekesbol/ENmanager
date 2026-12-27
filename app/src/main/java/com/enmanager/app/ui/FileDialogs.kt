package com.enmanager.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater

private data class CompressionOption(val label: String, val level: Int)

private val compressionOptions = listOf(
    CompressionOption("Без сжатия", Deflater.NO_COMPRESSION),
    CompressionOption("Быстрое", Deflater.BEST_SPEED),
    CompressionOption("Нормальное", Deflater.DEFAULT_COMPRESSION),
    CompressionOption("Максимальное", Deflater.BEST_COMPRESSION)
)

@Composable
fun ArchiveCreateDialog(
    targets: List<FileEntry>,
    onDismiss: () -> Unit,
    onConfirm: (archiveName: String, compressionLevel: Int, separateArchives: Boolean) -> Unit
) {
    val defaultName = remember(targets) {
        if (targets.size == 1) {
            targets.first().name.substringBeforeLast('.', targets.first().name)
        } else {
            "archive"
        }
    }
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    var selectedLevel by remember { mutableIntStateOf(Deflater.DEFAULT_COMPRESSION) }
    var separate by remember { mutableStateOf(false) }

    AlertDialog(
        containerColor = Color(0xFF1C1C1E),
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.FolderZip, null, tint = ENColors.BlueBright, modifier = Modifier.size(22.dp))
                Text("Создать архив ZIP", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!separate || targets.size <= 1) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text("Имя архива", color = ENColors.Text2, fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Уровень сжатия", color = ENColors.Text2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        compressionOptions.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { opt ->
                                    val active = opt.level == selectedLevel
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) ENColors.Blue else ENColors.Input)
                                            .border(
                                                0.5.dp,
                                                if (active) ENColors.BlueBright else ENColors.Border,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable { selectedLevel = opt.level }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            opt.label,
                                            color = if (active) Color.White else ENColors.Text2,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (targets.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { separate = !separate }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = separate,
                            onCheckedChange = { separate = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = ENColors.Blue,
                                uncheckedColor = ENColors.Text2
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Каждый файл в отдельный архив",
                            color = ENColors.Text,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = name.trim().removeSuffix(".zip").ifBlank { defaultName }
                    onConfirm(clean, selectedLevel, separate && targets.size > 1)
                }
            ) {
                Text("Создать", color = ENColors.BlueBright, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = ENColors.Text2)
            }
        }
    )
}

@Composable
fun FileInfoDialog(
    entry: FileEntry,
    isStarred: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateStr = remember(entry.lastModified) {
        if (entry.lastModified > 0L) {
            SimpleDateFormat("dd.MM.yyyy • HH:mm", Locale.getDefault()).format(Date(entry.lastModified))
        } else {
            "—"
        }
    }
    val typeStr = if (entry.isDirectory) {
        "Папка"
    } else {
        entry.name.substringAfterLast('.', "Файл").uppercase()
    }
    val sizeStr = if (entry.isDirectory) {
        "${entry.childCount} эл."
    } else {
        StorageRepository.formatSize(entry.sizeBytes)
    }

    AlertDialog(
        containerColor = Color(0xFF1C1C1E),
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Info, null, tint = ENColors.BlueBright, modifier = Modifier.size(22.dp))
                Text("Свойства", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Имя", entry.name)
                InfoRow("Тип", typeStr)
                InfoRow("Размер", sizeStr)
                InfoRow("Изменён", dateStr)
                InfoRow("Избранное", if (isStarred) "Да" else "Нет")
                InfoRow("Путь", entry.path)

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ENColors.Input)
                        .border(0.5.dp, ENColors.Border, RoundedCornerShape(10.dp))
                        .clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("path", entry.path))
                            Toast.makeText(context, "Путь скопирован", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, tint = ENColors.BlueBright, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Копировать путь", color = ENColors.Text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Готово", color = ENColors.BlueBright, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "$label:",
            color = ENColors.Text2,
            fontSize = 12.5.sp,
            modifier = Modifier.width(84.dp)
        )
        Text(
            value,
            color = ENColors.Text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ConfirmDeleteDialog(
    targets: List<FileEntry>,
    deleteImmediately: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val message = when {
        targets.size == 1 && deleteImmediately ->
            "Удалить «${targets.first().name}» навсегда? Это действие нельзя отменить."
        targets.size == 1 ->
            "Переместить «${targets.first().name}» в корзину?"
        deleteImmediately ->
            "Удалить выбранные объекты (${targets.size}) навсегда? Это действие нельзя отменить."
        else ->
            "Переместить выбранные объекты (${targets.size}) в корзину?"
    }

    AlertDialog(
        containerColor = Color(0xFF1C1C1E),
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Delete, null, tint = ENColors.Danger, modifier = Modifier.size(22.dp))
                Text(
                    if (deleteImmediately) "Удалить навсегда?" else "Переместить в корзину?",
                    color = Color.White,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Text(message, color = ENColors.Text2, fontSize = 13.sp, lineHeight = 19.sp)
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Удалить", color = ENColors.Danger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = ENColors.Text2)
            }
        }
    )
}
