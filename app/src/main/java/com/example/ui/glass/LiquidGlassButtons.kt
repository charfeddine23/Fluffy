package com.example.ui.glass

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LiquidGlassLabConfig
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig

/**
 * Global toggle controlled from Appearance Settings ("Liquid Glass Buttons").
 * When enabled, buttons and interactive pills across Fluffy use iOS-style Liquid Glass optics.
 */
val LocalLiquidGlassButtonsEnabled = staticCompositionLocalOf { false }

private data class LiquidGlassResolvedStyle(
    val contentColor: Color,
    val iconTint: Color,
    val resolvedAccent: Color?,
    val secondaryAccent: Color?,
    val smokedSurfaceTop: Color,
    val smokedSurfaceBot: Color,
    val topWhiteAlpha: Float,
    val botWhiteAlpha: Float,
    val domeAlpha: Float,
    val borderBrush: Brush
)

private fun resolveLiquidGlassStyle(
    preset: AppThemePreset,
    isDark: Boolean,
    coloredBorders: Boolean,
    accentTint: Color?,
    isOutlined: Boolean,
    glowProgress: Float,
    lab: LiquidGlassLabConfig = LiquidGlassLabConfig()
): LiquidGlassResolvedStyle {
    val baseInk = if (isDark == preset.isDark) {
        preset.onSurface
    } else if (isDark) {
        Color(0xFFF8FAFC)
    } else {
        Color(0xFF0F172A)
    }

    val contentColor = if (isDark) {
        if (baseInk.luminance() < 0.58f) lerp(baseInk, Color.White, 0.72f) else baseInk
    } else {
        if (baseInk.luminance() > 0.28f) lerp(baseInk, Color(0xFF0F172A), 0.72f) else baseInk
    }.let { ink ->
        if (isOutlined && isDark) ink.copy(alpha = 0.94f) else ink
    }

    val resolvedAccent = accentTint ?: if (coloredBorders && !isOutlined) {
        preset.primary
    } else if (coloredBorders && isOutlined) {
        preset.secondary
    } else {
        null
    }

    val secondaryAccent = if (coloredBorders) {
        if (accentTint != null && accentTint != preset.primary) preset.primary else preset.secondary
    } else {
        null
    }

    val iconTint = when {
        resolvedAccent == null -> contentColor
        isDark -> if (resolvedAccent.luminance() < 0.30f) {
            lerp(resolvedAccent, Color.White, 0.48f)
        } else {
            resolvedAccent
        }
        else -> if (resolvedAccent.luminance() > 0.48f) {
            lerp(resolvedAccent, contentColor, 0.46f)
        } else {
            resolvedAccent
        }
    }

    val smokedSurfaceTop: Color
    val smokedSurfaceBot: Color
    val topWhiteAlpha: Float
    val botWhiteAlpha: Float
    val domeAlpha: Float

    if (isDark) {
        val baseSurface = if (preset.isDark) preset.surface else Color(0xFF182032)
        val deepSurface = if (preset.isDark) lerp(preset.surface, preset.background, 0.55f) else Color(0xFF0E1422)
        val tintWeight = if (isOutlined) 0.08f else 0.18f
        val tintedTop = if (resolvedAccent != null) lerp(baseSurface, resolvedAccent, tintWeight) else baseSurface
        val tintedBot = if (resolvedAccent != null) lerp(deepSurface, resolvedAccent, tintWeight * 0.55f) else deepSurface
        val baseAlpha = if (lab.enabled) (lab.tintScrim * 1.45f + if (isOutlined) 0.08f else 0.18f).coerceIn(0.10f, 0.85f)
        else if (isOutlined) 0.30f else 0.46f
        smokedSurfaceTop = tintedTop.copy(alpha = baseAlpha)
        smokedSurfaceBot = tintedBot.copy(alpha = (baseAlpha + 0.10f).coerceAtMost(0.88f))
        val specFactor = if (lab.enabled) (0.35f + lab.specularRim * 1.45f) else 1f
        topWhiteAlpha = ((if (isOutlined) 0.14f else 0.20f) * specFactor + 0.08f * glowProgress).coerceIn(0.03f, 0.65f)
        botWhiteAlpha = ((if (isOutlined) 0.04f else 0.06f) * specFactor + 0.05f * glowProgress).coerceIn(0.01f, 0.35f)
        domeAlpha = ((if (isOutlined) 0.14f else 0.22f) * specFactor + 0.10f * glowProgress).coerceIn(0.03f, 0.72f)
    } else {
        val baseLightTop = if (!preset.isDark) lerp(Color.White, preset.surface, 0.34f) else Color(0xFFF8FAFC)
        val baseLightBot = if (!preset.isDark) lerp(Color.White, preset.surfaceVariant, 0.46f) else Color(0xFFE2E8F0)
        val tintWeight = if (isOutlined) 0.06f else 0.14f
        val tintedTop = if (resolvedAccent != null) lerp(baseLightTop, resolvedAccent, tintWeight) else baseLightTop
        val tintedBot = if (resolvedAccent != null) lerp(baseLightBot, resolvedAccent, tintWeight * 0.75f) else baseLightBot
        val baseAlpha = if (lab.enabled) (lab.tintScrim * 1.35f + if (isOutlined) 0.24f else 0.38f).coerceIn(0.16f, 0.90f)
        else if (isOutlined) 0.48f else 0.66f
        smokedSurfaceTop = tintedTop.copy(alpha = baseAlpha)
        smokedSurfaceBot = tintedBot.copy(alpha = (baseAlpha + 0.10f).coerceAtMost(0.92f))
        val specFactor = if (lab.enabled) (0.45f + lab.specularRim * 1.25f) else 1f
        topWhiteAlpha = ((if (isOutlined) 0.50f else 0.68f) * specFactor + 0.14f * glowProgress).coerceIn(0.14f, 0.96f)
        botWhiteAlpha = ((if (isOutlined) 0.24f else 0.36f) * specFactor + 0.10f * glowProgress).coerceIn(0.08f, 0.65f)
        domeAlpha = ((if (isOutlined) 0.32f else 0.46f) * specFactor + 0.12f * glowProgress).coerceIn(0.10f, 0.80f)
    }

    val safeMidEdgeColor = if (resolvedAccent != null) {
        if (!isDark && resolvedAccent.luminance() > 0.62f) {
            lerp(resolvedAccent, contentColor, 0.34f)
        } else {
            resolvedAccent
        }
    } else {
        if (isDark) Color.White else contentColor
    }

    val midEdgeAlpha = when {
        resolvedAccent != null && isDark -> (if (isOutlined) 0.32f else 0.46f) + 0.22f * glowProgress
        resolvedAccent != null -> (if (isOutlined) 0.34f else 0.50f) + 0.18f * glowProgress
        isDark -> 0.28f + 0.14f * glowProgress
        else -> 0.22f + 0.10f * glowProgress
    }.coerceAtMost(1f)

    val rimBoost = if (lab.enabled) (0.35f + lab.specularRim * 1.15f).coerceIn(0.20f, 1.45f) else 1f
    val borderBrush = if (lab.enabled && lab.chromaticDispersion > 0.02f) {
        val dispAlpha = (0.28f + lab.chromaticDispersion * 2.2f).coerceIn(0.22f, 0.96f)
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = (0.78f * rimBoost + 0.14f * glowProgress).coerceIn(0.20f, 1f)),
                0.28f to Color(0xFF38BDF8).copy(alpha = dispAlpha),
                0.55f to safeMidEdgeColor.copy(alpha = (midEdgeAlpha * rimBoost).coerceIn(0.18f, 1f)),
                0.80f to Color(0xFFF472B6).copy(alpha = dispAlpha),
                1.00f to Color.White.copy(alpha = (0.38f * rimBoost + 0.14f * glowProgress).coerceIn(0.14f, 0.90f))
            )
        )
    } else {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(
                    alpha = ((if (isDark) 0.84f else 0.98f) * rimBoost + 0.14f * glowProgress).coerceIn(0.20f, 1f)
                ),
                0.35f to safeMidEdgeColor.copy(alpha = (midEdgeAlpha * rimBoost).coerceIn(0.18f, 1f)),
                0.72f to if (isDark) {
                    Color.White.copy(alpha = (0.14f * rimBoost).coerceIn(0.06f, 0.45f))
                } else {
                    contentColor.copy(alpha = (0.12f * rimBoost).coerceIn(0.06f, 0.40f))
                },
                1.00f to if (isDark) {
                    Color.White.copy(alpha = ((0.34f * rimBoost) + 0.16f * glowProgress).coerceIn(0.12f, 0.85f))
                } else {
                    contentColor.copy(alpha = ((0.20f * rimBoost) + 0.10f * glowProgress).coerceIn(0.08f, 0.45f))
                }
            )
        )
    }

    return LiquidGlassResolvedStyle(
        contentColor = contentColor,
        iconTint = iconTint,
        resolvedAccent = resolvedAccent,
        secondaryAccent = secondaryAccent,
        smokedSurfaceTop = smokedSurfaceTop,
        smokedSurfaceBot = smokedSurfaceBot,
        topWhiteAlpha = topWhiteAlpha,
        botWhiteAlpha = botWhiteAlpha,
        domeAlpha = domeAlpha,
        borderBrush = borderBrush
    )
}

