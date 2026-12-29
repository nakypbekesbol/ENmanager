package com.enmanager.app.ui

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Build
import com.enmanager.app.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.enmanager.app.data.FileCategory
import com.enmanager.app.data.StorageRepository
import com.enmanager.app.data.StorageStats

private val Muted = Color(0xFFD5DEEC)

internal enum class Brand { PHOTO, AUDIO, VIDEO, DOC, APK, APPS, PHONE, SEND, CLOUD, TRASH, SD, FOLDER }

private fun DrawScope.box(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r, r))

private fun DrawScope.shape(color: Color, build: Path.() -> Unit) = drawPath(Path().apply(build), color)

private fun DrawScope.glyph(kind: Brand, ink: Color, accent: Color) {
    val soft = ink.copy(alpha = ink.alpha * 0.45f)
    when (kind) {
        Brand.PHOTO -> {
            rotate(-10f, Offset(50f, 50f)) { box(24f, 22f, 48f, 52f, 9f, soft) }
            box(26f, 28f, 52f, 48f, 9f, ink)
            drawCircle(accent, 6f, Offset(65f, 41f))
            shape(accent) { moveTo(31f, 70f); lineTo(46f, 48f); lineTo(56f, 61f); lineTo(62f, 55f); lineTo(73f, 70f); close() }
        }
        Brand.AUDIO -> listOf(16f, 34f, 56f, 42f, 24f).forEachIndexed { i, v ->
            box(21f + i * 12.5f, 50f - v / 2f, 8f, v, 4f, if (i == 2) ink else ink.copy(alpha = ink.alpha * 0.82f))
        }
        Brand.VIDEO -> {
            box(22f, 24f, 56f, 9f, 4f, soft)
            box(22f, 37f, 56f, 40f, 11f, ink)
            shape(accent) { moveTo(43f, 46f); lineTo(63f, 57f); lineTo(43f, 68f); close() }
        }
        Brand.DOC -> {
            shape(ink) { moveTo(29f, 20f); lineTo(58f, 20f); lineTo(73f, 35f); lineTo(73f, 80f); lineTo(29f, 80f); close() }
            shape(soft) { moveTo(58f, 20f); lineTo(58f, 35f); lineTo(73f, 35f); close() }
            listOf(46f to 28f, 56f to 28f, 66f to 18f).forEach { (y, w) -> box(37f, y, w, 5f, 2.5f, accent) }
        }
        Brand.APK -> {
            shape(ink) { moveTo(50f, 18f); lineTo(78f, 33f); lineTo(50f, 48f); lineTo(22f, 33f); close() }
            shape(ink.copy(alpha = ink.alpha * 0.75f)) { moveTo(22f, 39f); lineTo(47f, 53f); lineTo(47f, 83f); lineTo(22f, 68f); close() }
            shape(soft) { moveTo(78f, 39f); lineTo(53f, 53f); lineTo(53f, 83f); lineTo(78f, 68f); close() }
        }
        Brand.APPS -> {
            box(23f, 23f, 24f, 24f, 8f, ink)
            box(53f, 23f, 24f, 24f, 12f, soft)
            box(23f, 53f, 24f, 24f, 12f, soft)
            box(53f, 53f, 24f, 24f, 8f, ink)
        }
        Brand.PHONE -> {
            box(31f, 17f, 38f, 66f, 11f, ink)
            box(36f, 24f, 28f, 50f, 5f, accent)
            box(43f, 27f, 14f, 4f, 2f, ink)
        }
        Brand.SEND -> {
            shape(ink) { moveTo(18f, 46f); lineTo(82f, 20f); lineTo(62f, 80f); lineTo(47f, 57f); close() }
            shape(soft) { moveTo(47f, 57f); lineTo(82f, 20f); lineTo(38f, 50f); lineTo(39f, 74f); close() }
        }
        Brand.CLOUD -> {
            drawCircle(ink, 19f, Offset(48f, 45f))
            drawCircle(ink, 13f, Offset(67f, 56f))
            drawCircle(ink, 14f, Offset(31f, 57f))
            box(31f, 52f, 36f, 19f, 2f, ink)
        }
        Brand.TRASH -> {
            box(41f, 17f, 18f, 9f, 4f, soft)
            box(22f, 25f, 56f, 9f, 4.5f, ink)
            shape(ink) { moveTo(28f, 39f); lineTo(72f, 39f); lineTo(67f, 82f); lineTo(33f, 82f); close() }
            box(40f, 47f, 6f, 26f, 3f, accent)
            box(54f, 47f, 6f, 26f, 3f, accent)
        }
        Brand.SD -> {
            shape(ink) { moveTo(40f, 18f); lineTo(73f, 18f); lineTo(73f, 82f); lineTo(27f, 82f); lineTo(27f, 32f); close() }
            listOf(43f, 53f, 63f).forEach { box(it, 26f, 5f, 15f, 2.5f, accent) }
        }
        Brand.FOLDER -> {
            box(20f, 23f, 32f, 20f, 7f, soft)
            box(20f, 31f, 60f, 46f, 9f, soft)
            box(25f, 36f, 50f, 30f, 5f, ink)
            box(18f, 47f, 64f, 33f, 10f, ink.copy(alpha = ink.alpha * 0.82f))
        }
    }
}

