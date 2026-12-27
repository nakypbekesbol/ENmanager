package com.enmanager.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.enmanager.app.data.AccessCheckResult
import com.enmanager.app.data.DataObbMode
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.SortMode
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.data.StorageStats
import com.enmanager.app.ui.ArchiveViewerScreen
import com.enmanager.app.ui.AudioPlayerScreen
import com.enmanager.app.ui.GlassFolderIcon
import com.enmanager.app.ui.PhotoViewerScreen
import com.enmanager.app.ui.TextReaderScreen
import com.enmanager.app.ui.VideoPlayerScreen
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.launch
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data class Browser(val path: String, val title: String) : Screen
    data class Category(val category: FileCategory) : Screen
    data object Clean : Screen
    data object Transfer : Screen
    data object Cloud : Screen
    data object Settings : Screen
    data class Viewer(val entry: FileEntry, val kind: ViewerKind) : Screen
}

enum class ViewerKind { PHOTO, AUDIO, VIDEO, TEXT, ARCHIVE }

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
    var largeItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }

    var dataObbMode by remember { mutableStateOf(repo.getDataObbMode()) }
    var accessCheck by remember { mutableStateOf(AccessCheckResult(false, false)) }
    var showHidden by remember { mutableStateOf(repo.getShowHidden()) }
    var gridView by remember { mutableStateOf(repo.getGridView()) }
    var sortMode by remember { mutableStateOf(SortMode.NAME) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }

    fun push(screen: Screen) {
        searchOpen = false
        searchQuery = ""
        backStack = backStack + screen
    }

    fun pop() {
        if (searchOpen) {
            searchOpen = false
            searchQuery = ""
            return
        }
        if (backStack.size > 1) {
            backStack = backStack.dropLast(1)
        }
    }

    fun openFileSmart(entry: FileEntry) {
        when {
            repo.isImageFile(entry.name) && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.PHOTO))
            repo.isAudioFile(entry.name) && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.AUDIO))
            repo.isVideoFile(entry.name) && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.VIDEO))
            entry.name.lowercase().endsWith(".zip") && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.ARCHIVE))
            repo.isTextFile(entry.name) && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.TEXT))
            else -> repo.openExternal(entry)
        }
    }

    BackHandler(enabled = backStack.size > 1 || searchOpen) { pop() }

    val allFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAccess = repo.hasAllFilesPermission()
        refreshTick++
    }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
    }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data ?: return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val screen = current as? Screen.Browser ?: return@rememberLauncherForActivityResult
        repo.saveSafTreeUri(repo.safKeyForPath(screen.path), uri)
        refreshTick++
    }

    LaunchedEffect(Unit) {
        hasAccess = repo.hasAllFilesPermission()
        accessCheck = repo.checkSpecialAccess()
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
    }

    LaunchedEffect(current, hasAccess, showHidden, sortMode, refreshTick) {
        when (current) {
            Screen.Home -> if (hasAccess) stats = repo.loadStorageStats()
            is Screen.Browser -> {
                val (items, restricted) = repo.listDirectory(current.path, showHidden, sortMode)
                browserItems = items
                needsSafForCurrent = restricted
            }
            is Screen.Category -> categoryItems = repo.loadCategoryFiles(current.category)
            Screen.Clean -> {
                if (hasAccess) stats = repo.loadStorageStats()
                largeItems = repo.loadLargeFiles()
            }
            Screen.Settings -> accessCheck = repo.checkSpecialAccess()
            else -> Unit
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
            gridView = gridView,
            onToggleSearch = { searchOpen = !searchOpen },
            onToggleGrid = {
                gridView = !gridView
                repo.setGridView(gridView)
            },
            onSelectSort = { sortMode = it },
            onSettings = { push(Screen.Settings) }
        )

        if (searchOpen) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск файлов и папок...", color = ENColors.Text3, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }

        if (!hasAccess && current == Screen.Home) {
            PermissionCard(onGrant = { allFilesLauncher.launch(repo.buildManageAllFilesIntent()) })
        } else {
            when (current) {
                Screen.Home -> HomeScreen(
                    stats = stats,
                    onClean = { push(Screen.Clean) },
                    onCategory = { push(Screen.Category(it)) },
                    onInternal = {
                        val root = Environment.getExternalStorageDirectory().absolutePath
                        push(Screen.Browser(root, "Внутренняя память"))
                    },
                    onSdCard = { sdPath -> push(Screen.Browser(sdPath, "SD-карта")) },
                    onTransfer = { push(Screen.Transfer) },
                    onCloud = { push(Screen.Cloud) }
                )
                is Screen.Browser -> BrowserScreen(
                    repo = repo,
                    path = current.path,
                    items = browserItems.filter { searchQuery.isBlank() || it.name.contains(searchQuery, true) },
                    gridView = gridView,
                    needsSaf = needsSafForCurrent,
                    mode = dataObbMode,
                    accessCheck = accessCheck,
                    onOpenFolder = { entry -> push(Screen.Browser(entry.path, entry.name)) },
                    onOpenFile = { entry -> openFileSmart(entry) },
                    onGrantSaf = {
                        val key = repo.safKeyForPath(current.path)
                        safLauncher.launch(repo.buildSafFolderIntent(key))
                    },
                    onOpenSettings = { push(Screen.Settings) },
                    onChanged = { refreshTick++ }
                )
                is Screen.Category -> CategoryScreen(
                    repo = repo,
                    items = categoryItems.filter { searchQuery.isBlank() || it.name.contains(searchQuery, true) },
                    gridView = gridView,
                    onOpenFile = { openFileSmart(it) }
                )
                Screen.Clean -> CleanScreen(
                    stats = stats,
                    largeItems = largeItems,
                    onOpenArchives = { push(Screen.Category(FileCategory.ARCHIVE)) },
                    onOpenFile = { openFileSmart(it) }
                )
                Screen.Transfer -> TransferScreen(repo = repo, onOpenFile = { openFileSmart(it) })
                Screen.Cloud -> CloudScreen(repo = repo)
                Screen.Settings -> SettingsScreen(
                    mode = dataObbMode,
                    accessCheck = accessCheck,
                    showHidden = showHidden,
                    onToggleHidden = {
                        showHidden = it
                        repo.setShowHidden(it)
                    },
                    onRecheck = { scope.launch { accessCheck = repo.checkSpecialAccess() } },
                    onSelectMode = {
                        dataObbMode = it
                        repo.setDataObbMode(it)
                        scope.launch {
                            accessCheck = repo.checkSpecialAccess()
                            if (it == DataObbMode.ROOT && !accessCheck.rootGranted) {
                                Toast.makeText(context, "Root-доступ (su) не найден", Toast.LENGTH_SHORT).show()
                            } else if (it == DataObbMode.SHIZUKU && !accessCheck.shizukuInstalled) {
                                Toast.makeText(context, "Shizuku не установлен на устройстве", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                is Screen.Viewer -> when (current.kind) {
                    ViewerKind.PHOTO -> PhotoViewerScreen(current.entry, repo)
                    ViewerKind.AUDIO -> AudioPlayerScreen(current.entry, repo)
                    ViewerKind.VIDEO -> VideoPlayerScreen(current.entry, repo)
                    ViewerKind.TEXT -> TextReaderScreen(current.entry, repo)
                    ViewerKind.ARCHIVE -> ArchiveViewerScreen(current.entry, repo)
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    screen: Screen,
    gridView: Boolean,
    onToggleSearch: () -> Unit,
    onToggleGrid: () -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onSettings: () -> Unit
) {
    var sortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ENColors.TopBar)
            .padding(start = 16.dp, end = 10.dp, top = 22.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (screen is Screen.Home) {
            GlassFolderIcon(modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) { append("EN") }
                        withStyle(SpanStyle(color = ENColors.BlueBright, fontWeight = FontWeight.SemiBold)) { append("manager") }
                    },
                    fontSize = 20.sp,
                    letterSpacing = (-0.4).sp
                )
                Text("Файловый менеджер", color = ENColors.Text2, fontSize = 11.sp)
            }
            TopIconButton(Icons.Outlined.Search, onToggleSearch)
            TopIconButton(Icons.Outlined.Settings, onSettings)
        } else {
            val title = when (screen) {
                is Screen.Browser -> screen.title
                is Screen.Category -> screen.category.label
                Screen.Clean -> "Очистка и анализ"
                Screen.Transfer -> "Отправить"
                Screen.Cloud -> "Сеть и облако"
                Screen.Settings -> "Настройки"
                is Screen.Viewer -> screen.entry.name
                Screen.Home -> ""
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (screen is Screen.Browser || screen is Screen.Category) {
                TopIconButton(Icons.Outlined.Search, onToggleSearch)
                if (screen is Screen.Browser) {
                    Box {
                        TopIconButton(Icons.Outlined.Sort) { sortMenu = true }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label) },
                                    onClick = {
                                        onSelectSort(m)
                                        sortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
                TopIconButton(if (gridView) Icons.Outlined.ViewList else Icons.Outlined.GridView, onToggleGrid)
            }
        }
    }
}

@Composable
private fun TopIconButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = ENColors.Text, modifier = Modifier.size(22.dp))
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
            "Разрешите доступ ко всем файлам устройства, чтобы открывать папки, фото, видео, музыку, архивы и документы.",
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
    onSdCard: (String) -> Unit,
    onTransfer: () -> Unit,
    onCloud: () -> Unit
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
                    drawArc(color = ENColors.Track, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
                    drawArc(color = ENColors.BlueBright, startAngle = -90f, sweepAngle = 360f * (pct / 100f), useCenter = false, style = stroke)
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
                        Text("Очистка", color = ENColors.CleanBtnText, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)) { append(usedText) }
                        if (totalText.isNotEmpty()) {
                            withStyle(SpanStyle(color = ENColors.Text2, fontSize = 13.sp, fontWeight = FontWeight.Medium)) { append(" / $totalText") }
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            CategoryCard(Modifier.weight(1f), "Фото", StorageRepository.formatSize(stats?.photoBytes ?: 0L), Icons.Outlined.Image, ENColors.CatPhoto, ENColors.CatPhotoBg, ENColors.CatPhotoBorder) { onCategory(FileCategory.PHOTO) }
            CategoryCard(Modifier.weight(1f), "Аудио", StorageRepository.formatSize(stats?.audioBytes ?: 0L), Icons.Outlined.MusicNote, ENColors.CatAudio, ENColors.CatAudioBg, ENColors.CatAudioBorder) { onCategory(FileCategory.AUDIO) }
            CategoryCard(Modifier.weight(1f), "Видео", StorageRepository.formatSize(stats?.videoBytes ?: 0L), Icons.Outlined.Videocam, ENColors.CatVideo, ENColors.CatVideoBg, ENColors.CatVideoBorder) { onCategory(FileCategory.VIDEO) }
            CategoryCard(Modifier.weight(1f), "Документы", StorageRepository.formatSize(stats?.docBytes ?: 0L), Icons.Outlined.Description, ENColors.CatDoc, ENColors.CatDocBg, ENColors.CatDocBorder) { onCategory(FileCategory.DOC) }
        }

        // Сжатые файлы (архивы)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.Border, RoundedCornerShape(16.dp))
                .clickable { onCategory(FileCategory.ARCHIVE) }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.FolderZip, null, tint = ENColors.CatVideo, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text("Сжатые файлы (ZIP, 7Z, RAR)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(StorageRepository.formatSize(stats?.archiveBytes ?: 0L), color = ENColors.Text2, fontSize = 12.sp)
        }

        Text("Быстрый доступ", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickCard(Modifier.weight(1f), "Внутренняя", if (totalText.isNotEmpty()) "$usedText / $totalText" else "Открыть", Icons.Outlined.Smartphone, ENColors.QInternal, ENColors.QInternalTop, ENColors.QInternalBottom, ENColors.QInternalBorder, onInternal)
            val sdPath = stats?.sdCardPath
            if (sdPath != null) {
                QuickCard(Modifier.weight(1f), "SD-карта", "${StorageRepository.formatSize(stats.sdUsedBytes)} / ${StorageRepository.formatSize(stats.sdTotalBytes)}", Icons.Outlined.SdCard, ENColors.QSd, ENColors.QSdTop, ENColors.QSdBottom, ENColors.QSdBorder) { onSdCard(sdPath) }
            } else {
                QuickCard(Modifier.weight(1f), "Отправить", "Wi-Fi • QR", Icons.Outlined.Wifi, ENColors.QTransfer, ENColors.QTransferTop, ENColors.QTransferBottom, ENColors.QTransferBorder, onTransfer)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (stats?.sdCardPath != null) {
                QuickCard(Modifier.weight(1f), "Отправить", "Wi-Fi • QR", Icons.Outlined.Wifi, ENColors.QTransfer, ENColors.QTransferTop, ENColors.QTransferBottom, ENColors.QTransferBorder, onTransfer)
            }
            QuickCard(Modifier.weight(1f), "Сеть", "Облако", Icons.Outlined.Cloud, ENColors.QCloud, ENColors.QCloudTop, ENColors.QCloudBottom, ENColors.QCloudBorder, onCloud)
            if (stats?.sdCardPath == null) Spacer(Modifier.weight(1f))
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
            .padding(horizontal = 3.dp, vertical = 14.dp),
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
        Text(title, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(size, color = ENColors.Text2, fontSize = 10.sp, maxLines = 1)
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
    repo: StorageRepository,
    path: String,
    items: List<FileEntry>,
    gridView: Boolean,
    needsSaf: Boolean,
    mode: DataObbMode,
    accessCheck: AccessCheckResult,
    onOpenFolder: (FileEntry) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onGrantSaf: () -> Unit,
    onOpenSettings: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fabMenu by remember { mutableStateOf(false) }
    var dialogKind by remember { mutableStateOf<String?>(null) }
    var dialogInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Breadcrumb path
            Text(
                text = path.replace(Environment.getExternalStorageDirectory().absolutePath, "Внутренняя"),
                color = ENColors.Text2,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x661C1C1E))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )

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
                    Text("Ограничение Android 13–17", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Система блокирует SAF-доступ к Android/data и obb. Статус Root: ${if (accessCheck.rootGranted) "Активен" else "Нет"} • Shizuku: ${if (accessCheck.shizukuInstalled) "Установлен" else "Не установлен"}.",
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
                                .clickable { onOpenSettings() }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Настроить доступ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(ENColors.Input)
                                .border(0.5.dp, ENColors.Border, RoundedCornerShape(12.dp))
                                .clickable { onGrantSaf() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SAF", color = ENColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else if (gridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.path }) { entry ->
                        FileGridCard(repo, entry) {
                            if (entry.isDirectory) onOpenFolder(entry) else onOpenFile(entry)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(items, key = { it.path }) { entry ->
                        FileRow(
                            repo = repo,
                            entry = entry,
                            onClick = { if (entry.isDirectory) onOpenFolder(entry) else onOpenFile(entry) },
                            onRename = {
                                renameTarget = entry
                                dialogInput = entry.name
                                dialogKind = "rename"
                            },
                            onZip = {
                                scope.launch {
                                    val z = repo.compressToZip(entry)
                                    Toast.makeText(context, if (z != null) "Создан: ${z.name}" else "Ошибка архивации", Toast.LENGTH_SHORT).show()
                                    onChanged()
                                }
                            },
                            onDelete = {
                                val ok = repo.deleteEntry(entry)
                                Toast.makeText(context, if (ok) "Удалено" else "Не удалось удалить", Toast.LENGTH_SHORT).show()
                                onChanged()
                            }
                        )
                    }
                }
            }
        }

        // Frosted circular '+' FAB (HTML-мен 1:1)
        if (!needsSaf) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xE02C2C2E))
                        .border(0.5.dp, ENColors.BorderBright, CircleShape)
                        .clickable { fabMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Новая папка") },
                        onClick = {
                            fabMenu = false
                            dialogInput = ""
                            dialogKind = "folder"
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Новый файл") },
                        onClick = {
                            fabMenu = false
                            dialogInput = ""
                            dialogKind = "file"
                        }
                    )
                }
            }
        }
    }

    if (dialogKind != null) {
        val title = when (dialogKind) {
            "folder" -> "Новая папка"
            "file" -> "Новый файл"
            else -> "Переименовать"
        }
        AlertDialog(
            onDismissRequest = { dialogKind = null },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = dialogInput,
                    onValueChange = { dialogInput = it },
                    singleLine = true,
                    placeholder = { Text("Введите имя") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ok = when (dialogKind) {
                        "folder" -> repo.createFolder(path, dialogInput)
                        "file" -> repo.createEmptyFile(path, dialogInput)
                        else -> renameTarget?.let { repo.renameEntry(it, dialogInput) } ?: false
                    }
                    dialogKind = null
                    Toast.makeText(context, if (ok) "Готово" else "Ошибка", Toast.LENGTH_SHORT).show()
                    onChanged()
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { dialogKind = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun CategoryScreen(
    repo: StorageRepository,
    items: List<FileEntry>,
    gridView: Boolean,
    onOpenFile: (FileEntry) -> Unit
) {
    if (gridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.path }) { entry ->
                FileGridCard(repo, entry) { onOpenFile(entry) }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(items, key = { it.path }) { entry ->
                FileRow(repo, entry, onClick = { onOpenFile(entry) })
            }
        }
    }
}

@Composable
private fun FileThumb(repo: StorageRepository, entry: FileEntry, modifier: Modifier) {
    if (entry.isDirectory) {
        GlassFolderIcon(modifier = modifier)
        return
    }
    val hasMediaThumb = repo.isImageFile(entry.name) || repo.isVideoFile(entry.name) || repo.isAudioFile(entry.name)
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = entry.path) {
        if (hasMediaThumb && !entry.isRootEntry) {
            value = repo.loadThumbnail(entry.path)
        }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp!!.asImageBitmap(),
            contentDescription = entry.name,
            modifier = modifier.clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        val (icon, tint, bg) = when {
            repo.isImageFile(entry.name) -> Triple(Icons.Outlined.Image, ENColors.CatPhoto, ENColors.CatPhotoBg)
            repo.isAudioFile(entry.name) -> Triple(Icons.Outlined.AudioFile, ENColors.CatAudio, ENColors.CatAudioBg)
            repo.isVideoFile(entry.name) -> Triple(Icons.Outlined.Videocam, ENColors.CatVideo, ENColors.CatVideoBg)
            repo.isArchiveFile(entry.name) -> Triple(Icons.Outlined.FolderZip, ENColors.CatVideo, ENColors.CatVideoBg)
            repo.isTextFile(entry.name) -> Triple(Icons.Outlined.Description, ENColors.CatDoc, ENColors.CatDocBg)
            else -> Triple(Icons.Outlined.InsertDriveFile, ENColors.Text2, ENColors.Input)
        }
        Box(
            modifier = modifier.clip(RoundedCornerShape(10.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun FileRow(
    repo: StorageRepository,
    entry: FileEntry,
    onClick: () -> Unit,
    onRename: (() -> Unit)? = null,
    onZip: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileThumb(repo, entry, Modifier.size(40.dp))
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.name, color = ENColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (entry.isDirectory) "${entry.childCount} эл." else StorageRepository.formatSize(entry.sizeBytes),
                color = ENColors.Text2,
                fontSize = 11.sp
            )
        }
        if (onRename != null || onZip != null || onDelete != null) {
            Box {
                Icon(
                    Icons.Outlined.MoreVert,
                    null,
                    tint = ENColors.Text2,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { menuOpen = true }
                        .padding(4.dp)
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Открыть в другом") }, onClick = { menuOpen = false; repo.openExternal(entry) })
                    if (onZip != null && !entry.isRootEntry) {
                        DropdownMenuItem(text = { Text("Добавить в ZIP") }, onClick = { menuOpen = false; onZip() })
                    }
                    if (onRename != null && !entry.isRootEntry) {
                        DropdownMenuItem(text = { Text("Переименовать") }, onClick = { menuOpen = false; onRename() })
                    }
                    if (onDelete != null && !entry.isRootEntry) {
                        DropdownMenuItem(text = { Text("Удалить", color = ENColors.Danger) }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
        }
    }
}

@Composable
private fun FileGridCard(repo: StorageRepository, entry: FileEntry, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(ENColors.Card)
            .border(0.5.dp, ENColors.Border, RoundedCornerShape(15.dp))
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        FileThumb(repo, entry, Modifier.size(64.dp))
        Text(entry.name, color = ENColors.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (entry.isDirectory) "${entry.childCount} эл." else StorageRepository.formatSize(entry.sizeBytes),
            color = ENColors.Text2,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun CleanScreen(
    stats: StorageStats?,
    largeItems: List<FileEntry>,
    onOpenArchives: () -> Unit,
    onOpenFile: (FileEntry) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Основная память", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Занято ${StorageRepository.formatSize(stats?.usedBytes ?: 0L)} из ${StorageRepository.formatSize(stats?.totalBytes ?: 0L)}",
                    color = ENColors.Text2,
                    fontSize = 12.5.sp
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(16.dp))
                    .clickable { onOpenArchives() }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Архивы (ZIP, 7Z, RAR)", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text(StorageRepository.formatSize(stats?.archiveBytes ?: 0L), color = ENColors.BlueBright, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Text("Большие файлы (> 10 МБ)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        }
        items(largeItems.take(40), key = { it.path }) { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(14.dp))
                    .clickable { onOpenFile(entry) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(entry.name, color = ENColors.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(StorageRepository.formatSize(entry.sizeBytes), color = ENColors.BlueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TransferScreen(repo: StorageRepository, onOpenFile: (FileEntry) -> Unit) {
    val tabs = listOf(FileCategory.PHOTO, FileCategory.VIDEO, FileCategory.AUDIO, FileCategory.DOC, FileCategory.ARCHIVE)
    var activeTab by remember { mutableStateOf(FileCategory.PHOTO) }
    var items by remember { mutableStateOf<List<FileEntry>>(emptyList()) }

    LaunchedEffect(activeTab) {
        items = repo.loadCategoryFiles(activeTab)
    }

    Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(20.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Outlined.Wifi, null, tint = ENColors.QTransfer, modifier = Modifier.size(32.dp))
            Text("Локальная отправка Wi-Fi", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text("Выберите реальный файл ниже для отправки или просмотра", color = ENColors.Text2, fontSize = 11.5.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { cat ->
                val active = cat == activeTab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) ENColors.Blue else ENColors.Input)
                        .clickable { activeTab = cat }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(cat.label, color = if (active) Color.White else ENColors.Text2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(items, key = { it.path }) { entry ->
                FileRow(repo, entry, onClick = { repo.openExternal(entry) })
            }
        }
    }
}

@Composable
private fun CloudScreen(repo: StorageRepository) {
    val services = listOf(
        Triple("Google Диск", "GD", "https://drive.google.com"),
        Triple("Яндекс Диск", "ЯД", "https://disk.yandex.ru"),
        Triple("Microsoft OneDrive", "OD", "https://onedrive.live.com"),
        Triple("Dropbox", "DB", "https://www.dropbox.com"),
        Triple("Облако Mail.ru", "MR", "https://cloud.mail.ru"),
        Triple("iCloud Drive", "iC", "https://www.icloud.com/iclouddrive")
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(services) { (name, badge, url) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.Border, RoundedCornerShape(16.dp))
                    .clickable { repo.openUrl(url) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ENColors.QCloudBottom)
                        .border(0.5.dp, ENColors.QCloudBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(badge, color = ENColors.QCloud, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Открыть в браузере", color = ENColors.Text2, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    mode: DataObbMode,
    accessCheck: AccessCheckResult,
    showHidden: Boolean,
    onToggleHidden: (Boolean) -> Unit,
    onRecheck: () -> Unit,
    onSelectMode: (DataObbMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ENColors.Card)
                .border(0.5.dp, ENColors.Border, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Скрытые файлы (.*)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Показывать .SHAREit, .$recycle_bin$ и др.", color = ENColors.Text2, fontSize = 11.5.sp)
            }
            Switch(checked = showHidden, onCheckedChange = onToggleHidden)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Доступ к Android/data и obb", color = ENColors.Text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Проверить",
                color = ENColors.BlueBright,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onRecheck() }
            )
        }

        DataObbMode.entries.forEach { option ->
            val selected = option == mode
            val (badgeText, badgeColor) = when (option) {
                DataObbMode.SAF -> if (selected) "Выбран" to ENColors.Blue else "Выбрать" to ENColors.Input
                DataObbMode.SHIZUKU -> when {
                    !accessCheck.shizukuInstalled -> "Не установлен" to Color(0x33FF9F0A)
                    selected -> "Выбран" to ENColors.Blue
                    else -> "Найден" to Color(0x3330D158)
                }
                DataObbMode.ROOT -> when {
                    !accessCheck.rootGranted -> "Нет Root" to Color(0x33FF453A)
                    selected -> "Активно" to ENColors.Success
                    else -> "Доступен" to Color(0x3330D158)
                }
            }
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
                        .background(badgeColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(badgeText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
