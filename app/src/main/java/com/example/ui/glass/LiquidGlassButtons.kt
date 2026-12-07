package com.example.ui.glass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppThemePreset

/**
 * Clean surface modifier for interactive chips, icon pills, and toolbar tiles.
 */
@Composable
fun Modifier.adaptiveGlassButtonSurface(
    shape: Shape = RoundedCornerShape(16.dp),
    @Suppress("UNUSED_PARAMETER") isDark: Boolean = LocalAppThemePreset.current.isDark,
    @Suppress("UNUSED_PARAMETER") isPressed: Boolean = false,
    @Suppress("UNUSED_PARAMETER") accentTint: Color? = null,
    fallbackBackground: Color = Color.Transparent,
    fallbackBorderColor: Color? = null,
    fallbackBorderWidth: Dp = 1.dp,
    @Suppress("UNUSED_PARAMETER") isOutlined: Boolean = false,
    @Suppress("UNUSED_PARAMETER") adaptCircleCornerInLab: Boolean = true
): Modifier {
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
 * Primary Material 3 Button wrapper.
 */
@Composable
fun FluffyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    @Suppress("UNUSED_PARAMETER") accentTint: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Secondary Material 3 OutlinedButton wrapper.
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
    @Suppress("UNUSED_PARAMETER") accentTint: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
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
}
