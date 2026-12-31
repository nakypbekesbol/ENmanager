package com.enmanager.app

import com.enmanager.app.ui.LiquidGlassOverlayView
import com.enmanager.app.ui.LiquidGlassRegistry
import com.enmanager.app.ui.neonBackdrop
import com.enmanager.app.ui.glass
import com.enmanager.app.ui.GlassPage
import com.enmanager.app.ui.GlassFloatingButton
import com.enmanager.app.ui.SearchBar
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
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
import com.enmanager.app.ui.GlassMenu
import com.enmanager.app.ui.PhotoAction
import com.enmanager.app.ui.isApkPackage
import com.enmanager.app.ui.matte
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
import com.enmanager.app.ui.ENAppIcon
import com.enmanager.app.ui.GlassHome
import com.enmanager.app.ui.GlassSettings
import com.enmanager.app.ui.GlobalAudioController
import com.enmanager.app.ui.ImageToCodeDialog
import com.enmanager.app.ui.MusicIsland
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
    data object Packages : Screen
    data object Apps : Screen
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
            com.enmanager.app.ui.InstallHost()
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

    // Фоновый сервис работает, пока открыта музыка или видео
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
            isApkPackage(entry.name) && !entry.isRootEntry -> com.enmanager.app.ui.InstallRequest.file = java.io.File(entry.path)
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

    // Остров лежит поверх экрана и не меняет размер основного содержимого
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ENColors.Bg)
                // Мягкая цветная подсветка сзади: поверх неё видны стеклянные карточки
                .background(Brush.radialGradient(listOf(Color(0x402F6BFF), Color.Transparent), Offset(0f, 250f), 1100f))
                .background(Brush.radialGradient(listOf(Color(0x30BF5AF2), Color.Transparent), Offset(1100f, 1200f), 1000f))
        ) {
            var glassHeader: @Composable () -> Unit = {}
            // The video player has its own glass title, so no big app bar there
            // В альбомном режиме музыка открывается без большой верхней панели
            val audioLandscape = current is Screen.Viewer && current.kind == ViewerKind.AUDIO &&
                androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val photoViewer = current is Screen.Viewer && current.kind == ViewerKind.PHOTO
            if ((current !is Screen.Viewer || current.kind != ViewerKind.VIDEO) && !audioLandscape && !photoViewer && current != Screen.Home && current != Screen.Settings && current != Screen.Clean) {
                // На фото-страницах шапка рисуется внутри стеклянного фона
                val glassPage = current is Screen.Category || current is Screen.Browser || (current == Screen.Starred && starredItems.isNotEmpty())
                val bar: @Composable () -> Unit = {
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

            if (searchOpen && current != Screen.Home && current !is Screen.Browser) {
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
                            { Icon(Icons.Rounded.Close, "Очистить", tint = ENColors.Text2, modifier = Modifier.clip(CircleShape).clickable { searchQuery = "" }) }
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
                }
                if (glassPage) glassHeader = bar else bar()
            }

            // Позиция прокрутки каждого экрана сохраняется (возврат не перескакивает в начало)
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
                    Screen.Home -> HomeScreen(
                        onSearch = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        searchOpen = searchOpen,
                        onQueryChange = { searchQuery = it },
                        onSettings = { push(Screen.Settings) },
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
                        onPackages = { push(Screen.Packages) },
                        onApps = { push(Screen.Apps) },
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
                    Screen.Packages -> ApkManagerScreen(
                        repo = repo,
                        onShareToTransfer = { push(Screen.Transfer) },
                        initialTab = 0,
                        lockToTab = true
                    )
                    Screen.Apps -> ApkManagerScreen(
                        repo = repo,
                        onShareToTransfer = { push(Screen.Transfer) },
                        initialTab = 1,
                        lockToTab = true
                    )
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
                        onChanged = { refreshTick++ },
                        header = glassHeader,
                        searchOpen = searchOpen,
                        searchQuery = searchQuery,
                        onQueryChange = { searchQuery = it }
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
                        onChanged = { refreshTick++ },
                        header = glassHeader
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
                                onChanged = { refreshTick++ },
                                header = glassHeader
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
        }

        // Остров музыки поверх всех экранов, кроме аудиоплеера и видеоплеера
        val viewerKind = (current as? Screen.Viewer)?.kind
        if (audio.currentTrack != null && viewerKind != ViewerKind.AUDIO && viewerKind != ViewerKind.VIDEO) {
            MusicIsland(audio = audio) {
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

    // Стекло кнопок: тот же слой и фон, что у кнопок шапки на главном экране
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val registry = remember { LiquidGlassRegistry() }
    val backdrop = remember { neonBackdrop(context) }
    val screenWidth = remember(configuration) { view.rootView.width }
    val screenHeight = remember(configuration) { view.rootView.height }

    Box(
        Modifier
            .fillMaxWidth()
            .background(
                if (screen is Screen.Browser || screen is Screen.Category || screen is Screen.Starred) Color.Transparent else ENColors.TopBar
            )
    ) {
    // Шапка начинается в левом верхнем углу экрана, поэтому фон в кнопках совпадает с фоном страницы
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = Modifier
            .matchParentSize()
            .drawWithContent {
                val circles = androidx.compose.ui.graphics.Path()
                registry.shapes.values.forEach { circles.addOval(it.rect) }
                clipPath(circles) { this@drawWithContent.drawContent() }
            }
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(
                with(density) { maxOf(screenWidth, configuration.screenWidthDp.dp.roundToPx()).toDp() },
                with(density) { maxOf(screenHeight, configuration.screenHeightDp.dp.roundToPx()).toDp() }
            ),
        factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
        update = { glassView ->
            @Suppress("UNUSED_VARIABLE")
            val v = registry.version
            glassView.registry = registry
            glassView.crispBackdrop = true
            glassView.setStaticBackdrop(backdrop)
            glassView.invalidate()
        }
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (screen is Screen.Home) {
            ENAppIcon(modifier = Modifier.size(38.dp))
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
            TopIconButton(registry, "top_search", com.enmanager.app.ui.GlassIcons.Search, onToggleSearch)
            TopIconButton(registry, "top_settings", Icons.Rounded.Settings, onSettings)
        } else {
            val title = when (screen) {
                is Screen.Browser -> screen.title
                is Screen.Category -> screen.category.label
                Screen.Starred -> "Избранное"
                Screen.Packages -> "Пакеты"
                Screen.Apps -> "Приложения"
                Screen.Clean -> "Очистка и анализ"
                Screen.Transfer -> "Отправить"
                Screen.Cloud -> "Сеть и облако"
                Screen.Trash -> "Корзина"
                Screen.Settings -> "Настройки"
                // В аудиоплеере название находится под обложкой, сверху не повторяем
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
                TopIconButton(registry, "top_search", com.enmanager.app.ui.GlassIcons.Search, onToggleSearch)
                if (screen is Screen.Browser || screen is Screen.Category) {
                    Box {
                        TopIconButton(registry, "top_sort", com.enmanager.app.ui.GlassIcons.Sort) { sortMenu = true }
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
                TopIconButton(registry, "top_view", if (gridView) com.enmanager.app.ui.GlassIcons.List else com.enmanager.app.ui.GlassIcons.Grid, onToggleGrid)
            }
        }
    }
    }
}

@Composable
private fun TopIconButton(registry: LiquidGlassRegistry, id: String, icon: ImageVector, onClick: () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    Box(
        modifier = Modifier.padding(start = 6.dp).size(40.dp).glass(registry, id, density, 20.dp, onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HomeScreen(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    searchOpen: Boolean,
    onQueryChange: (String) -> Unit,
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
    onPackages: () -> Unit,
    onApps: () -> Unit,
    onInternal: () -> Unit,
    onSdCard: (String) -> Unit,
    onTransfer: () -> Unit,
    onCloud: () -> Unit,
    onTrash: () -> Unit
) {
    GlassHome(
        stats = stats,
        showTrash = showTrash,
        onClean = onClean,
        onCategory = onCategory,
        onPackages = onPackages,
        onApps = onApps,
        onInternal = onInternal,
        onSdCard = onSdCard,
        onTransfer = onTransfer,
        onCloud = onCloud,
        onTrash = onTrash,
        onSearch = onSearch,
        onSettings = onSettings,
        searchOpen = searchOpen,
        query = searchQuery,
        onQueryChange = onQueryChange,
        results = {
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
        }
    )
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
    onChanged: () -> Unit,
    header: @Composable () -> Unit,
    searchOpen: Boolean,
    searchQuery: String,
    onQueryChange: (String) -> Unit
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

    val density = androidx.compose.ui.platform.LocalDensity.current.density

    GlassPage { registry, pageSize ->
        Column(modifier = Modifier.fillMaxSize()) {
            header()
            if (searchOpen) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    SearchBar(registry, density, searchQuery, onQueryChange)
                }
            }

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
                            glassRegistry = registry,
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
                            glassRegistry = registry,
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
                            glassRegistry = registry,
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
                GlassFloatingButton(registry, pageSize, onClick = { fabMenu = true }) {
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
    val hasMediaThumb = repo.isImageFile(entry.name) || repo.isVideoFile(entry.name) || repo.isAudioFile(entry.name) || isApkPackage(entry.name)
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
    if (!expanded) return
    val real = !entry.isRootEntry
    val ext = entry.name.substringAfterLast('.', "").lowercase()
    val actions = buildList {
        add(PhotoAction("Открыть в другом", Icons.Rounded.OpenInNew, ENColors.QCloud) { repo.openExternal(entry) })
        if (onShare != null && !entry.isDirectory && real) add(PhotoAction("Поделиться", Icons.Rounded.Share, ENColors.QTransfer, onShare))
        if (onCopy != null && real) add(PhotoAction("Копировать", Icons.Rounded.ContentCopy, ENColors.Text2, onCopy))
        if (onMove != null && real) add(PhotoAction("Переместить", Icons.Rounded.DriveFileMove, ENColors.Text2, onMove))
        if (onZip != null && real) add(PhotoAction("Добавить в ZIP", Icons.Rounded.FolderZip, ENColors.CatVideo, onZip))
        if (onStar != null && real) add(PhotoAction(if (isStarred) "Убрать из избранного" else "В избранное", if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline, Color(0xFFF59E0B), onStar))
        if (onRename != null && real) add(PhotoAction("Переименовать", Icons.Rounded.DriveFileRenameOutline, ENColors.QInternal, onRename))
        if (onInspectApk != null && !entry.isDirectory && real && ext in setOf("apk", "xapk", "apks", "apkm")) add(PhotoAction("Редактор APK", Icons.Rounded.Code, ENColors.Success, onInspectApk))
        if (onImageToCode != null && repo.isImageFile(entry.name) && !entry.isDirectory && real) add(PhotoAction("Фото в код", Icons.Rounded.Code, ENColors.CyanBar, onImageToCode))
        if (onInfo != null) add(PhotoAction("Свойства", Icons.Rounded.Info, ENColors.BlueBright, onInfo))
        if (onDelete != null && real) add(PhotoAction("Удалить", Icons.Rounded.Delete, ENColors.Danger, onDelete))
    }
    GlassMenu(repo, entry, actions, onDismiss)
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
    onDelete: (() -> Unit)? = null,
    glassRegistry: LiquidGlassRegistry? = null
) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    var menuOpen by remember { mutableStateOf(false) }
    val showMenu = !selectionMode && (onShare != null || onCopy != null || onMove != null || onStar != null || onInfo != null || onImageToCode != null || onInspectApk != null || onRename != null || onZip != null || onDelete != null)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glassRegistry != null) Modifier.glass(glassRegistry, "file_row_${entry.path}", density, 24.dp)
                else Modifier.matte(RoundedCornerShape(22.dp))
            )
            .background(if (isSelected) Color(0x330A84FF) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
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
        FileThumb(repo, entry, Modifier.size(54.dp))
        Spacer(Modifier.width(12.dp))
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
    onDelete: (() -> Unit)? = null,
    glassRegistry: LiquidGlassRegistry? = null
) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    var menuOpen by remember { mutableStateOf(false) }
    val showMenu = !selectionMode && (onShare != null || onCopy != null || onMove != null || onStar != null || onInfo != null || onImageToCode != null || onInspectApk != null || onRename != null || onZip != null || onDelete != null)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glassRegistry != null) Modifier.glass(glassRegistry, "file_grid_${entry.path}", density, 22.dp)
                else Modifier.matte(RoundedCornerShape(20.dp))
            )
            .background(if (isSelected) Color(0x330A84FF) else Color.Transparent)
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
    GlassSettings(mode, accessCheck, showHidden, deleteImmediately, onToggleHidden, onToggleDeleteImmediately, onRecheck, onSelectMode)
}
