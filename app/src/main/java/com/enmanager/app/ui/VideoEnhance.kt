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
import kotlin.math.abs

data class VideoEnhanceParams(
    val hdBoost: Boolean = false,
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
        val neutral = !p.hdBoost && !p.hdrPlus && !p.clearScreen && p.sharpness < 0.01f &&
            abs(p.saturation - 1f) < 0.005f && abs(p.contrast - 1f) < 0.005f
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
        val sat = (p.saturation * (if (p.hdBoost) 1.08f else 1f) * (if (p.hdrPlus) 1.12f else 1f)).coerceIn(0.2f, 2.2f)
        val matrix = ColorMatrix().apply { setSaturation(sat) }
        val c = (p.contrast * (if (p.hdBoost) 1.05f else 1f) * (if (p.hdrPlus) 1.08f else 1f)).coerceIn(0.7f, 1.8f)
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
        val ratioX = if (sourceWidth > 1) (viewWidth.toFloat() / sourceWidth).coerceIn(1f, 6f) else 1f
        val ratioY = if (sourceHeight > 1) (viewHeight.toFloat() / sourceHeight).coerceIn(1f, 6f) else 1f
        val upscale = maxOf(ratioX, ratioY)
        val lowRes = ((upscale - 1.25f) / 3.5f).coerceIn(0f, 1f)

        val denoise = when {
            p.clearScreen -> 0.85f + 0.15f * lowRes
            p.hdrPlus -> 0.18f
            p.hdBoost -> 0.12f
            else -> 0f
        }.coerceIn(0f, 1f)

        val sharpen = (
            p.sharpness.coerceIn(0f, 1f) * 0.72f +
                (if (p.clearScreen) 0.28f * (1f - 0.35f * lowRes) else 0f) +
                (if (p.hdBoost) 0.22f else 0f) +
                (if (p.hdrPlus) 0.14f else 0f)
            ).coerceIn(0f, 1.05f)

        val highlight = maxOf(
            if (p.hdrPlus) 0.42f else 0f,
            if (p.hdBoost) 0.16f else 0f,
            if (p.clearScreen) 0.14f else 0f
        )
        val shadow = maxOf(
            if (p.hdrPlus) 0.26f else 0f,
            if (p.hdBoost) 0.14f else 0f
        )
        val localBoost = (if (p.hdrPlus) 0.18f else 0f) + (if (p.hdBoost) 0.10f else 0f)
        val vibrance = (if (p.hdrPlus) 0.24f else 0f) + (if (p.hdBoost) 0.12f else 0f)
        val hdLuma = if (p.hdBoost) 0.04f else 0f

        val shader = RuntimeShader(SOURCE).apply {
            setFloatUniform("size", viewWidth.toFloat(), viewHeight.toFloat())
            setFloatUniform("stepPx", (0.75f + 0.45f * lowRes).coerceIn(0.75f, 1.85f))
            setFloatUniform("lowRes", lowRes)
            setFloatUniform("denoise", denoise)
            setFloatUniform("sharpen", sharpen)
            setFloatUniform("highlight", highlight)
            setFloatUniform("shadow", shadow)
            setFloatUniform("localBoost", localBoost)
            setFloatUniform("vibrance", vibrance)
            setFloatUniform("hdLuma", hdLuma)
            setFloatUniform("saturation", p.saturation.coerceIn(0.2f, 2.2f))
            setFloatUniform("contrast", p.contrast.coerceIn(0.7f, 1.8f))
        }
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }

    private const val SOURCE = """
uniform shader content;
uniform float2 size;
uniform float stepPx;
uniform float lowRes;
uniform float denoise;
uniform float sharpen;
uniform float highlight;
uniform float shadow;
uniform float localBoost;
uniform float vibrance;
uniform float hdLuma;
uniform float saturation;
uniform float contrast;

float lumaOf(float3 c) {
    return dot(c, float3(0.2126, 0.7152, 0.0722));
}

float3 fetch(float2 p) {
    return float3(content.eval(clamp(p, float2(0.5), size - float2(0.5))).rgb);
}

void bilateralTap(float3 sampleColor, float centerLuma, float spatial, float invSigma2, inout float3 sum, inout float total) {
    float dl = lumaOf(sampleColor) - centerLuma;
    float w = spatial * exp(-dl * dl * invSigma2);
    sum += sampleColor * w;
    total += w;
}

half4 main(float2 coord) {
    float alpha = float(content.eval(coord).a);
    float3 c = fetch(coord);
    float lc = lumaOf(c);
    float3 color = c;
    float luma = lc;

    if (denoise > 0.001 || sharpen > 0.001) {
        float2 dx = float2(stepPx, 0.0);
        float2 dy = float2(0.0, stepPx);

        float3 n = fetch(coord - dy);
        float3 s = fetch(coord + dy);
        float3 w = fetch(coord - dx);
        float3 e = fetch(coord + dx);
        float3 nw = fetch(coord - dx - dy);
        float3 ne = fetch(coord + dx - dy);
        float3 sw = fetch(coord - dx + dy);
        float3 se = fetch(coord + dx + dy);

        if (denoise > 0.001) {
            float sigma = mix(0.025, 0.095, denoise) + 0.035 * lowRes;
            float invSigma2 = 1.0 / max(sigma * sigma, 0.0004);
            float3 sum = c * 1.4;
            float total = 1.4;
            bilateralTap(n, lc, 0.90, invSigma2, sum, total);
            bilateralTap(s, lc, 0.90, invSigma2, sum, total);
            bilateralTap(w, lc, 0.90, invSigma2, sum, total);
            bilateralTap(e, lc, 0.90, invSigma2, sum, total);
            bilateralTap(nw, lc, 0.65, invSigma2, sum, total);
            bilateralTap(ne, lc, 0.65, invSigma2, sum, total);
            bilateralTap(sw, lc, 0.65, invSigma2, sum, total);
            bilateralTap(se, lc, 0.65, invSigma2, sum, total);

            float2 dx2 = dx * 2.1;
            float2 dy2 = dy * 2.1;
            bilateralTap(fetch(coord - dy2), lc, 0.45, invSigma2, sum, total);
            bilateralTap(fetch(coord + dy2), lc, 0.45, invSigma2, sum, total);
            bilateralTap(fetch(coord - dx2), lc, 0.45, invSigma2, sum, total);
            bilateralTap(fetch(coord + dx2), lc, 0.45, invSigma2, sum, total);

            float3 denoised = sum / total;
            color = mix(c, denoised, denoise);
            luma = lumaOf(color);
        }

        if (sharpen > 0.001) {
            float ln = lumaOf(n);
            float ls = lumaOf(s);
            float lw = lumaOf(w);
            float le = lumaOf(e);
            float lnw = lumaOf(nw);
            float lne = lumaOf(ne);
            float lsw = lumaOf(sw);
            float lse = lumaOf(se);

            float blur = (luma * 4.0 + (ln + ls + lw + le) * 2.0 + lnw + lne + lsw + lse) / 16.0;
            float detail = luma - blur;
            float lo = min(luma, min(min(min(ln, ls), min(lw, le)), min(min(lnw, lne), min(lsw, lse))));
            float hi = max(luma, max(max(max(ln, ls), max(lw, le)), max(max(lnw, lne), max(lsw, lse))));
            float range = hi - lo;
            float noiseGate = smoothstep(0.012, 0.048, abs(detail));
            float antiRing = 1.0 - 0.55 * smoothstep(0.22, 0.65, range);
            float sharpLuma = clamp(luma + detail * sharpen * noiseGate * antiRing, lo, hi);
            color += float3(sharpLuma - luma);
            luma = sharpLuma;
        }
    }

    float mapped = luma + hdLuma * (1.0 - abs(luma * 2.0 - 1.0));

    if (localBoost > 0.001) {
        float2 r = float2(stepPx * 8.0);
        float mean = (lumaOf(fetch(coord + float2(r.x, r.y))) +
            lumaOf(fetch(coord + float2(-r.x, r.y))) +
            lumaOf(fetch(coord + float2(r.x, -r.y))) +
            lumaOf(fetch(coord + float2(-r.x, -r.y))) +
            luma) / 5.0;
        float mid = 4.0 * clamp(mapped, 0.0, 1.0) * (1.0 - clamp(mapped, 0.0, 1.0));
        mapped += clamp((mapped - mean) * localBoost, -0.035, 0.035) * mid;
    }

    float m = clamp(mapped, 0.0, 1.0);
    mapped += shadow * m * (1.0 - m) * (1.0 - m);

    float knee = 0.72;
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
