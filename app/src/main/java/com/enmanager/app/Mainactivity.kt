package com.enmanager.app

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.enmanager.app.ui.PlaybackService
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.enmanager.app.data.AccessCheckResult
import com.enmanager.app.data.DataObbMode
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.SortMode
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.data.StorageStats
import com.enmanager.app.data.TrashItem
import com.enmanager.app.ui.ArchiveCreateDialog
import com.enmanager.app.ui.ArchiveViewerScreen
import com.enmanager.app.ui.AudioPlayerScreen
import com.enmanager.app.ui.ApkInspectorDialog
import com.enmanager.app.ui.ApkManagerScreen
import com.enmanager.app.ui.CleanAnalyzeScreen
import com.enmanager.app.ui.CloudScreenEnhanced
import com.enmanager.app.ui.CodeEditorScreen
import com.enmanager.app.ui.ConfirmDeleteDialog
import com.enmanager.app.ui.PhotoGalleryScreen
import com.enmanager.app.ui.WelcomeScreen
import com.enmanager.app.ui.isWelcomeDone
import com.enmanager.app.ui.FileInfoDialog
import com.enmanager.app.ui.GlassFolderIcon
import com.enmanager.app.ui.GlobalAudioController
import com.enmanager.app.ui.ImageToCodeDialog
import com.enmanager.app.ui.MiniAudioPlayerBar
import com.enmanager.app.ui.PhotoViewerScreen
import com.enmanager.app.ui.TransferScreenEnhanced
import com.enmanager.app.ui.TrashScreenEnhanced
import com.enmanager.app.ui.VideoPlayerScreen
import com.enmanager.app.ui.theme.ENColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data class Browser(val path: String, val title: String) : Screen
    data class Category(val category: FileCategory) : Screen
    data object Starred : Screen
    data object Clean : Screen
    data object Transfer : Screen
    data object Cloud : Screen
    data object Trash : Screen
    data object Settings : Screen
    data class Viewer(val entry: FileEntry, val kind: ViewerKind) : Screen
}

enum class ViewerKind { PHOTO, AUDIO, VIDEO, TEXT, ARCHIVE }

private data class FileClipboard(val entries: List<FileEntry>, val isMove: Boolean)

private data class BreadcrumbPart(val label: String, val path: String)

private fun buildBreadcrumbs(path: String, sdCardPath: String?): List<BreadcrumbPart> {
    val internalRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
    val normalized = path.replace('\\', '/').trimEnd('/')
    val (rootPath, rootLabel) = when {
        !sdCardPath.isNullOrBlank() && normalized.startsWith(sdCardPath.trimEnd('/')) ->
            sdCardPath.trimEnd('/') to "SD-карта"
        normalized.startsWith(internalRoot) ->
            internalRoot to "Внутренняя"
        else ->
            "/" to "Корень"
    }

    val parts = mutableListOf(BreadcrumbPart(rootLabel, rootPath))
    if (normalized.length > rootPath.length) {
        val relative = normalized.removePrefix(rootPath).trimStart('/')
        var current = rootPath
        relative.split('/').filter { it.isNotEmpty() }.forEach { segment ->
            current = if (current == "/") "/$segment" else "$current/$segment"
            parts.add(BreadcrumbPart(segment, current))
        }
    }
    return parts
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ENColors.Blue,
                    background = ENColors.Bg,
                    surface = Color(0xFF1C1C1E),
                    onBackground = ENColors.Text,
                    onSurface = ENColors.Text
                )
            ) {
                var welcomeDone by remember { mutableStateOf(isWelcomeDone(this@MainActivity)) }
                if (welcomeDone) {
                    ENmanagerApp()
                } else {
                    WelcomeScreen { welcomeDone = true }
                }
            }
        }
    }
}