/**
 * Applies iOS-style Liquid Glass button styling cleanly to any custom Box/pill/orb container
 * while keeping text/icons above the frosted layer sharp and unblurred, and harmonizing with
 * the active [LocalAppThemePreset] and [LocalColoredContainerBorders].
 */
@Composable
fun Modifier.liquidGlassButtonSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    isDark: Boolean = LocalAppThemePreset.current.isDark,
    isPressed: Boolean = false,
    accentTint: Color? = null,
    elevation: Dp = 0.dp,
    isOutlined: Boolean = false
): Modifier {
    @Suppress("UNUSED_VARIABLE")
    val ignoredElevation = elevation
    if (LocalSecondLiquidGlassEnabled.current) {
        return this.secondLiquidGlass(
            shape = shape,
            isSelected = isPressed || (!isOutlined && accentTint != null)
        )
    }
    val preset = LocalAppThemePreset.current
    val coloredBorders = LocalColoredContainerBorders.current
    val appearance = LocalAppearanceConfig.current
    val lab = appearance.liquidGlassLab
    val effectiveShape = if (lab.enabled && shape != CircleShape) {
        RoundedCornerShape(lab.cornerRadiusDp.dp)
    } else {
        shape
    }
    val reduceMotion = appearance.reduceMotionEnabled
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 150),
        label = "liquid_glass_btn_glow"
    )
    val style = resolveLiquidGlassStyle(
        preset = preset,
        isDark = isDark,
        coloredBorders = coloredBorders,
        accentTint = accentTint,
        isOutlined = isOutlined,
        glowProgress = glowAlpha,
        lab = lab
    )

    return this
        .clip(effectiveShape)
        .drawBehind {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)

            // 1. Theme-harmonized smoked / frosted glass backing
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(style.smokedSurfaceTop, style.smokedSurfaceBot)
                )
            )

            // 2. Subtle refractive accent radiance inside the glass
            style.resolvedAccent?.let { tint ->
                val accentAlpha = if (lab.enabled) {
                    (lab.accentGlow * 0.95f + 0.12f * glowAlpha).coerceIn(0.04f, 0.72f)
                } else {
                    (if (isDark) 0.28f else 0.18f) + 0.12f * glowAlpha
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tint.copy(alpha = accentAlpha),
                            tint.copy(alpha = if (isDark) 0.08f else 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.45f, h * 0.42f),
                        radius = maxOf(w, h) * 0.85f
                    )
                )
            }

            // 3. Translucent vertical specular gradient fill (0.20 -> 0.06 in Dark Mode)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = style.topWhiteAlpha),
                        Color.White.copy(alpha = (style.topWhiteAlpha + style.botWhiteAlpha) * 0.5f),
                        Color.White.copy(alpha = style.botWhiteAlpha)
                    )
                )
            )

            // 4. Top-left curved dome catchlight reflection
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = style.domeAlpha),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.14f),
                    radius = maxOf(w, h) * 0.62f
                )
            )

            // 5. Real-time Liquid Glass Lab optical refraction, falloff, curve, dispersion & lens dome
            if (lab.enabled) {
                drawLabOpticalGlassOverlay(
                    lab = lab,
                    isDark = isDark,
                    accentColor = style.resolvedAccent ?: preset.primary,
                    outlineShape = effectiveShape,
                    isPressed = isPressed
                )
            }
        }
        .border(
            border = BorderStroke(
                width = (1.25f + 0.45f * glowAlpha).dp,
                brush = style.borderBrush
            ),
            shape = effectiveShape
        )
}