/** Фирменный значок: цветная плитка, объёмный знак с тенью и блик сверху */
@Composable
internal fun BrandIcon(kind: Brand, dim: Dp = 44.dp) {
    val (top, bottom) = when (kind) {
        Brand.PHOTO -> Color(0xFF8F6BFF) to Color(0xFF4C27C9)
        Brand.AUDIO -> Color(0xFFFF6B7A) to Color(0xFFD81F4F)
        Brand.VIDEO -> Color(0xFFFFA63D) to Color(0xFFF2600C)
        Brand.DOC, Brand.PHONE -> Color(0xFF3F8CFF) to Color(0xFF1449C8)
        Brand.APK -> Color(0xFF2FCB7E) to Color(0xFF087A48)
        Brand.APPS -> Color(0xFF2B2E38) to Color(0xFF0E1015)
        Brand.SEND -> Color(0xFF35D3C4) to Color(0xFF07909E)
        Brand.CLOUD -> Color(0xFF5CC4FF) to Color(0xFF1473E6)
        Brand.TRASH -> Color(0xFFFF5F55) to Color(0xFFC1221F)
        Brand.SD -> Color(0xFFFFD43B) to Color(0xFFE69500)
        Brand.FOLDER -> Color(0xFF4DA2FF) to Color(0xFF0A5CE0)
    }
    Canvas(Modifier.size(dim)) {
        scale(size.width / 100f, size.width / 100f, pivot = Offset.Zero) {
            drawRoundRect(Brush.verticalGradient(listOf(top, bottom), 0f, 100f), size = Size(100f, 100f), cornerRadius = CornerRadius(28f, 28f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color.Transparent), 0f, 55f), size = Size(100f, 100f), cornerRadius = CornerRadius(28f, 28f))
            translate(0f, 5f) { glyph(kind, Color(0x33000000), Color.Transparent) }
            glyph(kind, Color.White, bottom)
        }
    }
}

/** Значок приложения: папка с буквами EN на переднем кармане */
@Composable
fun ENAppIcon(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val textSize = with(LocalDensity.current) { (maxWidth * 0.34f).toSp() }
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 100f, size.width / 100f, pivot = Offset.Zero) {
                box(8f, 14f, 40f, 30f, 10f, Color(0xFF1656C9))
                box(8f, 24f, 84f, 56f, 12f, Color(0xFF1656C9))
                box(17f, 32f, 66f, 30f, 6f, Color.White)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF55ADFF), Color(0xFF1E72F0)), 42f, 86f),
                    Offset(8f, 42f), Size(84f, 44f), CornerRadius(12f, 12f)
                )
            }
        }
        Text("EN", color = Color.White, fontSize = textSize, fontWeight = FontWeight.Black, maxLines = 1,
            modifier = Modifier.offset(y = maxHeight * 0.14f))
    }
}

/** Неоновое рифлёное стекло из картинки, цвета усилены */
internal fun neonBackdrop(context: Context): Bitmap {
    val src = BitmapFactory.decodeResource(context.resources, R.drawable.bg_neon)
    val bmp = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val matrix = ColorMatrix().apply { setSaturation(1.25f) }
    val paint = android.graphics.Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    android.graphics.Canvas(bmp).drawBitmap(src, 0f, 0f, paint)
    return bmp
}

/** Включает HDR окна, пока виден неоновый фон (Android 14+) */
@Composable
internal fun HdrWindow() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val previous = window?.colorMode ?: ActivityInfo.COLOR_MODE_DEFAULT
        if (Build.VERSION.SDK_INT >= 34) window?.colorMode = ActivityInfo.COLOR_MODE_HDR
        onDispose { if (Build.VERSION.SDK_INT >= 34) window?.colorMode = previous }
    }
}

/** Круглая стеклянная кнопка шапки: лупа или регуляторы */
@Composable
private fun HeaderButton(registry: LiquidGlassRegistry, id: String, density: Float, search: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).glass(registry, id, density, 23.dp, onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(22.dp).semantics { contentDescription = if (search) "Поиск" else "Настройки" }) {
            val u = size.width / 22f
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(Color.White, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 2.2f * u, StrokeCap.Round)
            if (search) {
                drawCircle(Color.White, 6.8f * u, Offset(9.5f * u, 9.5f * u), style = Stroke(2.2f * u))
                line(14.6f, 14.6f, 20f, 20f)
            } else {
                listOf(4f to 14f, 11f to 7f, 18f to 13f).forEach { (y, x) ->
                    line(2f, y, 20f, y)
                    drawCircle(Color.White, 3f * u, Offset(x * u, y * u))
                }
            }
        }
    }
}

