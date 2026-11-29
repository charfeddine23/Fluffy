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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppThemePreset

/**
 * Global toggle controlled from Appearance Settings ("Liquid Glass Buttons").
 * When enabled, buttons and interactive pills across Fluffy use iOS-style Liquid Glass optics.
 */
val LocalLiquidGlassButtonsEnabled = staticCompositionLocalOf { false }

/**
 * Applies iOS-style Liquid Glass button styling cleanly to any custom Box/pill/orb container
 * while keeping text/icons above the frosted layer sharp and unblurred.
 */
@Composable
fun Modifier.liquidGlassButtonSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    isDark: Boolean = LocalAppThemePreset.current.isDark,
    isPressed: Boolean = false,
    accentTint: Color? = null,
    elevation: Dp = 14.dp
): Modifier {
    val preset = LocalAppThemePreset.current
    val coloredBorders = LocalColoredContainerBorders.current
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(150),
        label = "liquid_glass_btn_glow"
    )

    val resolvedTint = accentTint ?: if (coloredBorders) preset.primary else null
    val topWhiteAlpha = if (isDark) (0.20f + 0.08f * glowAlpha) else (0.74f + 0.14f * glowAlpha)
    val botWhiteAlpha = if (isDark) (0.06f + 0.04f * glowAlpha) else (0.40f + 0.08f * glowAlpha)

    val borderBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.White.copy(alpha = if (isDark) 0.84f + 0.14f * glowAlpha else 0.96f),
            0.35f to (resolvedTint ?: Color.White).copy(alpha = if (isDark) 0.42f + 0.20f * glowAlpha else 0.56f),
            0.70f to Color.White.copy(alpha = if (isDark) 0.16f else 0.28f),
            1.00f to Color.White.copy(alpha = if (isDark) 0.34f + 0.14f * glowAlpha else 0.62f)
        )
    )

    val ambientShadow = if (resolvedTint != null && isDark) {
        resolvedTint.copy(alpha = 0.42f + 0.24f * glowAlpha)
    } else {
        Color.Black.copy(alpha = if (isDark) 0.48f else 0.20f)
    }

    return this
        .shadow(
            elevation = if (isPressed) (elevation * 0.65f) else elevation,
            shape = shape,
            clip = false,
            ambientColor = ambientShadow,
            spotColor = ambientShadow
        )
        .clip(shape)
        .drawBehind {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)

            // 1. Subtle refractive tint backing behind the translucent glass
            if (resolvedTint != null) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedTint.copy(alpha = (if (isDark) 0.30f else 0.20f) + 0.12f * glowAlpha),
                            resolvedTint.copy(alpha = if (isDark) 0.09f else 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.45f),
                        radius = maxOf(w, h) * 0.85f
                    )
                )
            }

            // 2. Translucent vertical gradient fill (0.20 -> 0.06 in Dark Mode)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topWhiteAlpha),
                        Color.White.copy(alpha = (topWhiteAlpha + botWhiteAlpha) * 0.5f),
                        Color.White.copy(alpha = botWhiteAlpha)
                    )
                )
            )

            // 3. Top-left curved dome reflection
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isDark) 0.22f else 0.46f) + 0.10f * glowAlpha),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.14f),
                    radius = maxOf(w, h) * 0.60f
                )
            )
        }
        .border(
            border = BorderStroke(
                width = (1.25f + 0.45f * glowAlpha).dp,
                brush = borderBrush
            ),
            shape = shape
        )
}

