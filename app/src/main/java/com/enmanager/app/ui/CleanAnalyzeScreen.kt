package com.enmanager.app.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.FileEntry
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.data.StorageStats
import com.enmanager.app.data.TrashItem
import com.enmanager.app.ui.theme.ENColors

private enum class CleanTab(val label: String) {
    ANALYZE("Анализ"),
    CLEANUP("Очистка")
}

@Composable
fun CleanAnalyzeScreen(
    repo: StorageRepository,
    stats: StorageStats?,
    largeItems: List<FileEntry>,
    trashItems: List<TrashItem>,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenTrash: () -> Unit,
    onEmptyTrash: () -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onDeleteLargeFile: (FileEntry) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(CleanTab.CLEANUP) }
    var minSizeMb by remember { mutableIntStateOf(10) }

    val filteredLarge = remember(largeItems, minSizeMb) {
        val threshold = minSizeMb.toLong() * 1024L * 1024L
        largeItems.filter { it.sizeBytes >= threshold }
    }
    val largeTotalBytes = remember(filteredLarge) {
        filteredLarge.sumOf { it.sizeBytes }
    }
    val trashTotalBytes = remember(trashItems) {
        trashItems.sumOf { it.sizeBytes }
    }
    var appCacheBytes by remember { mutableStateOf(0L) }
    var cacheTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(stats, cacheTick) {
        appCacheBytes = withContext(Dispatchers.IO) {
            listOfNotNull(context.cacheDir, context.externalCacheDir).sumOf { dir ->
                runCatching { dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
            }
        }
    }
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var flash by remember { mutableIntStateOf(0) }
    val messageAlpha = remember { Animatable(0f) }
    LaunchedEffect(flash) {
        if (flash > 0) {
            messageAlpha.snapTo(0f)
            messageAlpha.animateTo(1f, tween(500))
            delay(1800)
            messageAlpha.animateTo(0f, tween(900))
        }
    }

    HdrWindow()
    val registry = remember { LiquidGlassRegistry() }
    val density = LocalDensity.current.density
    val backdrop = remember { neonBackdrop(context) }

    val header: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandIcon(Brand.CHART, 40.dp)
                Spacer(Modifier.width(12.dp))
                Text("Очистка и анализ", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().glass(registry, "clean_tabs", density, 26.dp).padding(4.dp)) {
            CleanTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) Color(0x40FFFFFF) else Color.Transparent)
                        .clickable { activeTab = tab }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else Color(0xFFD5DEEC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        }
    }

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
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
        if (activeTab == CleanTab.ANALYZE) {
            AnalyzeTabContent(
                stats = stats,
                filteredLarge = filteredLarge,
                largeTotalBytes = largeTotalBytes,
                minSizeMb = minSizeMb,
                onSelectMinSize = { minSizeMb = it },
                onOpenCategory = onOpenCategory,
                onOpenFile = onOpenFile,
                onDeleteLargeFile = onDeleteLargeFile,
                repo = repo,
                registry = registry,
                density = density,
                header = header
            )
        } else {
            CleanupTabContent(
                registry = registry,
                density = density,
                header = header,
                trashItems = trashItems,
                trashTotalBytes = trashTotalBytes,
                appCacheBytes = appCacheBytes,
                onOpenTrash = onOpenTrash,
                onEmptyTrash = onEmptyTrash,
                message = message,
                messageAlpha = { messageAlpha.value },
                onClearAppCache = {
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) {
                            var total = 0L
                            listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
                                dir.listFiles()?.forEach { item ->
                                    val size = item.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                    if (item.deleteRecursively()) total += size
                                }
                            }
                            total
                        }
                        message = if (freed > 0L) "Очищено: ${StorageRepository.formatSize(freed)}" else "Кэш уже очищен"
                        cacheTick++
                        flash++
                    }
                }
            )
        }
        }
    }
}

