package com.enmanager.app.ui

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.widget.Toast
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.ui.theme.ENColors

internal fun Modifier.matte(shape: Shape): Modifier =
    clip(shape)
        .background(Color(0xB82C2C30))
        .border(0.7.dp, Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x12FFFFFF))), shape)

@Composable
private fun rememberThumb(repo: StorageRepository, path: String?): Bitmap? {
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = path) {
        value = path?.let {
            if (repo.isImageFile(it) || repo.isVideoFile(it) || repo.isAudioFile(it) || isApkPackage(it)) repo.loadThumbnail(it) else null
        }
    }
    return bmp
}

@Composable
internal fun PhotoThumb(repo: StorageRepository, entry: FileEntry, modifier: Modifier) {
    val bmp = rememberThumb(repo, if (entry.isDirectory) null else entry.path)
    Box(modifier.background(Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
        if (bmp != null) {
            Image(bmp.asImageBitmap(), entry.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val (icon, tint) = when {
                entry.isDirectory -> Icons.Outlined.Folder to Color(0xFF64B5F6)
                repo.isArchiveFile(entry.name) -> Icons.Outlined.FolderZip to Color(0xFFFFA64D)
                repo.isImageFile(entry.name) -> Icons.Outlined.Image to Color(0xFF64B5F6)
                repo.isAudioFile(entry.name) -> Icons.Outlined.AudioFile to Color(0xFFFF6B8A)
                repo.isVideoFile(entry.name) -> Icons.Outlined.Videocam to Color(0xFFFFA64D)
                else -> Icons.Outlined.Description to Color(0xFF6EA8FF)
            }
            Icon(icon, null, tint = tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoGalleryScreen(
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
    onChanged: () -> Unit,
    header: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    var menuTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var input by remember { mutableStateOf("") }
    HdrWindow()
    val registry = remember { LiquidGlassRegistry() }
    val density = LocalDensity.current.density
    val backdrop = remember { neonBackdrop(context) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { registry.rootOffset = it.positionInRoot() }) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
            update = { view ->
                @Suppress("UNUSED_VARIABLE")
                val v = registry.version
                view.crispBackdrop = true
                view.setStaticBackdrop(backdrop)
                view.invalidate()
            }
        )
        Column(Modifier.fillMaxSize()) {
        header()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (gridView) 112.dp else 320.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.path }) { entry ->
                val starred = entry.path in starredPaths
                if (gridView) {
                    val shape = RoundedCornerShape(20.dp)
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(shape)
                            .border(0.7.dp, Color(0x33FFFFFF), shape)
                            .combinedClickable(onClick = { onOpenFile(entry) }, onLongClick = { menuTarget = entry })
                    ) {
                        PhotoThumb(repo, entry, Modifier.fillMaxSize())
                        if (!entry.isDirectory && repo.isVideoFile(entry.name)) {
                            Box(Modifier.align(Alignment.Center).size(36.dp).matte(CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.PlayArrow, null, tint = Color.White)
                            }
                        }
                        if (entry.isDirectory || !repo.isImageFile(entry.name)) {
                            Text(
                                entry.name,
                                color = Color.White,
                                fontSize = 10.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color(0xB3000000))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        if (starred) {
                            Icon(Icons.Outlined.Star, null, tint = Color(0xFFFFB300), modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(18.dp))
                        }
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(6.dp).size(30.dp).matte(CircleShape).clickable { menuTarget = entry },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.MoreVert, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(registry, "ph_${entry.path}", density, 24.dp)
                            .combinedClickable(onClick = { onOpenFile(entry) }, onLongClick = { menuTarget = entry })
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PhotoThumb(repo, entry, Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(entry.name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (entry.isDirectory) "Папка" else StorageRepository.formatSize(entry.sizeBytes), color = Color(0x99FFFFFF), fontSize = 11.5.sp)
                        }
                        if (starred) {
                            Icon(Icons.Outlined.Star, null, tint = Color(0xFFFFB300), modifier = Modifier.size(18.dp))
                        }
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable { menuTarget = entry }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.MoreVert, null, tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    }

    menuTarget?.let { entry ->
        fun run(action: () -> Unit) {
            menuTarget = null
            action()
        }
        val actions = listOfNotNull(
            PhotoAction("Открыть в другом", Icons.Outlined.OpenInNew, Color(0xFF64B5F6)) { repo.openExternal(entry) },
            if (entry.isDirectory) null else PhotoAction("Поделиться", Icons.Outlined.Share, Color(0xFF5BD68A)) { repo.shareEntry(entry) },
            PhotoAction("Копировать", Icons.Outlined.ContentCopy, Color(0xFFB0B0B8)) { onCopy(entry) },
            PhotoAction("Переместить", Icons.Outlined.DriveFileMove, Color(0xFFB0B0B8)) { onMove(entry) },
            PhotoAction("Добавить в ZIP", Icons.Outlined.FolderZip, Color(0xFFFFA64D)) { onArchive(entry) },
            PhotoAction(if (entry.path in starredPaths) "Убрать из избранного" else "В избранное", Icons.Outlined.Star, Color(0xFFFFB300)) { onStar(entry) },
            PhotoAction("Переименовать", Icons.Outlined.DriveFileRenameOutline, Color(0xFF90B4F8)) { renameTarget = entry; input = entry.name },
            if (entry.isDirectory || !repo.isImageFile(entry.name)) null else PhotoAction("Фото в код", Icons.Outlined.Code, Color(0xFF5AD1FF)) { onImageToCode(entry) },
            PhotoAction("Свойства", Icons.Outlined.Info, Color(0xFF409CFF)) { onInfo(entry) },
            PhotoAction("Удалить", Icons.Outlined.Delete, Color(0xFFFF453A)) { onDeleteRequest(entry) }
        )

        GlassMenu(repo, entry, actions) { menuTarget = null }
    }

    renameTarget?.let { target ->
        AlertDialog(
            containerColor = Color(0xF22C2C30),
            shape = RoundedCornerShape(28.dp),
            onDismissRequest = { renameTarget = null },
            title = { Text("Переименовать", color = Color.White) },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }, singleLine = true, placeholder = { Text("Введите имя") }) },
            confirmButton = {
                TextButton(onClick = {
                    val ok = repo.renameEntry(target, input)
                    renameTarget = null
                    Toast.makeText(context, if (ok) "Готово" else "Ошибка", Toast.LENGTH_SHORT).show()
                    onChanged()
                }) { Text("Сохранить", color = ENColors.BlueBright) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Отмена", color = ENColors.Text2) } }
        )
    }
}

internal fun isApkPackage(path: String) = path.substringAfterLast('.', "").lowercase() in setOf("apk", "xapk")

/** Стеклянное меню действий: общее для категорий и проводника. */
@Composable
internal fun GlassMenu(repo: StorageRepository, entry: FileEntry, actions: List<PhotoAction>, onDismiss: () -> Unit) {
    // View экрана под меню: берётся до открытия диалога
    val screenView = LocalView.current
    val density = LocalDensity.current

    // Сильное размытие всего экрана позади меню (Android 12+)
    DisposableEffect(screenView) {
        if (Build.VERSION.SDK_INT >= 31) {
            val radius = 30f * density.density
            screenView.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= 31) screenView.setRenderEffect(null)
        }
    }

    Dialog(onDismissRequest = { onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Окно меню занимает весь экран, поэтому карточка не уезжает за правый и нижний края
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.let {
                it.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                it.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                it.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                it.attributes = it.attributes.apply {
                    if (Build.VERSION.SDK_INT >= 30) {
                        fitInsetsTypes = 0
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    }
                }
            }
        }

        // Отступы системных панелей и выреза берутся у основного окна
        val insets = ViewCompat.getRootWindowInsets(screenView)?.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val insetLeft = with(density) { (insets?.left ?: 0).toDp() }
        val insetTop = with(density) { (insets?.top ?: 0).toDp() }
        val insetRight = with(density) { (insets?.right ?: 0).toDp() }
        val insetBottom = with(density) { (insets?.bottom ?: 0).toDp() }

        // Без системного размытия (Android 11 и ниже) фон затемняется плотнее
        val scrim = if (Build.VERSION.SDK_INT >= 31) Color(0x66000000) else Color(0xD9000000)

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
        ) {
            val landscape = maxWidth > maxHeight
            // В альбомном режиме отступы симметричны, чтобы карточка была ровно по центру
            val side = maxOf(insetLeft, insetRight) + if (landscape) 16.dp else 12.dp
            val vertical = maxOf(insetTop, insetBottom) + 8.dp
            val outer = if (landscape) {
                PaddingValues(start = side, top = vertical, end = side, bottom = vertical)
            } else {
                PaddingValues(start = side, top = insetTop + 12.dp, end = side, bottom = insetBottom + 24.dp)
            }
            val cardWidth = minOf(maxWidth - side * 2, if (landscape) 760.dp else 420.dp)
            val columns = if (landscape) 4 else 2
            val tileWidth = (cardWidth - 24.dp - 8.dp * (columns - 1)) / columns

            // Ширина самого длинного слова в подписях кнопок
            val measurer = rememberTextMeasurer()
            val labelStyle = LocalTextStyle.current.merge(TextStyle(fontSize = 12.sp))
            val longestWord = with(density) {
                actions.flatMap { it.label.split(' ') }
                    .maxOfOrNull { measurer.measure(it, labelStyle, softWrap = false, maxLines = 1).size.width }
                    ?.toDp() ?: 0.dp
            } + 2.dp
            // На узких кнопках значок ставится над подписью
            val sideSpace = tileWidth - 61.dp
            val stacked = sideSpace < longestWord * 0.85f
            val textSpace = if (stacked) tileWidth - 12.dp else sideSpace
            // Шрифт слегка уменьшается, чтобы слова не разрывались по буквам
            val scale = if (longestWord > textSpace) textSpace / longestWord else 1f

            Box(
                Modifier.fillMaxSize().padding(outer),
                contentAlignment = if (landscape) Alignment.Center else Alignment.BottomCenter
            ) {
                Column(
                    Modifier
                        .width(cardWidth)
                        .liquid(RoundedCornerShape(32.dp), 0x99101420)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().liquid(RoundedCornerShape(22.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PhotoThumb(repo, entry, Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)))
                        Text(entry.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
                    }
                    actions.chunked(columns).forEach { line ->
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            line.forEach { action ->
                                val tile = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 62.dp)
                                    .liquid(RoundedCornerShape(22.dp))
                                    .clickable { onDismiss(); action.onClick() }
                                    .padding(horizontal = if (stacked) 6.dp else 8.dp, vertical = 6.dp)
                                val icon: @Composable () -> Unit = {
                                    Box(
                                        Modifier.size(36.dp).clip(CircleShape)
                                            .background(Brush.verticalGradient(listOf(action.tint, lerp(action.tint, Color.Black, 0.4f)))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(GlassIcons.forLabel(action.label, action.icon), null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                val label: @Composable (Modifier) -> Unit = { modifier ->
                                    Text(
                                        action.label,
                                        color = if (action.label == "Удалить") action.tint else Color.White,
                                        fontSize = 12.sp * scale, lineHeight = 15.sp * scale, maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = if (stacked) TextAlign.Center else TextAlign.Start,
                                        modifier = modifier
                                    )
                                }
                                if (stacked) {
                                    Column(tile, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                        icon()
                                        label(Modifier.padding(top = 4.dp))
                                    }
                                } else {
                                    Row(tile, verticalAlignment = Alignment.CenterVertically) {
                                        icon()
                                        label(Modifier.padding(start = 8.dp))
                                    }
                                }
                            }
                            repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/** Прозрачное стекло со светлой кромкой */
private fun Modifier.liquid(shape: Shape, fill: Long = 0x1FFFFFFF): Modifier =
    clip(shape)
        .background(Color(fill))
        .border(1.dp, Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x14FFFFFF), Color(0x55FFFFFF))), shape)

internal class PhotoAction(val label: String, val icon: ImageVector, val tint: Color, val onClick: () -> Unit)