/**
 * Convenience modifier for interactive chips, icon pills, and toolbar tiles across Fluffy:
 * seamlessly upgrades them to [liquidGlassButtonSurface] (and Liquid Glass Lab corner radius)
 * whenever Liquid Glass Lab or global Liquid Glass buttons are active, otherwise keeps clean fallback styling.
 */
@Composable
fun Modifier.adaptiveGlassButtonSurface(
    shape: Shape = RoundedCornerShape(16.dp),
    isDark: Boolean = LocalAppThemePreset.current.isDark,
    isPressed: Boolean = false,
    accentTint: Color? = null,
    fallbackBackground: Color = Color.Transparent,
    fallbackBorderColor: Color? = null,
    fallbackBorderWidth: Dp = 1.dp,
    isOutlined: Boolean = false,
    adaptCircleCornerInLab: Boolean = true
): Modifier {
    val lab = LocalAppearanceConfig.current.liquidGlassLab
    val glassActive = lab.enabled || LocalLiquidGlassButtonsEnabled.current || LocalSecondLiquidGlassEnabled.current
    if (glassActive) {
        val resolvedShape = if (lab.enabled && (shape != CircleShape || adaptCircleCornerInLab)) {
            val radius = if (shape == CircleShape) {
                (lab.cornerRadiusDp * 0.78f).coerceIn(8f, 32f).dp
            } else {
                lab.cornerRadiusDp.dp
            }
            RoundedCornerShape(radius)
        } else {
            shape
        }
        return this.liquidGlassButtonSurface(
            shape = resolvedShape,
            isDark = isDark,
            isPressed = isPressed,
            accentTint = accentTint,
            elevation = 10.dp,
            isOutlined = isOutlined
        )
    }
    return this
        .clip(shape)
        .background(fallbackBackground)
        .then(
            if (fallbackBorderColor != null) {
                Modifier.border(fallbackBorderWidth, fallbackBorderColor, shape)
            } else {
                Modifier
            }
        )
}

