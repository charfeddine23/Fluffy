package com.example.ui.glass

import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.ViewOutlineProvider
import androidx.annotation.DrawableRes
import com.example.R
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView

private const val FALLBACK_DARK_SURFACE = 0xCC1C1C1E.toInt()
private const val STROKE_LIGHT_RIM = 0x40FFFFFF

/**
 * Reusable iOS-style Liquid Glass setup for Dimezis [BlurView] (v3.x):
 * - Applies the rounded shape drawable (`glass_pill` / `glass_circle`)
 * - Clips to the background outline (`ViewOutlineProvider.BACKGROUND` + `clipToOutline = true`)
 * - API 31+: Enables hardware-accelerated backdrop blur (`radius = 24f`) over [blurTarget]
 * - Below API 31: Falls back to solid `#CC1C1C1E` fill with the same 1dp `#40FFFFFF` rim
 */
fun BlurView.setupLiquidGlass(
    blurTarget: BlurTarget,
    @DrawableRes backgroundRes: Int = R.drawable.glass_pill,
    radius: Float = 24f,
    windowBackground: Drawable? = null,
    isCircle: Boolean = false
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setBackgroundResource(backgroundRes)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true

        setupWith(blurTarget)
            .setFrameClearDrawable(windowBackground)
            .setBlurRadius(radius)

        setOverlayColor(Color.TRANSPARENT)
        setBlurAutoUpdate(true)
        setBlurEnabled(true)
    } else {
        val density = resources.displayMetrics
        val strokePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1f, density)
            .toInt()
            .coerceAtLeast(1)
        val cornerPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 32f, density)

        background = GradientDrawable().apply {
            shape = if (isCircle) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!isCircle) {
                cornerRadius = cornerPx
            }
            setColor(FALLBACK_DARK_SURFACE)
            setStroke(strokePx, STROKE_LIGHT_RIM)
        }
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        setOverlayColor(Color.TRANSPARENT)
        setBlurEnabled(false)
    }
}