/**
 * Complete, production-ready iOS-style Liquid Glass Button in Jetpack Compose.
 * Features hardware background blur (RenderEffect via Modifier.blur on Android 12+ with frosted fallback)
 * behind unblurred text & icons, vertical translucent glass gradient (20% -> 6% white in Dark Mode),
 * specular top-left light-reflection border, soft ambient glow, and spring press physics.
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
    val isDark = isDarkOverride ?: preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 460f
        ),
        label = "liquid_glass_button_scale"
    )
    val glowProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(150),
        label = "liquid_glass_button_glow"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val resolvedAccent = accentTint ?: preset.primary
    val contentColor = if (isDark) Color.White else Color(0xFF0F172A)
    val topAlpha = if (isDark) (0.20f + 0.08f * glowProgress) else (0.72f + 0.14f * glowProgress)
    val botAlpha = if (isDark) (0.06f + 0.05f * glowProgress) else (0.38f + 0.10f * glowProgress)

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(20.dp, BlurredEdgeTreatment(shape))
    } else {
        Modifier
    }

    val specularBorder = BorderStroke(
        width = (1.25f + 0.5f * glowProgress).dp,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = if (isDark) 0.86f + 0.14f * glowProgress else 0.98f),
                0.34f to resolvedAccent.copy(alpha = if (isDark) 0.45f + 0.25f * glowProgress else 0.52f),
                0.72f to Color.White.copy(alpha = if (isDark) 0.14f else 0.28f),
                1.00f to Color.White.copy(alpha = if (isDark) 0.34f + 0.18f * glowProgress else 0.64f)
            )
        )
    )

    val ambientColor = if (isDark) {
        resolvedAccent.copy(alpha = 0.48f + 0.26f * glowProgress)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.18f)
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
            .shadow(
                elevation = if (isPressed) 8.dp else 14.dp,
                shape = shape,
                clip = false,
                ambientColor = ambientColor,
                spotColor = ambientColor
            )
            .clip(shape)
            .border(border = specularBorder, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 1. Blurred optical refraction backdrop layer (never blurs foreground text or icons)
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(blurModifier)
                .drawBehind {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                resolvedAccent.copy(alpha = if (isDark) 0.36f else 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.28f, h * 0.35f),
                            radius = w * 0.65f
                        ),
                        center = Offset(w * 0.28f, h * 0.35f),
                        radius = w * 0.65f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                preset.secondary.copy(alpha = if (isDark) 0.26f else 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.78f, h * 0.72f),
                            radius = w * 0.55f
                        ),
                        center = Offset(w * 0.78f, h * 0.72f),
                        radius = w * 0.55f
                    )
                }
        )

        // 2. Translucent vertical Liquid Glass fill + specular top sheen
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = topAlpha),
                            Color.White.copy(alpha = (topAlpha + botAlpha) * 0.5f),
                            Color.White.copy(alpha = botAlpha)
                        )
                    )
                )
        )

        // 3. Unblurred, high-contrast foreground text & optional leading/trailing icon slots
        CompositionLocalProvider(LocalContentColor provides contentColor) {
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
                    color = contentColor,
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
    val isDark = isDarkOverride ?: preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "liquid_glass_pill_scale"
    )
    val contentColor = if (isDark) Color.White else Color(0xFF0F172A)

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
                shape = CircleShape,
                isDark = isDark,
                isPressed = isPressed,
                accentTint = accentTint ?: preset.primary,
                elevation = 12.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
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
            tint = accentTint?.takeIf { !isDark || it.luminance() > 0.32f } ?: contentColor,
            modifier = Modifier.size(20.dp)
        )
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = contentColor,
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
 * renders as [LiquidGlassButton] when Liquid Glass Buttons are enabled in Appearance Settings,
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
    if (!LocalLiquidGlassButtonsEnabled.current) {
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

    val preset = LocalAppThemePreset.current
    val isDark = preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "fluffy_liquid_btn_scale"
    )
    val tint = accentTint ?: preset.primary
    val contentColor = if (isDark) Color.White else Color(0xFF0F172A)
    val glassShape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.48f)
            .liquidGlassButtonSurface(
                shape = glassShape,
                isDark = isDark,
                isPressed = isPressed,
                accentTint = tint,
                elevation = 14.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelLarge.copy(
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                content()
            }
        }
    }
}

/**
 * App-wide adaptive secondary OutlinedButton:
 * renders as subtle translucent Liquid Glass capsule when Liquid Glass Buttons are enabled,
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
    content: @Composable RowScope.() -> Unit
) {
    if (!LocalLiquidGlassButtonsEnabled.current) {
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

    val preset = LocalAppThemePreset.current
    val isDark = preset.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "fluffy_liquid_outlined_scale"
    )
    val contentColor = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF1E293B)
    val glassShape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.48f)
            .liquidGlassButtonSurface(
                shape = glassShape,
                isDark = isDark,
                isPressed = isPressed,
                accentTint = null,
                elevation = 8.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelLarge.copy(
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                content()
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
        targetValue = if (previewDark) Color(0xFF070B18) else Color(0xFFEEF4FF),
        animationSpec = tween(280),
        label = "demo_canvas_bg"
    )
    val textColor = if (previewDark) Color.White else Color(0xFF0F172A)
    val subTextColor = if (previewDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .testTag("liquid_glass_demo_screen"),
        color = canvasBg
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Vibrant multi-orb refractive background so blur & specular highlights stand out clearly
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF06B6D4).copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(w * 0.20f, h * 0.24f),
                        radius = w * 0.56f
                    ),
                    center = Offset(w * 0.20f, h * 0.24f),
                    radius = w * 0.56f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF8B5CF6).copy(alpha = 0.74f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.42f),
                        radius = w * 0.58f
                    ),
                    center = Offset(w * 0.82f, h * 0.42f),
                    radius = w * 0.58f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF43F5E).copy(alpha = 0.58f), Color.Transparent),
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
