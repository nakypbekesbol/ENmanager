package com.enmanager.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wifi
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.enmanager.app.data.DataObbMode
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.data.StorageStats
import com.enmanager.app.ui.GlassFolderIcon
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.launch
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data class Browser(val path: String, val title: String) : Screen
    data class Category(val category: FileCategory) : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ENmanagerApp()
        }
    }
}

@Composable
private fun ENmanagerApp() {
    val context = LocalContext.current
    val repo = remember { StorageRepository(context) }
    val scope = rememberCoroutineScope()

    var hasAccess by remember { mutableStateOf(repo.hasAllFilesPermission()) }
    var stats by remember { mutableStateOf<StorageStats?>(null) }
    var backStack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val current = backStack.last()

    var browserItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var needsSafForCurrent by remember { mutableStateOf(false) }
    var categoryItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var dataObbMode by remember { mutableStateOf(repo.getDataObbMode()) }

    fun push(screen: Screen) {
        backStack = backStack + screen
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack = backStack.dropLast(1)
        }
    }

    // Смартфонның өз Back батырмасы (көрінетін стрелка назад жоқ)
    BackHandler(enabled = backStack.size > 1) { pop() }

    val allFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAccess = repo.hasAllFilesPermission()
        if (hasAccess) {
            scope.launch { stats = repo.loadStorageStats() }
        }
    }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scope.launch { stats = repo.loadStorageStats() }
    }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data ?: return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val screen = current as? Screen.Browser ?: return@rememberLauncherForActivityResult
        repo.saveSafTreeUri(repo.safKeyForPath(screen.path), uri)
        scope.launch {
            val (items, restricted) = repo.listDirectory(screen.path)
            browserItems = items
            needsSafForCurrent = restricted
        }
    }

    LaunchedEffect(Unit) {
        hasAccess = repo.hasAllFilesPermission()
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            mediaPermLauncher.launch(missing.toTypedArray())
        }
        if (hasAccess) {
            stats = repo.loadStorageStats()
        }
    }

    LaunchedEffect(current, hasAccess) {
        when (current) {
            Screen.Home -> if (hasAccess) stats = repo.loadStorageStats()
            is Screen.Browser -> {
                val (items, restricted) = repo.listDirectory(current.path)
                browserItems = items
                needsSafForCurrent = restricted
            }
            is Screen.Category -> {
                categoryItems = repo.loadCategoryFiles(current.category)
            }
            Screen.Settings -> Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF061020), ENColors.Bg),
                    startY = 0f,
                    endY = 520f
                )
            )
    ) {
        TopBar(
            screen = current,
            onSettings = { push(Screen.Settings) }
        )

        if (!hasAccess && current == Screen.Home) {
            PermissionCard(
                onGrant = { allFilesLauncher.launch(repo.buildManageAllFilesIntent()) }
            )
        } else {
            when (current) {
                Screen.Home -> HomeScreen(
                    stats = stats,
                    onClean = {
                        // Келесі қадамда Очистка / Анализ экраны осында жалғанады
                    },
                    onCategory = { push(Screen.Category(it)) },
                    onInternal = {
                        val root = Environment.getExternalStorageDirectory().absolutePath
                        push(Screen.Browser(root, "Внутренняя память"))
                    },
                    onSdCard = { sdPath ->
                        push(Screen.Browser(sdPath, "SD-карта"))
                    }
                )
                is Screen.Browser -> BrowserScreen(
                    path = current.path,
                    items = browserItems,
                    needsSaf = needsSafForCurrent,
                    mode = dataObbMode,
                    onOpenFolder = { entry -> push(Screen.Browser(entry.path, entry.name)) },
                    onOpenFile = { entry -> repo.openEntry(entry) },
                    onGrantSaf = {
                        val key = repo.safKeyForPath(current.path)
                        safLauncher.launch(repo.buildSafFolderIntent(key))
                    },
                    onOpenSettings = { push(Screen.Settings) }
                )
                is Screen.Category -> CategoryScreen(
                    items = categoryItems,
                    onOpenFile = { repo.openEntry(it) }
                )
                Screen.Settings -> SettingsScreen(
                    mode = dataObbMode,
                    onSelectMode = {
                        dataObbMode = it
                        repo.setDataObbMode(it)
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBar(screen: Screen, onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ENColors.TopBar)
            .padding(start = 16.dp, end = 12.dp, top = 22.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (screen is Screen.Home) {
            GlassFolderIcon(modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                            append("EN")
                        }
                        withStyle(SpanStyle(color = ENColors.BlueBright, fontWeight = FontWeight.SemiBold)) {
                            append("manager")
                        }
                    },
                    fontSize = 20.sp,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "Файловый менеджер",
                    color = ENColors.Text2,
                    fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Search, null, tint = ENColors.Text, modifier = Modifier.size(24.dp))
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onSettings() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Settings, null, tint = ENColors.Text, modifier = Modifier.size(24.dp))
            }
        } else {
            val title = when (screen) {
                is Screen.Browser -> screen.title
                is Screen.Category -> screen.category.label
                Screen.Settings -> "Настройки"
                Screen.Home -> ""
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Доступ к файлам", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            "Разрешите доступ ко всем файлам устройства, чтобы открывать папки, фото, видео, музыку и документы.",
            color = ENColors.Text2,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ENColors.Blue)
                .clickable { onGrant() }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Выдать разрешение", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeScreen(
    stats: StorageStats?,
    onClean: () -> Unit,
    onCategory: (FileCategory) -> Unit,
    onInternal: () -> Unit,
    onSdCard: (String) -> Unit
) {
    val pct = stats?.percent ?: 0
    val usedText = StorageRepository.formatSize(stats?.usedBytes ?: 0L)
    val totalText = if ((stats?.totalBytes ?: 0L) > 0L) StorageRepository.formatSize(stats!!.totalBytes) else ""
    val freeText = if ((stats?.freeBytes ?: 0L) > 0L) "Свободно ${StorageRepository.formatSize(stats!!.freeBytes)}" else "Подключение памяти..."

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Storage Hero Card (HTML-мен 1:1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(ENColors.HeroTop, ENColors.HeroBottom)))
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(22.dp))
                .padding(15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = ENColors.Track,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = ENColors.BlueBright,
                        startAngle = -90f,
                        sweepAngle = 360f * (pct / 100f),
                        useCenter = false,
                        style = stroke
                    )
                }
                Text("$pct%", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Внутренняя память",
                        color = ENColors.Text2,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(ENColors.CleanBtnBg)
                            .border(0.5.dp, ENColors.CleanBtnBorder, RoundedCornerShape(999.dp))
                            .clickable { onClean() }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Очистка",
                            color = ENColors.CleanBtnText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)) {
                            append(usedText)
                        }
                        if (totalText.isNotEmpty()) {
                            withStyle(SpanStyle(color = ENColors.Text2, fontSize = 13.sp, fontWeight = FontWeight.Medium)) {
                                append(" / $totalText")
                            }
                        }
                    }
                )
                Spacer(Modifier.height(2.dp))
                Text(freeText, color = ENColors.Text3, fontSize = 11.5.sp)
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(ENColors.Track)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(99.dp))
                            .background(Brush.horizontalGradient(listOf(ENColors.Blue, ENColors.CyanBar)))
                    )
                }
            }
        }

        // 4 Category Cards (HTML-мен 1:1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            CategoryCard(
                modifier = Modifier.weight(1f),
                title = "Фото",
                size = StorageRepository.formatSize(stats?.photoBytes ?: 0L),
                icon = Icons.Outlined.Image,
                tint = ENColors.CatPhoto,
                bg = ENColors.CatPhotoBg,
                border = ENColors.CatPhotoBorder,
                onClick = { onCategory(FileCategory.PHOTO) }
            )
            CategoryCard(
                modifier = Modifier.weight(1f),
                title = "Аудио",
                size = StorageRepository.formatSize(stats?.audioBytes ?: 0L),
                icon = Icons.Outlined.MusicNote,
                tint = ENColors.CatAudio,
                bg = ENColors.CatAudioBg,
                border = ENColors.CatAudioBorder,
                onClick = { onCategory(FileCategory.AUDIO) }
            )
            CategoryCard(
                modifier = Modifier.weight(1f),
                title = "Видео",
                size = StorageRepository.formatSize(stats?.videoBytes ?: 0L),
                icon = Icons.Outlined.Videocam,
                tint = ENColors.CatVideo,
                bg = ENColors.CatVideoBg,
                border = ENColors.CatVideoBorder,
                onClick = { onCategory(FileCategory.VIDEO) }
            )
            CategoryCard(
                modifier = Modifier.weight(1f),
                title = "Документы",
                size = StorageRepository.formatSize(stats?.docBytes ?: 0L),
                icon = Icons.Outlined.Description,
                tint = ENColors.CatDoc,
                bg = ENColors.CatDocBg,
                border = ENColors.CatDocBorder,
                onClick = { onCategory(FileCategory.DOC) }
            )
        }

        Text(
            text = "Быстрый доступ",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        // Quick Access 2x2 Grid (HTML-мен 1:1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickCard(
                modifier = Modifier.weight(1f),
                title = "Внутренняя",
                sub = if (totalText.isNotEmpty()) "$usedText / $totalText" else "Открыть",
                icon = Icons.Outlined.Smartphone,
                tint = ENColors.QInternal,
                topBg = ENColors.QInternalTop,
                bottomBg = ENColors.QInternalBottom,
                border = ENColors.QInternalBorder,
                onClick = onInternal
            )
            val sdPath = stats?.sdCardPath
            if (sdPath != null) {
                QuickCard(
                    modifier = Modifier.weight(1f),
                    title = "SD-карта",
                    sub = "${StorageRepository.formatSize(stats.sdUsedBytes)} / ${StorageRepository.formatSize(stats.sdTotalBytes)}",
                    icon = Icons.Outlined.SdCard,
                    tint = ENColors.QSd,
                    topBg = ENColors.QSdTop,
                    bottomBg = ENColors.QSdBottom,
                    border = ENColors.QSdBorder,
                    onClick = { onSdCard(sdPath) }
                )
            } else {
                QuickCard(
                    modifier = Modifier.weight(1f),
                    title = "Отправить",
                    sub = "Wi-Fi • QR",
                    icon = Icons.Outlined.Wifi,
                    tint = ENColors.QTransfer,
                    topBg = ENColors.QTransferTop,
                    bottomBg = ENColors.QTransferBottom,
                    border = ENColors.QTransferBorder,
                    onClick = { }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (stats?.sdCardPath != null) {
                QuickCard(
                    modifier = Modifier.weight(1f),
                    title = "Отправить",
                    sub = "Wi-Fi • QR",
                    icon = Icons.Outlined.Wifi,
                    tint = ENColors.QTransfer,
                    topBg = ENColors.QTransferTop,
                    bottomBg = ENColors.QTransferBottom,
                    border = ENColors.QTransferBorder,
                    onClick = { }
                )
            }
            QuickCard(
                modifier = Modifier.weight(1f),
                title = "Сеть",
                sub = "Облако",
                icon = Icons.Outlined.Cloud,
                tint = ENColors.QCloud,
                topBg = ENColors.QCloudTop,
                bottomBg = ENColors.QCloudBottom,
                border = ENColors.QCloudBorder,
                onClick = { }
            )
            if (stats?.sdCardPath == null) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CategoryCard(
    modifier: Modifier,
    title: String,
    size: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    border: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(19.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(19.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(bg)
                .border(0.5.dp, border, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(text = size, color = ENColors.Text2, fontSize = 10.5.sp, maxLines = 1)
    }
}

@Composable
private fun QuickCard(
    modifier: Modifier,
    title: String,
    sub: String,
    icon: ImageVector,
    tint: Color,
    topBg: Color,
    bottomBg: Color,
    border: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(topBg, bottomBg)))
                .border(0.5.dp, border, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(27.dp))
        }
        Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = ENColors.Text2, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BrowserScreen(
    path: String,
    items: List<FileEntry>,
    needsSaf: Boolean,
    mode: DataObbMode,
    onOpenFolder: (FileEntry) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onGrantSaf: () -> Unit,
    onOpenSettings: () -> Unit
) {
    if (needsSaf) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Ограниченный каталог Android", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Текущий режим: ${mode.title}. Для открытия $path выберите папку через системный доступ SAF либо включите Shizuku / Root в настройках.",
                color = ENColors.Text2,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ENColors.Blue)
                        .clickable { onGrantSaf() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Открыть через SAF", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ENColors.Input)
                        .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                        .clickable { onOpenSettings() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Режим", color = ENColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it.path }) { entry ->
            FileRow(entry = entry, onClick = {
                if (entry.isDirectory) onOpenFolder(entry) else onOpenFile(entry)
            })
        }
    }
}

@Composable
private fun CategoryScreen(items: List<FileEntry>, onOpenFile: (FileEntry) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it.path }) { entry ->
            FileRow(entry = entry, onClick = { onOpenFile(entry) })
        }
    }
}

