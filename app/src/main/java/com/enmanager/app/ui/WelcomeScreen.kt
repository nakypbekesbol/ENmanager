package com.enmanager.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private const val PREFS = "welcome_prefs"
private const val KEY_DONE = "welcome_done"

fun isWelcomeDone(context: Context): Boolean =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)

private fun granted(context: Context, permissions: Array<String>): Boolean =
    permissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

private val galleryPermissions: Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private val audioPermissions: Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun filesGranted(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else granted(context, arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE))

private fun openSettings(context: Context, action: String) {
    val intent = Intent(action, Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(intent) }
}

@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var gallery by remember { mutableStateOf(granted(context, galleryPermissions)) }
    var audio by remember { mutableStateOf(granted(context, audioPermissions)) }
    var files by remember { mutableStateOf(filesGranted(context)) }

    // Обновляем галочки после возврата из системных настроек
    LaunchedEffect(Unit) {
        while (true) {
            gallery = granted(context, galleryPermissions)
            audio = granted(context, audioPermissions)
            files = filesGranted(context)
            delay(500)
        }
    }

    // Если система больше не показывает запрос, открываем настройки приложения
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { !it } && System.currentTimeMillis() - askedAt < 400) {
            openSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
    }
    fun ask(permissions: Array<String>) {
        askedAt = System.currentTimeMillis()
        launcher.launch(permissions)
    }

    val allGranted = gallery && audio && files

    val registry = remember { LiquidGlassRegistry() }
    val density = LocalDensity.current.density
    val backdrop = remember { zigzagBackdrop() }
    val version = registry.version
    val count = listOf(files, gallery, audio).count { it }

    Box(Modifier.fillMaxSize().onGloballyPositioned { registry.rootOffset = it.positionInRoot() }) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
            update = { view ->
                @Suppress("UNUSED_VARIABLE")
                val v = version
                view.crispBackdrop = true
                view.setStaticBackdrop(backdrop)
                view.invalidate()
            }
        )
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ENAppIcon(Modifier.size(96.dp))
            Text("Добро пожаловать", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Разрешено $count из 3", color = Color(0xFFEADFD6), fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            PermissionRow(registry, "w_files", density, "Все файлы", "Папки и документы", Brand.FOLDER, files) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    openSettings(context, Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                } else {
                    ask(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE))
                }
            }
            PermissionRow(registry, "w_gallery", density, "Галерея", "Фото и видео", Brand.PHOTO, gallery) { ask(galleryPermissions) }
            PermissionRow(registry, "w_audio", density, "Музыка", "Песни и записи", Brand.AUDIO, audio) { ask(audioPermissions) }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().height(60.dp)
                    .glass(registry, "w_next", density, 30.dp)
                    .background(if (allGranted) Brush.verticalGradient(listOf(Color(0xE6FFC58A), Color(0xE6E07A35))) else SolidColor(Color.Transparent))
                    .clickable(enabled = allGranted) {
                        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()
                        onDone()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("Далее", color = if (allGranted) Color(0xFF2A1408) else Color(0x80FFFFFF), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    registry: LiquidGlassRegistry, id: String, density: Float,
    title: String, sub: String, kind: Brand, isGranted: Boolean, onAllow: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .glass(registry, id, density, 26.dp, if (isGranted) null else onAllow)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandIcon(kind, 48.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = Color(0xFFEADFD6), fontSize = 12.sp)
        }
        if (isGranted) {
            Icon(Icons.Rounded.CheckCircle, "Разрешено", tint = Color(0xFF5BE38A), modifier = Modifier.size(28.dp))
        } else {
            Text(
                "Разрешить", color = Color(0xFF2A1408), fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).background(Color(0xF2FFFFFF)).padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}
