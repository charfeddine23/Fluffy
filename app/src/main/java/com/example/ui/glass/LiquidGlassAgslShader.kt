package com.example.ui.glass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.theme.LiquidGlassLabConfig

/**
 * Real-time AGSL Optical Refraction Shader (Android 13 / API 33+):
 * - Rounded-rectangle SDF using uCornerRadius and uEdgeFalloff
 * - Perimeter-concentrated refraction warp via pow(edgeProximity, uRefractionCurve)
 * - Lens magnification from center via uLensZoom
 * - Separate RGB chromatic dispersion sampling along the edge normal via uDispersion
 * - Specular Fresnel rim highlight (uSpecularRim), tint scrim (uTintScrim), and accent glow (uAccentGlow)
 */
const val LIQUID_GLASS_LAB_AGSL_SRC = """
uniform shader uContent;
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uEdgeFalloff;
uniform float uLensZoom;
uniform float uRefraction;
uniform float uRefractionCurve;
uniform float uDispersion;
uniform float uSpecularRim;
uniform float uTintScrim;
uniform float uAccentGlow;
uniform float4 uTintColor;
uniform float4 uAccentColor;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 clampUv(float2 uv, float2 sz) {
    return clamp(uv, float2(0.5), max(sz - float2(0.5), float2(1.0)));
}

half4 main(float2 fragCoord) {
    float2 safeSize = max(uSize, float2(2.0));
    float2 center = safeSize * 0.5;
    float maxRadius = max(min(center.x, center.y), 1.0);
    float r = clamp(uCornerRadius, 1.0, maxRadius);
    float2 p = fragCoord - center;

    float d = sdRoundedBox(p, center, r);
    if (d > 0.0) {
        return half4(0.0);
    }

    // Analytic outward normal on rounded rectangle perimeter
    float eps = 1.0;
    float dx = sdRoundedBox(p + float2(eps, 0.0), center, r) - sdRoundedBox(p - float2(eps, 0.0), center, r);
    float dy = sdRoundedBox(p + float2(0.0, eps), center, r) - sdRoundedBox(p - float2(0.0, eps), center, r);
    float2 normal = float2(dx, dy);
    float nLen = length(normal);
    normal = nLen > 0.0001 ? normal / nLen : float2(0.0, -1.0);

    // Curved refraction zone near rounded perimeter (uEdgeFalloff: 10%..60%)
    float bandPx = max(maxRadius * clamp(uEdgeFalloff, 0.10, 0.60), 2.0);
    float edgeProximity = clamp(1.0 - (-d / bandPx), 0.0, 1.0);
    float edgeFactor = edgeProximity > 0.0001 ? pow(edgeProximity, max(uRefractionCurve, 1.0)) : 0.0;

    // Lens magnification from center + curved edge refraction displacement
    float safeZoom = max(uLensZoom, 0.50);
    float2 zoomCoord = center + (fragCoord - center) / safeZoom;
    float2 warpOffset = normal * (uRefraction * maxRadius * 0.42 * edgeFactor);
    float2 baseCoord = zoomCoord - warpOffset;

    // Chromatic dispersion: separate RGB channels along refracted perimeter normal
    float2 dispShift = normal * (uDispersion * 38.0 * edgeFactor);
    float rChan = float(uContent.eval(clampUv(baseCoord + dispShift, safeSize)).r);
    float4 gSample = float4(uContent.eval(clampUv(baseCoord, safeSize)));
    float bChan = float(uContent.eval(clampUv(baseCoord - dispShift, safeSize)).b);
    float3 refractedRgb = float3(rChan, gSample.g, bChan);

    // Subtle glass tint scrim & directional accent glow
    float3 tinted = mix(refractedRgb, uTintColor.rgb, clamp(uTintScrim, 0.0, 0.85));
    float glowMask = clamp((fragCoord.y / safeSize.y) * 0.55 + edgeProximity * 0.55, 0.0, 1.0);
    tinted += uAccentColor.rgb * (uAccentGlow * 0.45 * glowMask);

    // Crisp Fresnel specular rim along curved edges
    float rimMask = smoothstep(bandPx * 0.22, 0.0, -d);
    float topLeftLight = clamp(dot(normal, float2(-0.64998, -0.75995)) * 0.5 + 0.5, 0.0, 1.0);
    float fresnel = (0.28 + 0.72 * topLeftLight) * rimMask * uSpecularRim;
    float3 finalRgb = clamp(tinted + float3(fresnel), float3(0.0), float3(1.0));

    return half4(half3(finalRgb), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildOpticalAgslRenderEffect(
    shader: RuntimeShader,
    size: IntSize,
    cornerRadiusPx: Float,
    config: LiquidGlassLabConfig,
    tintColor: Color,
    accentColor: Color
): AndroidRenderEffect? = runCatching {
    val w = size.width.toFloat().coerceAtLeast(2f)
    val h = size.height.toFloat().coerceAtLeast(2f)
    shader.setFloatUniform("uSize", w, h)
    shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(1f))
    shader.setFloatUniform("uEdgeFalloff", config.edgeFalloff.coerceIn(0.10f, 0.60f))
    shader.setFloatUniform("uLensZoom", config.lensZoom.coerceIn(0.90f, 1.15f))
    shader.setFloatUniform("uRefraction", config.refractionStrength.coerceIn(0f, 0.60f))
    shader.setFloatUniform("uRefractionCurve", config.refractionCurve.coerceIn(1.0f, 4.0f))
    shader.setFloatUniform("uDispersion", config.chromaticDispersion.coerceIn(0f, 0.30f))
    shader.setFloatUniform("uSpecularRim", config.specularRim.coerceIn(0f, 1.0f))
    shader.setFloatUniform("uTintScrim", config.tintScrim.coerceIn(0f, 0.85f))
    shader.setFloatUniform("uAccentGlow", config.accentGlow.coerceIn(0f, 0.75f))

    val tArgb = tintColor.toArgb()
    shader.setFloatUniform(
        "uTintColor",
        android.graphics.Color.red(tArgb) / 255f,
        android.graphics.Color.green(tArgb) / 255f,
        android.graphics.Color.blue(tArgb) / 255f,
        android.graphics.Color.alpha(tArgb) / 255f
    )
    val aArgb = accentColor.toArgb()
    shader.setFloatUniform(
        "uAccentColor",
        android.graphics.Color.red(aArgb) / 255f,
        android.graphics.Color.green(aArgb) / 255f,
        android.graphics.Color.blue(aArgb) / 255f,
        android.graphics.Color.alpha(aArgb) / 255f
    )

    val shaderEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "uContent")
    val blurPx = config.blurIntensity.coerceIn(0f, 36f)
    if (blurPx > 0.5f) {
        val safeBlur = blurPx.coerceAtLeast(1f)
        val blurEffect = AndroidRenderEffect.createBlurEffect(safeBlur, safeBlur, Shader.TileMode.CLAMP)
        AndroidRenderEffect.createChainEffect(shaderEffect, blurEffect)
    } else {
        shaderEffect
    }
}.getOrElse {
    val fallbackBlur = config.blurIntensity.coerceIn(0f, 36f)
    if (fallbackBlur > 0.5f) {
        runCatching {
            val safeBlur = fallbackBlur.coerceAtLeast(1f)
            AndroidRenderEffect.createBlurEffect(safeBlur, safeBlur, Shader.TileMode.CLAMP)
        }.getOrNull()
    } else {
        null
    }
}

/**
 * Applies the live AGSL optical shader (API 33+) or RenderEffect blur (API 31-32)
 * to a backdrop/preview surface sampled behind a Liquid Glass element.
 */
fun Modifier.liquidGlassOpticalShader(
    config: LiquidGlassLabConfig,
    tintColor: Color,
    accentColor: Color,
    cornerRadiusDpOverride: Float? = null
): Modifier = composed {
    val density = LocalDensity.current
    var measuredSize by remember { mutableStateOf(IntSize.Zero) }
    val cornerPx = with(density) { (cornerRadiusDpOverride ?: config.cornerRadiusDp).dp.toPx() }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_LAB_AGSL_SRC) }.getOrNull()
        } else {
            null
        }
    }

    val composeEffect = remember(
        measuredSize,
        cornerPx,
        config,
        tintColor,
        accentColor,
        shader
    ) {
        if (measuredSize.width <= 1 || measuredSize.height <= 1) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            buildOpticalAgslRenderEffect(
                shader = shader,
                size = measuredSize,
                cornerRadiusPx = cornerPx,
                config = config,
                tintColor = tintColor,
                accentColor = accentColor
            )?.asComposeRenderEffect()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurIntensity > 0.5f) {
            val blurPx = config.blurIntensity.coerceIn(1f, 36f)
            runCatching {
                AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }.getOrNull()
        } else {
            null
        }
    }

    this
        .onSizeChanged { measuredSize = it }
        .graphicsLayer {
            renderEffect = composeEffect
        }
}