/** Та же оптика, что у кнопки Play в видеоплеере (GlassKind.HERO) */
internal fun Modifier.glass(
    registry: LiquidGlassRegistry,
    id: String,
    density: Float,
    radius: Dp,
    onClick: (() -> Unit)? = null
): Modifier = this
    .liquidGlass(registry, id, density, GlassKind.HERO, radius)
    .clip(RoundedCornerShape(radius))
    .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)

@Composable
internal fun GlassHome(
    stats: StorageStats?,
    showTrash: Boolean,
    onClean: () -> Unit,
    onCategory: (FileCategory) -> Unit,
    onPackages: () -> Unit,
    onApps: () -> Unit,
    onInternal: () -> Unit,
    onSdCard: (String) -> Unit,
    onTransfer: () -> Unit,
    onCloud: () -> Unit,
    onTrash: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit
) {
    HdrWindow()
    val neonContext = LocalContext.current
    val registry = remember { LiquidGlassRegistry() }
    val density = LocalDensity.current.density
    val backdrop = neonContext.let { remember { neonBackdrop(it) } }
    val version = registry.version

    val pct = stats?.percent ?: 0
    val used = StorageRepository.formatSize(stats?.usedBytes ?: 0L)
    val total = StorageRepository.formatSize(stats?.totalBytes ?: 0L)
    val free = StorageRepository.formatSize(stats?.freeBytes ?: 0L)
    val sdPath = stats?.sdCardPath

    Box(Modifier.fillMaxSize().onGloballyPositioned { registry.rootOffset = it.positionInRoot() }) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
            update = { view ->
                @Suppress("UNUSED_VARIABLE")
                val v = version
                view.registry = registry
                view.crispBackdrop = true
                view.setStaticBackdrop(backdrop)
                view.invalidate()
            }
        )
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ENAppIcon(Modifier.size(42.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("ENmanager", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Файловый менеджер", color = Muted, fontSize = 11.sp)
                }
                HeaderButton(registry, "home_search", density, true, onSearch)
                Spacer(Modifier.width(8.dp))
                HeaderButton(registry, "home_settings", density, false, onSettings)
            }

            Column(Modifier.fillMaxWidth().glass(registry, "home_memory", density, 28.dp).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Внутренняя память", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.glass(registry, "home_clean", density, 18.dp, onClean)
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) { Text("Очистка", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(Color(0x26FFFFFF), 0f, 360f, false, style = stroke)
                            drawArc(Color(0xFF3FD4FF), -90f, 360f * pct / 100f, false, style = stroke)
                        }
                        Text("$pct%", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(used, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("из $total", color = Muted, fontSize = 13.sp)
                        Text("Свободно $free", color = Muted, fontSize = 12.sp)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category(registry, "home_photo", density, "Фото", stats?.photoBytes ?: 0L, Brand.PHOTO) { onCategory(FileCategory.PHOTO) }
                Category(registry, "home_audio", density, "Аудио", stats?.audioBytes ?: 0L, Brand.AUDIO) { onCategory(FileCategory.AUDIO) }
                Category(registry, "home_video", density, "Видео", stats?.videoBytes ?: 0L, Brand.VIDEO) { onCategory(FileCategory.VIDEO) }
                Category(registry, "home_doc", density, "Документы", stats?.docBytes ?: 0L, Brand.DOC) { onCategory(FileCategory.DOC) }
            }

            Pair2 {
                Tile(registry, "home_pkg", density, "Пакеты", "APK", Brand.APK, onPackages)
                Tile(registry, "home_apps", density, "Приложения", "Открыть", Brand.APPS, onApps)
            }

            Text("Быстрый доступ", color = Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

            Pair2 {
                Tile(registry, "home_internal", density, "Внутренняя", used, Brand.PHONE, onInternal)
                Tile(registry, "home_send", density, "Отправить", "Wi-Fi • QR", Brand.SEND, onTransfer)
            }
            Pair2 {
                Tile(registry, "home_cloud", density, "Сеть", "Облако", Brand.CLOUD, onCloud)
                if (showTrash) {
                    val count = stats?.trashCount ?: 0
                    Tile(registry, "home_trash", density, "Корзина", if (count > 0) "$count эл." else "Пусто", Brand.TRASH, onTrash)
                } else Spacer(Modifier.weight(1f))
            }
            if (sdPath != null) {
                Pair2 {
                    Tile(registry, "home_sd", density, "SD-карта", StorageRepository.formatSize(stats?.sdUsedBytes ?: 0L), Brand.SD) { onSdCard(sdPath) }
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Pair2(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun RowScope.Category(
    registry: LiquidGlassRegistry, id: String, density: Float,
    title: String, bytes: Long, kind: Brand, onClick: () -> Unit
) {
    Column(
        Modifier.weight(1f).glass(registry, id, density, 24.dp, onClick).padding(vertical = 14.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        BrandIcon(kind)
        Text(title, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(StorageRepository.formatSize(bytes), color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun RowScope.Tile(
    registry: LiquidGlassRegistry, id: String, density: Float,
    title: String, sub: String, kind: Brand, onClick: () -> Unit
) {
    Row(
        Modifier.weight(1f).glass(registry, id, density, 26.dp, onClick).padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandIcon(kind, 42.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