@Composable
private fun ENmanagerApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repo = remember { StorageRepository(context) }
    val audio = remember { PlaybackService.audio }
    val scope = rememberCoroutineScope()

    var hasAccess by remember { mutableStateOf(repo.hasAllFilesPermission()) }
    var stats by remember { mutableStateOf<StorageStats?>(null) }
    var backStack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val current = backStack.last()

    var browserItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var needsSafForCurrent by remember { mutableStateOf(false) }
    var categoryItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var starredItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var starredPaths by remember { mutableStateOf(repo.getStarredPaths()) }
    var homeSearchResults by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var largeItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var trashItems by remember { mutableStateOf<List<TrashItem>>(emptyList()) }
    var clipboard by remember { mutableStateOf<FileClipboard?>(null) }

    var dataObbMode by remember { mutableStateOf(repo.getDataObbMode()) }
    var accessCheck by remember { mutableStateOf(AccessCheckResult(false, false)) }
    var showHidden by remember { mutableStateOf(repo.getShowHidden()) }
    var deleteImmediately by remember { mutableStateOf(repo.getDeleteImmediately()) }
    val fileOps = remember { Mutex() }
    var gridView by remember { mutableStateOf(repo.getGridView()) }
    var sortMode by remember { mutableStateOf(SortMode.NAME) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }

    // Общие диалоги
    var archiveTargets by remember { mutableStateOf<List<FileEntry>?>(null) }
    var archiveTargetDir by remember { mutableStateOf<String?>(null) }
    var infoTarget by remember { mutableStateOf<FileEntry?>(null) }
    var imageToCodeTarget by remember { mutableStateOf<FileEntry?>(null) }
    var apkInspectTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileEntry>?>(null) }
    var photoGalleryList by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var videoGalleryList by remember { mutableStateOf<List<FileEntry>>(emptyList()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = repo.hasAllFilesPermission()
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Музыка немесе видео ашық тұрғанда фондық қызмет жұмыс істейді
    val needsPlaybackService = audio.currentTrack != null ||
        backStack.last().let { it is Screen.Viewer && it.kind == ViewerKind.VIDEO }
    LaunchedEffect(needsPlaybackService) {
        if (needsPlaybackService) PlaybackService.start(context) else PlaybackService.stop(context)
    }

    fun push(screen: Screen) {
        searchOpen = false
        searchQuery = ""
        backStack = backStack + screen
    }

    fun navigateToBrowserPath(path: String) {
        val title = File(path).name.ifBlank {
            when {
                stats?.sdCardPath != null && path == stats?.sdCardPath -> "SD-карта"
                path == Environment.getExternalStorageDirectory().absolutePath -> "Внутренняя память"
                else -> path
            }
        }
        val existingIdx = backStack.indexOfLast { it is Screen.Browser && it.path == path }
        backStack = if (existingIdx >= 0) {
            backStack.take(existingIdx + 1)
        } else {
            backStack.dropLast(1) + Screen.Browser(path, title)
        }
    }

    fun pop() {
        if (searchOpen) {
            searchOpen = false
            searchQuery = ""
            return
        }
        if (backStack.size > 1) backStack = backStack.dropLast(1)
    }

    fun openFileSmart(entry: FileEntry, contextList: List<FileEntry> = emptyList()) {
        if (entry.isDirectory) {
            push(Screen.Browser(entry.path, entry.name))
            return
        }
        when {
            repo.isImageFile(entry.name) && !entry.isRootEntry -> {
                val photos = contextList.filter { !it.isDirectory && repo.isImageFile(it.name) }
                    .ifEmpty { listOf(entry) }
                photoGalleryList = photos
                push(Screen.Viewer(entry, ViewerKind.PHOTO))
            }
            repo.isAudioFile(entry.name) && !entry.isRootEntry -> {
                val tracks = contextList.filter { !it.isDirectory && repo.isAudioFile(it.name) }
                    .ifEmpty { listOf(entry) }
                val idx = tracks.indexOfFirst { it.path == entry.path }.coerceAtLeast(0)
                audio.playList(tracks, idx)
                push(Screen.Viewer(entry, ViewerKind.AUDIO))
            }
            repo.isVideoFile(entry.name) && !entry.isRootEntry -> {
                videoGalleryList = contextList.filter { !it.isDirectory && repo.isVideoFile(it.name) }
                push(Screen.Viewer(entry, ViewerKind.VIDEO))
            }
            entry.name.lowercase().endsWith(".zip") && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.ARCHIVE))
            repo.isTextFile(entry.name) && !entry.isRootEntry -> push(Screen.Viewer(entry, ViewerKind.TEXT))
            else -> repo.openExternal(entry)
        }
    }

    fun toggleStar(entry: FileEntry) {
        val added = repo.toggleStarred(entry.path)
        starredPaths = repo.getStarredPaths()
        Toast.makeText(
            context,
            if (added) "Добавлено в избранное" else "Убрано из избранного",
            Toast.LENGTH_SHORT
        ).show()
        if (current is Screen.Starred) refreshTick++
    }

    fun requestArchive(targets: List<FileEntry>, fallbackDir: String? = null) {
        if (targets.isEmpty()) return
        archiveTargets = targets
        archiveTargetDir = fallbackDir ?: File(targets.first().path).parent
    }

    BackHandler(enabled = backStack.size > 1 || searchOpen) { pop() }

    val allFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        hasAccess = repo.hasAllFilesPermission()
        refreshTick++
    }
    val mediaPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshTick++
    }
    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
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
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val all = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed + "android.permission.POST_NOTIFICATIONS"
        } else needed
        val missing = all.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) mediaPermLauncher.launch(missing.toTypedArray())
    }

    LaunchedEffect(current, hasAccess, showHidden, sortMode, deleteImmediately, refreshTick) {
        starredPaths = repo.getStarredPaths()
        when (current) {
            Screen.Home -> stats = repo.loadStorageStats()
            is Screen.Browser -> {
                val (items, restricted) = repo.listDirectory(current.path, showHidden, sortMode)
                browserItems = items
                needsSafForCurrent = restricted
            }
            is Screen.Category -> categoryItems = repo.loadCategoryFiles(current.category, sortMode)
            Screen.Starred -> starredItems = repo.loadStarredEntries()
            Screen.Clean -> {
                stats = repo.loadStorageStats()
                largeItems = repo.loadLargeFiles()
                trashItems = repo.getTrashItems()
            }
            Screen.Trash -> trashItems = repo.getTrashItems()
            Screen.Settings -> accessCheck = repo.checkSpecialAccess()
            else -> Unit
        }
    }

    LaunchedEffect(current, searchQuery, showHidden, refreshTick) {
        if (current is Screen.Home && searchQuery.isNotBlank()) {
            homeSearchResults = repo.searchFiles(searchQuery, showHidden)
        } else if (searchQuery.isBlank()) {
            homeSearchResults = emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ENColors.Bg)
            // Артқы жұмсақ түсті жарық — шыны карталар соның үстінде көрінеді
            .background(Brush.radialGradient(listOf(Color(0x402F6BFF), Color.Transparent), Offset(0f, 250f), 1100f))
            .background(Brush.radialGradient(listOf(Color(0x30BF5AF2), Color.Transparent), Offset(1100f, 1200f), 1000f))
    ) {
        // The video player has its own glass title, so no big app bar there
        // Музыка альбомдық режимде үлкен жоғарғы панельсіз ашылады
        val audioLandscape = current is Screen.Viewer && current.kind == ViewerKind.AUDIO &&
            androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val photoViewer = current is Screen.Viewer && current.kind == ViewerKind.PHOTO
        if ((current !is Screen.Viewer || current.kind != ViewerKind.VIDEO) && !audioLandscape && !photoViewer) {
            TopBar(
                screen = if (current is Screen.Viewer && current.kind == ViewerKind.AUDIO) {
                    current.copy(entry = audio.currentTrack ?: current.entry)
                } else {
                    current
                },
                gridView = gridView,
                sortMode = sortMode,
                onToggleSearch = {
                    searchOpen = !searchOpen
                    if (!searchOpen) searchQuery = ""
                },
                onToggleGrid = {
                    gridView = !gridView
                    repo.setGridView(gridView)
                },
                onSelectSort = { sortMode = it },
                onSettings = { push(Screen.Settings) }
            )
        }

        if (searchOpen) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск файлов и папок...", color = ENColors.Text3, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = ENColors.Text2) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        { Icon(Icons.Rounded.Close, "Тазалау", tint = ENColors.Text2, modifier = Modifier.clip(CircleShape).clickable { searchQuery = "" }) }
                    } else null,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ENColors.Input,
                        unfocusedContainerColor = ENColors.Input,
                        focusedBorderColor = Color(0x66FFFFFF),
                        unfocusedBorderColor = Color(0x26FFFFFF)
                    )
                )
            }
        }

        // Әр экранның айналдыру орны сақталады (артқа қайтқанда басына секірмейді)
        val screenStates = rememberSaveableStateHolder()
        val screenKeys = backStack.mapIndexed { index, screen -> "$index|$screen" }
        val savedKeys = remember { mutableSetOf<String>() }
        LaunchedEffect(screenKeys) {
            (savedKeys - screenKeys.toSet()).forEach { screenStates.removeState(it) }
            savedKeys.clear()
            savedKeys.addAll(screenKeys)
        }

        Box(modifier = Modifier.weight(1f)) {
            screenStates.SaveableStateProvider(screenKeys.last()) {
            when (current) {
                Screen.Home -> {
                    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f),
                            userScrollEnabled = searchQuery.isBlank()
                        ) { page ->
                            if (page == 0) {
                                HomeScreen(
                                    repo = repo,
                                    stats = stats,
                                    starredCount = starredPaths.size,
                                    starredPaths = starredPaths,
                                    showTrash = !deleteImmediately,
                                    searchQuery = searchQuery,
                                    searchResults = homeSearchResults,
                                    onOpenSearchEntry = { entry -> openFileSmart(entry, homeSearchResults) },
                                    onStar = ::toggleStar,
                                    onInfo = { infoTarget = it },
                                    onImageToCode = { imageToCodeTarget = it },
                                    onArchive = { requestArchive(listOf(it)) },
                                    onDeleteRequest = { deleteTargets = listOf(it) },
                                    onCopy = { clipboard = FileClipboard(listOf(it), isMove = false); Toast.makeText(context, "Скопировано в буфер", Toast.LENGTH_SHORT).show() },
                                    onMove = { clipboard = FileClipboard(listOf(it), isMove = true); Toast.makeText(context, "Откройте папку и нажмите «Вставить»", Toast.LENGTH_SHORT).show() },
                                    onClean = { push(Screen.Clean) },
                                    onCategory = { push(Screen.Category(it)) },
                                    onStarred = { push(Screen.Starred) },
                                    onInternal = {
                                        if (!repo.hasAllFilesPermission()) {
                                            allFilesLauncher.launch(repo.buildManageAllFilesIntent())
                                        } else {
                                            push(Screen.Browser(Environment.getExternalStorageDirectory().absolutePath, "Внутренняя память"))
                                        }
                                    },
                                    onSdCard = { sdPath -> push(Screen.Browser(sdPath, "SD-карта")) },
                                    onTransfer = { push(Screen.Transfer) },
                                    onCloud = { push(Screen.Cloud) },
                                    onTrash = { push(Screen.Trash) }
                                )
                            } else {
                                ApkManagerScreen(repo = repo, onShareToTransfer = { push(Screen.Transfer) })
                            }
                        }
                        if (searchQuery.isBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(2) { idx ->
                                    val active = pagerState.currentPage == idx
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .height(6.dp)
                                            .width(if (active) 20.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(if (active) ENColors.BlueBright else ENColors.Text3.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }
                    }
                }
                is Screen.Browser -> BrowserScreen(
                    repo = repo,
                    path = current.path,
                    sdCardPath = stats?.sdCardPath,
                    items = browserItems.filter { searchQuery.isBlank() || it.name.contains(searchQuery, true) },
                    starredPaths = starredPaths,
                    clipboard = clipboard,
                    gridView = gridView,
                    needsSaf = needsSafForCurrent,
                    accessCheck = accessCheck,
                    onBreadcrumbClick = { targetPath -> navigateToBrowserPath(targetPath) },
                    onOpenFolder = { entry -> push(Screen.Browser(entry.path, entry.name)) },
                    onOpenFile = { entry -> openFileSmart(entry, browserItems) },
                    onStar = ::toggleStar,
                    onInfo = { infoTarget = it },
                    onImageToCode = { imageToCodeTarget = it },
                    onInspectApk = { apkInspectTarget = it },
                    onCopy = { entries ->
                        clipboard = FileClipboard(entries, isMove = false)
                        Toast.makeText(context, "Скопировано: ${entries.size}", Toast.LENGTH_SHORT).show()
                    },
                    onMove = { entries ->
                        clipboard = FileClipboard(entries, isMove = true)
                        Toast.makeText(context, "Откройте папку и нажмите «Вставить»", Toast.LENGTH_SHORT).show()
                    },
                    onPaste = {
                        val cb = clipboard ?: return@BrowserScreen
                        scope.launch {
                            var okCount = 0
                            cb.entries.forEach { entry ->
                                val ok = if (cb.isMove) repo.moveEntry(entry, current.path)
                                else repo.copyEntry(entry, current.path)
                                if (ok) okCount++
                            }
                            clipboard = null
                            Toast.makeText(
                                context,
                                if (okCount > 0) "Выполнено: $okCount" else "Не удалось выполнить",
                                Toast.LENGTH_SHORT
                            ).show()
                            refreshTick++
                        }
                    },
                    onCancelClipboard = { clipboard = null },
                    onArchive = { targets -> requestArchive(targets, current.path) },
                    onDeleteRequest = { targets -> deleteTargets = targets },
                    onGrantSaf = { safLauncher.launch(repo.buildSafFolderIntent(repo.safKeyForPath(current.path))) },
                    onOpenSettings = { push(Screen.Settings) },
                    onChanged = { refreshTick++ }
                )
                is Screen.Category -> PhotoGalleryScreen(
                    repo = repo,
                    items = categoryItems.filter { searchQuery.isBlank() || it.name.contains(searchQuery, true) },
                    starredPaths = starredPaths,
                    gridView = gridView,
                    onOpenFile = { entry -> openFileSmart(entry, categoryItems) },
                    onStar = ::toggleStar,
                    onInfo = { infoTarget = it },
                    onImageToCode = { imageToCodeTarget = it },
                    onCopy = { clipboard = FileClipboard(listOf(it), isMove = false); Toast.makeText(context, "Скопировано в буфер", Toast.LENGTH_SHORT).show() },
                    onMove = { clipboard = FileClipboard(listOf(it), isMove = true); Toast.makeText(context, "Откройте папку и нажмите «Вставить»", Toast.LENGTH_SHORT).show() },
                    onArchive = { requestArchive(listOf(it)) },
                    onDeleteRequest = { deleteTargets = listOf(it) },
                    onChanged = { refreshTick++ }
                )
                Screen.Starred -> {
                    if (starredItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("В избранном пока пусто", color = ENColors.Text2, fontSize = 14.sp)
                        }
                    } else {
                        PhotoGalleryScreen(
                            repo = repo,
                            items = starredItems.filter { searchQuery.isBlank() || it.name.contains(searchQuery, true) },
                            starredPaths = starredPaths,
                            gridView = gridView,
                            onOpenFile = { entry -> openFileSmart(entry, starredItems) },
                            onStar = ::toggleStar,
                            onInfo = { infoTarget = it },
                            onImageToCode = { imageToCodeTarget = it },
                            onCopy = { clipboard = FileClipboard(listOf(it), isMove = false); Toast.makeText(context, "Скопировано в буфер", Toast.LENGTH_SHORT).show() },
                            onMove = { clipboard = FileClipboard(listOf(it), isMove = true); Toast.makeText(context, "Откройте папку и нажмите «Вставить»", Toast.LENGTH_SHORT).show() },
                            onArchive = { requestArchive(listOf(it)) },
                            onDeleteRequest = { deleteTargets = listOf(it) },
                            onChanged = { refreshTick++ }
                        )
                    }
                }
                Screen.Clean -> CleanAnalyzeScreen(
                    repo = repo,
                    stats = stats,
                    largeItems = largeItems,
                    trashItems = trashItems,
                    onOpenCategory = { push(Screen.Category(it)) },
                    onOpenTrash = { push(Screen.Trash) },
                    onEmptyTrash = {
                        trashItems = emptyList()
                        scope.launch {
                            fileOps.withLock { withContext(Dispatchers.IO) { repo.emptyTrash() } }
                            Toast.makeText(context, "Корзина очищена", Toast.LENGTH_SHORT).show()
                            refreshTick++
                        }
                    },
                    onOpenFile = { openFileSmart(it, largeItems) },
                    onDeleteLargeFile = { deleteTargets = listOf(it) }
                )
                Screen.Transfer -> com.enmanager.app.ui.RadarTransferScreen(repo = repo)
                Screen.Cloud -> CloudScreenEnhanced(repo = repo)
                Screen.Trash -> TrashScreenEnhanced(
                    items = trashItems,
                    onRestore = { item ->
                        trashItems = trashItems.filterNot { it.id == item.id }
                        scope.launch {
                            val ok = fileOps.withLock { withContext(Dispatchers.IO) { repo.restoreTrashItem(item) } }
                            Toast.makeText(context, if (ok) "Восстановлено" else "Не удалось восстановить", Toast.LENGTH_SHORT).show()
                            refreshTick++
                        }
                    },
                    onRestoreAll = {
                        scope.launch {
                            val count = fileOps.withLock { withContext(Dispatchers.IO) { repo.restoreAllTrash() } }
                            Toast.makeText(context, if (count > 0) "Восстановлено: $count" else "Не удалось восстановить", Toast.LENGTH_SHORT).show()
                            refreshTick++
                        }
                    },
                    onDeleteForever = { item ->
                        trashItems = trashItems.filterNot { it.id == item.id }
                        scope.launch {
                            val ok = fileOps.withLock { withContext(Dispatchers.IO) { repo.deleteTrashPermanently(item) } }
                            Toast.makeText(context, if (ok) "Удалено навсегда" else "Не удалось удалить", Toast.LENGTH_SHORT).show()
                            refreshTick++
                        }
                    },
                    onEmpty = {
                        trashItems = emptyList()
                        scope.launch {
                            fileOps.withLock { withContext(Dispatchers.IO) { repo.emptyTrash() } }
                            Toast.makeText(context, "Корзина очищена", Toast.LENGTH_SHORT).show()
                            refreshTick++
                        }
                    }
                )
                Screen.Settings -> SettingsScreen(
                    mode = dataObbMode,
                    accessCheck = accessCheck,
                    showHidden = showHidden,
                    deleteImmediately = deleteImmediately,
                    onToggleHidden = {
                        showHidden = it
                        repo.setShowHidden(it)
                    },
                    onToggleDeleteImmediately = {
                        deleteImmediately = it
                        repo.setDeleteImmediately(it)
                        refreshTick++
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
                    ViewerKind.PHOTO -> PhotoViewerScreen(current.entry, repo, photoGalleryList.ifEmpty { listOf(current.entry) })
                    ViewerKind.AUDIO -> AudioPlayerScreen(audio, repo)
                    ViewerKind.VIDEO -> key(current.entry.path) {
                        VideoPlayerScreen(current.entry, repo, videoGalleryList) { next ->
                            backStack = backStack.dropLast(1) + Screen.Viewer(next, ViewerKind.VIDEO)
                        }
                    }
                    ViewerKind.TEXT -> CodeEditorScreen(current.entry, repo)
                    ViewerKind.ARCHIVE -> ArchiveViewerScreen(current.entry, repo)
                }
            }
            }
        }

        // Мини-плеер виден на всех экранах, пока играет музыка (кроме самого аудиоплеера)
        if (audio.currentTrack != null && (current !is Screen.Viewer || current.kind != ViewerKind.AUDIO)) {
            MiniAudioPlayerBar(audio = audio) {
                audio.currentTrack?.let { push(Screen.Viewer(it, ViewerKind.AUDIO)) }
            }
        }
    }

    // Диалог создания архива ZIP
    archiveTargets?.let { targets ->
        val dir = archiveTargetDir ?: File(targets.first().path).parent ?: Environment.getExternalStorageDirectory().absolutePath
        ArchiveCreateDialog(
            targets = targets,
            onDismiss = { archiveTargets = null },
            onConfirm = { archiveName, level, separate ->
                archiveTargets = null
                scope.launch {
                    val created = if (separate) {
                        var count = 0
                        targets.forEach { t ->
                            if (repo.compressToZip(t, File(t.path).nameWithoutExtension, level) != null) count++
                        }
                        if (count > 0) "Создано архивов: $count" else "Ошибка архивации"
                    } else {
                        val f = repo.compressEntriesToZip(targets, dir, archiveName, level)
                        if (f != null) "Создан: ${f.name}" else "Ошибка архивации"
                    }
                    Toast.makeText(context, created, Toast.LENGTH_SHORT).show()
                    refreshTick++
                }
            }
        )
    }

    // Диалог свойств файла
    infoTarget?.let { entry ->
        FileInfoDialog(
            entry = entry,
            isStarred = entry.path in starredPaths,
            onDismiss = { infoTarget = null }
        )
    }

    // Диалог «Фото в код»
    imageToCodeTarget?.let { entry ->
        ImageToCodeDialog(
            entry = entry,
            onDismiss = { imageToCodeTarget = null }
        )
    }

    // Диалог «Редактор APK» (из Внутренней памяти)
    apkInspectTarget?.let { entry ->
        ApkInspectorDialog(
            repo = repo,
            title = entry.name,
            apkPath = entry.path,
            onDismiss = { apkInspectTarget = null }
        )
    }

    // Диалог подтверждения удаления
    deleteTargets?.let { targets ->
        ConfirmDeleteDialog(
            targets = targets,
            deleteImmediately = deleteImmediately,
            onDismiss = { deleteTargets = null },
            onConfirm = {
                deleteTargets = null
                if (!repo.hasAllFilesPermission()) {
                    Toast.makeText(context, "Разрешите доступ ко всем файлам и повторите удаление", Toast.LENGTH_LONG).show()
                    allFilesLauncher.launch(repo.buildManageAllFilesIntent())
                } else {
                    val removedPaths = targets.map { it.path }.toSet()
                    browserItems = browserItems.filterNot { it.path in removedPaths }
                    categoryItems = categoryItems.filterNot { it.path in removedPaths }
                    starredItems = starredItems.filterNot { it.path in removedPaths }
                    largeItems = largeItems.filterNot { it.path in removedPaths }
                    homeSearchResults = homeSearchResults.filterNot { it.path in removedPaths }
                    scope.launch {
                        val okCount = fileOps.withLock {
                            withContext(Dispatchers.IO) {
                                var count = 0
                                targets.forEach { entry ->
                                    val ok = runCatching { repo.deleteEntry(entry) }.getOrDefault(false)
                                    if (ok) count++
                                }
                                count
                            }
                        }
                        val msg = when {
                            okCount == 0 -> "Не удалось удалить"
                            deleteImmediately -> "Удалено навсегда: $okCount"
                            else -> "В корзине: $okCount"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        refreshTick++
                    }
                }
            }
        )
    }
}

