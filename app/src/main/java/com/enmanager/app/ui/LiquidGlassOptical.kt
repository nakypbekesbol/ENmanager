package com.enmanager.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Permanent Optical Clear Liquid Glass parameters (locked to reference screenshot)
internal object LiquidGlassDefaults {
    const val REFRACT_DP = 18f
    const val DISPERSION_FRAC = 0.24f // RGB = 24
    const val BLUR_DP = 6f
    const val LIGHT_X = 0.25f
    const val LIGHT_Y = 0.15f
    const val SHADOW_MAX_DP = 5.5f
    const val AA_BAND_DP = 1.0f
    const val RIM_CENTER_DP = 0.72f
    const val RIM_WIDTH_DP = 0.95f
    const val MAX_CA_DP = 2.6f
}

internal enum class GlassKind(val shaderIndex: Float) {
    PILL(0f),
    CARD(1f),
    ACTIVE(2f),
    HERO(3f),
    HERO_SUB(4f)
}

internal data class GlassShapeEntry(
    val rect: Rect,
    val kind: GlassKind,
    val cornerRadiusPx: Float,
    val visible: Boolean = true
)

internal class LiquidGlassRegistry {
    val shapes = mutableStateMapOf<String, GlassShapeEntry>()
    var version by mutableIntStateOf(0)
    var rootOffset by mutableStateOf(Offset.Zero)

    fun update(id: String, entry: GlassShapeEntry) {
        val prev = shapes[id]
        if (prev != entry) {
            shapes[id] = entry
            version++
        }
    }

    fun remove(id: String) {
        if (shapes.remove(id) != null) {
            version++
        }
    }
}

/**
 * Registers a glass surface with exact pixel density for sharp corner rounding.
 */
internal fun Modifier.liquidGlass(
    registry: LiquidGlassRegistry,
    id: String,
    densityPx: Float,
    kind: GlassKind = GlassKind.PILL,
    cornerRadiusDp: Dp? = null,
    visible: Boolean = true
): Modifier = composed {
    DisposableEffect(registry, id) {
        onDispose { registry.remove(id) }
    }
    this.onGloballyPositioned { coords ->
        if (!coords.isAttached) {
            registry.remove(id)
            return@onGloballyPositioned
        }
        val size = coords.size.toSize()
        if (size.width < 4f || size.height < 4f) {
            registry.remove(id)
            return@onGloballyPositioned
        }
        val pos = coords.positionInRoot() - registry.rootOffset
        val rect = Rect(pos, size)
        val halfMin = min(size.width, size.height) * 0.5f
        val radPx = if (cornerRadiusDp != null) {
            min(halfMin, cornerRadiusDp.value * densityPx)
        } else {
            when (kind) {
                GlassKind.CARD -> min(halfMin, 22f * densityPx)
                else -> halfMin
            }
        }
        registry.update(
            id = id,
            entry = GlassShapeEntry(
                rect = rect,
                kind = kind,
                cornerRadiusPx = radPx,
                visible = visible
            )
        )
    }
}

