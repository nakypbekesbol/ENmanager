package com.enmanager.app.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.enmanager.app.data.AccessCheckResult
import com.enmanager.app.data.DataObbMode
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.InstalledAppInfo
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

@Composable
fun ApkManagerScreen(
    repo: StorageRepository,
    onShareToTransfer: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = APK/XAPK/APKS/APKM, 1 = Приложения
    var apkFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var showSystem by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var selectedAppInfo by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var inspectingPath by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showEnginesDialog by remember { mutableStateOf(false) }
    var accessCheck by remember { mutableStateOf(AccessCheckResult(false, false)) }

    var canInstallUnknown by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else true
        )
    }
    var hasStoragePerm by remember { mutableStateOf(repo.hasAllFilesPermission()) }
    var rescanTick by remember { mutableIntStateOf(0) }

    val pickPackageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                installPackageFromUri(context, uri)
            }
        }
    }

    LaunchedEffect(rescanTick) {
        loading = true
        canInstallUnknown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
        hasStoragePerm = repo.hasAllFilesPermission()
        apkFiles = loadAllInstallPackages(repo)
        if (apps.isEmpty() || rescanTick == 0) {
            apps = repo.loadInstalledAppsBySize()
        }
        accessCheck = repo.checkSpecialAccess()
        loading = false
    }

    selectedAppInfo?.let { app ->
        AppInfoSheetDialog(
            app = app,
            onDismiss = { selectedAppInfo = null },
            onOpen = {
                val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                } else {
                    Toast.makeText(context, "Приложение нельзя запустить напрямую", Toast.LENGTH_SHORT).show()
                }
            },
            onBackup = {
                scope.launch {
                    val saved = backupAppToDownload(app)
                    Toast.makeText(
                        context,
                        if (saved != null) "Бэкап сохранён: Download/ENmanager_Backup/${saved.name}" else "Не удалось сделать бэкап",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onShare = {
                val f = File(app.sourceDir)
                if (f.exists()) {
                    shareApkFile(context, f, app.appName)
                    onShareToTransfer?.invoke()
                } else {
                    Toast.makeText(context, "APK-файл недоступен", Toast.LENGTH_SHORT).show()
                }
            },
            onAppSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${app.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            },
            onInspect = {
                selectedAppInfo = null
                inspectingPath = app.appName to app.sourceDir
            },
            onUninstall = {
                selectedAppInfo = null
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.parse("package:${app.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        )
    }

    inspectingPath?.let { (title, path) ->
        ApkInspectorDialog(
            repo = repo,
            title = title,
            apkPath = path,
            onDismiss = { inspectingPath = null }
        )
    }

    if (showEnginesDialog) {
        InstallEnginesDialog(
            currentMode = repo.getDataObbMode(),
            accessCheck = accessCheck,
            onSelectMode = { mode ->
                repo.setDataObbMode(mode)
                scope.launch { accessCheck = repo.checkSpecialAccess() }
            },
            onDismiss = { showEnginesDialog = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Пакеты (${apkFiles.size})", "Приложения").forEachIndexed { idx, label ->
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
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                    .clickable { showEnginesDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Tune, null, tint = ENColors.BlueBright, modifier = Modifier.size(20.dp))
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
                        if (showSystem) "Все приложения" else "Только мои",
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
            // Панель разрешений и выбора файла для установки (в стиле APKCombo / Apple OLED)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xCC1C1C1E))
                    .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Установка APK / XAPK / APKS / APKM",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0x1AFFFFFF))
                            .clickable { rescanTick++ },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Refresh, null, tint = ENColors.BlueBright, modifier = Modifier.size(16.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionStatusPill(
                        label = "Установка",
                        granted = canInstallUnknown,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            }
                        }
                    )
                    PermissionStatusPill(
                        label = "Файлы",
                        granted = hasStoragePerm,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            runCatching {
                                context.startActivity(repo.buildManageAllFilesIntent().apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                })
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ENColors.Success)
                        .clickable {
                            pickPackageLauncher.launch(
                                arrayOf(
                                    "application/vnd.android.package-archive",
                                    "application/zip",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.UploadFile, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Выбрать и установить из файлов",
                        color = Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (apkFiles.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.InstallMobile, null, tint = ENColors.Text3, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("APK / XAPK / APKS / APKM не найдены", color = ENColors.Text2, fontSize = 13.5.sp)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(apkFiles, key = { it.path }) { entry ->
                        val ext = entry.name.substringAfterLast('.', "apk").uppercase()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ENColors.Card)
                                .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                                .clickable {
                                    scope.launch {
                                        installPackageAuto(context, File(entry.path))
                                    }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0x2430D158))
                                    .border(0.5.dp, Color(0x4430D158), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(ext.take(4), color = ENColors.Success, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name, color = ENColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 11.5.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(ENColors.Blue)
                                    .clickable {
                                        scope.launch { installPackageAuto(context, File(entry.path)) }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Установить", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Outlined.FolderZip,
                                null,
                                tint = ENColors.Text2,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { inspectingPath = entry.name to entry.path }
                                    .padding(5.dp)
                            )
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
                    AppListRow(
                        app = app,
                        onOpenInfo = { selectedAppInfo = app },
                        onBackup = {
                            scope.launch {
                                val saved = backupAppToDownload(app)
                                Toast.makeText(
                                    context,
                                    if (saved != null) "Бэкап: Download/ENmanager_Backup/${saved.name}" else "Ошибка бэкапа",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        onShare = {
                            val f = File(app.sourceDir)
                            if (f.exists()) {
                                shareApkFile(context, f, app.appName)
                                onShareToTransfer?.invoke()
                            } else {
                                Toast.makeText(context, "APK-файл недоступен", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onUninstall = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_DELETE).apply {
                                        data = Uri.parse("package:${app.packageName}")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppListRow(
    app: InstalledAppInfo,
    onOpenInfo: () -> Unit,
    onBackup: () -> Unit,
    onShare: () -> Unit,
    onUninstall: () -> Unit
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    val iconBitmap by produceState<Bitmap?>(initialValue = null, key1 = app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(app.packageName)
                drawableToBitmap(drawable)
            }.getOrNull()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
            .clickable { onOpenInfo() }
            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap!!.asImageBitmap(),
                contentDescription = app.appName,
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0x260A84FF))
                    .border(0.5.dp, Color(0x40409CFF), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Apps, null, tint = ENColors.BlueBright, modifier = Modifier.size(21.dp))
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.appName,
                    color = ENColors.Text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (app.isSystem) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Сист.",
                        color = ENColors.Text3,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0x1FFFFFFF))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(app.packageName, color = ENColors.Text3, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Spacer(Modifier.width(8.dp))

        Text(
            StorageRepository.formatSize(app.apkSizeBytes),
            color = ENColors.BlueBright,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.width(2.dp))

        Box {
            Icon(
                Icons.Outlined.MoreVert,
                null,
                tint = ENColors.Text2,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { menuOpen = true }
                    .padding(5.dp)
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = Color(0xF21C1C1E),
                shape = RoundedCornerShape(14.dp)
            ) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Download, null, tint = ENColors.Success) },
                    text = { Text("Бэкап в Download", color = ENColors.Text) },
                    onClick = { menuOpen = false; onBackup() }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Share, null, tint = ENColors.QTransfer) },
                    text = { Text("Поделиться", color = ENColors.Text) },
                    onClick = { menuOpen = false; onShare() }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Info, null, tint = ENColors.BlueBright) },
                    text = { Text("Инфо", color = ENColors.Text) },
                    onClick = { menuOpen = false; onOpenInfo() }
                )
                if (!app.isSystem) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = ENColors.Danger) },
                        text = { Text("Удалить", color = ENColors.Danger) },
                        onClick = { menuOpen = false; onUninstall() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppInfoSheetDialog(
    app: InstalledAppInfo,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onBackup: () -> Unit,
    onShare: () -> Unit,
    onAppSettings: () -> Unit,
    onInspect: () -> Unit,
    onUninstall: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val iconBitmap by produceState<Bitmap?>(initialValue = null, key1 = app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching { drawableToBitmap(context.packageManager.getApplicationIcon(app.packageName)) }.getOrNull()
        }
    }
    val pkgInfo = remember(app.packageName) {
        runCatching {
            context.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        }.getOrNull()
    }
    val versionName = pkgInfo?.versionName ?: "—"
    @Suppress("DEPRECATION")
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo?.longVersionCode ?: 0L else (pkgInfo?.versionCode?.toLong() ?: 0L)
    val df = remember { SimpleDateFormat("dd MMM yyyy", Locale("ru")) }
    val installed = pkgInfo?.firstInstallTime?.takeIf { it > 0L }?.let { df.format(Date(it)) } ?: "—"
    val updated = pkgInfo?.lastUpdateTime?.takeIf { it > 0L }?.let { df.format(Date(it)) } ?: "—"
    val permCount = pkgInfo?.requestedPermissions?.size ?: 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141418))
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!.asImageBitmap(),
                        contentDescription = app.appName,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x260A84FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Apps, null, tint = ENColors.BlueBright, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.appName, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            clipboard.setText(AnnotatedString(app.packageName))
                            Toast.makeText(context, "Имя пакета скопировано", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(app.packageName, color = ENColors.Text2, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.ContentCopy, null, tint = ENColors.Text3, modifier = Modifier.size(13.dp))
                    }
                    Text("v$versionName ($versionCode) • ${StorageRepository.formatSize(app.apkSizeBytes)}", color = ENColors.Text3, fontSize = 11.sp)
                }
                Icon(Icons.Outlined.Close, null, tint = ENColors.Text2, modifier = Modifier.size(28.dp).clip(CircleShape).clickable { onDismiss() }.padding(4.dp))
            }

            Spacer(Modifier.height(8.dp))
            Text("Установлено: $installed • Обновлено: $updated", color = ENColors.Text2, fontSize = 11.5.sp)
            Spacer(Modifier.height(14.dp))

            // 4 быстрых действия
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionTile(Modifier.weight(1f), Icons.Outlined.OpenInNew, "Открыть", ENColors.BlueBright, onOpen)
                QuickActionTile(Modifier.weight(1f), Icons.Outlined.Download, "Бэкап", ENColors.Success, onBackup)
                QuickActionTile(Modifier.weight(1f), Icons.Outlined.Share, "Отправить", ENColors.QTransfer, onShare)
                QuickActionTile(Modifier.weight(1f), Icons.Outlined.Info, "О прил.", ENColors.CatVideo, onAppSettings)
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoFeatureCard(Modifier.weight(1f), Icons.Outlined.Security, "Разрешения", "$permCount разреш.", onAppSettings)
                InfoFeatureCard(Modifier.weight(1f), Icons.Outlined.Code, "Инспектор APK", "Файлы, DEX", onInspect)
            }

            if (!app.isSystem) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x28FF453A))
                        .border(0.5.dp, Color(0x55FF453A), RoundedCornerShape(14.dp))
                        .clickable { onUninstall() }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Delete, null, tint = ENColors.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Удалить приложение", color = ENColors.Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = ENColors.Text, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InfoFeatureCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = ENColors.BlueBright, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = ENColors.Text2, fontSize = 10.5.sp, maxLines = 1)
        }
    }
}