@Composable
private fun FileRow(entry: FileEntry, onClick: () -> Unit) {
    val ext = entry.name.substringAfterLast('.', "").lowercase()
    val icon = when {
        ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic") -> Icons.Outlined.Image
        ext in setOf("mp3", "wav", "m4a", "flac", "ogg", "aac") -> Icons.Outlined.AudioFile
        ext in setOf("mp4", "mkv", "mov", "avi", "webm") -> Icons.Outlined.Videocam
        ext in setOf("pdf", "doc", "docx", "txt", "md", "xls", "xlsx") -> Icons.Outlined.Description
        else -> Icons.Outlined.InsertDriveFile
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (entry.isDirectory) {
            GlassFolderIcon(modifier = Modifier.size(34.dp))
        } else {
            Icon(icon, null, tint = ENColors.BlueBright, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                color = ENColors.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.isDirectory) "${entry.childCount} элементов" else StorageRepository.formatSize(entry.sizeBytes),
                color = ENColors.Text2,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
private fun SettingsScreen(mode: DataObbMode, onSelectMode: (DataObbMode) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Доступ к Android/data и obb",
            color = ENColors.Text2,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )
        DataObbMode.entries.forEach { option ->
            val selected = option == mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) ENColors.CardHover else ENColors.Card)
                    .border(
                        0.5.dp,
                        if (selected) ENColors.BlueBright else ENColors.Border,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelectMode(option) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(option.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(option.subtitle, color = ENColors.Text2, fontSize = 11.5.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) ENColors.Blue else ENColors.Input)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (selected) "Активно" else "Выбрать",
                        color = if (selected) Color.White else ENColors.Text2,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
