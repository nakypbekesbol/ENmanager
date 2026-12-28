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
        if (!isUhd) return true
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
        val ratioX = if (sourceWidth > 1) (viewWidth.toFloat() / sourceWidth).coerceIn(1f, 12f) else 1f
        val ratioY = if (sourceHeight > 1) (viewHeight.toFloat() / sourceHeight).coerceIn(1f, 12f) else 1f
        val upscale = maxOf(ratioX, ratioY)
        val softness = 1f - 0.4f * ((upscale - 2f) / 4f).coerceIn(0f, 1f)

        val gridX = if (sourceWidth > 1) (viewWidth.toFloat() / sourceWidth).coerceIn(0.25f, 12f) else 1f
        val gridY = if (sourceHeight > 1) (viewHeight.toFloat() / sourceHeight).coerceIn(0.25f, 12f) else 1f
        val lowRes = ((upscale - 1.5f) / 4f).coerceIn(0f, 1f)

        val denoise = maxOf(
            if (p.clearScreen) 0.85f else 0f,
            if (p.hdrPlus) 0.25f else 0f
        )
        val deblock = if (p.clearScreen) 1f else 0f
        val sharpen = (
            p.sharpness.coerceIn(0f, 1f) * 1.1f +
                (if (p.clearScreen) 0.35f else 0f) +
                (if (p.hdrPlus) 0.20f else 0f)
            ).coerceAtMost(1.4f) * softness
        val highlight = maxOf(
            if (p.hdrPlus) 0.36f else 0f,
            if (p.clearScreen) 0.16f else 0f
        )
        val shadow = if (p.hdrPlus) 0.22f else 0f
        val local = if (p.hdrPlus) 0.16f else if (p.clearScreen) 0.06f else 0f
        val vibrance = if (p.hdrPlus) 0.22f else if (p.clearScreen) 0.05f else 0f

        val shader = RuntimeShader(SOURCE).apply {
            setFloatUniform("size", viewWidth.toFloat(), viewHeight.toFloat())
            setFloatUniform("texel", ratioX, ratioY)
            setFloatUniform("grid", gridX, gridY)
            setFloatUniform("lowRes", lowRes)
            setFloatUniform("denoise", denoise)
            setFloatUniform("deblock", deblock)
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
uniform float2 grid;
uniform float lowRes;
uniform float denoise;
uniform float deblock;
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

float3 deblockAxis(float3 color, float2 coord, float2 axis, float pitch, float position) {
    float cell = position / 8.0;
    float offset = (cell - floor(cell + 0.5)) * 8.0;
    float reach = 1.0 - smoothstep(0.5, 2.5, abs(offset));
    if (reach <= 0.0) {
        return color;
    }
    float2 boundary = coord - axis * (offset * pitch);
    float3 before = fetch(boundary - axis * (pitch * 1.5));
    float3 after = fetch(boundary + axis * (pitch * 1.5));
    float jump = abs(lumaOf(before) - lumaOf(after));
    float flatness = 1.0 - smoothstep(0.04 + 0.02 * lowRes, 0.14 + 0.05 * lowRes, jump);
    float3 bridged = (fetch(coord - axis * (pitch * 1.5)) + color * 2.0 +
        fetch(coord + axis * (pitch * 1.5))) * 0.25;
    return mix(color, bridged, reach * flatness);
}

void gather(float3 value, float3 center, float spatial, float sigma, inout float3 sum, inout float total) {
    float weight = spatial * similarity(lumaOf(value), lumaOf(center), sigma);
    sum += value * weight;
    total += weight;
}

float3 refineEdge(float3 color, float2 coord, float2 gradient, float amount) {
    float magnitude = length(gradient);
    if (magnitude < 0.08) {
        return color;
    }
    float2 tangent = float2(-gradient.y, gradient.x) / magnitude;
    float2 offset = tangent * texel;
    float reference = lumaOf(color);
    float3 sum = color;
    float total = 1.0;
    gather(fetch(coord + offset * 0.6), color, 0.80, 0.12, sum, total);
    gather(fetch(coord - offset * 0.6), color, 0.80, 0.12, sum, total);
    gather(fetch(coord + offset * 1.2), color, 0.50, 0.10, sum, total);
    gather(fetch(coord - offset * 1.2), color, 0.50, 0.10, sum, total);
    float strength = amount * smoothstep(0.08, 0.60, magnitude);
    return mix(color, sum / total, strength);
}

half4 main(float2 coord) {
    float alpha = float(content.eval(coord).a);
    float3 c = fetch(coord);
    float lc = lumaOf(c);
    float3 color = c;
    float luma = lc;

    if (denoise > 0.0 || sharpen > 0.0) {
        float2 dx = float2(texel.x, 0.0);
        float2 dy = float2(0.0, texel.y);

        float3 n = fetch(coord - dy);
        float3 s = fetch(coord + dy);
        float3 w = fetch(coord - dx);
        float3 e = fetch(coord + dx);
        float3 nw = fetch(coord - dx - dy);
        float3 ne = fetch(coord + dx - dy);
        float3 sw = fetch(coord - dx + dy);
        float3 se = fetch(coord + dx + dy);

        if (denoise > 0.0) {
            float sigma = mix(0.03, 0.09, denoise) + 0.03 * lowRes * deblock;
            float3 sum = c;
            float total = 1.0;
            gather(n, c, 0.80, sigma, sum, total);
            gather(s, c, 0.80, sigma, sum, total);
            gather(w, c, 0.80, sigma, sum, total);
            gather(e, c, 0.80, sigma, sum, total);
            gather(nw, c, 0.65, sigma, sum, total);
            gather(ne, c, 0.65, sigma, sum, total);
            gather(sw, c, 0.65, sigma, sum, total);
            gather(se, c, 0.65, sigma, sum, total);
            gather(fetch(coord - dy * 2.0), c, 0.40, sigma, sum, total);
            gather(fetch(coord + dy * 2.0), c, 0.40, sigma, sum, total);
            gather(fetch(coord - dx * 2.0), c, 0.40, sigma, sum, total);
            gather(fetch(coord + dx * 2.0), c, 0.40, sigma, sum, total);
            color = mix(c, sum / total, denoise);
        }

        if (deblock > 0.0) {
            float3 cleaned = color;
            cleaned = deblockAxis(cleaned, coord, float2(1.0, 0.0), grid.x, coord.x / grid.x);
            cleaned = deblockAxis(cleaned, coord, float2(0.0, 1.0), grid.y, coord.y / grid.y);
            color = mix(color, cleaned, deblock);
        }

        float ln = lumaOf(n);
        float ls = lumaOf(s);
        float lw = lumaOf(w);
        float le = lumaOf(e);
        float lnw = lumaOf(nw);
        float lne = lumaOf(ne);
        float lsw = lumaOf(sw);
        float lse = lumaOf(se);

        if (deblock > 0.0) {
            float2 gradient = float2(
                (lne + 2.0 * le + lse) - (lnw + 2.0 * lw + lsw),
                (lsw + 2.0 * ls + lse) - (lnw + 2.0 * ln + lne)
            ) * 0.25;
            color = refineEdge(color, coord, gradient, 0.45 + 0.40 * lowRes);
        }
        luma = lumaOf(color);

        float blur = (lc * 4.0 + (ln + ls + lw + le) * 2.0 + lnw + lne + lsw + lse) / 16.0;
        float detail = mix(lc, luma, deblock * 0.7) - blur;
        float lo = min(luma, min(lc, min(min(min(ln, ls), min(lw, le)), min(min(lnw, lne), min(lsw, lse)))));
        float hi = max(luma, max(lc, max(max(max(ln, ls), max(lw, le)), max(max(lnw, lne), max(lsw, lse)))));
        float noiseGate = smoothstep(0.008, 0.008 + mix(0.012, 0.045, denoise), abs(detail));
        float edgeGuard = 1.0 - 0.6 * smoothstep(0.25, 0.65, hi - lo);
        float sharpened = clamp(luma + detail * sharpen * noiseGate * edgeGuard, lo, hi);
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