@Composable
private fun TopBar(
    screen: Screen,
    gridView: Boolean,
    sortMode: SortMode,
    onToggleSearch: () -> Unit,
    onToggleGrid: () -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onSettings: () -> Unit
) {
    var sortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                ENColors.TopBar
            )
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 12.dp),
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
            TopIconButton(Icons.Rounded.Search, onToggleSearch)
            TopIconButton(Icons.Rounded.Settings, onSettings)
        } else {
            val title = when (screen) {
                is Screen.Browser -> screen.title
                is Screen.Category -> screen.category.label
                Screen.Starred -> "Избранное"
                Screen.Clean -> "Очистка и анализ"
                Screen.Transfer -> "Отправить"
                Screen.Cloud -> "Сеть и облако"
                Screen.Trash -> "Корзина"
                Screen.Settings -> "Настройки"
                // Аудиоплеерде атау мұқаба астында тұр, жоғарыда қайталамаймыз
                is Screen.Viewer -> if (screen.kind == ViewerKind.AUDIO) "" else screen.entry.name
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
            if (screen is Screen.Browser || screen is Screen.Category || screen is Screen.Starred) {
                TopIconButton(Icons.Rounded.Search, onToggleSearch)
                if (screen is Screen.Browser || screen is Screen.Category) {
                    Box {
                        TopIconButton(Icons.Rounded.Sort) { sortMenu = true }
                        DropdownMenu(
                            expanded = sortMenu,
                            onDismissRequest = { sortMenu = false },
                            containerColor = Color(0xF21C1C1E),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            SortMode.entries.forEach { m ->
                                val active = m == sortMode
                                DropdownMenuItem(
                                    leadingIcon = {
                                        if (active) {
                                            Icon(Icons.Rounded.Check, null, tint = ENColors.BlueBright, modifier = Modifier.size(18.dp))
                                        } else {
                                            Spacer(Modifier.size(18.dp))
                                        }
                                    },
                                    text = {
                                        Text(
                                            m.label,
                                            color = if (active) ENColors.BlueBright else ENColors.Text,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = { onSelectSort(m); sortMenu = false }
                                )
                            }
                        }
                    }
                }
                TopIconButton(if (gridView) Icons.Rounded.ViewList else Icons.Rounded.GridView, onToggleGrid)
            }
        }
    }
}

@Composable
private fun TopIconButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier.padding(start = 6.dp).size(40.dp).clip(CircleShape).background(ENColors.GlassFill)
            .border(0.8.dp, ENColors.GlassRim, CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = ENColors.Text, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HomeScreen(
    repo: StorageRepository,
    stats: StorageStats?,
    starredCount: Int,
    starredPaths: Set<String>,
    showTrash: Boolean,
    searchQuery: String,
    searchResults: List<FileEntry>,
    onOpenSearchEntry: (FileEntry) -> Unit,
    onStar: (FileEntry) -> Unit,
    onInfo: (FileEntry) -> Unit,
    onImageToCode: (FileEntry) -> Unit,
    onArchive: (FileEntry) -> Unit,
    onDeleteRequest: (FileEntry) -> Unit,
    onCopy: (FileEntry) -> Unit,
    onMove: (FileEntry) -> Unit,
    onClean: () -> Unit,
    onCategory: (FileCategory) -> Unit,
    onStarred: () -> Unit,
    onInternal: () -> Unit,
    onSdCard: (String) -> Unit,
    onTransfer: () -> Unit,
    onCloud: () -> Unit,
    onTrash: () -> Unit
) {
    if (searchQuery.isNotBlank()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Результаты поиска (${searchResults.size})",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (searchResults.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Ничего не найдено по «$searchQuery»",
                        color = ENColors.Text2,
                        fontSize = 13.5.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(searchResults, key = { it.path }) { entry ->
                        FileRow(
                            repo = repo,
                            entry = entry,
                            isStarred = entry.path in starredPaths,
                            isSelected = false,
                            selectionMode = false,
                            onClick = { onOpenSearchEntry(entry) },
                            onLongClick = {},
                            onShare = if (!entry.isDirectory) ({ repo.shareEntry(entry) }) else null,
                            onCopy = { onCopy(entry) },
                            onMove = { onMove(entry) },
                            onStar = { onStar(entry) },
                            onInfo = { onInfo(entry) },
                            onImageToCode = { onImageToCode(entry) },
                            onZip = { onArchive(entry) },
                            onDelete = { onDeleteRequest(entry) }
                        )
                    }
                }
            }
        }
        return
    }

    val pct = stats?.percent ?: 0
    val usedText = StorageRepository.formatSize(stats?.usedBytes ?: 0L)
    val totalText = if ((stats?.totalBytes ?: 0L) > 0L) StorageRepository.formatSize(stats!!.totalBytes) else ""
    val freeText = if ((stats?.freeBytes ?: 0L) > 0L) "Свободно ${StorageRepository.formatSize(stats!!.freeBytes)}" else "—"
    val sdPath = stats?.sdCardPath

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(ENColors.HeroTop, ENColors.HeroBottom)))
                .border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(22.dp))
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
                    Text("Внутренняя память", color = ENColors.Text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)) { append(usedText) }
                        if (totalText.isNotEmpty()) {
                            withStyle(SpanStyle(color = ENColors.Text2, fontSize = 13.sp, fontWeight = FontWeight.Medium)) { append(" / $totalText") }
                        }
                    }
                )
                Spacer(Modifier.height(2.dp))
                Text(freeText, color = ENColors.Text3, fontSize = 11.5.sp)
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)).background(ENColors.Track)) {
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
            CategoryCard(Modifier.weight(1f), "Фото", StorageRepository.formatSize(stats?.photoBytes ?: 0L), Icons.Rounded.Image, ENColors.CatPhoto, ENColors.CatPhotoBg, ENColors.CatPhotoBorder) { onCategory(FileCategory.PHOTO) }
            CategoryCard(Modifier.weight(1f), "Аудио", StorageRepository.formatSize(stats?.audioBytes ?: 0L), Icons.Rounded.MusicNote, ENColors.CatAudio, ENColors.CatAudioBg, ENColors.CatAudioBorder) { onCategory(FileCategory.AUDIO) }
            CategoryCard(Modifier.weight(1f), "Видео", StorageRepository.formatSize(stats?.videoBytes ?: 0L), Icons.Rounded.Videocam, ENColors.CatVideo, ENColors.CatVideoBg, ENColors.CatVideoBorder) { onCategory(FileCategory.VIDEO) }
            CategoryCard(Modifier.weight(1f), "Документы", StorageRepository.formatSize(stats?.docBytes ?: 0L), Icons.Rounded.Description, ENColors.CatDoc, ENColors.CatDocBg, ENColors.CatDocBorder) { onCategory(FileCategory.DOC) }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier
                    .weight(1.35f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ENColors.GlassFill)
                    .border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(16.dp))
                    .clickable { onCategory(FileCategory.ARCHIVE) }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.FolderZip, null, tint = ENColors.CatVideo, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(9.dp))
                Text("Архивы", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(StorageRepository.formatSize(stats?.archiveBytes ?: 0L), color = ENColors.Text2, fontSize = 11.5.sp)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ENColors.GlassFill)
                    .border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(16.dp))
                    .clickable { onStarred() }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Star, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(8.dp))
                Text("Избранное", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                Text("$starredCount", color = ENColors.Text2, fontSize = 11.5.sp)
            }
        }

        Text("Быстрый доступ", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)

        if (sdPath != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard(Modifier.weight(1f), "Внутренняя", if (totalText.isNotEmpty()) "$usedText / $totalText" else "Открыть", Icons.Rounded.Smartphone, ENColors.QInternal, ENColors.QInternalTop, ENColors.QInternalBottom, ENColors.QInternalBorder, onInternal)
                QuickCard(Modifier.weight(1f), "SD-карта", "${StorageRepository.formatSize(stats.sdUsedBytes)} / ${StorageRepository.formatSize(stats.sdTotalBytes)}", Icons.Rounded.SdCard, ENColors.QSd, ENColors.QSdTop, ENColors.QSdBottom, ENColors.QSdBorder) { onSdCard(sdPath) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard(Modifier.weight(1f), "Отправить", "Wi-Fi • QR", Icons.Rounded.Wifi, ENColors.QTransfer, ENColors.QTransferTop, ENColors.QTransferBottom, ENColors.QTransferBorder, onTransfer)
                QuickCard(Modifier.weight(1f), "Сеть", "Облако", Icons.Rounded.Cloud, ENColors.QCloud, ENColors.QCloudTop, ENColors.QCloudBottom, ENColors.QCloudBorder, onCloud)
            }
            if (showTrash) {
                val tc = stats?.trashCount ?: 0
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickCard(
                        Modifier.weight(1f),
                        "Корзина",
                        if (tc > 0) "$tc эл." else "Пусто",
                        Icons.Rounded.Delete,
                        Color(0xFFE08B86),
                        Color(0x38FF453A),
                        Color(0x24691D1A),
                        Color(0x47E08B86),
                        onTrash
                    )
                    Spacer(Modifier.weight(1f))
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard(Modifier.weight(1f), "Внутренняя", if (totalText.isNotEmpty()) "$usedText / $totalText" else "Открыть", Icons.Rounded.Smartphone, ENColors.QInternal, ENColors.QInternalTop, ENColors.QInternalBottom, ENColors.QInternalBorder, onInternal)
                QuickCard(Modifier.weight(1f), "Отправить", "Wi-Fi • QR", Icons.Rounded.Wifi, ENColors.QTransfer, ENColors.QTransferTop, ENColors.QTransferBottom, ENColors.QTransferBorder, onTransfer)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard(Modifier.weight(1f), "Сеть", "Облако", Icons.Rounded.Cloud, ENColors.QCloud, ENColors.QCloudTop, ENColors.QCloudBottom, ENColors.QCloudBorder, onCloud)
                if (showTrash) {
                    val tc = stats?.trashCount ?: 0
                    QuickCard(
                        Modifier.weight(1f),
                        "Корзина",
                        if (tc > 0) "$tc эл." else "Пусто",
                        Icons.Rounded.Delete,
                        Color(0xFFE08B86),
                        Color(0x38FF453A),
                        Color(0x24691D1A),
                        Color(0x47E08B86),
                        onTrash
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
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
            .background(ENColors.GlassFill)
            .border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(19.dp))
            .clickable { onClick() }
            .padding(horizontal = 3.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.95f), tint.copy(alpha = 0.6f)))).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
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
            .background(ENColors.GlassFill)
            .border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.95f), tint.copy(alpha = 0.6f)))).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(27.dp))
        }
        Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = ENColors.Text2, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BrowserScreen(
    repo: StorageRepository,
    path: String,
    sdCardPath: String?,
    items: List<FileEntry>,
    starredPaths: Set<String>,
    clipboard: FileClipboard?,
    gridView: Boolean,
    needsSaf: Boolean,
    accessCheck: AccessCheckResult,
    onBreadcrumbClick: (String) -> Unit,
    onOpenFolder: (FileEntry) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onStar: (FileEntry) -> Unit,
    onInfo: (FileEntry) -> Unit,
    onImageToCode: (FileEntry) -> Unit,
    onInspectApk: (FileEntry) -> Unit,
    onCopy: (List<FileEntry>) -> Unit,
    onMove: (List<FileEntry>) -> Unit,
    onPaste: () -> Unit,
    onCancelClipboard: () -> Unit,
    onArchive: (List<FileEntry>) -> Unit,
    onDeleteRequest: (List<FileEntry>) -> Unit,
    onGrantSaf: () -> Unit,
    onOpenSettings: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    var fabMenu by remember { mutableStateOf(false) }
    var dialogKind by remember { mutableStateOf<String?>(null) }
    var dialogInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var selectedPaths by remember(path) { mutableStateOf(setOf<String>()) }

    val selectionMode = selectedPaths.isNotEmpty()
    val selectedEntries = remember(selectedPaths, items) { items.filter { it.path in selectedPaths } }
    val breadcrumbs = remember(path, sdCardPath) { buildBreadcrumbs(path, sdCardPath) }
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    fun toggleSelect(entry: FileEntry) {
        if (entry.isRootEntry) return
        selectedPaths = if (entry.path in selectedPaths) {
            selectedPaths - entry.path
        } else {
            selectedPaths + entry.path
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Apple-style frosted capsule breadcrumbs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xB81C1C1E))
                    .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                breadcrumbs.forEachIndexed { idx, part ->
                    val isCurrent = idx == breadcrumbs.lastIndex
                    if (idx > 0) {
                        Text("›", color = Color(0x66EBEBF5), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 2.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isCurrent) Color(0x2E0A84FF) else Color(0x0DFFFFFF))
                            .border(
                                0.5.dp,
                                if (isCurrent) Color(0x70409CFF) else Color(0x14FFFFFF),
                                RoundedCornerShape(9.dp)
                            )
                            .clickable(enabled = !isCurrent) { onBreadcrumbClick(part.path) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = part.label,
                            color = if (isCurrent) Color.White else Color(0xC2EBEBF5),
                            fontSize = 11.5.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Баннер буфера обмена (Вставить / Отмена)
            if (clipboard != null && !needsSaf && !selectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1C33))
                        .border(0.5.dp, Color(0x66409CFF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${if (clipboard.isMove) "Перенос" else "Копия"}: ${clipboard.entries.size} эл.",
                        color = ENColors.Text,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ENColors.Blue)
                                .clickable { onPaste() }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text("Вставить", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ENColors.Input)
                                .clickable { onCancelClipboard() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Отмена", color = ENColors.Text2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            if (needsSaf) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(20.dp)).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(20.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ограничение Android 13–17", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Система блокирует SAF-доступ к Android/data и obb. Root: ${if (accessCheck.rootGranted) "Активен" else "Нет"} • Shizuku: ${if (accessCheck.shizukuInstalled) "Установлен" else "Не установлен"}.",
                        color = ENColors.Text2, fontSize = 12.5.sp, lineHeight = 18.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(ENColors.Blue).clickable { onOpenSettings() }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("Настроить доступ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(ENColors.Input).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(12.dp)).clickable { onGrantSaf() }.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("SAF", color = ENColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            } else if (gridView) {
                LazyVerticalGrid(
                    columns = if (isLandscape) GridCells.Adaptive(minSize = 116.dp) else GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 92.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(items, key = { it.path }) { entry ->
                        FileGridCard(
                            repo = repo,
                            entry = entry,
                            isStarred = entry.path in starredPaths,
                            isSelected = entry.path in selectedPaths,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) toggleSelect(entry)
                                else if (entry.isDirectory) onOpenFolder(entry)
                                else onOpenFile(entry)
                            },
                            onLongClick = { toggleSelect(entry) },
                            onShare = if (!entry.isDirectory) ({ repo.shareEntry(entry) }) else null,
                            onCopy = { onCopy(listOf(entry)) },
                            onMove = { onMove(listOf(entry)) },
                            onStar = { onStar(entry) },
                            onInfo = { onInfo(entry) },
                            onImageToCode = { onImageToCode(entry) },
                            onInspectApk = { onInspectApk(entry) },
                            onRename = { renameTarget = entry; dialogInput = entry.name; dialogKind = "rename" },
                            onZip = { onArchive(listOf(entry)) },
                            onDelete = { onDeleteRequest(listOf(entry)) }
                        )
                    }
                }
            } else if (isLandscape) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp, 6.dp, 14.dp, 92.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(items, key = { it.path }) { entry ->
                        FileRow(
                            repo = repo,
                            entry = entry,
                            isStarred = entry.path in starredPaths,
                            isSelected = entry.path in selectedPaths,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) toggleSelect(entry)
                                else if (entry.isDirectory) onOpenFolder(entry)
                                else onOpenFile(entry)
                            },
                            onLongClick = { toggleSelect(entry) },
                            onShare = if (!entry.isDirectory) ({ repo.shareEntry(entry) }) else null,
                            onCopy = { onCopy(listOf(entry)) },
                            onMove = { onMove(listOf(entry)) },
                            onStar = { onStar(entry) },
                            onInfo = { onInfo(entry) },
                            onImageToCode = { onImageToCode(entry) },
                            onInspectApk = { onInspectApk(entry) },
                            onRename = { renameTarget = entry; dialogInput = entry.name; dialogKind = "rename" },
                            onZip = { onArchive(listOf(entry)) },
                            onDelete = { onDeleteRequest(listOf(entry)) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp, 6.dp, 12.dp, 92.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items, key = { it.path }) { entry ->
                        FileRow(
                            repo = repo,
                            entry = entry,
                            isStarred = entry.path in starredPaths,
                            isSelected = entry.path in selectedPaths,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) toggleSelect(entry)
                                else if (entry.isDirectory) onOpenFolder(entry)
                                else onOpenFile(entry)
                            },
                            onLongClick = { toggleSelect(entry) },
                            onShare = if (!entry.isDirectory) ({ repo.shareEntry(entry) }) else null,
                            onCopy = { onCopy(listOf(entry)) },
                            onMove = { onMove(listOf(entry)) },
                            onStar = { onStar(entry) },
                            onInfo = { onInfo(entry) },
                            onImageToCode = { onImageToCode(entry) },
                            onInspectApk = { onInspectApk(entry) },
                            onRename = { renameTarget = entry; dialogInput = entry.name; dialogKind = "rename" },
                            onZip = { onArchive(listOf(entry)) },
                            onDelete = { onDeleteRequest(listOf(entry)) }
                        )
                    }
                }
            }
        }

        // Нижняя панель мультивыбора
        if (selectionMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xF5141A24))
                    .border(0.5.dp, ENColors.BorderBright, RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Close,
                        null,
                        tint = ENColors.Text2,
                        modifier = Modifier.size(28.dp).clip(CircleShape).clickable { selectedPaths = emptySet() }.padding(4.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("${selectedEntries.size}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MultiBarBtn("Копия") { onCopy(selectedEntries); selectedPaths = emptySet() }
                    MultiBarBtn("Перенос") { onMove(selectedEntries); selectedPaths = emptySet() }
                    MultiBarBtn("Архив") { onArchive(selectedEntries); selectedPaths = emptySet() }
                    MultiBarBtn("Удалить", ENColors.Danger) { onDeleteRequest(selectedEntries); selectedPaths = emptySet() }
                }
            }
        } else if (!needsSaf) {
            Box(modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp)) {
                Box(
                    modifier = Modifier.size(50.dp).clip(CircleShape).background(Color(0xE62C2C2E)).border(0.5.dp, ENColors.BorderBright, CircleShape).clickable { fabMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                DropdownMenu(
                    expanded = fabMenu,
                    onDismissRequest = { fabMenu = false },
                    containerColor = Color(0xF21C1C1E),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, tint = ENColors.CatDoc) },
                        text = { Text("Новая папка", color = ENColors.Text) },
                        onClick = { fabMenu = false; dialogInput = ""; dialogKind = "folder" }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.NoteAdd, null, tint = ENColors.QTransfer) },
                        text = { Text("Новый файл", color = ENColors.Text) },
                        onClick = { fabMenu = false; dialogInput = ""; dialogKind = "file" }
                    )
                }
            }
        }
    }

    if (dialogKind != null) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1E),
            onDismissRequest = { dialogKind = null },
            title = { Text(when (dialogKind) { "folder" -> "Новая папка"; "file" -> "Новый файл"; else -> "Переименовать" }, color = Color.White) },
            text = { OutlinedTextField(value = dialogInput, onValueChange = { dialogInput = it }, singleLine = true, placeholder = { Text("Введите имя") }) },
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
                }) { Text("Сохранить", color = ENColors.BlueBright) }
            },
            dismissButton = { TextButton(onClick = { dialogKind = null }) { Text("Отмена", color = ENColors.Text2) } }
        )
    }
}

