package com.example.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * Global toggle controlled from Appearance Settings ("الزجاج السائل الثاني" / "Second Liquid Glass").
 * When enabled, Fluffy uses real backdrop blur (radius 24.dp on API 31+, #CC1C1C1E fallback below)
 * with translucent white tint #26FFFFFF, 1.dp #40FFFFFF stroke, pill (32.dp) / circle geometry,
 * and #33FFFFFF selected inner pill highlights with scrollable content passing behind the glass.
 */
val LocalSecondLiquidGlassEnabled = staticCompositionLocalOf { false }

/**
 * Shared [HazeState] provided by backdrop/screen roots when [LocalSecondLiquidGlassEnabled] is active.
 */
val LocalBackdropHazeState = staticCompositionLocalOf<HazeState?> { null }

val SecondLiquidGlassTint = Color(0x26FFFFFF)
val SecondLiquidGlassStroke = Color(0x40FFFFFF)
val SecondLiquidGlassSelectedPill = Color(0x33FFFFFF)
val SecondLiquidGlassFallbackFill = Color(0xCC1C1C1E)
val SecondLiquidGlassPillShape = RoundedCornerShape(32.dp)

/**
 * Marks scrolling content/backdrop layers as the live optical source for Second Liquid Glass elements.
 */
fun Modifier.secondLiquidGlassSource(hazeState: HazeState?): Modifier =
    if (hazeState != null) this.hazeSource(state = hazeState) else this

/**
 * Applies the exact Second Liquid Glass surface in Jetpack Compose:
 * - API 31+: Live backdrop blur (`radius = 24.dp`) via Haze + `#26FFFFFF` translucent white tint + `1.dp #40FFFFFF` stroke.
 * - Below API 31 (or when no backdrop source is attached): solid `#CC1C1C1E` fallback + `1.dp #40FFFFFF` stroke.
 * - Selected state adds the `#33FFFFFF` lighter inner pill layer cleanly.
 */
@Composable
fun Modifier.secondLiquidGlass(
    shape: Shape = SecondLiquidGlassPillShape,
    isSelected: Boolean = false,
    blurRadius: Dp = 24.dp,
    hazeStateOverride: HazeState? = null
): Modifier {
    val activeHazeState = hazeStateOverride ?: LocalBackdropHazeState.current
    val supportsRealBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activeHazeState != null

    val surfaceModifier = if (supportsRealBlur && activeHazeState != null) {
        val style = HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(color = SecondLiquidGlassTint)),
            blurRadius = blurRadius,
            noiseFactor = 0f
        )
        Modifier
            .clip(shape)
            .hazeEffect(
                state = activeHazeState,
                style = style
            )
            .then(
                if (isSelected) {
                    Modifier.background(SecondLiquidGlassSelectedPill, shape)
                } else {
                    Modifier
                }
            )
    } else {
        Modifier
            .clip(shape)
            .background(
                color = if (isSelected) SecondLiquidGlassSelectedPill else SecondLiquidGlassFallbackFill,
                shape = shape
            )
    }

    return this
        .then(surfaceModifier)
        .border(width = 1.dp, color = SecondLiquidGlassStroke, shape = shape)
}
