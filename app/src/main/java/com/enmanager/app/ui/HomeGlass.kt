package com.enmanager.app.ui

import android.graphics.Bitmap
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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

private val Muted = Color(0xFFB4BBC8)

/** Новый значок приложения: стекло и EN по центру */
@Composable
fun ENAppIcon(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(30)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF4C9BEA), Color(0xFF17499A))))
            .background(Brush.verticalGradient(0f to Color(0x66FFFFFF), 0.5f to Color(0x0DFFFFFF), 1f to Color(0x1AFFFFFF)))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xD9FFFFFF), Color(0x26FFFFFF), Color(0x80FFFFFF))), shape),
        contentAlignment = Alignment.Center
    ) {
        Text("EN", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/** Спокойный цветной фон: без него стеклу нечего преломлять */
private fun homeBackdrop(): Bitmap {
    val w = 360
    val h = 760
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(0xFF0C1524.toInt())
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    fun glow(x: Float, y: Float, r: Float, color: Int) {
        p.shader = RadialGradient(x, y, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p)
    }
    glow(30f, 110f, 260f, 0xFF3F7FD0.toInt())
    glow(350f, 340f, 240f, 0xFF6B57B8.toInt())
    glow(60f, 600f, 250f, 0xFF23808C.toInt())
    glow(320f, 720f, 180f, 0xFF35599E.toInt())
    return bmp
}

/** Та же оптика, что у кнопки Play в видеоплеере (GlassKind.HERO) */
private fun Modifier.glass(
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
private fun LayerIcon(icon: ImageVector, top: Color, bottom: Color, size: Dp = 44.dp) {
    val shape = RoundedCornerShape(30)
    Box(
        Modifier.size(size).clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .background(Brush.linearGradient(listOf(Color(0x73FFFFFF), Color.Transparent), end = Offset(90f, 90f)))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x1AFFFFFF), Color(0x66FFFFFF))), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color(0x55FFFFFF), modifier = Modifier.size(size * 0.58f).offset(x = 3.dp, y = (-3).dp))
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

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
    onTrash: () -> Unit
) {
    val registry = remember { LiquidGlassRegistry() }
    val density = LocalDensity.current.density
    val backdrop = remember { homeBackdrop() }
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
                view.setStaticBackdrop(backdrop)
                view.invalidate()
            }
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            drawArc(Color(0xFF6FB6FF), -90f, 360f * pct / 100f, false, style = stroke)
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
                Category(registry, "home_photo", density, "Фото", stats?.photoBytes ?: 0L, Icons.Rounded.Image, Color(0xFF9B86E8), Color(0xFF6650C4)) { onCategory(FileCategory.PHOTO) }
                Category(registry, "home_audio", density, "Аудио", stats?.audioBytes ?: 0L, Icons.Rounded.MusicNote, Color(0xFFE8768C), Color(0xFFC03A5A)) { onCategory(FileCategory.AUDIO) }
                Category(registry, "home_video", density, "Видео", stats?.videoBytes ?: 0L, Icons.Rounded.Videocam, Color(0xFFEFA65C), Color(0xFFC86F22)) { onCategory(FileCategory.VIDEO) }
                Category(registry, "home_doc", density, "Документы", stats?.docBytes ?: 0L, Icons.Rounded.Description, Color(0xFF62A8F0), Color(0xFF2A6FD0)) { onCategory(FileCategory.DOC) }
            }

            Pair2 {
                Tile(registry, "home_pkg", density, "Пакеты", "APK", Icons.Rounded.Android, Color(0xFF5CC28A), Color(0xFF2A8A58), onPackages)
                Tile(registry, "home_apps", density, "Приложения", "Открыть", Icons.Rounded.Apps, Color(0xFF7C86E0), Color(0xFF4A50B0), onApps)
            }

            Text("Быстрый доступ", color = Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

            Pair2 {
                Tile(registry, "home_internal", density, "Внутренняя", used, Icons.Rounded.Smartphone, Color(0xFF8E97A8), Color(0xFF545C6E), onInternal)
                Tile(registry, "home_send", density, "Отправить", "Wi-Fi • QR", Icons.Rounded.Wifi, Color(0xFF5CC28A), Color(0xFF2A8A58), onTransfer)
            }
            Pair2 {
                Tile(registry, "home_cloud", density, "Сеть", "Облако", Icons.Rounded.Cloud, Color(0xFF6CC0E8), Color(0xFF2C80B8), onCloud)
                if (showTrash) {
                    val count = stats?.trashCount ?: 0
                    Tile(registry, "home_trash", density, "Корзина", if (count > 0) "$count эл." else "Пусто", Icons.Rounded.Delete, Color(0xFFE57C76), Color(0xFFB8423E), onTrash)
                } else Spacer(Modifier.weight(1f))
            }
            if (sdPath != null) {
                Pair2 {
                    Tile(registry, "home_sd", density, "SD-карта", StorageRepository.formatSize(stats?.sdUsedBytes ?: 0L), Icons.Rounded.SdCard, Color(0xFF55C4BC), Color(0xFF22807A)) { onSdCard(sdPath) }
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
    title: String, bytes: Long, icon: ImageVector, top: Color, bottom: Color, onClick: () -> Unit
) {
    Column(
        Modifier.weight(1f).glass(registry, id, density, 24.dp, onClick).padding(vertical = 14.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        LayerIcon(icon, top, bottom)
        Text(title, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(StorageRepository.formatSize(bytes), color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun RowScope.Tile(
    registry: LiquidGlassRegistry, id: String, density: Float,
    title: String, sub: String, icon: ImageVector, top: Color, bottom: Color, onClick: () -> Unit
) {
    Row(
        Modifier.weight(1f).glass(registry, id, density, 26.dp, onClick).padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LayerIcon(icon, top, bottom, 40.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