@Composable
private fun InstallEnginesDialog(
    currentMode: DataObbMode,
    accessCheck: AccessCheckResult,
    onSelectMode: (DataObbMode) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF141418))
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Движки установки", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Выберите способ установки APK / XAPK / APKS / APKM.", color = ENColors.Text2, fontSize = 12.sp)

            DataObbMode.entries.forEach { mode ->
                val active = mode == currentMode
                val label = when (mode) {
                    DataObbMode.SAF -> "По умолчанию (PackageInstaller)"
                    DataObbMode.SHIZUKU -> "Shizuku"
                    DataObbMode.ROOT -> "Root (su)"
                }
                val status = when (mode) {
                    DataObbMode.SAF -> if (active) "Активен" else "Резерв"
                    DataObbMode.SHIZUKU -> if (accessCheck.shizukuInstalled) "Найден" else "Не установлен"
                    DataObbMode.ROOT -> if (accessCheck.rootGranted) "Доступен" else "Нет Root"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) Color(0x260A84FF) else ENColors.Card)
                        .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(14.dp))
                        .clickable { onSelectMode(mode) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(status, color = if (active) ENColors.BlueBright else ENColors.Text2, fontSize = 11.5.sp)
                    }
                    if (active) {
                        Text("Активен", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(ENColors.Blue).padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ENColors.Blue)
                        .clickable { onDismiss() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("ОК", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusPill(
    label: String,
    granted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (granted) Color(0x2430D158) else Color(0x24FF9F0A)
    val border = if (granted) Color(0x5530D158) else Color(0x55FF9F0A)
    val fg = if (granted) ENColors.Success else Color(0xFFFFB340)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.5.dp, border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.Tune,
            null,
            tint = fg,
            modifier = Modifier.size(15.dp)
        )
        Text(
            if (granted) "$label: вкл" else "$label: дать",
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class ZipDisplayItem(
    val name: String,
    val fullPath: String,
    val isFolder: Boolean,
    val size: Long,
    val childCount: Int,
    val lastModified: Long
)

private val ZIP_IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
private val ZIP_CODE_EXTS = setOf(
    "txt", "json", "xml", "mf", "sf", "properties", "pro", "kotlin_module",
    "version", "html", "htm", "js", "ts", "jsx", "tsx", "css", "scss",
    "kt", "kts", "java", "py", "sh", "gradle", "md", "yml", "yaml", "svg", "cfg", "ini"
)

@Composable
fun ApkInspectorDialog(
    repo: StorageRepository,
    title: String,
    apkPath: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<StorageRepository.ZipEntryInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    var currentDir by remember { mutableStateOf("") } // "" = root, e.g. "res/drawable"
    var busy by remember { mutableStateOf(false) }
    var previewCodeTitle by remember { mutableStateOf<String?>(null) }
    var previewCodeText by remember { mutableStateOf("") }
    var previewImageTitle by remember { mutableStateOf<String?>(null) }
    var previewImageBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(apkPath) {
        loading = true
        entries = repo.listZipEntriesDetailed(apkPath)
        loading = false
    }

    val folderName = remember(title) { title.removeSuffix(".apk") + "_unpacked" }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yy HH:mm", Locale.getDefault()) }

    val baseFiltered = remember(entries, query, filter) {
        entries.filter { e ->
            if (e.isDirectory) return@filter false
            val matchesQuery = query.isBlank() || e.name.contains(query, ignoreCase = true)
            val ext = e.name.substringAfterLast('.', "").lowercase()
            val matchesFilter = when (filter) {
                "Ресурсы" -> e.name.startsWith("res/") || e.name.startsWith("assets/")
                "Картинки" -> ext in ZIP_IMAGE_EXTS
                "Код" -> ext in ZIP_CODE_EXTS
                "DEX" -> ext == "dex"
                "Manifest" -> e.name.contains("Manifest", ignoreCase = true) || e.name.startsWith("META-INF/")
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val displayItems = remember(baseFiltered, currentDir, query, filter) {
        if (query.isNotBlank() || filter != "Все") {
            baseFiltered.map { e ->
                ZipDisplayItem(
                    name = e.name.substringAfterLast('/'),
                    fullPath = e.name,
                    isFolder = false,
                    size = e.size,
                    childCount = 0,
                    lastModified = e.lastModified
                )
            }.sortedBy { it.fullPath.lowercase() }
        } else {
            val prefix = if (currentDir.isEmpty()) "" else "$currentDir/"
            val folderCounts = linkedMapOf<String, Int>()
            val folderTimes = mutableMapOf<String, Long>()
            val directFiles = mutableListOf<ZipDisplayItem>()

            for (e in baseFiltered) {
                if (prefix.isNotEmpty() && !e.name.startsWith(prefix)) continue
                val rel = if (prefix.isEmpty()) e.name else e.name.removePrefix(prefix)
                if (rel.isEmpty()) continue
                val slashIdx = rel.indexOf('/')
                if (slashIdx >= 0) {
                    val folder = rel.substring(0, slashIdx)
                    folderCounts[folder] = (folderCounts[folder] ?: 0) + 1
                    val prevT = folderTimes[folder] ?: 0L
                    if (e.lastModified > prevT) folderTimes[folder] = e.lastModified
                } else {
                    directFiles.add(
                        ZipDisplayItem(
                            name = rel,
                            fullPath = e.name,
                            isFolder = false,
                            size = e.size,
                            childCount = 0,
                            lastModified = e.lastModified
                        )
                    )
                }
            }

            val folderItems = folderCounts.entries
                .sortedBy { it.key.lowercase() }
                .map { (name, count) ->
                    ZipDisplayItem(
                        name = name,
                        fullPath = if (currentDir.isEmpty()) name else "$currentDir/$name",
                        isFolder = true,
                        size = 0L,
                        childCount = count,
                        lastModified = folderTimes[name] ?: 0L
                    )
                }
            folderItems + directFiles.sortedBy { it.name.lowercase() }
        }
    }

    val breadcrumbs = remember(currentDir) {
        if (currentDir.isEmpty()) listOf("Корень" to "")
        else {
            val parts = currentDir.split('/')
            val acc = mutableListOf("Корень" to "")
            var built = ""
            for (p in parts) {
                built = if (built.isEmpty()) p else "$built/$p"
                acc.add(p to built)
            }
            acc
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 22.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF101216))
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Обзор архива / APK", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "$title • ${entries.count { !it.isDirectory }} ф.",
                        color = ENColors.Text2,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(ENColors.Input).clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, null, tint = ENColors.Text, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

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
                            Toast.makeText(
                                context,
                                if (dir != null) "Извлечено в Download/${dir.name}" else "Не удалось распаковать APK",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (busy) "Извлечение..." else "Распаковать всё в Download", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ENColors.Input).padding(horizontal = 10.dp, vertical = 8.dp),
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
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close,
                        null,
                        tint = ENColors.Text2,
                        modifier = Modifier.size(16.dp).clickable { query = "" }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("Все", "Картинки", "Код", "Ресурсы", "DEX", "Manifest").forEach { tab ->
                    val active = filter == tab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) ENColors.Blue else ENColors.Input)
                            .clickable { filter = tab }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(tab, color = if (active) Color.White else ENColors.Text2, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Навигация по дереву папок (breadcrumbs)
            if (query.isBlank() && filter == "Все") {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1A1D24))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    breadcrumbs.forEachIndexed { idx, (label, path) ->
                        val isLast = idx == breadcrumbs.lastIndex
                        if (idx > 0) Text("›", color = ENColors.Text3, fontSize = 12.sp)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isLast) Color(0x2E0A84FF) else Color.Transparent)
                                .clickable(enabled = !isLast) { currentDir = path }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(label, color = if (isLast) Color.White else ENColors.Text2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            if (loading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ENColors.BlueBright)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (currentDir.isNotEmpty() && query.isBlank() && filter == "Все") {
                        item(key = "__parent__") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1B1F27))
                                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        currentDir = currentDir.substringBeforeLast('/', "")
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = ENColors.BlueBright, modifier = Modifier.size(18.dp))
                                Text("Назад (..)", color = ENColors.BlueBright, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    items(displayItems, key = { (if (it.isFolder) "D:" else "F:") + it.fullPath }) { item ->
                        val ext = item.name.substringAfterLast('.', "").lowercase()
                        val isImg = !item.isFolder && ext in ZIP_IMAGE_EXTS
                        val isCode = !item.isFolder && ext in ZIP_CODE_EXTS
                        val dateText = if (item.lastModified > 0L) " • ${dateFmt.format(Date(item.lastModified))}" else ""

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ENColors.Card)
                                .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (item.isFolder) {
                                        currentDir = item.fullPath
                                    } else {
                                        scope.launch {
                                            when {
                                                isImg -> {
                                                    val bmp = repo.loadZipEntryBitmap(apkPath, item.fullPath, maxSize = 1024)
                                                    if (bmp != null) {
                                                        previewImageTitle = item.fullPath
                                                        previewImageBmp = bmp
                                                    } else {
                                                        Toast.makeText(context, "Не удалось открыть изображение", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                isCode -> {
                                                    previewCodeTitle = item.fullPath
                                                    previewCodeText = repo.readZipEntryText(apkPath, item.fullPath) ?: "Не удалось прочитать файл"
                                                }
                                                else -> {
                                                    val out = repo.extractZipEntryToDownload(apkPath, item.fullPath, folderName)
                                                    Toast.makeText(context, if (out != null) "В Download/$folderName/${out.name}" else "Ошибка", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.isFolder) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x240A84FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Folder, null, tint = Color(0xFF409CFF), modifier = Modifier.size(22.dp))
                                }
                            } else if (isImg) {
                                val thumb by produceState<Bitmap?>(initialValue = null, key1 = item.fullPath) {
                                    value = repo.loadZipEntryBitmap(apkPath, item.fullPath, maxSize = 96)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0xFF20242C))
                                        .border(0.5.dp, Color(0x24FFFFFF), RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb!!.asImageBitmap(),
                                            contentDescription = item.name,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Outlined.Image, null, tint = ENColors.CatPhoto, modifier = Modifier.size(20.dp))
                                    }
                                }
                            } else {
                                val (icon, tint) = zipFileIconAndTint(ext)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                                }
                            }

                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (query.isNotBlank() || filter != "Все") item.fullPath else item.name,
                                    color = ENColors.Text,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (item.isFolder) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (item.isFolder) "ПАПКА • ${item.childCount} эл.$dateText"
                                    else "${ext.uppercase().ifEmpty { "ФАЙЛ" }} • ${StorageRepository.formatSize(item.size)}$dateText",
                                    color = ENColors.Text3,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.isFolder) {
                                Icon(
                                    Icons.Outlined.Download,
                                    null,
                                    tint = ENColors.BlueBright,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            scope.launch {
                                                val out = repo.extractZipEntryToDownload(apkPath, item.fullPath, folderName)
                                                Toast.makeText(context, if (out != null) "В Download/$folderName" else "Ошибка", Toast.LENGTH_SHORT).show()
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
    }

    // Просмотр кода с подсветкой синтаксиса (One Dark)
    val cTitle = previewCodeTitle
    if (cTitle != null) {
        val fileName = File(cTitle).name
        val badge = codeLanguageBadge(fileName)
        val highlighted = remember(previewCodeText, fileName) {
            highlightCodeText(previewCodeText, fileName)
        }
        Dialog(
            onDismissRequest = { previewCodeTitle = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF1E222A))
                    .border(0.5.dp, Color(0x28FFFFFF), RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badge.second.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(badge.first, color = badge.second, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Text(fileName, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Outlined.Close,
                        null,
                        tint = ENColors.Text2,
                        modifier = Modifier.size(22.dp).clickable { previewCodeTitle = null }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF181B21))
                        .padding(10.dp)
                ) {
                    Text(
                        text = highlighted,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                    )
                }
            }
        }
    }

    // Полноразмерный просмотр изображения из APK
    val iTitle = previewImageTitle
    val iBmp = previewImageBmp
    if (iTitle != null && iBmp != null) {
        Dialog(onDismissRequest = { previewImageTitle = null; previewImageBmp = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF14161A))
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(File(iTitle).name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${iBmp.width} × ${iBmp.height}", color = ENColors.Text2, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0A0C))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(iBmp.asImageBitmap(), iTitle, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ENColors.Blue)
                        .clickable { previewImageTitle = null; previewImageBmp = null }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text("Закрыть", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun zipFileIconAndTint(ext: String): Pair<ImageVector, Color> = when (ext) {
    "dex", "so", "jar" -> Icons.Outlined.Android to ENColors.Success
    "xml", "html", "htm", "kt", "kts", "java", "js", "ts", "css", "json", "py", "sh" -> Icons.Outlined.Code to Color(0xFF61AFEF)
    "mp3", "ogg", "wav", "m4a", "flac" -> Icons.Outlined.AudioFile to ENColors.CatAudio
    "mp4", "webm", "mkv", "mov" -> Icons.Outlined.VideoFile to ENColors.CatVideo
    "zip", "rar", "7z", "tar", "gz" -> Icons.Outlined.FolderZip to Color(0xFFD19A66)
    "txt", "md", "properties", "pro", "mf", "sf", "rsa", "version" -> Icons.Outlined.Description to Color(0xFF98C379)
    else -> Icons.Outlined.InsertDriveFile to ENColors.Text2
}

private suspend fun loadAllInstallPackages(repo: StorageRepository): List<FileEntry> {
    return withContext(Dispatchers.IO) {
        val map = LinkedHashMap<String, FileEntry>()
        repo.loadApkFiles().forEach { map[it.path] = it }
        val exts = setOf("apk", "xapk", "apks", "apkm")

        fun scanDir(dir: File, depth: Int) {
            if (depth > 4 || !dir.exists() || !dir.isDirectory) return
            val nameLower = dir.name.lowercase()
            if (nameLower in setOf(".trash", ".enmanager_trash", "data", "obb") && dir.parentFile?.name?.equals("Android", ignoreCase = true) == true) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (f in children) {
                if (f.isDirectory) {
                    if (!f.name.startsWith(".")) scanDir(f, depth + 1)
                } else if (f.isFile && f.extension.lowercase() in exts && f.absolutePath !in map) {
                    map[f.absolutePath] = FileEntry(
                        name = f.name,
                        path = f.absolutePath,
                        isDirectory = false,
                        sizeBytes = f.length(),
                        lastModified = f.lastModified()
                    )
                }
            }
        }

        val root = Environment.getExternalStorageDirectory()
        listOf(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            File(root, "Telegram"),
            File(root, "Android/media/org.telegram.messenger/Telegram"),
            root
        ).forEachIndexed { idx, dir ->
            scanDir(dir, depth = if (idx == 4) 3 else 0)
        }
        map.values.sortedByDescending { it.lastModified }
    }
}

private suspend fun backupAppToDownload(app: InstalledAppInfo): File? {
    return withContext(Dispatchers.IO) {
        val src = File(app.sourceDir)
        if (!src.exists()) return@withContext null
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ENmanager_Backup")
        if (!dir.exists()) dir.mkdirs()
        val safe = app.appName.replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ._ -]"), "_").trim().ifEmpty { app.packageName }
        var out = File(dir, "$safe.apk")
        var i = 1
        while (out.exists()) {
            out = File(dir, "$safe ($i).apk")
            i++
        }
        runCatching {
            src.copyTo(out, overwrite = false)
            out
        }.getOrNull()
    }
}

private fun shareApkFile(context: Context, file: File, label: String) {
    val uri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.android.package-archive"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Отправить: $label")) }
}

private suspend fun installPackageFromUri(context: Context, uri: Uri) {
    val cachedFile = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "package.apk"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = c.getString(idx) ?: displayName
                }
            }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val out = File(context.cacheDir, "install_$safeName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            out
        }.getOrNull()
    }
    if (cachedFile == null || !cachedFile.exists()) {
        Toast.makeText(context, "Не удалось прочитать выбранный файл", Toast.LENGTH_SHORT).show()
        return
    }
    installPackageAuto(context, cachedFile)
}

private suspend fun installPackageAuto(context: Context, file: File) {
    if (!file.exists()) {
        Toast.makeText(context, "Файл не найден", Toast.LENGTH_SHORT).show()
        return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        Toast.makeText(context, "Разрешите «Установка неизвестных приложений»", Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
        return
    }

    val ext = file.extension.lowercase()
    if (ext == "apk") {
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull() ?: run {
            Toast.makeText(context, "Нет доступа к APK", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "Не удалось запустить системный установщик", Toast.LENGTH_LONG).show()
        }
        return
    }

    // Установка bundle: XAPK / APKS / APKM / ZIP через PackageInstaller.Session + рабочий BroadcastReceiver
    val appCtx = context.applicationContext
    val action = "${appCtx.packageName}.INSTALL_STATUS_${System.currentTimeMillis()}"
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            runCatching { appCtx.unregisterReceiver(this) }
            val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    @Suppress("DEPRECATION")
                    val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                    if (confirmIntent != null) {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { appCtx.startActivity(confirmIntent) }
                    }
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    Toast.makeText(appCtx, "Пакет успешно установлен", Toast.LENGTH_SHORT).show()
                }
                else -> {
                    val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Ошибка установки"
                    Toast.makeText(appCtx, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    ContextCompat.registerReceiver(appCtx, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)

    val result = withContext(Dispatchers.IO) {
        runCatching {
            val pi = appCtx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = pi.createSession(params)
            val session = pi.openSession(sessionId)
            var apkCount = 0
            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (!e.isDirectory && e.name.lowercase().endsWith(".apk")) {
                        val safeName = e.name.replace('/', '_')
                        session.openWrite(safeName, 0, -1).use { out ->
                            zis.copyTo(out)
                            session.fsync(out)
                        }
                        apkCount++
                    }
                    e = zis.nextEntry
                }
            }
            if (apkCount == 0) {
                session.abandon()
                return@runCatching false
            }
            val intent = Intent(action).apply { setPackage(appCtx.packageName) }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(appCtx, sessionId, intent, flags)
            session.commit(pending.intentSender)
            session.close()
            true
        }.getOrDefault(false)
    }
    if (!result) {
        runCatching { appCtx.unregisterReceiver(receiver) }
    }
    Toast.makeText(
        context,
        if (result) "Открываем установщик для $ext..." else "Внутри архива не найдены APK",
        Toast.LENGTH_LONG
    ).show()
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}