/**
 * Complete, production-ready iOS-style Liquid Glass Button in Jetpack Compose.
 * Features hardware background blur (RenderEffect via Modifier.blur on Android 12+ with frosted fallback)
 * behind unblurred text & icons, vertical translucent glass gradient (20% -> 6% white in Dark Mode),
 * specular top-left light-reflection border, soft ambient glow, spring press physics,
 * and full harmony with all Fluffy themes & modes.
 */
@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    cornerRadius: Dp = 24.dp,
    enabled: Boolean = true,
    accentTint: Color? = null,
    isDarkOverride: Boolean? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    testTag: String? = null
) {
    val preset = LocalAppThemePreset.current
    val coloredBorders = LocalColoredContainerBorders.current
    val appearance = LocalAppearanceConfig.current
    val lab = appearance.liquidGlassLab
    val reduceMotion = appearance.reduceMotionEnabled
    val isDark = isDarkOverride ?: preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.96f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 460f
        ),
        label = "liquid_glass_button_scale"
    )
    val glowProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 150),
        label = "liquid_glass_button_glow"
    )

    val effectiveCorner = if (lab.enabled) lab.cornerRadiusDp.dp else cornerRadius
    val shape = RoundedCornerShape(effectiveCorner)
    val style = resolveLiquidGlassStyle(
        preset = preset,
        isDark = isDark,
        coloredBorders = coloredBorders,
        accentTint = accentTint,
        isOutlined = false,
        glowProgress = glowProgress,
        lab = lab
    )

    val blurDp = if (lab.enabled) lab.blurIntensity.dp else 20.dp
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.5.dp) {
        Modifier.blur(blurDp, BlurredEdgeTreatment(shape))
    } else {
        Modifier
    }

    val specularBorder = BorderStroke(
        width = (1.25f + 0.5f * glowProgress).dp,
        brush = style.borderBrush
    )

    val backdropModifier = if (lab.enabled) {
        Modifier.liquidGlassOpticalShader(
            config = lab,
            tintColor = style.smokedSurfaceTop,
            accentColor = style.resolvedAccent ?: preset.primary,
            cornerRadiusDpOverride = lab.cornerRadiusDp
        )
    } else {
        blurModifier
    }

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.48f)
            .clip(shape)
            .border(border = specularBorder, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = style.contentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 1. Blurred / AGSL optical refraction backdrop layer (never blurs foreground text or icons)
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(backdropModifier)
                .drawBehind {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(style.smokedSurfaceTop, style.smokedSurfaceBot)
                        )
                    )
                    style.resolvedAccent?.let { primaryTint ->
                        val alpha = if (lab.enabled) (lab.accentGlow * 0.85f).coerceIn(0.05f, 0.65f) else if (isDark) 0.34f else 0.20f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primaryTint.copy(alpha = alpha),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.28f, h * 0.35f),
                                radius = w * 0.65f
                            ),
                            center = Offset(w * 0.28f, h * 0.35f),
                            radius = w * 0.65f
                        )
                    }
                    style.secondaryAccent?.let { secTint ->
                        val secAlpha = if (lab.enabled) (lab.accentGlow * 0.58f).coerceIn(0.04f, 0.45f) else if (isDark) 0.24f else 0.14f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    secTint.copy(alpha = secAlpha),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.78f, h * 0.72f),
                                radius = w * 0.55f
                            ),
                            center = Offset(w * 0.78f, h * 0.72f),
                            radius = w * 0.55f
                        )
                    }
                    if (lab.enabled) {
                        drawLabOpticalGlassOverlay(
                            lab = lab,
                            isDark = isDark,
                            accentColor = style.resolvedAccent ?: preset.primary,
                            outlineShape = shape,
                            isPressed = isPressed
                        )
                    }
                }
        )

        // 2. Translucent vertical Liquid Glass fill + specular top sheen
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = style.topWhiteAlpha),
                            Color.White.copy(alpha = (style.topWhiteAlpha + style.botWhiteAlpha) * 0.5f),
                            Color.White.copy(alpha = style.botWhiteAlpha)
                        )
                    )
                )
        )

        // 3. Unblurred, theme-harmonized high-contrast foreground text & icons
        CompositionLocalProvider(LocalContentColor provides style.contentColor) {
            Row(
                modifier = Modifier.padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = style.contentColor,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailingIcon()
                }
            }
        }
    }
}