@Composable
private fun MultiBarBtn(label: String, textColor: Color = ENColors.Text, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(ENColors.Input)
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(label, color = textColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CategoryScreen(
    repo: StorageRepository,
    items: List<FileEntry>,
    starredPaths: Set<String>,
    gridView: Boolean,
    onOpenFile: (FileEntry) -> Unit,
    onStar: (FileEntry) -> Unit,
    onInfo: (FileEntry) -> Unit,
    onImageToCode: (FileEntry) -> Unit,
    onCopy: (FileEntry) -> Unit,
    onMove: (FileEntry) -> Unit,
    onArchive: (FileEntry) -> Unit,
    onDeleteRequest: (FileEntry) -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var dialogInput by remember { mutableStateOf("") }

    if (gridView) {
        LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.path }) { entry ->
                FileGridCard(
                    repo = repo,
                    entry = entry,
                    isStarred = entry.path in starredPaths,
                    isSelected = false,
                    selectionMode = false,
                    onClick = { onOpenFile(entry) },
                    onLongClick = {},
                    onShare = if (!entry.isDirectory) ({ repo.shareEntry(entry) }) else null,
                    onCopy = { onCopy(entry) },
                    onMove = { onMove(entry) },
                    onStar = { onStar(entry) },
                    onInfo = { onInfo(entry) },
                    onImageToCode = { onImageToCode(entry) },
                    onRename = { renameTarget = entry; dialogInput = entry.name },
                    onZip = { onArchive(entry) },
                    onDelete = { onDeleteRequest(entry) }
                )
            }
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(items, key = { it.path }) { entry ->
                FileRow(
                    repo = repo,
                    entry = entry,
                    isStarred = entry.path in starredPaths,
                    isSelected = false,
                    selectionMode = false,
                    onClick = { onOpenFile(entry) },
                    onLongClick = {},
                    onShare = if (!entry.isDirectory) ({ repo.shareEntry(entry) }) else null,
                    onCopy = { onCopy(entry) },
                    onMove = { onMove(entry) },
                    onStar = { onStar(entry) },
                    onInfo = { onInfo(entry) },
                    onImageToCode = { onImageToCode(entry) },
                    onRename = { renameTarget = entry; dialogInput = entry.name },
                    onZip = { onArchive(entry) },
                    onDelete = { onDeleteRequest(entry) }
                )
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            containerColor = Color(0xFF1C1C1E),
            onDismissRequest = { renameTarget = null },
            title = { Text("Переименовать", color = Color.White) },
            text = { OutlinedTextField(value = dialogInput, onValueChange = { dialogInput = it }, singleLine = true, placeholder = { Text("Введите имя") }) },
            confirmButton = {
                TextButton(onClick = {
                    val ok = renameTarget?.let { repo.renameEntry(it, dialogInput) } ?: false
                    renameTarget = null
                    Toast.makeText(context, if (ok) "Готово" else "Ошибка", Toast.LENGTH_SHORT).show()
                    onChanged()
                }) { Text("Сохранить", color = ENColors.BlueBright) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Отмена", color = ENColors.Text2) } }
        )
    }
}

@Composable
private fun FileThumb(repo: StorageRepository, entry: FileEntry, modifier: Modifier) {
    if (entry.isDirectory) { GlassFolderIcon(modifier = modifier); return }
    val hasMediaThumb = repo.isImageFile(entry.name) || repo.isVideoFile(entry.name) || repo.isAudioFile(entry.name)
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = entry.path) {
        if (hasMediaThumb && !entry.isRootEntry) value = repo.loadThumbnail(entry.path)
    }
    if (bmp != null) {
        Image(bitmap = bmp!!.asImageBitmap(), contentDescription = entry.name, modifier = modifier.clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
    } else {
        val (icon, tint, bg) = when {
            repo.isImageFile(entry.name) -> Triple(Icons.Rounded.Image, ENColors.CatPhoto, ENColors.CatPhotoBg)
            repo.isAudioFile(entry.name) -> Triple(Icons.Rounded.AudioFile, ENColors.CatAudio, ENColors.CatAudioBg)
            repo.isVideoFile(entry.name) -> Triple(Icons.Rounded.Videocam, ENColors.CatVideo, ENColors.CatVideoBg)
            repo.isArchiveFile(entry.name) -> Triple(Icons.Rounded.FolderZip, ENColors.CatVideo, ENColors.CatVideoBg)
            repo.isTextFile(entry.name) -> Triple(Icons.Rounded.Description, ENColors.CatDoc, ENColors.CatDocBg)
            else -> Triple(Icons.Rounded.InsertDriveFile, ENColors.Text2, ENColors.Input)
        }
        Box(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun FileActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    repo: StorageRepository,
    entry: FileEntry,
    isStarred: Boolean,
    onShare: (() -> Unit)?,
    onCopy: (() -> Unit)?,
    onMove: (() -> Unit)?,
    onStar: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    onImageToCode: (() -> Unit)? = null,
    onInspectApk: (() -> Unit)? = null,
    onRename: (() -> Unit)?,
    onZip: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = Color(0xF21C1C1E),
        shape = RoundedCornerShape(16.dp)
    ) {
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, tint = ENColors.QCloud) },
            text = { Text("Открыть в другом", color = ENColors.Text) },
            onClick = { onDismiss(); repo.openExternal(entry) }
        )
        if (onShare != null && !entry.isDirectory && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Share, null, tint = ENColors.QTransfer) },
                text = { Text("Поделиться", color = ENColors.Text) },
                onClick = { onDismiss(); onShare() }
            )
        }
        if (onCopy != null && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = ENColors.Text2) },
                text = { Text("Копировать", color = ENColors.Text) },
                onClick = { onDismiss(); onCopy() }
            )
        }
        if (onMove != null && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.DriveFileMove, null, tint = ENColors.Text2) },
                text = { Text("Переместить", color = ENColors.Text) },
                onClick = { onDismiss(); onMove() }
            )
        }
        if (onZip != null && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.FolderZip, null, tint = ENColors.CatVideo) },
                text = { Text("Добавить в ZIP", color = ENColors.Text) },
                onClick = { onDismiss(); onZip() }
            )
        }
        if (onStar != null && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        null,
                        tint = Color(0xFFF59E0B)
                    )
                },
                text = { Text(if (isStarred) "Убрать из избранного" else "В избранное", color = ENColors.Text) },
                onClick = { onDismiss(); onStar() }
            )
        }
        if (onRename != null && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null, tint = ENColors.QInternal) },
                text = { Text("Переименовать", color = ENColors.Text) },
                onClick = { onDismiss(); onRename() }
            )
        }
        if (onInspectApk != null && !entry.isDirectory && !entry.isRootEntry && entry.name.substringAfterLast('.', "").lowercase() in setOf("apk", "xapk", "apks", "apkm")) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Code, null, tint = ENColors.Success) },
                text = { Text("Редактор APK", color = ENColors.Text) },
                onClick = { onDismiss(); onInspectApk() }
            )
        }
        if (onImageToCode != null && repo.isImageFile(entry.name) && !entry.isDirectory && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Code, null, tint = ENColors.CyanBar) },
                text = { Text("Фото в код", color = ENColors.Text) },
                onClick = { onDismiss(); onImageToCode() }
            )
        }
        if (onInfo != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Info, null, tint = ENColors.BlueBright) },
                text = { Text("Свойства", color = ENColors.Text) },
                onClick = { onDismiss(); onInfo() }
            )
        }
        if (onDelete != null && !entry.isRootEntry) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = ENColors.Danger) },
                text = { Text("Удалить", color = ENColors.Danger) },
                onClick = { onDismiss(); onDelete() }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    repo: StorageRepository,
    entry: FileEntry,
    isStarred: Boolean = false,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onShare: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onStar: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onImageToCode: (() -> Unit)? = null,
    onInspectApk: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onZip: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    val showMenu = !selectionMode && (onShare != null || onCopy != null || onMove != null || onStar != null || onInfo != null || onImageToCode != null || onInspectApk != null || onRename != null || onZip != null || onDelete != null)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) Color(0x2C0A84FF) else Color(0xCC1C1C1E))
            .border(
                if (isSelected) 1.dp else 0.5.dp,
                if (isSelected) ENColors.BlueBright else Color(0x20FFFFFF),
                RoundedCornerShape(16.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) ENColors.Blue else Color.Transparent)
                    .border(1.5.dp, if (isSelected) ENColors.BlueBright else ENColors.Text2, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
            Spacer(Modifier.width(9.dp))
        }
        FileThumb(repo, entry, Modifier.size(40.dp))
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.name, color = ENColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (isStarred) {
                    Icon(Icons.Rounded.Star, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(13.dp))
                }
            }
            Text(if (entry.isDirectory) "${entry.childCount} эл." else StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 11.sp)
        }
        if (showMenu) {
            Box {
                Icon(Icons.Rounded.MoreVert, null, tint = ENColors.Text2, modifier = Modifier.size(28.dp).clip(CircleShape).clickable { menuOpen = true }.padding(4.dp))
                FileActionsMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    repo = repo,
                    entry = entry,
                    isStarred = isStarred,
                    onShare = onShare,
                    onCopy = onCopy,
                    onMove = onMove,
                    onStar = onStar,
                    onInfo = onInfo,
                    onImageToCode = onImageToCode,
                    onInspectApk = onInspectApk,
                    onRename = onRename,
                    onZip = onZip,
                    onDelete = onDelete
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    repo: StorageRepository,
    entry: FileEntry,
    isStarred: Boolean = false,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onShare: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onStar: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onImageToCode: (() -> Unit)? = null,
    onInspectApk: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onZip: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    val showMenu = !selectionMode && (onShare != null || onCopy != null || onMove != null || onStar != null || onInfo != null || onImageToCode != null || onInspectApk != null || onRename != null || onZip != null || onDelete != null)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) Color(0x2C0A84FF) else Color(0xCC1C1C1E))
            .border(
                if (isSelected) 1.dp else 0.5.dp,
                if (isSelected) ENColors.BlueBright else Color(0x20FFFFFF),
                RoundedCornerShape(18.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FileThumb(repo, entry, Modifier.size(64.dp))
            Text(entry.name, color = ENColors.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (entry.isDirectory) "${entry.childCount} эл." else StorageRepository.formatSize(entry.sizeBytes), color = ENColors.Text2, fontSize = 10.sp)
        }
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(19.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) ENColors.Blue else Color(0x99000000))
                    .border(1.5.dp, if (isSelected) ENColors.BlueBright else ENColors.Text2, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        } else if (isStarred) {
            Icon(
                Icons.Rounded.Star,
                null,
                tint = Color(0xFFF59E0B),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(14.dp)
            )
        }
        if (showMenu) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                Icon(
                    Icons.Rounded.MoreVert,
                    null,
                    tint = ENColors.Text2,
                    modifier = Modifier.size(26.dp).clip(CircleShape).clickable { menuOpen = true }.padding(4.dp)
                )
                FileActionsMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    repo = repo,
                    entry = entry,
                    isStarred = isStarred,
                    onShare = onShare,
                    onCopy = onCopy,
                    onMove = onMove,
                    onStar = onStar,
                    onInfo = onInfo,
                    onImageToCode = onImageToCode,
                    onInspectApk = onInspectApk,
                    onRename = onRename,
                    onZip = onZip,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun TrashScreen(
    items: List<TrashItem>,
    onRestore: (TrashItem) -> Unit,
    onDeleteForever: (TrashItem) -> Unit,
    onEmpty: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (items.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${items.size} объектов", color = ENColors.Text2, fontSize = 12.5.sp)
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0x28FF453A)).clickable { onEmpty() }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DeleteSweep, null, tint = ENColors.Danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Очистить всё", color = ENColors.Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Корзина пуста", color = ENColors.Text2, fontSize = 14.sp)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(14.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.originalName, color = ENColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(StorageRepository.formatSize(item.sizeBytes), color = ENColors.Text2, fontSize = 11.sp)
                        }
                        Icon(Icons.Rounded.RestoreFromTrash, null, tint = ENColors.BlueBright, modifier = Modifier.size(30.dp).clip(CircleShape).clickable { onRestore(item) }.padding(4.dp))
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Delete, null, tint = ENColors.Danger, modifier = Modifier.size(30.dp).clip(CircleShape).clickable { onDeleteForever(item) }.padding(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferScreen(repo: StorageRepository) {
    val tabs = listOf(FileCategory.PHOTO, FileCategory.VIDEO, FileCategory.AUDIO, FileCategory.DOC, FileCategory.ARCHIVE)
    var activeTab by remember { mutableStateOf(FileCategory.PHOTO) }
    var items by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    LaunchedEffect(activeTab) { items = repo.loadCategoryFiles(activeTab) }

    Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(20.dp)).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(20.dp)).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(ENColors.QTransferBottom).border(1.dp, ENColors.QTransferBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Wifi, null, tint = ENColors.QTransfer, modifier = Modifier.size(30.dp))
            }
            Text("Локальная отправка Wi-Fi", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text("Выберите файл для отправки через системный Share", color = ENColors.Text2, fontSize = 11.5.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEach { cat ->
                val active = cat == activeTab
                Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (active) ENColors.Blue else ENColors.Input).clickable { activeTab = cat }.padding(horizontal = 14.dp, vertical = 7.dp)) {
                    Text(cat.label, color = if (active) Color.White else ENColors.Text2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items, key = { it.path }) { entry ->
                FileRow(
                    repo = repo,
                    entry = entry,
                    onClick = { repo.shareEntry(entry) },
                    onShare = { repo.shareEntry(entry) }
                )
            }
        }
    }
}