// True Rounded-Rect SDF + Snell's Law rim refraction + RGB chromatic dispersion + Fresnel specular rim
// Tuned permanently for Optical Clear (Refract = 18dp, RGB = 24%, Blur = 6dp) with premultiplied alpha output.
private const val AGSL_LIQUID_GLASS_SHADER = """
uniform shader sharpTex;
uniform shader blurTex;
uniform float2 uCenter;
uniform float2 uHalfSize;
uniform float uRadius;
uniform float uDensity;
uniform float uBevel;
uniform float uKind;
uniform float2 uLightDir;

float roundedRectSDF(float2 p, float2 c, float2 hs, float r) {
    float2 q = abs(p - c) - (hs - r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float3 applyFrostTone(float3 rgb) {
    // Matches saturate(150%) brightness(1.02) for crisp jewel-like glass refraction
    float luma = dot(rgb, float3(0.299, 0.587, 0.114));
    float3 sat = mix(float3(luma), rgb, 1.50);
    return clamp(sat * 1.02, 0.0, 1.0);
}

half4 main(float2 coord) {
    float d = roundedRectSDF(coord, uCenter, uHalfSize, uRadius);
    float shadowMax = 5.5 * uDensity;
    if (d > shadowMax) {
        return half4(0.0);
    }

    float aaBand = 1.0 * uDensity;
    // Soft contact shadow outside the glass rim
    if (d > aaBand) {
        float sd = (d - aaBand) / max(shadowMax - aaBand, 0.001);
        float a = (1.0 - sd) * (1.0 - sd) * 0.24;
        return half4(0.0, 0.0, 0.0, half(a));
    }

    float coverage = 1.0 - smoothstep(-aaBand * 0.30, aaBand * 0.75, d);
    if (coverage <= 0.004) {
        return half4(0.0);
    }

    // Crisp sub-pixel SDF normal
    float eps = 0.75 * uDensity;
    float dx = roundedRectSDF(coord + float2(eps, 0.0), uCenter, uHalfSize, uRadius)
             - roundedRectSDF(coord - float2(eps, 0.0), uCenter, uHalfSize, uRadius);
    float dy = roundedRectSDF(coord + float2(0.0, eps), uCenter, uHalfSize, uRadius)
             - roundedRectSDF(coord - float2(0.0, eps), uCenter, uHalfSize, uRadius);
    float2 grad = float2(dx, dy);
    float nLen = max(length(grad), 0.0001);
    float2 n = grad / nLen;

    float inset = max(0.0, -d);
    float t = min(1.0, inset / max(uBevel, 1.0));
    float invT = 1.0 - t;

    // Convex squircle Snell's Law lensing profile + gentle center magnification
    float squircle = sqrt(max(0.0, 1.0 - t * t));
    float bendProfile = squircle * invT * 1.38;
    float refractPx = 18.0 * uDensity;
    float dispFrac = 0.24;
    float maxCaPx = 2.6 * uDensity;

    float2 mag = (coord - uCenter) * -0.036;
    float dispPx = bendProfile * refractPx;
    float2 baseS = coord - n * dispPx + mag;

    // Clean bounded sapphire-style RGB chromatic dispersion along the refraction normal
    float caShift = min(maxCaPx, bendProfile * dispFrac * max(refractPx, 6.0 * uDensity) * 0.22);

    float3 sCol;
    sCol.r = sharpTex.eval(baseS - n * caShift).r;
    sCol.g = sharpTex.eval(baseS).g;
    sCol.b = sharpTex.eval(baseS + n * caShift).b;

    float3 rgb = sCol;

    // Dual-layer frosted center mixing (smoothly transparent near the crisp lens rim)
    float frostMix = smoothstep(0.10, 0.72, t) * 0.60;
    if (frostMix > 0.005) {
        float3 bCol = applyFrostTone(blurTex.eval(baseS).rgb);
        rgb = mix(sCol, bCol, frostMix);
    }

    // Subtle crisp optical contrast boost inside clear glass
    float lum = dot(rgb, float3(0.299, 0.587, 0.114));

    if (uKind > 2.5 && uKind < 3.5) {
        // HERO (Play / Pause 78dp crystal-clear iOS Liquid Glass lens)
        float heroDark = 0.14 + max(0.0, lum - 0.45) * 0.32;
        rgb = rgb * (1.0 - heroDark) + float3(0.08, 0.09, 0.11) + float3(14.0/255.0, 18.0/255.0, 26.0/255.0) * heroDark;
    } else if (uKind > 3.5) {
        // HERO_SUB (-10s / +10s 56dp lens)
        float subDark = 0.18 + max(0.0, lum - 0.40) * 0.36;
        rgb = rgb * (1.0 - subDark) + float3(12.0/255.0, 16.0/255.0, 26.0/255.0) * subDark;
    } else if (uKind > 1.5 && uKind < 2.5) {
        // ACTIVE chip (sapphire optical tint, zero dots)
        rgb = rgb * 0.50 + float3(24.0/255.0, 126.0/255.0, 250.0/255.0) * 0.50;
    } else {
        // PILL / CARD (Optical Clear adaptive damping for razor-sharp white text over clouds)
        float adaptDark = 0.14 + max(0.0, lum - 0.44) * 0.42;
        rgb = rgb * (1.0 - adaptDark) + float3(12.0/255.0, 18.0/255.0, 28.0/255.0) * adaptDark;
    }

    // Ultra-crisp Fresnel specular hairline + directional key light + bottom bounce + inner sheen
    float rimCenter = 0.72 * uDensity;
    float rimWidth = max(0.95 * uDensity * uDensity, 0.001);
    float diff = inset - rimCenter;
    float hairline = exp(-(diff * diff) / rimWidth);

    float ndotl = dot(n, uLightDir);
    float topLight = max(0.0, -n.y * 0.80 - n.x * 0.34);
    float rimSpec = hairline * (0.20 + 0.55 * max(0.0, ndotl) + 0.34 * topLight);
    float bounce = hairline * max(0.0, n.y * 0.65 + n.x * 0.25) * 0.22;
    float innerSheen = pow(max(invT, 0.0001), 3.0) * topLight * 0.10;
    float lift = rimSpec + bounce + innerSheen;

    rgb = clamp(rgb + float3(lift, lift * 1.01, lift * 1.05), 0.0, 1.0);
    return half4(half3(rgb * coverage), half(coverage));
}
"""