@Composable
private fun AnalyzeTabContent(
    registry: LiquidGlassRegistry,
    density: Float,
    header: @Composable () -> Unit,
    repo: StorageRepository,
    stats: StorageStats?,
    filteredLarge: List<FileEntry>,
    largeTotalBytes: Long,
    minSizeMb: Int,
    onSelectMinSize: (Int) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onDeleteLargeFile: (FileEntry) -> Unit
) {
    val pct = stats?.percent ?: 0
    val used = stats?.usedBytes ?: 0L
    val total = stats?.totalBytes ?: 0L
    val free = stats?.freeBytes ?: 0L
    val categorized = (stats?.photoBytes ?: 0L) +
        (stats?.audioBytes ?: 0L) +
        (stats?.videoBytes ?: 0L) +
        (stats?.docBytes ?: 0L) +
        (stats?.archiveBytes ?: 0L)
    val otherBytes = (used - categorized).coerceAtLeast(0L)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { header() }
        // Карточка: Основная память + разбивка по категориям
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(registry, "clean_memory", density, 24.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Основная память", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${StorageRepository.formatSize(free)} свободно",
                        color = ENColors.BlueBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("$pct%", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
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

                Text(
                    "Занято ${StorageRepository.formatSize(used)} из ${StorageRepository.formatSize(total)}",
                    color = Color(0xFFD5DEEC),
                    fontSize = 11.5.sp
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BreakdownRow(Modifier.weight(1f), "Фото", stats?.photoBytes ?: 0L, Brand.PHOTO) { onOpenCategory(FileCategory.PHOTO) }
                    BreakdownRow(Modifier.weight(1f), "Аудио", stats?.audioBytes ?: 0L, Brand.AUDIO) { onOpenCategory(FileCategory.AUDIO) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BreakdownRow(Modifier.weight(1f), "Видео", stats?.videoBytes ?: 0L, Brand.VIDEO) { onOpenCategory(FileCategory.VIDEO) }
                    BreakdownRow(Modifier.weight(1f), "Документы", stats?.docBytes ?: 0L, Brand.DOC) { onOpenCategory(FileCategory.DOC) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BreakdownRow(Modifier.weight(1f), "Сжатые", stats?.archiveBytes ?: 0L, Brand.ARCHIVE) { onOpenCategory(FileCategory.ARCHIVE) }
                    BreakdownRow(Modifier.weight(1f), "Другое", otherBytes, Brand.OTHER) {}
                }
            }
        }

        // Заголовок + фильтры для больших файлов
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Большие файлы", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${filteredLarge.size} шт. • ${StorageRepository.formatSize(largeTotalBytes)}",
                        color = ENColors.BlueBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 50, 100).forEach { mb ->
                        val active = minSizeMb == mb
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) ENColors.Blue else ENColors.Card)
                                .border(0.5.dp, if (active) ENColors.BlueBright else ENColors.Border, RoundedCornerShape(999.dp))
                                .clickable { onSelectMinSize(mb) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "> $mb МБ",
                                color = if (active) Color.White else Color(0xFFD5DEEC),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (filteredLarge.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glass(registry, "clean_empty", density, 18.dp)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Файлов больше $minSizeMb МБ не найдено", color = Color(0xFFD5DEEC), fontSize = 13.sp)
                }
            }
        } else {
            items(filteredLarge.take(60), key = { it.path }) { entry ->
                LargeFileRow(
                    registry = registry,
                    density = density,
                    repo = repo,
                    entry = entry,
                    onClick = { onOpenFile(entry) },
                    onDelete = { onDeleteLargeFile(entry) }
                )
            }
        }
    }
}