@Composable
private fun CloudScreen(repo: StorageRepository) {
    data class CloudItem(val name: String, val badge: String, val fg: Color, val bg: Color, val url: String)
    val services = listOf(
        CloudItem("Google Диск", "GD", Color(0xFF7CB7FF), Color(0x2B2563EB), "https://drive.google.com"),
        CloudItem("Яндекс Диск", "ЯД", Color(0xFFFFD66B), Color(0x2BD97706), "https://disk.yandex.ru"),
        CloudItem("Microsoft OneDrive", "OD", Color(0xFF78C8FF), Color(0x2B0284C7), "https://onedrive.live.com"),
        CloudItem("Dropbox", "DB", Color(0xFF8EA4FF), Color(0x2B4F46E5), "https://www.dropbox.com"),
        CloudItem("Облако Mail.ru", "MR", Color(0xFF66C2FF), Color(0x2B0369A1), "https://cloud.mail.ru"),
        CloudItem("iCloud Drive", "iC", Color(0xFFD6E4F0), Color(0x2B64748B), "https://www.icloud.com/iclouddrive")
    )
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(services) { s ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(16.dp)).clickable { repo.openUrl(s.url) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(s.bg).border(0.5.dp, s.fg.copy(alpha = 0.35f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text(s.badge, color = s.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
    deleteImmediately: Boolean,
    onToggleHidden: (Boolean) -> Unit,
    onToggleDeleteImmediately: (Boolean) -> Unit,
    onRecheck: () -> Unit,
    onSelectMode: (DataObbMode) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Скрытые файлы (.*)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Показывать папки, начинающиеся с точки", color = ENColors.Text2, fontSize = 11.5.sp)
            }
            Switch(checked = showHidden, onCheckedChange = onToggleHidden, colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ENColors.Success, uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF39393D), uncheckedBorderColor = Color.Transparent))
        }

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ENColors.GlassFill).border(0.8.dp, ENColors.GlassRim, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Сразу удалять", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Скрывает корзину и удаляет файлы навсегда", color = ENColors.Text2, fontSize = 11.5.sp)
            }
            Switch(checked = deleteImmediately, onCheckedChange = onToggleDeleteImmediately, colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ENColors.Success, uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF39393D), uncheckedBorderColor = Color.Transparent))
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Доступ к Android/data и obb", color = ENColors.Text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Проверить", color = ENColors.BlueBright, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onRecheck() })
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
                    .border(0.5.dp, if (selected) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(16.dp))
                    .clickable { onSelectMode(option) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(option.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(option.subtitle, color = ENColors.Text2, fontSize = 11.5.sp)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(badgeColor).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(badgeText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
