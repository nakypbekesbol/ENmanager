package com.enmanager.app.ui

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import java.io.File

data class VideoEnhanceParams(
    val hdrPlus: Boolean = false,
    val sharpness: Float = 0f,
    val clearScreen: Boolean = false,
    val saturation: Float = 1f,
    val contrast: Float = 1f
)

object ClearScreenRule {
    private const val FULL_HD_SHORT_SIDE = 1088
    private const val UHD_SHORT_SIDE = 2000
    private const val UHD_LONG_SIDE = 3800

    private const val LOW_4K_KBPS_AVC = 20_000
    private const val LOW_4K_KBPS_HEVC_VP9 = 14_000
    private const val LOW_4K_KBPS_AV1 = 10_000
    private const val HIGH_FPS_FACTOR = 1.5f

    fun isAvailable(
        width: Int,
        height: Int,
        bitrateKbps: Int,
        fps: Float,
        codec: String
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val shortSide = minOf(width, height)
        val longSide = maxOf(width, height)
        if (shortSide <= 1) return false
        val isUhd = shortSide >= UHD_SHORT_SIDE || longSide >= UHD_LONG_SIDE
        if (!isUhd) return shortSide <= FULL_HD_SHORT_SIDE
        if (bitrateKbps <= 0) return false
        val base = when {
            codec.contains("AV1", true) -> LOW_4K_KBPS_AV1
            codec.contains("HEVC", true) || codec.contains("VP9", true) -> LOW_4K_KBPS_HEVC_VP9
            else -> LOW_4K_KBPS_AVC
        }
        val limit = if (fps > 40f) base * HIGH_FPS_FACTOR else base.toFloat()
        return bitrateKbps < limit
    }

    fun resolveBitrateKbps(path: String, metaKbps: Int, durationMs: Int): Int {
        if (metaKbps > 0) return metaKbps
        if (durationMs <= 1000) return 0
        val bytes = File(path).length()
        return (bytes * 8L / durationMs).toInt()
    }
}

class VideoEffectFrame(context: Context) : FrameLayout(context) {
    private var params = VideoEnhanceParams()
    private var sourceWidth = 0
    private var sourceHeight = 0

    var status: String = "Выключено"
        private set

    fun update(newParams: VideoEnhanceParams, videoWidth: Int, videoHeight: Int) {
        if (newParams == params && videoWidth == sourceWidth && videoHeight == sourceHeight) return
        params = newParams
        sourceWidth = videoWidth
        sourceHeight = videoHeight
        applyEffect()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyEffect()
    }