/**
 * Pill / Icon Liquid Glass Button variant for compact actions, toolbars, and floating chips.
 */
@Composable
fun LiquidGlassPillButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    accentTint: Color? = null,
    isDarkOverride: Boolean? = null,
    testTag: String? = null
) {
    val preset = LocalAppThemePreset.current
    val coloredBorders = LocalColoredContainerBorders.current
    val appearance = LocalAppearanceConfig.current
    val lab = appearance.liquidGlassLab
    val reduceMotion = appearance.reduceMotionEnabled
    val isDark = isDarkOverride ?: preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.93f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "liquid_glass_pill_scale"
    )
    val style = resolveLiquidGlassStyle(
        preset = preset,
        isDark = isDark,
        coloredBorders = coloredBorders,
        accentTint = accentTint,
        isOutlined = false,
        glowProgress = if (isPressed) 1f else 0f,
        lab = lab
    )
    val pillShape = if (lab.enabled) {
        RoundedCornerShape((lab.cornerRadiusDp * if (label != null) 1f else 0.76f).coerceIn(8f, 32f).dp)
    } else {
        CircleShape
    }

    Row(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.48f)
            .liquidGlassButtonSurface(
                shape = pillShape,
                isDark = isDark,
                isPressed = isPressed,
                accentTint = accentTint,
                elevation = 12.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = style.contentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(
                horizontal = if (label != null) 16.dp else 12.dp,
                vertical = 10.dp
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (accentTint != null) style.iconTint else style.contentColor,
            modifier = Modifier.size(20.dp)
        )
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = style.contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * App-wide adaptive primary Button:
 * renders as layered blurred Liquid Glass button harmonized with active theme & mode when enabled,
 * or standard Material 3 [Button] otherwise.
 */
@Composable
fun FluffyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    accentTint: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    val secondGlass = LocalSecondLiquidGlassEnabled.current
    val labEnabled = LocalAppearanceConfig.current.liquidGlassLab.enabled
    if (!LocalLiquidGlassButtonsEnabled.current && !secondGlass && !labEnabled) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            contentPadding = contentPadding,
            content = content
        )
        return
    }

    if (secondGlass) {
        FluffySecondLiquidGlassButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding,
            isOutlined = false,
            content = content
        )
        return
    }

    FluffyLiquidGlassContainerButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding,
        accentTint = accentTint,
        isOutlined = false,
        content = content
    )
}

