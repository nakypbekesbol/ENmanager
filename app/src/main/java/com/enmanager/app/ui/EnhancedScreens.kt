package com.enmanager.app.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.data.TrashItem
import com.enmanager.app.ui.theme.ENColors

@Composable
fun CloudScreenEnhanced(repo: StorageRepository) {
    data class CloudItem(val name: String, val brand: CloudBrand, val subtitle: String, val url: String)

    val services = listOf(
        CloudItem("Google Диск", CloudBrand.GOOGLE_DRIVE, "drive.google.com", "https://drive.google.com"),
        CloudItem("Яндекс Диск", CloudBrand.YANDEX_DISK, "disk.yandex.ru", "https://disk.yandex.ru"),
        CloudItem("Microsoft OneDrive", CloudBrand.ONEDRIVE, "onedrive.live.com", "https://onedrive.live.com"),
        CloudItem("Dropbox", CloudBrand.DROPBOX, "dropbox.com", "https://www.dropbox.com"),
        CloudItem("Облако Mail.ru", CloudBrand.MAIL_RU, "cloud.mail.ru", "https://cloud.mail.ru"),
        CloudItem("iCloud Drive", CloudBrand.ICLOUD, "icloud.com", "https://www.icloud.com/iclouddrive")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(services) { s ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(16.dp))
                    .clickable { repo.openUrl(s.url) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1B20))
                        .border(0.5.dp, ENColors.BorderBright, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CloudBrandIcon(brand = s.brand, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.name, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(s.subtitle, color = ENColors.Text2, fontSize = 11.5.sp)
                }
                Icon(Icons.Outlined.OpenInNew, null, tint = ENColors.Text3, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun TrashScreenEnhanced(
    items: List<TrashItem>,
    onRestore: (TrashItem) -> Unit,
    onRestoreAll: () -> Unit,
    onDeleteForever: (TrashItem) -> Unit,
    onEmpty: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (items.isNotEmpty()) {
            val totalBytes = items.sumOf { it.sizeBytes }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${items.size} объектов", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(StorageRepository.formatSize(totalBytes), color = ENColors.Text2, fontSize = 11.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x280A84FF))
                            .border(0.5.dp, Color(0x44409CFF), RoundedCornerShape(999.dp))
                            .clickable { onRestoreAll() }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.RestoreFromTrash, null, tint = ENColors.BlueBright, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Восстановить всё", color = ENColors.BlueBright, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x28FF453A))
                            .border(0.5.dp, Color(0x44FF453A), RoundedCornerShape(999.dp))
                            .clickable { onEmpty() }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, null, tint = ENColors.Danger, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Очистить", color = ENColors.Danger, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.DeleteSweep, null, tint = ENColors.Text3, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Корзина пуста", color = ENColors.Text2, fontSize = 14.sp)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ENColors.Card)
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            item.originalName,
                            color = ENColors.Text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${StorageRepository.formatSize(item.sizeBytes)} • ${item.originalPath}",
                            color = ENColors.Text3,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x260A84FF))
                                    .clickable { onRestore(item) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.RestoreFromTrash, null, tint = ENColors.BlueBright, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Восстановить", color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x26FF453A))
                                    .clickable { onDeleteForever(item) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Delete, null, tint = ENColors.Danger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Удалить", color = ENColors.Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransferScreenEnhanced(repo: StorageRepository) {
    val context = LocalContext.current
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Отправить, 1 = Получить
    val tabs = listOf("Фото", "Видео", "Аудио", "Документы", "Архивы", "APK")
    var activeTab by remember { mutableStateOf("Фото") }
    var items by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var sentCount by remember { mutableIntStateOf(0) }
    var sentBytes by remember { mutableStateOf(0L) }

    LaunchedEffect(activeTab) {
        items = when (activeTab) {
            "Фото" -> repo.loadCategoryFiles(FileCategory.PHOTO)
            "Видео" -> repo.loadCategoryFiles(FileCategory.VIDEO)
            "Аудио" -> repo.loadCategoryFiles(FileCategory.AUDIO)
            "Документы" -> repo.loadCategoryFiles(FileCategory.DOC)
            "Архивы" -> repo.loadCategoryFiles(FileCategory.ARCHIVE)
            else -> repo.loadApkFiles()
        }
    }

    val openWifiPanel = {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Не удалось открыть настройки Wi-Fi", Toast.LENGTH_SHORT).show()
        }
    }

    val openHotspotSettings = {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            setClassName("com.android.settings", "com.android.settings.TetherSettings")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure {
                Toast.makeText(context, "Откройте «Точка доступа» в настройках телефона", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Переключатель Отправить / Получить
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Отправить", "Получить").forEachIndexed { idx, label ->
                val active = modeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) ENColors.QTransfer.copy(alpha = 0.22f) else ENColors.Card)
                        .border(0.5.dp, if (active) ENColors.QTransferBorder else ENColors.Border, RoundedCornerShape(12.dp))
                        .clickable { modeTab = idx }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (active) ENColors.QTransfer else ENColors.Text2,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Карточка анализа и быстрого включения Wi-Fi / Точки доступа
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RadarPulseBadge(isHotspot = modeTab == 1)
            Spacer(Modifier.height(8.dp))
            Text(
                if (modeTab == 0) "Отправка по Wi-Fi" else "Приём через точку доступа",
                color = Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (modeTab == 0) {
                    "Включите Wi-Fi и выберите файл для передачи"
                } else {
                    "Включите точку доступа, чтобы принять файлы рядом"
                },
                color = ENColors.Text2,
                fontSize = 11.5.sp
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ENColors.QTransferBottom)
                        .border(0.5.dp, ENColors.QTransferBorder, RoundedCornerShape(11.dp))
                        .clickable { openWifiPanel() }
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Wifi, null, tint = ENColors.QTransfer, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Wi-Fi", color = ENColors.QTransfer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0x260A84FF))
                        .border(0.5.dp, Color(0x44409CFF), RoundedCornerShape(11.dp))
                        .clickable { openHotspotSettings() }
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.WifiTethering, null, tint = ENColors.BlueBright, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Точка доступа", color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Анализ передачи
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill("Отправлено", "$sentCount шт.", Modifier.weight(1f))
                StatPill("Объём", StorageRepository.formatSize(sentBytes), Modifier.weight(1f))
                StatPill("В списке", "${items.size}", Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(10.dp))

        if (modeTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val active = tab == activeTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) ENColors.Blue else ENColors.Input)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(tab, color = if (active) Color.White else ENColors.Text2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.path }) { entry ->
                    val icon = when (activeTab) {
                        "Фото" -> Icons.Outlined.Image
                        "Видео" -> Icons.Outlined.Movie
                        "Аудио" -> Icons.Outlined.MusicNote
                        "Архивы" -> Icons.Outlined.FolderZip
                        "APK" -> Icons.Outlined.Android
                        else -> Icons.Outlined.Description
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ENColors.Card)
                            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                            .clickable {
                                sentCount += 1
                                sentBytes += entry.sizeBytes
                                repo.shareEntry(entry)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, null, tint = ENColors.QTransfer, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, color = ENColors.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 11.sp)
                        }
                        Icon(Icons.Outlined.Share, null, tint = ENColors.BlueBright, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Android 10+ не позволяет приложениям включать точку доступа без участия пользователя. Нажмите «Точка доступа» выше, чтобы открыть системный переключатель.",
                    color = ENColors.Text2,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
private fun RadarPulseBadge(isHotspot: Boolean) {
    val transition = rememberInfiniteTransition(label = "radar")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val accent = if (isHotspot) ENColors.BlueBright else ENColors.QTransfer
    Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = (1f - pulse) * 0.65f),
                radius = (size.minDimension / 2f) * pulse,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = accent.copy(alpha = 0.16f),
                radius = size.minDimension * 0.34f
            )
        }
        Icon(
            if (isHotspot) Icons.Outlined.WifiTethering else Icons.Outlined.Wifi,
            null,
            tint = accent,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x14FFFFFF))
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = ENColors.Text3, fontSize = 10.sp, maxLines = 1)
    }
}