/**
 * Hardware-accelerated View drawing every registered liquid glass element in a single GPU pass per shape.
 * Uses the live TextureView video frame mapped 1:1 to screen coordinates so refraction matches moving video.
 */
internal class LiquidGlassOverlayView(context: Context) : View(context) {
    var registry: LiquidGlassRegistry? = null
    var textureViewProvider: (() -> TextureView?)? = null
    var videoRectInOverlay: RectF = RectF()
    var active: Boolean = true

    private var sharpBmp: Bitmap? = null
    private var blurBmp: Bitmap? = null
    private var sharpShader: BitmapShader? = null
    private var blurShader: BitmapShader? = null
    private var intBufA: IntArray = IntArray(0)
    private var intBufB: IntArray = IntArray(0)
    private val shaderMatrix = Matrix()
    private val blurMatrix = Matrix()

    private val runtimeShader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(AGSL_LIQUID_GLASS_SHADER) }.getOrNull()
    } else null

    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fallbackStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 1.0f
    }
    private val fallbackShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x3A000000
    }
    private val tmpRect = RectF()
    private val lightDirX: Float
    private val lightDirY: Float

    private var lastCaptureMs = 0L

    init {
        setWillNotDraw(false)
        val lx = LiquidGlassDefaults.LIGHT_X - 0.5f
        val ly = LiquidGlassDefaults.LIGHT_Y - 0.5f
        val len = hypot(lx, ly).coerceAtLeast(0.001f)
        lightDirX = lx / len
        lightDirY = ly / len
    }

    fun refreshFrame(force: Boolean = false) {
        if (!active || width < 4 || height < 4) return
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastCaptureMs < 28L) return // ~35fps glass frame sync keeps 60-120fps buttery smooth
        val tv = textureViewProvider?.invoke() ?: return
        if (!tv.isAvailable || tv.width < 8 || tv.height < 8) return
        lastCaptureMs = now

        // Capture sharp bitmap capped cleanly for fast GPU upload while keeping razor-sharp pixels in glass pills
        val maxSide = 1280
        val scale = min(1f, maxSide.toFloat() / max(tv.width, tv.height).toFloat())
        val bw = (tv.width * scale).roundToInt().coerceAtLeast(64)
        val bh = (tv.height * scale).roundToInt().coerceAtLeast(64)

        val targetSharp = ensureBitmap(sharpBmp, bw, bh)
        sharpBmp = targetSharp
        val grabbed = runCatching { tv.getBitmap(targetSharp) }.getOrNull() ?: return

        // Downscaled fast 3-pass separable box blur approximating true 6dp Gaussian blur
        val blurScale = 0.25f
        val blw = (bw * blurScale).roundToInt().coerceAtLeast(32)
        val blh = (bh * blurScale).roundToInt().coerceAtLeast(32)
        val targetBlur = ensureBitmap(blurBmp, blw, blh)
        blurBmp = targetBlur
        val scaledCanvas = Canvas(targetBlur)
        val dst = RectF(0f, 0f, blw.toFloat(), blh.toFloat())
        scaledCanvas.drawBitmap(grabbed, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))

        val radiusPx = ((LiquidGlassDefaults.BLUR_DP * resources.displayMetrics.density) * scale * blurScale)
            .roundToInt().coerceIn(2, 14)
        fastBoxBlurInPlace(targetBlur, radiusPx)

        // Update BitmapShaders mapping bitmap pixels directly to TextureView coordinates in overlay space
        val locOverlay = IntArray(2)
        val locVideo = IntArray(2)
        getLocationOnScreen(locOverlay)
        tv.getLocationOnScreen(locVideo)
        val vx = (locVideo[0] - locOverlay[0]).toFloat()
        val vy = (locVideo[1] - locOverlay[1]).toFloat()
        val vw = tv.width.toFloat()
        val vh = tv.height.toFloat()
        videoRectInOverlay.set(vx, vy, vx + vw, vy + vh)

        val sShader = BitmapShader(grabbed, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val bShader = BitmapShader(targetBlur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sShader.filterMode = BitmapShader.FILTER_MODE_LINEAR
            bShader.filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
        shaderMatrix.reset()
        shaderMatrix.setScale(vw / bw.toFloat(), vh / bh.toFloat())
        shaderMatrix.postTranslate(vx, vy)
        sShader.setLocalMatrix(shaderMatrix)

        blurMatrix.reset()
        blurMatrix.setScale(vw / blw.toFloat(), vh / blh.toFloat())
        blurMatrix.postTranslate(vx, vy)
        bShader.setLocalMatrix(blurMatrix)

        sharpShader = sShader
        blurShader = bShader

        invalidate()
    }

    private fun ensureBitmap(existing: Bitmap?, w: Int, h: Int): Bitmap {
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h) {
            return existing
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    }

    private fun fastBoxBlurInPlace(bmp: Bitmap, radius: Int) {
        val w = bmp.width
        val h = bmp.height
        val count = w * h
        if (intBufA.size < count) {
            intBufA = IntArray(count)
            intBufB = IntArray(count)
        }
        val a = intBufA
        val b = intBufB
        bmp.getPixels(a, 0, w, 0, 0, w, h)

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val win = radius * 2 + 1
                for (i in -radius..radius) {
                    val px = a[rowOff + i.coerceIn(0, w - 1)]
                    rSum += (px shr 16) and 0xFF
                    gSum += (px shr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (x in 0 until w) {
                    b[rowOff + x] = (0xFF shl 24) or ((rSum / win) shl 16) or ((gSum / win) shl 8) or (bSum / win)
                    val outIdx = (x - radius).coerceIn(0, w - 1)
                    val inIdx = (x + radius + 1).coerceIn(0, w - 1)
                    val pOut = a[rowOff + outIdx]
                    val pIn = a[rowOff + inIdx]
                    rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                    gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                    bSum += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val win = radius * 2 + 1
                for (i in -radius..radius) {
                    val py = b[i.coerceIn(0, h - 1) * w + x]
                    rSum += (py shr 16) and 0xFF
                    gSum += (py shr 8) and 0xFF
                    bSum += py and 0xFF
                }
                for (y in 0 until h) {
                    a[y * w + x] = (0xFF shl 24) or ((rSum / win) shl 16) or ((gSum / win) shl 8) or (bSum / win)
                    val outIdx = (y - radius).coerceIn(0, h - 1)
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1)
                    val pOut = b[outIdx * w + x]
                    val pIn = b[inIdx * w + x]
                    rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                    gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                    bSum += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
        }
        bmp.setPixels(a, 0, w, 0, 0, w, h)
    }

    override fun onDraw(canvas: Canvas) {
        if (!active) return
        val reg = registry ?: return
        if (reg.shapes.isEmpty()) return

        val density = resources.displayMetrics.density
        val pad = (LiquidGlassDefaults.SHADOW_MAX_DP + 1.0f) * density

        val sShader = sharpShader
        val bShader = blurShader

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runtimeShader is RuntimeShader &&
            sShader != null &&
            bShader != null
        ) {
            runtimeShader.setInputShader("sharpTex", sShader)
            runtimeShader.setInputShader("blurTex", bShader)
            runtimeShader.setFloatUniform("uDensity", density)
            runtimeShader.setFloatUniform("uLightDir", lightDirX, lightDirY)
            glassPaint.shader = runtimeShader

            for (entry in reg.shapes.values) {
                if (!entry.visible) continue
                val r = entry.rect
                if (r.width < 8f || r.height < 8f) continue
                val hw = r.width * 0.5f
                val hh = r.height * 0.5f
                val cx = r.left + hw
                val cy = r.top + hh
                val rad = min(entry.cornerRadiusPx, min(hw, hh))
                val bevel = min(max(10f * density, min(hw, hh) * 0.68f), 22f * density)

                runtimeShader.setFloatUniform("uCenter", cx, cy)
                runtimeShader.setFloatUniform("uHalfSize", hw, hh)
                runtimeShader.setFloatUniform("uRadius", rad)
                runtimeShader.setFloatUniform("uBevel", bevel)
                runtimeShader.setFloatUniform("uKind", entry.kind.shaderIndex)

                tmpRect.set(
                    (r.left - pad).coerceAtLeast(0f),
                    (r.top - pad).coerceAtLeast(0f),
                    (r.right + pad).coerceAtMost(width.toFloat()),
                    (r.bottom + pad).coerceAtMost(height.toFloat())
                )
                canvas.drawRect(tmpRect, glassPaint)
            }
            return
        }

        // Crisp fallback for API < 33 or before the first video frame is decoded
        for (entry in reg.shapes.values) {
            if (!entry.visible) continue
            val r = entry.rect
            if (r.width < 8f || r.height < 8f) continue
            val hw = r.width * 0.5f
            val hh = r.height * 0.5f
            val rad = min(entry.cornerRadiusPx, min(hw, hh))

            tmpRect.set(r.left, r.top + 2f * density, r.right, r.bottom + 2f * density)
            canvas.drawRoundRect(tmpRect, rad, rad, fallbackShadowPaint)

            tmpRect.set(r.left, r.top, r.right, r.bottom)
            val (topCol, botCol, borderTop, borderBot) = when (entry.kind) {
                GlassKind.ACTIVE -> intArrayOf(0xB82D86F8.toInt(), 0xA81663D9.toInt(), 0xAAFFFFFF.toInt(), 0x44B5E4FF.toInt())
                GlassKind.HERO -> intArrayOf(0x52FFFFFF, 0x381C2434, 0xCCFFFFFF.toInt(), 0x55FFFFFF)
                GlassKind.HERO_SUB -> intArrayOf(0x48101622, 0x5A0E1420, 0xAAFFFFFF.toInt(), 0x44FFFFFF)
                GlassKind.CARD -> intArrayOf(0x70101622, 0x820C121D.toInt(), 0x88FFFFFF.toInt(), 0x33FFFFFF)
                GlassKind.PILL -> intArrayOf(0x66101622, 0x7A0C121D, 0x99FFFFFF.toInt(), 0x38FFFFFF)
            }
            fallbackFillPaint.shader = LinearGradient(
                r.left, r.top, r.left, r.bottom, topCol, botCol, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(tmpRect, rad, rad, fallbackFillPaint)

            fallbackStrokePaint.shader = LinearGradient(
                r.left, r.top, r.left, r.bottom, borderTop, borderBot, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(tmpRect, rad, rad, fallbackStrokePaint)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        sharpBmp?.recycle()
        sharpBmp = null
        blurBmp?.recycle()
        blurBmp = null
        sharpShader = null
        blurShader = null
    }
}

@Composable
internal fun LiquidGlassBackdropHost(
    registry: LiquidGlassRegistry,
    textureViewProvider: () -> TextureView?,
    isPlaying: Boolean,
    controlsVisible: Boolean,
    refreshTrigger: Any?,
    modifier: Modifier = Modifier
) {
    val overlayRef = remember { arrayOfNulls<LiquidGlassOverlayView>(1) }
    val version = registry.version

    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                registry.rootOffset = coords.positionInRoot()
            },
        factory = { ctx ->
            LiquidGlassOverlayView(ctx).also { view ->
                view.registry = registry
                view.textureViewProvider = textureViewProvider
                view.active = controlsVisible
                overlayRef[0] = view
                view.post { view.refreshFrame(force = true) }
            }
        },
        update = { view ->
            view.registry = registry
            view.textureViewProvider = textureViewProvider
            view.active = controlsVisible
            // Touch version to keep Compose invalidating when any glass chip scrolls or resizes
            @Suppress("UNUSED_VARIABLE")
            val v = version
            view.invalidate()
        }
    )

    // Keep refracted video frame synced whenever controls are visible (zero overhead when hidden)
    LaunchedEffect(controlsVisible, isPlaying, refreshTrigger) {
        if (!controlsVisible) return@LaunchedEffect
        overlayRef[0]?.refreshFrame(force = true)
        while (controlsVisible) {
            delay(if (isPlaying) 32L else 220L)
            overlayRef[0]?.refreshFrame(force = !isPlaying)
        }
    }
}

/**
 * Exact optical Play/Pause icon matching the 78dp Liquid Glass hero circle.
 * Rounded-corner play triangle and symmetric pill pause bars with subtle depth shadow.
 */
@Composable
internal fun OpticalPlayPauseIcon(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    ComposeCanvas(modifier = modifier) {
        val sx = size.width / 28f
        val sy = size.height / 28f
        val shadowOffsetY = 1.4f * sy
        val shadowColor = Color(0x5C000000)
        val fgColor = Color(0xF5FFFFFF)

        if (isPlaying) {
            val barW = 4.4f * sx
            val barH = 15.2f * sy
            val r = CornerRadius(1.8f * sx, 1.8f * sy)
            val y = 6.4f * sy
            val x1 = 7.8f * sx
            val x2 = 15.8f * sx

            drawRoundRect(color = shadowColor, topLeft = Offset(x1, y + shadowOffsetY), size = Size(barW, barH), cornerRadius = r)
            drawRoundRect(color = shadowColor, topLeft = Offset(x2, y + shadowOffsetY), size = Size(barW, barH), cornerRadius = r)

            drawRoundRect(color = fgColor, topLeft = Offset(x1, y), size = Size(barW, barH), cornerRadius = r)
            drawRoundRect(color = fgColor, topLeft = Offset(x2, y), size = Size(barW, barH), cornerRadius = r)
        } else {
            val path = Path().apply {
                moveTo(9.6f * sx, 7.4f * sy)
                cubicTo(9.6f * sx, 6.25f * sy, 10.84f * sx, 5.53f * sy, 11.84f * sx, 6.11f * sy)
                lineTo(22.94f * sx, 12.71f * sy)
                cubicTo(23.90f * sx, 13.28f * sy, 23.90f * sx, 14.70f * sy, 22.94f * sx, 15.27f * sy)
                lineTo(11.84f * sx, 21.87f * sy)
                cubicTo(10.84f * sx, 22.46f * sy, 9.6f * sx, 21.73f * sy, 9.6f * sx, 20.58f * sy)
                close()
            }
            translate(top = shadowOffsetY) {
                drawPath(path = path, color = shadowColor)
            }
            drawPath(path = path, color = fgColor)
        }
    }
}

/**
 * Exact, mathematically centered -10s / +10s icon matching the 56dp Liquid Glass skip circles.
 * Draws a crisp symmetric arc + rounded arrowhead with dead-center bold "10".
 */
@Composable
internal fun OpticalSkip10Icon(
    forward: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
            val s = min(size.width, size.height)
            val strokeW = s * 0.072f
            val r = s * 0.365f
            val cx = size.width * 0.5f
            val cy = size.height * 0.52f
            val rectTopLeft = Offset(cx - r, cy - r)
            val rectSize = Size(r * 2f, r * 2f)

            val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val shadowColor = Color(0x66000000)
            val fgColor = Color(0xF5FFFFFF)

            // Symmetric gap near the arrowhead at top-left (-10s) or top-right (+10s)
            val startAngle = if (forward) -46f else -134f
            val sweepAngle = if (forward) -292f else 292f

            // Arrowhead tip sits right on the circle at startAngle
            val tipRad = (startAngle * PI / 180.0)
            val tipX = cx + (r * cos(tipRad)).toFloat()
            val tipY = cy + (r * sin(tipRad)).toFloat()
            val arm = s * 0.165f

            val arrowPath = Path().apply {
                if (forward) {
                    // Clockwise pointing down-right into the arc
                    moveTo(tipX - arm * 0.92f, tipY + arm * 0.10f)
                    lineTo(tipX, tipY)
                    lineTo(tipX - arm * 0.05f, tipY - arm * 0.92f)
                } else {
                    // Counter-clockwise pointing down-left into the arc
                    moveTo(tipX + arm * 0.92f, tipY + arm * 0.10f)
                    lineTo(tipX, tipY)
                    lineTo(tipX + arm * 0.05f, tipY - arm * 0.92f)
                }
            }

            // Soft drop shadow for legibility over bright clouds
            translate(top = s * 0.04f) {
                drawArc(
                    color = shadowColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = rectTopLeft,
                    size = rectSize,
                    style = stroke
                )
                drawPath(path = arrowPath, color = shadowColor, style = stroke)
            }

            drawArc(
                color = fgColor,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = rectTopLeft,
                size = rectSize,
                style = stroke
            )
            drawPath(path = arrowPath, color = fgColor, style = stroke)
        }

        Text(
            text = "10",
            color = Color(0xF8FFFFFF),
            fontSize = 8.8.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(
                letterSpacing = (-0.3).sp,
                shadow = Shadow(
                    color = Color(0x88000000),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 3f
                )
            )
        )
    }
}