/**
 * App-wide adaptive secondary OutlinedButton:
 * renders as subtle translucent Liquid Glass capsule harmonized with active theme & mode when enabled,
 * or standard Material 3 [OutlinedButton] otherwise.
 */
@Composable
fun FluffyOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    accentTint: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    val secondGlass = LocalSecondLiquidGlassEnabled.current
    val labEnabled = LocalAppearanceConfig.current.liquidGlassLab.enabled
    if (!LocalLiquidGlassButtonsEnabled.current && !secondGlass && !labEnabled) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            border = border,
            colors = colors,
            contentPadding = contentPadding,
            content = content
        )
        return
    }

    if (secondGlass) {
        FluffySecondLiquidGlassButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding,
            isOutlined = true,
            content = content
        )
        return
    }

    FluffyLiquidGlassContainerButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding,
        accentTint = accentTint,
        isOutlined = true,
        content = content
    )
}

@Composable
private fun FluffySecondLiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    contentPadding: PaddingValues,
    isOutlined: Boolean,
    content: @Composable RowScope.() -> Unit
) {
    val preset = LocalAppThemePreset.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "fluffy_second_glass_btn_scale"
    )
    val ink = if (preset.isDark) Color.White else preset.onSurface

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.48f)
            .secondLiquidGlass(
                shape = SecondLiquidGlassPillShape,
                isSelected = !isOutlined || isPressed
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = ink),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides ink) {
                ProvideTextStyle(
                    value = MaterialTheme.typography.labelLarge.copy(
                        color = ink,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun FluffyLiquidGlassContainerButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    contentPadding: PaddingValues,
    accentTint: Color?,
    isOutlined: Boolean,
    content: @Composable RowScope.() -> Unit
) {
    val preset = LocalAppThemePreset.current
    val coloredBorders = LocalColoredContainerBorders.current
    val appearance = LocalAppearanceConfig.current
    val lab = appearance.liquidGlassLab
    val reduceMotion = appearance.reduceMotionEnabled
    val isDark = preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.96f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "fluffy_liquid_btn_scale"
    )
    val glowProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 150),
        label = "fluffy_liquid_btn_glow"
    )
    val style = resolveLiquidGlassStyle(
        preset = preset,
        isDark = isDark,
        coloredBorders = coloredBorders,
        accentTint = accentTint,
        isOutlined = isOutlined,
        glowProgress = glowProgress,
        lab = lab
    )
    val glassShape = RoundedCornerShape(if (lab.enabled) lab.cornerRadiusDp.dp else 24.dp)
    val blurDp = if (lab.enabled) lab.blurIntensity.dp else if (isOutlined) 16.dp else 20.dp
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.5.dp) {
        Modifier.blur(blurDp, BlurredEdgeTreatment(glassShape))
    } else {
        Modifier
    }

    val containerBackdropModifier = if (lab.enabled) {
        Modifier.liquidGlassOpticalShader(
            config = lab,
            tintColor = style.smokedSurfaceTop,
            accentColor = style.resolvedAccent ?: preset.primary,
            cornerRadiusDpOverride = lab.cornerRadiusDp
        )
    } else {
        blurModifier
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.48f)
            .clip(glassShape)
            .border(
                border = BorderStroke((if (isOutlined) 1.05f else 1.25f + 0.45f * glowProgress).dp, style.borderBrush),
                shape = glassShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = style.contentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 1. Real blurred / AGSL refractive layer beneath crisp text & icons
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(containerBackdropModifier)
                .drawBehind {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(style.smokedSurfaceTop, style.smokedSurfaceBot)
                        )
                    )
                    if (!isOutlined) {
                        style.resolvedAccent?.let { primaryTint ->
                            val alpha = if (lab.enabled) (lab.accentGlow * 0.85f).coerceIn(0.04f, 0.62f) else if (isDark) 0.30f else 0.18f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryTint.copy(alpha = alpha),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.28f, h * 0.35f),
                                    radius = w * 0.65f
                                ),
                                center = Offset(w * 0.28f, h * 0.35f),
                                radius = w * 0.65f
                            )
                        }
                        style.secondaryAccent?.let { secTint ->
                            val secAlpha = if (lab.enabled) (lab.accentGlow * 0.55f).coerceIn(0.04f, 0.42f) else if (isDark) 0.22f else 0.12f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        secTint.copy(alpha = secAlpha),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.78f, h * 0.72f),
                                    radius = w * 0.55f
                                ),
                                center = Offset(w * 0.78f, h * 0.72f),
                                radius = w * 0.55f
                            )
                        }
                    }
                    if (lab.enabled) {
                        drawLabOpticalGlassOverlay(
                            lab = lab,
                            isDark = isDark,
                            accentColor = style.resolvedAccent ?: preset.primary,
                            outlineShape = glassShape,
                            isPressed = isPressed
                        )
                    }
                }
        )

        // 2. Translucent vertical glass fill + specular top catchlight
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = style.topWhiteAlpha),
                            Color.White.copy(alpha = (style.topWhiteAlpha + style.botWhiteAlpha) * 0.5f),
                            Color.White.copy(alpha = style.botWhiteAlpha)
                        )
                    )
                )
        )

        // 3. Sharp, theme-harmonized foreground content
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides style.contentColor) {
                ProvideTextStyle(
                    value = MaterialTheme.typography.labelLarge.copy(
                        color = style.contentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * Interactive preview screen over a vibrant multi-orb canvas showcasing [LiquidGlassButton]
 * and [LiquidGlassPillButton] variants in Dark & Light Mode, plus a master switch to activate
 * Liquid Glass Buttons across the entire Fluffy application.
 */
@Composable
fun LiquidGlassDemoScreen(
    isArabic: Boolean,
    isGloballyEnabled: Boolean,
    onToggleGlobal: (Boolean) -> Unit,
    onBack: (() -> Unit)? = null,
    scrollable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    var previewDark by remember(preset.isDark) { mutableStateOf(preset.isDark) }
    var tapFeedback by remember { mutableStateOf(0) }

    val canvasBg by animateColorAsState(
        targetValue = if (previewDark == preset.isDark) {
            preset.background
        } else if (previewDark) {
            Color(0xFF070B18)
        } else {
            Color(0xFFEEF4FF)
        },
        animationSpec = tween(280),
        label = "demo_canvas_bg"
    )
    val textColor = if (previewDark == preset.isDark) preset.onSurface else if (previewDark) Color.White else Color(0xFF0F172A)
    val subTextColor = if (previewDark == preset.isDark) preset.onSurfaceVariant else if (previewDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .testTag("liquid_glass_demo_screen"),
        color = canvasBg
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Theme-harmonized multi-orb refractive background so blur & specular highlights stand out clearly
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(preset.primary.copy(alpha = 0.68f), Color.Transparent),
                        center = Offset(w * 0.20f, h * 0.24f),
                        radius = w * 0.56f
                    ),
                    center = Offset(w * 0.20f, h * 0.24f),
                    radius = w * 0.56f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(preset.secondary.copy(alpha = 0.68f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.42f),
                        radius = w * 0.58f
                    ),
                    center = Offset(w * 0.82f, h * 0.42f),
                    radius = w * 0.58f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(preset.tertiary.copy(alpha = 0.56f), Color.Transparent),
                        center = Offset(w * 0.35f, h * 0.84f),
                        radius = w * 0.52f
                    ),
                    center = Offset(w * 0.35f, h * 0.84f),
                    radius = w * 0.52f
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        LiquidGlassPillButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isArabic) "رجوع" else "Back",
                            onClick = onBack,
                            isDarkOverride = previewDark,
                            testTag = "liquid_glass_demo_back_btn"
                        )
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    LiquidGlassPillButton(
                        icon = if (previewDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (previewDark) "Light preview" else "Dark preview",
                        label = if (previewDark) {
                            if (isArabic) "داكن" else "Dark"
                        } else {
                            if (isArabic) "فاتح" else "Light"
                        },
                        onClick = { previewDark = !previewDark },
                        isDarkOverride = previewDark,
                        testTag = "liquid_glass_demo_theme_toggle"
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isArabic) "معاينة أزرار Liquid Glass" else "Liquid Glass Buttons",
                        color = textColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isArabic) {
                            "ضبابية خلفية حقيقية، لمعان زجاجي علوي، وحركة ضغط مرنة بتردد عالٍ."
                        } else {
                            "Real optical backdrop blur, top-left specular refraction & spring touch physics."
                        },
                        color = subTextColor,
                        fontSize = 12.5.sp
                    )
                }

                // Standard primary Liquid Glass Button (24.dp corner radius + leading & trailing icons)
                LiquidGlassButton(
                    text = if (isGloballyEnabled) {
                        if (isArabic) "مفعّل في كل التطبيق ✓" else "Active Across Entire App ✓"
                    } else {
                        if (isArabic) "تفعيل في كل التطبيق" else "Enable Across Entire App"
                    },
                    onClick = {
                        tapFeedback++
                        onToggleGlobal(!isGloballyEnabled)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = if (isGloballyEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    cornerRadius = 24.dp,
                    accentTint = if (isGloballyEnabled) Color(0xFF10B981) else Color(0xFF38BDF8),
                    isDarkOverride = previewDark,
                    testTag = "liquid_glass_demo_primary_btn"
                )

                // Pill & Icon Liquid Glass Button Variants
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassButton(
                        text = if (isArabic) "تجربة اللمس ($tapFeedback)" else "Test Glass ($tapFeedback)",
                        onClick = { tapFeedback++ },
                        modifier = Modifier.weight(1f),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        accentTint = Color(0xFFA855F7),
                        isDarkOverride = previewDark,
                        testTag = "liquid_glass_demo_secondary_btn"
                    )

                    LiquidGlassPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        onClick = { tapFeedback++ },
                        accentTint = Color(0xFF38BDF8),
                        isDarkOverride = previewDark,
                        testTag = "liquid_glass_demo_icon_pill"
                    )

                    LiquidGlassPillButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share",
                        label = if (isArabic) "مشاركة" else "Share",
                        onClick = { tapFeedback++ },
                        accentTint = Color(0xFFF43F5E),
                        isDarkOverride = previewDark,
                        testTag = "liquid_glass_demo_label_pill"
                    )
                }
            }
        }
    }
}