@Composable
private fun CleanupTabContent(
    registry: LiquidGlassRegistry,
    density: Float,
    header: @Composable () -> Unit,
    trashItems: List<TrashItem>,
    trashTotalBytes: Long,
    appCacheBytes: Long,
    onOpenTrash: () -> Unit,
    onEmptyTrash: () -> Unit,
    message: String,
    messageAlpha: () -> Float,
    onClearAppCache: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { header() }
        // Карточка: Корзина
        item {
            CleanActionCard(
                registry = registry,
                density = density,
                kind = Brand.TRASH,
                title = "Корзина",
                sizeText = StorageRepository.formatSize(trashTotalBytes),
                description = if (trashItems.isNotEmpty()) {
                    "В корзине ${trashItems.size} объектов. Очистите, чтобы освободить место."
                } else {
                    "Корзина пуста. Удалённые файлы будут попадать сюда."
                },
                primaryText = "Очистить",
                primaryEnabled = trashItems.isNotEmpty(),
                onPrimaryClick = onEmptyTrash,
                secondaryText = "Ещё",
                onSecondaryClick = onOpenTrash
            ) {
                trashItems.take(2).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandIcon(Brand.OTHER, 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            item.originalName,
                            color = ENColors.Text,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            StorageRepository.formatSize(item.sizeBytes),
                            color = ENColors.BlueBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Карточка: Кэш ENmanager
        item {
            CleanActionCard(
                registry = registry,
                density = density,
                kind = Brand.CLEAN,
                title = "Кэш приложения",
                sizeText = StorageRepository.formatSize(appCacheBytes),
                description = "Временные файлы, созданные ENmanager.",
                primaryText = "Очистить",
                primaryEnabled = true,
                onPrimaryClick = onClearAppCache,
                secondaryText = null,
                onSecondaryClick = null
            ) {
                ShineMessage(message, messageAlpha)
            }
        }

        // Карточка: кэш других приложений
        item { OtherCacheCard(registry, density) }
    }
}

@Composable
private fun BreakdownRow(
    modifier: Modifier,
    label: String,
    bytes: Long,
    kind: Brand,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x14FFFFFF))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            BrandIcon(kind, 26.dp)
            Spacer(Modifier.width(7.dp))
            Text(label, color = ENColors.Text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(4.dp))
        Text(
            StorageRepository.formatSize(bytes),
            color = Color(0xFFD5DEEC),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CleanActionCard(
    registry: LiquidGlassRegistry,
    density: Float,
    kind: Brand,
    title: String,
    sizeText: String,
    description: String,
    primaryText: String,
    primaryEnabled: Boolean,
    onPrimaryClick: () -> Unit,
    secondaryText: String?,
    onSecondaryClick: (() -> Unit)?,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(registry, "card_$title", density, 24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrandIcon(kind, 40.dp)
                Text(title, color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
                Text(sizeText, color = ENColors.BlueBright, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(5.dp))
            Text(description, color = Color(0xFFD5DEEC), fontSize = 12.5.sp, lineHeight = 18.sp)
            content()
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(ENColors.Border))

        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = primaryEnabled) { onPrimaryClick() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    primaryText,
                    color = if (primaryEnabled) ENColors.BlueBright else ENColors.Text3,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (secondaryText != null && onSecondaryClick != null) {
                Box(modifier = Modifier.width(0.5.dp).height(42.dp).background(ENColors.Border))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSecondaryClick() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        secondaryText,
                        color = ENColors.Text,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LargeFileRow(
    registry: LiquidGlassRegistry,
    density: Float,
    repo: StorageRepository,
    entry: FileEntry,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val kind = when {
        repo.isImageFile(entry.name) -> Brand.PHOTO
        repo.isAudioFile(entry.name) -> Brand.AUDIO
        repo.isVideoFile(entry.name) -> Brand.VIDEO
        repo.isArchiveFile(entry.name) -> Brand.ARCHIVE
        repo.isTextFile(entry.name) -> Brand.DOC
        else -> Brand.OTHER
    }
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = entry.path) {
        value = repo.loadThumbnail(entry.path)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glass(registry, "big_${entry.path}", density, 20.dp, onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val picture = thumb
        if (picture != null) {
            Image(picture.asImageBitmap(), null, Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        } else {
            BrandIcon(kind, 46.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.name, color = ENColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                entry.path.substringBeforeLast('/', ""),
                color = ENColors.Text3,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            StorageRepository.formatSize(entry.sizeBytes),
            color = ENColors.BlueBright,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Rounded.Delete,
            null,
            tint = ENColors.Danger,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { onDelete() }
                .padding(4.dp)
        )
    }
}

/** Крупная бело-серая надпись с бликом: появляется и гаснет, место под неё не меняется */
@Composable
private fun ShineMessage(text: String, alpha: () -> Float) {
    val shift by rememberInfiniteTransition(label = "clean_shine").animateFloat(
        -400f, 1100f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "clean_shift"
    )
    val brush = Brush.linearGradient(
        0f to Color(0xFF9AA3B2), 0.5f to Color.White, 1f to Color(0xFF9AA3B2),
        start = Offset(shift, 0f), end = Offset(shift + 400f, 0f)
    )
    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = TextStyle(brush = brush, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold),
            maxLines = 1,
            modifier = Modifier.graphicsLayer { this.alpha = alpha() }
        )
    }
}
