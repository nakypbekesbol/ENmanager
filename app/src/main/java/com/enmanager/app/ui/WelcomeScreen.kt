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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF0B1F3F), Color(0xFF05060A), Color(0xFF24103A))))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        val card = RoundedCornerShape(30.dp)
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Добро пожаловать", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(card)
                    .background(Color(0x1FFFFFFF))
                    .border(0.8.dp, Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x14FFFFFF))), card)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PermissionRow("Все файлы", Icons.Outlined.Folder, Color(0xFF0A84FF), files) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        openSettings(context, Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                    } else {
                        ask(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    }
                }
                PermissionRow("Галерея", Icons.Outlined.Image, Color(0xFFFF9F0A), gallery) { ask(galleryPermissions) }
                PermissionRow("Музыка", Icons.Outlined.MusicNote, Color(0xFFFF375F), audio) { ask(audioPermissions) }
            }
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(if (allGranted) Color(0xFF0A84FF) else Color(0x1FFFFFFF))
                    .clickable(enabled = allGranted) {
                        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()
                        onDone()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("Далее", color = if (allGranted) Color.White else Color(0x66FFFFFF), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, icon: ImageVector, tint: Color, isGranted: Boolean, onAllow: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x14FFFFFF))
            .clickable(enabled = !isGranted, onClick = onAllow)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 12.dp))
        if (isGranted) {
            Icon(Icons.Outlined.CheckCircle, "Разрешено", tint = Color(0xFF30D158), modifier = Modifier.size(28.dp))
        } else {
            Text(
                "Разрешить",
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(Color(0x33FFFFFF)).padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