/**
 * Optical Liquid Glass scrub track matching the demo:
 * 7dp translucent groove, luminous cyan-blue-white gradient fill, 24x16dp glossy white pill thumb.
 */
@Composable
internal fun LiquidGlassScrubber(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(valueRange.start, valueRange.endInclusive) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + f * span)
                }
            }
            .pointerInput(valueRange.start, valueRange.endInclusive) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + f * span)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
            val trackH = 7.dp.toPx()
            val trackY = (size.height - trackH) * 0.5f
            val trackR = CornerRadius(trackH * 0.5f, trackH * 0.5f)
            val w = size.width

            // Track groove background + subtle inner dark rim
            drawRoundRect(
                color = Color(0x47FFFFFF),
                topLeft = Offset(0f, trackY),
                size = Size(w, trackH),
                cornerRadius = trackR
            )
            drawRoundRect(
                color = Color(0x55000000),
                topLeft = Offset(0f, trackY),
                size = Size(w, trackH * 0.45f),
                cornerRadius = trackR
            )

            // Active gradient fill
            val fillW = (w * fraction).coerceAtLeast(0f)
            if (fillW > 1f) {
                // Soft glow under active track
                drawRoundRect(
                    color = Color(0x5548AEFF),
                    topLeft = Offset(0f, trackY - 2.dp.toPx()),
                    size = Size(fillW, trackH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(trackH, trackH)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to Color(0xFF6DC4FF),
                        0.65f to Color(0xFF3498FF),
                        1f to Color(0xFFFFFFFF),
                        startX = 0f,
                        endX = fillW.coerceAtLeast(1f)
                    ),
                    topLeft = Offset(0f, trackY),
                    size = Size(fillW, trackH),
                    cornerRadius = trackR
                )
            }

            // Sleek glossy white pill thumb (24dp x 16dp)
            val thumbW = 24.dp.toPx()
            val thumbH = 16.dp.toPx()
            val thumbX = (w * fraction - thumbW * 0.5f).coerceIn(0f, (w - thumbW).coerceAtLeast(0f))
            val thumbY = (size.height - thumbH) * 0.5f
            val thumbR = CornerRadius(thumbH * 0.5f, thumbH * 0.5f)

            // Soft contact shadow
            drawRoundRect(
                color = Color(0x66000000),
                topLeft = Offset(thumbX, thumbY + 2.dp.toPx()),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbR
            )
            // White body
            drawRoundRect(
                color = Color(0xEBFFFFFF),
                topLeft = Offset(thumbX, thumbY),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbR
            )
            // Top specular hairline inside thumb
            drawRoundRect(
                color = Color(0xFFFFFFFF),
                topLeft = Offset(thumbX + 1.5.dp.toPx(), thumbY + 1.dp.toPx()),
                size = Size((thumbW - 3.dp.toPx()).coerceAtLeast(0f), 1.5.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}