    private fun applyEffect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            status = "Не поддерживается (нужен Android 12+)"
            return
        }
        val p = params
        val neutral = !p.hdrPlus && !p.clearScreen && p.sharpness < 0.01f &&
            kotlin.math.abs(p.saturation - 1f) < 0.005f && kotlin.math.abs(p.contrast - 1f) < 0.005f
        if (neutral) {
            setRenderEffect(null)
            status = "Выключено"
            return
        }
        if (width <= 0 || height <= 0) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val result = runCatching {
                setRenderEffect(VideoShader.create(p, width, height, sourceWidth, sourceHeight))
            }
            if (result.isSuccess) {
                status = "AGSL шейдер активен"
                return
            }
            status = "Ошибка шейдера: ${result.exceptionOrNull()?.message?.take(80)}"
        } else {
            status = "Только цвет (резкость с Android 13)"
        }
        setRenderEffect(colorOnlyEffect(p))
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun colorOnlyEffect(p: VideoEnhanceParams): RenderEffect {
        val matrix = ColorMatrix().apply { setSaturation(p.saturation.coerceIn(0.2f, 2.2f)) }
        val c = p.contrast.coerceIn(0.7f, 1.8f)
        val t = (0.5f - 0.5f * c) * 255f
        matrix.postConcat(
            ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object VideoShader {
    fun create(
        p: VideoEnhanceParams,
        viewWidth: Int,
        viewHeight: Int,
        sourceWidth: Int,
        sourceHeight: Int
    ): RenderEffect {
        val stepX = if (sourceWidth > 1) (viewWidth.toFloat() / sourceWidth).coerceIn(1f, 3f) else 1f
        val stepY = if (sourceHeight > 1) (viewHeight.toFloat() / sourceHeight).coerceIn(1f, 3f) else 1f

        val denoise = maxOf(
            if (p.clearScreen) 0.75f else 0f,
            if (p.hdrPlus) 0.25f else 0f
        )
        val sharpen = (
            p.sharpness.coerceIn(0f, 1f) * 1.1f +
                (if (p.clearScreen) 0.45f else 0f) +
                (if (p.hdrPlus) 0.20f else 0f)
            ).coerceAtMost(1.6f)
        val highlight = maxOf(
            if (p.hdrPlus) 0.36f else 0f,
            if (p.clearScreen) 0.16f else 0f
        )
        val shadow = if (p.hdrPlus) 0.22f else 0f
        val local = if (p.hdrPlus) 0.16f else if (p.clearScreen) 0.06f else 0f
        val vibrance = if (p.hdrPlus) 0.22f else if (p.clearScreen) 0.05f else 0f

        val shader = RuntimeShader(SOURCE).apply {
            setFloatUniform("size", viewWidth.toFloat(), viewHeight.toFloat())
            setFloatUniform("texel", stepX, stepY)
            setFloatUniform("denoise", denoise)
            setFloatUniform("sharpen", sharpen)
            setFloatUniform("highlight", highlight)
            setFloatUniform("shadow", shadow)
            setFloatUniform("localBoost", local)
            setFloatUniform("vibrance", vibrance)
            setFloatUniform("saturation", p.saturation.coerceIn(0.2f, 2.2f))
            setFloatUniform("contrast", p.contrast.coerceIn(0.7f, 1.8f))
        }
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }

    private const val SOURCE = """
uniform shader content;
uniform float2 size;
uniform float2 texel;
uniform float denoise;
uniform float sharpen;
uniform float highlight;
uniform float shadow;
uniform float localBoost;
uniform float vibrance;
uniform float saturation;
uniform float contrast;

float lumaOf(float3 c) {
    return dot(c, float3(0.2126, 0.7152, 0.0722));
}

float3 fetch(float2 p) {
    return float3(content.eval(clamp(p, float2(0.5), size - float2(0.5))).rgb);
}

float similarity(float a, float b, float sigma) {
    float d = (a - b) / sigma;
    return exp(-d * d);
}

half4 main(float2 coord) {
    float alpha = float(content.eval(coord).a);
    float3 c = fetch(coord);
    float lc = lumaOf(c);
    float3 color = c;
    float luma = lc;

    if (denoise > 0.0 || sharpen > 0.0) {
        float3 n = fetch(coord + float2(0.0, -texel.y));
        float3 s = fetch(coord + float2(0.0, texel.y));
        float3 w = fetch(coord + float2(-texel.x, 0.0));
        float3 e = fetch(coord + float2(texel.x, 0.0));
        float3 nw = fetch(coord + float2(-texel.x, -texel.y));
        float3 ne = fetch(coord + float2(texel.x, -texel.y));
        float3 sw = fetch(coord + float2(-texel.x, texel.y));
        float3 se = fetch(coord + float2(texel.x, texel.y));

        float ln = lumaOf(n);
        float ls = lumaOf(s);
        float lw = lumaOf(w);
        float le = lumaOf(e);
        float lnw = lumaOf(nw);
        float lne = lumaOf(ne);
        float lsw = lumaOf(sw);
        float lse = lumaOf(se);

        float sigma = mix(0.02, 0.07, denoise);
        float wn = 0.75 * similarity(ln, lc, sigma);
        float ws = 0.75 * similarity(ls, lc, sigma);
        float ww = 0.75 * similarity(lw, lc, sigma);
        float we = 0.75 * similarity(le, lc, sigma);
        float wnw = 0.55 * similarity(lnw, lc, sigma);
        float wne = 0.55 * similarity(lne, lc, sigma);
        float wsw = 0.55 * similarity(lsw, lc, sigma);
        float wse = 0.55 * similarity(lse, lc, sigma);
        float total = 1.0 + wn + ws + ww + we + wnw + wne + wsw + wse;
        float3 smoothed = (c + n * wn + s * ws + w * ww + e * we +
            nw * wnw + ne * wne + sw * wsw + se * wse) / total;
        color = mix(c, smoothed, denoise);
        luma = lumaOf(color);

        float blur = (lc * 4.0 + (ln + ls + lw + le) * 2.0 + lnw + lne + lsw + lse) / 16.0;
        float detail = lc - blur;
        float lo = min(lc, min(min(min(ln, ls), min(lw, le)), min(min(lnw, lne), min(lsw, lse))));
        float hi = max(lc, max(max(max(ln, ls), max(lw, le)), max(max(lnw, lne), max(lsw, lse))));
        float noiseGate = smoothstep(0.004, 0.004 + mix(0.012, 0.035, denoise), abs(detail));
        float edgeGuard = 1.0 - 0.6 * smoothstep(0.25, 0.65, hi - lo);
        float sharpened = clamp(luma + detail * sharpen * noiseGate * edgeGuard, min(lo, luma), max(hi, luma));
        color += float3(sharpened - luma);
        luma = sharpened;
    }

    float mapped = luma;

    if (localBoost > 0.0) {
        float2 r = texel * 10.0;
        float mean = (lumaOf(fetch(coord + float2(r.x, r.y))) +
            lumaOf(fetch(coord + float2(-r.x, r.y))) +
            lumaOf(fetch(coord + float2(r.x, -r.y))) +
            lumaOf(fetch(coord + float2(-r.x, -r.y))) +
            luma) / 5.0;
        float midtone = 4.0 * mapped * (1.0 - mapped);
        mapped += clamp((mapped - mean) * localBoost, -0.03, 0.03) * clamp(midtone, 0.0, 1.0);
    }

    float m = clamp(mapped, 0.0, 1.0);
    mapped += shadow * m * (1.0 - m) * (1.0 - m);

    float knee = 0.70;
    if (mapped > knee) {
        float t = (min(mapped, 1.0) - knee) / (1.0 - knee);
        mapped = knee + (1.0 - knee) * (t - 0.5 * highlight * t * t);
    }

    color += float3(mapped - luma);
    color = (color - 0.5) * contrast + 0.5;

    float gray = lumaOf(color);
    float chroma = max(color.r, max(color.g, color.b)) - min(color.r, min(color.g, color.b));
    float boost = saturation * (1.0 + vibrance * (1.0 - clamp(chroma, 0.0, 1.0)));
    color = float3(gray) + (color - float3(gray)) * boost;

    color = clamp(color, 0.0, 1.0);
    return half4(half3(color * alpha), half(alpha));
}
"""
}
