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

// Tuned iOS 26 / Kyant0 Liquid Glass parameters (Optical Clear — permanent, no sliders)
internal object LiquidGlassDefaults {
    const val REFRACT_DP = 10f
    const val DISPERSION_MAX_DP = 1.1f
    const val BLUR_DP = 3f
    const val LIGHT_X = 0.25f
    const val LIGHT_Y = 0.15f
    const val SHADOW_MAX_DP = 6.0f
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

// Authentic iOS 26 / Kyant0 SDF Liquid Glass AGSL Shader:
// 1. Bounds-aware sampling (uVideoRect) -> ZERO stretched green/blue edges over black letterbox bars!
// 2. Adaptive circleMap rim refraction -> smooth water-drop edge ring, crystal-clear center (zero starburst noise).
// 3. Subtle outer-edge chromatic dispersion (never rainbow confetti).
// 4. Natural vibrancy (1.18x) + clean dark glass tint + crisp Fresnel hairline.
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
uniform float4 uVideoRect;

float sdRoundedRect(float2 p, float2 c, float2 hs, float r) {
    float2 q = abs(p - c) - (hs - r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float videoMask(float2 p) {
    float feather = 1.5 * uDensity;
    float mx = smoothstep(uVideoRect.x - feather, uVideoRect.x + feather, p.x)
             * (1.0 - smoothstep(uVideoRect.z - feather, uVideoRect.z + feather, p.x));
    float my = smoothstep(uVideoRect.y - feather, uVideoRect.y + feather, p.y)
             * (1.0 - smoothstep(uVideoRect.w - feather, uVideoRect.w + feather, p.y));
    return mx * my;
}

float3 sampleSharpMasked(float2 p) {
    float m = videoMask(p);
    if (m <= 0.001) return float3(0.0);
    float2 cp = clamp(p, uVideoRect.xy + 1.0, uVideoRect.zw - 1.0);
    return sharpTex.eval(cp).rgb * m;
}

float3 sampleBlurMasked(float2 p) {
    float m = videoMask(p);
    if (m <= 0.001) return float3(0.0);
    float2 cp = clamp(p, uVideoRect.xy + 1.0, uVideoRect.zw - 1.0);
    return blurTex.eval(cp).rgb * m;
}

float3 naturalVibrancy(float3 rgb) {
    float luma = dot(rgb, float3(0.299, 0.587, 0.114));
    return clamp(mix(float3(luma), rgb, 1.18), 0.0, 1.0);
}

half4 main(float2 coord) {
    float d = sdRoundedRect(coord, uCenter, uHalfSize, uRadius);
    float shadowMax = 6.0 * uDensity;
    if (d > shadowMax) {
        return half4(0.0);
    }

    float aaBand = 1.0 * uDensity;
    if (d > aaBand) {
        float sd = (d - aaBand) / max(shadowMax - aaBand, 0.001);
        float a = (1.0 - sd) * (1.0 - sd) * 0.20;
        return half4(0.0, 0.0, 0.0, half(a));
    }

    float coverage = 1.0 - smoothstep(-aaBand * 0.35, aaBand * 0.65, d);
    if (coverage <= 0.004) {
        return half4(0.0);
    }

    // Smooth SDF outward normal
    float eps = 1.0 * uDensity;
    float dx = sdRoundedRect(coord + float2(eps, 0.0), uCenter, uHalfSize, uRadius)
             - sdRoundedRect(coord - float2(eps, 0.0), uCenter, uHalfSize, uRadius);
    float dy = sdRoundedRect(coord + float2(0.0, eps), uCenter, uHalfSize, uRadius)
             - sdRoundedRect(coord - float2(0.0, eps), uCenter, uHalfSize, uRadius);
    float2 grad = float2(dx, dy);
    float gLen = length(grad);
    float2 n = gLen > 0.0001 ? (grad / gLen) : float2(0.0, -1.0);

    // Fade refraction out smoothly at the medial axis (center of pills/circles) to prevent seams/starbursts
    float medialFade = smoothstep(0.08, 0.45, gLen / max(2.0 * eps, 0.001));

    float inset = max(0.0, -d);
    float bevel = max(uBevel, 2.0);
    float x = clamp(1.0 - (inset / bevel), 0.0, 1.0);

    // Kyant0 / Apple circleMap lens curve: flat crystal center, smooth bent rim
    float rimBend = (1.0 - sqrt(max(0.0, 1.0 - x * x))) * medialFade;

    // Gentle edge guard avoids cracked-glass noise on the outermost pixel
    float edgeGuard = smoothstep(0.0, 1.5 * uDensity, inset);
    float refractAmount = min(22.0 * uDensity, bevel * 0.90);
    float2 baseS = coord - n * (rimBend * refractAmount * edgeGuard);

    // Subtle, refined outer-rim chromatic dispersion (only where rimBend is strong)
    float caShift = min(0.5 * uDensity, rimBend * rimBend * 0.6 * uDensity * edgeGuard);
    float3 sharpCol;
    if (caShift > 0.05) {
        sharpCol.r = sampleSharpMasked(baseS - n * caShift).r;
        sharpCol.g = sampleSharpMasked(baseS).g;
        sharpCol.b = sampleSharpMasked(baseS + n * caShift).b;
    } else {
        sharpCol = sampleSharpMasked(baseS);
    }

    // Soft frosted center using downscaled blurred video frame (clean even over black bars)
    float3 blurCol = naturalVibrancy(sampleBlurMasked(baseS));
    float frostMix = mix(0.04, 0.14, 1.0 - rimBend);
    float3 rgb = mix(sharpCol, blurCol, frostMix);

    float lum = dot(rgb, float3(0.299, 0.587, 0.114));

    if (uKind > 2.5 && uKind < 3.5) {
        // HERO (Play / Pause 78dp clear glass button)
        float darkMix = 0.02 + max(0.0, lum - 0.55) * 0.25;
        rgb = mix(rgb, float3(0.08, 0.10, 0.14), darkMix);
    } else if (uKind > 3.5) {
        // HERO_SUB (-10s / +10s 56dp glass button)
        float darkMix = 0.05 + max(0.0, lum - 0.55) * 0.28;
        rgb = mix(rgb, float3(0.07, 0.09, 0.13), darkMix);
    } else if (uKind > 1.5 && uKind < 2.5) {
        // ACTIVE chip: thick matte white 3D glass
        float t = smoothstep(0.0, 1.0, clamp((coord.y - uCenter.y) / max(uHalfSize.y, 1.0) * 0.5 + 0.5, 0.0, 1.0));
        float3 body = mix(float3(0.97, 0.975, 0.98), float3(0.80, 0.81, 0.83), t);
        rgb = mix(blurCol, body, 0.88);
        float edge = x * x;
        rgb += float3(edge * max(0.0, -n.y) * 0.30);
        rgb -= float3(edge * max(0.0, n.y) * 0.24);
    } else {
        // PILL / CARD (calm smoked clear glass — stays neutral over black bars!)
        float darkMix = 0.08 + max(0.0, lum - 0.50) * 0.35;
        rgb = mix(rgb, float3(0.07, 0.09, 0.13), darkMix);
    }

    // Crisp even Fresnel rim outline (like iOS 26 UIGlassEffect) + soft directional key light
    // Faint frost so glass stays visible over black bars
    rgb = mix(rgb, float3(1.0), 0.025);

    // Thin, light rim: brightest where light enters and leaves, almost gone on the sides
    float diff = inset - 0.50 * uDensity;
    float hairline = exp(-(diff * diff) / max(0.35 * uDensity * uDensity, 0.001));
    float facing = abs(dot(n, uLightDir));
    float rimGlow = hairline * (0.12 + 0.42 * facing * facing);
    float sheen = pow(max(x, 0.0001), 3.0) * max(0.0, -n.y) * 0.05
                + pow(max(x, 0.0001), 2.0) * facing * facing * 0.11;

    rgb = clamp(rgb + float3(rimGlow + sheen), 0.0, 1.0);
    return half4(half3(rgb * coverage), half(coverage));
}
"""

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

    // Қозғалмайтын фон (аудио плеердің альбомдық режимі): мұқаба сурет әйнектің артына салынады
    private var staticSource: Bitmap? = null
    private var staticBg: Bitmap? = null

    // Чёткий фон без сильного размытия (главный экран и приветствие)
    var crispBackdrop = false

    fun setStaticBackdrop(source: Bitmap?) {
        if (staticSource === source && (source == null || staticBg != null)) return
        staticSource = source
        buildStaticBackdrop()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (staticSource != null) buildStaticBackdrop()
    }

    private fun buildStaticBackdrop() {
        val src = staticSource
        if (src == null || width < 4 || height < 4) {
            staticBg = null
            sharpShader = null
            blurShader = null
            invalidate()
            return
        }
        val div = if (crispBackdrop) 1 else 8
        val bw = (width / div).coerceAtLeast(32)
        val bh = (height / div).coerceAtLeast(32)
        val bg = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bg)
        val scale = max(bw.toFloat() / src.width, bh.toFloat() / src.height)
        val dw = src.width * scale
        val dh = src.height * scale
        val dst = RectF((bw - dw) / 2f, (bh - dh) / 2f, (bw + dw) / 2f, (bh + dh) / 2f)
        // HARDWARE bitmap болса, бағдарламалық Canvas-қа салу үшін көшірме аламыз
        val soft = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else src
        canvas.drawBitmap(soft, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        if (!crispBackdrop) {
            fastBoxBlurInPlace(bg, 5)
            canvas.drawColor(0x73000000)
        }
        if (crispBackdrop && Build.VERSION.SDK_INT >= 34) applyHdrGain(bg)
        staticBg = bg

        val matrix = Matrix().apply { setScale(width.toFloat() / bw, height.toFloat() / bh) }
        val shader = BitmapShader(bg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(matrix)

        // Более чёткая копия только для стекла кнопок: прозрачная линза, как на видео
        val glassDiv = if (crispBackdrop) 1 else 3
        val gw = (width / glassDiv).coerceAtLeast(64)
        val gh = (height / glassDiv).coerceAtLeast(64)
        val clear = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888)
        val clearCanvas = Canvas(clear)
        val gs = max(gw.toFloat() / src.width, gh.toFloat() / src.height)
        val clearDst = RectF((gw - src.width * gs) / 2f, (gh - src.height * gs) / 2f, (gw + src.width * gs) / 2f, (gh + src.height * gs) / 2f)
        clearCanvas.drawBitmap(soft, null, clearDst, Paint(Paint.FILTER_BITMAP_FLAG))
        if (!crispBackdrop) fastBoxBlurInPlace(clear, 3)
        clearCanvas.drawColor(if (crispBackdrop) 0x1F000000 else 0x73000000)
        val clearShader = BitmapShader(clear, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        clearShader.setLocalMatrix(Matrix().apply { setScale(width.toFloat() / gw, height.toFloat() / gh) })

        sharpShader = clearShader
        blurShader = shader
        videoRectInOverlay.set(0f, 0f, width.toFloat(), height.toFloat())
        invalidate()
    }

    // Яркие неоновые линии получают запас яркости HDR, тёмные участки не меняются
    @androidx.annotation.RequiresApi(34)
    private fun applyHdrGain(bg: Bitmap) {
        val small = Bitmap.createScaledBitmap(bg, bg.width / 2, bg.height / 2, true)
        val pixels = IntArray(small.width * small.height)
        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        for (i in pixels.indices) {
            val c = pixels[i]
            val peak = maxOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
            val t = ((peak - 120) / 135f).coerceIn(0f, 1f)
            pixels[i] = (t * t * 255f).toInt() shl 24
        }
        val gain = Bitmap.createBitmap(small.width, small.height, Bitmap.Config.ALPHA_8)
        gain.setPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        bg.gainmap = android.graphics.Gainmap(gain).apply {
            setRatioMin(1f, 1f, 1f)
            setRatioMax(2.5f, 2.5f, 2.5f)
            displayRatioForFullHdr = 2.5f
        }
    }

    fun refreshFrame(force: Boolean = false) {
        if (!active || width < 4 || height < 4) return
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastCaptureMs < 28L) return
        val tv = textureViewProvider?.invoke() ?: return
        if (!tv.isAvailable || tv.width < 8 || tv.height < 8) return
        lastCaptureMs = now

        val maxSide = 1080
        val scale = min(1f, maxSide.toFloat() / max(tv.width, tv.height).toFloat())
        val bw = (tv.width * scale).roundToInt().coerceAtLeast(64)
        val bh = (tv.height * scale).roundToInt().coerceAtLeast(64)

        val targetSharp = ensureBitmap(sharpBmp, bw, bh)
        sharpBmp = targetSharp
        val grabbed = runCatching { tv.getBitmap(targetSharp) }.getOrNull() ?: return

        val blurScale = 0.25f
        val blw = (bw * blurScale).roundToInt().coerceAtLeast(32)
        val blh = (bh * blurScale).roundToInt().coerceAtLeast(32)
        val targetBlur = ensureBitmap(blurBmp, blw, blh)
        blurBmp = targetBlur
        val scaledCanvas = Canvas(targetBlur)
        val dst = RectF(0f, 0f, blw.toFloat(), blh.toFloat())
        scaledCanvas.drawBitmap(grabbed, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))

        val radiusPx = ((LiquidGlassDefaults.BLUR_DP * resources.displayMetrics.density) * scale * blurScale)
            .roundToInt().coerceIn(2, 12)
        fastBoxBlurInPlace(targetBlur, radiusPx)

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
        staticBg?.let {
            tmpRect.set(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawBitmap(it, null, tmpRect, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val reg = registry ?: return
        if (reg.shapes.isEmpty()) return

        val density = resources.displayMetrics.density
        val pad = (LiquidGlassDefaults.SHADOW_MAX_DP + 1.0f) * density

        val sShader = sharpShader
        val bShader = blurShader

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runtimeShader is RuntimeShader &&
            sShader != null &&
            bShader != null &&
            videoRectInOverlay.width() > 4f &&
            videoRectInOverlay.height() > 4f
        ) {
            runtimeShader.setInputShader("sharpTex", sShader)
            runtimeShader.setInputShader("blurTex", bShader)
            runtimeShader.setFloatUniform("uDensity", density)
            runtimeShader.setFloatUniform("uLightDir", lightDirX, lightDirY)
            runtimeShader.setFloatUniform(
                "uVideoRect",
                videoRectInOverlay.left,
                videoRectInOverlay.top,
                videoRectInOverlay.right,
                videoRectInOverlay.bottom
            )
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
                // Adaptive bevel width capped by short side so small pills/buttons never over-refract
                val bevel = min(max(11f * density, min(hw, hh) * 0.62f), 24f * density)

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
                GlassKind.ACTIVE -> intArrayOf(0xF2F7F8FA.toInt(), 0xE6C9CCD2.toInt(), 0xFFFFFFFF.toInt(), 0x99A8ACB4.toInt())
                GlassKind.HERO -> intArrayOf(0x52FFFFFF, 0x381C2434, 0x66FFFFFF, 0x26FFFFFF)
                GlassKind.HERO_SUB -> intArrayOf(0x48101622, 0x5A0E1420, 0x55FFFFFF, 0x20FFFFFF)
                GlassKind.CARD -> intArrayOf(0x70101622, 0x820C121D.toInt(), 0x44FFFFFF, 0x18FFFFFF)
                GlassKind.PILL -> intArrayOf(0x66101622, 0x7A0C121D, 0x4DFFFFFF, 0x1CFFFFFF)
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
                view.alpha = if (controlsVisible) 1f else 0f
                overlayRef[0] = view
                view.post { view.refreshFrame(force = true) }
            }
        },
        update = { view ->
            view.registry = registry
            view.textureViewProvider = textureViewProvider
            if (view.active != controlsVisible) {
                view.animate().cancel()
                if (controlsVisible) {
                    view.active = true
                    view.animate().alpha(1f).setDuration(220L).withEndAction(null).start()
                } else {
                    view.animate().alpha(0f).setDuration(220L).withEndAction {
                        view.active = false
                        view.invalidate()
                    }.start()
                }
            }
            @Suppress("UNUSED_VARIABLE")
            val v = version
            view.invalidate()
        }
    )

    LaunchedEffect(controlsVisible, isPlaying, refreshTrigger) {
        if (!controlsVisible) return@LaunchedEffect
        overlayRef[0]?.refreshFrame(force = true)
        while (controlsVisible) {
            delay(if (isPlaying) 32L else 220L)
            overlayRef[0]?.refreshFrame(force = !isPlaying)
        }
    }
}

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

            val startAngle = if (forward) -46f else -134f
            val sweepAngle = if (forward) -292f else 292f

            val tipRad = (startAngle * PI / 180.0)
            val tipX = cx + (r * cos(tipRad)).toFloat()
            val tipY = cy + (r * sin(tipRad)).toFloat()
            val arm = s * 0.165f

            val arrowPath = Path().apply {
                if (forward) {
                    moveTo(tipX - arm * 0.92f, tipY + arm * 0.10f)
                    lineTo(tipX, tipY)
                    lineTo(tipX - arm * 0.05f, tipY - arm * 0.92f)
                } else {
                    moveTo(tipX + arm * 0.92f, tipY + arm * 0.10f)
                    lineTo(tipX, tipY)
                    lineTo(tipX + arm * 0.05f, tipY - arm * 0.92f)
                }
            }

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

            val fillW = (w * fraction).coerceAtLeast(0f)
            if (fillW > 1f) {
                drawRoundRect(
                    color = Color(0x22FFFFFF),
                    topLeft = Offset(0f, trackY - 2.dp.toPx()),
                    size = Size(fillW, trackH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(trackH, trackH)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to Color(0xB3FFFFFF),
                        1f to Color(0xF2FFFFFF),
                        startX = 0f,
                        endX = fillW.coerceAtLeast(1f)
                    ),
                    topLeft = Offset(0f, trackY),
                    size = Size(fillW, trackH),
                    cornerRadius = trackR
                )
            }

            val thumbW = 24.dp.toPx()
            val thumbH = 16.dp.toPx()
            val thumbX = (w * fraction - thumbW * 0.5f).coerceIn(0f, (w - thumbW).coerceAtLeast(0f))
            val thumbY = (size.height - thumbH) * 0.5f
            val thumbR = CornerRadius(thumbH * 0.5f, thumbH * 0.5f)

            drawRoundRect(
                color = Color(0x66000000),
                topLeft = Offset(thumbX, thumbY + 2.dp.toPx()),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbR
            )
            drawRoundRect(
                color = Color(0xEBFFFFFF),
                topLeft = Offset(thumbX, thumbY),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbR
            )
        }
    }
}
