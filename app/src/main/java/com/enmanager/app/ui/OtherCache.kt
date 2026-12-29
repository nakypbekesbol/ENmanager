package com.enmanager.app.ui

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class AppCache(val pkg: String, val name: String, val bytes: Long, val icon: ImageBitmap?)

private fun hasUsageAccess(context: Context): Boolean {
    val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    @Suppress("DEPRECATION")
    val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    return mode == AppOpsManager.MODE_ALLOWED
}

/** Размер кэша каждого приложения по данным системы (Android 8+) */
private fun loadCaches(context: Context): List<AppCache> {
    if (Build.VERSION.SDK_INT < 26) return emptyList()
    val pm = context.packageManager
    val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
    return pm.getInstalledApplications(0).mapNotNull { info ->
        if (info.packageName == context.packageName) return@mapNotNull null
        val bytes = runCatching {
            stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, info.packageName, Process.myUserHandle()).cacheBytes
        }.getOrDefault(0L)
        if (bytes <= 0L) null else info to bytes
    }.sortedByDescending { it.second }.map { (info, bytes) ->
        AppCache(
            info.packageName,
            info.loadLabel(pm).toString(),
            bytes,
            runCatching { info.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        )
    }
}

@Composable
internal fun OtherCacheCard(registry: LiquidGlassRegistry, density: Float) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(hasUsageAccess(context)) }
    var apps by remember { mutableStateOf<List<AppCache>?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    // Ждём возврата из настроек с выданным доступом
    LaunchedEffect(Unit) {
        while (!allowed) {
            delay(700)
            allowed = hasUsageAccess(context)
        }
    }
    LaunchedEffect(allowed, tick) {
        if (allowed) apps = withContext(Dispatchers.IO) { loadCaches(context) }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }
    fun open(intent: Intent) {
        runCatching { launcher.launch(intent) }
            .onFailure { Toast.makeText(context, "Телефон не поддерживает это действие", Toast.LENGTH_SHORT).show() }
    }

    Column(Modifier.fillMaxWidth().glass(registry, "card_other_cache", density, 24.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandIcon(Brand.APPS, 40.dp)
                Column(Modifier.padding(start = 10.dp)) {
                    Text("Кэш других приложений", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    apps?.let { list ->
                        Text(StorageRepository.formatSize(list.sumOf { it.bytes }), color = Color(0xFF6FD6FF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val list = apps
            when {
                Build.VERSION.SDK_INT < 26 -> Note("Доступно начиная с Android 8")
                !allowed -> {
                    Note("Нужен доступ к статистике использования. Найдите ENmanager и включите его.")
                    Pill("Разрешить доступ") { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                }
                list == null -> Note("Подсчёт кэша…")
                list.isEmpty() -> Note("Кэш не найден")
                else -> {
                    list.take(15).forEach { app ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")))
                                }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val icon = app.icon
                            if (icon != null) Image(icon, null, Modifier.size(36.dp)) else BrandIcon(Brand.APPS, 36.dp)
                            Text(app.name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                            Text(StorageRepository.formatSize(app.bytes), color = Color(0xFF6FD6FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= 30 && allowed && !apps.isNullOrEmpty()) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(ENColors.Border))
            Box(
                Modifier.fillMaxWidth()
                    .clickable { open(Intent(StorageManager.ACTION_CLEAR_APP_CACHE)) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Очистить весь кэш", color = ENColors.BlueBright, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = Color(0xFFD5DEEC), fontSize = 12.5.sp)
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
        Text(
            text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.background(Color(0x40FFFFFF), CircleShape).clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 11.dp)
        )
    }
}
