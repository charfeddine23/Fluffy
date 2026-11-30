package com.charfeddine.fluffy.scanner.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.charfeddine.fluffy.scanner.data.model.ScanMode
import com.charfeddine.fluffy.scanner.ui.theme.ScannerGlassPalette

internal data class ScanFrameBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val cornerRadiusPx: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

internal fun computeScanFrameBounds(
    mode: ScanMode,
    viewportWidth: Float,
    viewportHeight: Float,
    idGuideTopOffsetPx: Float,
    idCornerRadiusPx: Float,
    bookCornerRadiusPx: Float,
    qrCornerRadiusPx: Float
): ScanFrameBounds {
    val safeW = viewportWidth.coerceAtLeast(1f)
    val safeH = viewportHeight.coerceAtLeast(1f)
    return when (mode) {
        ScanMode.ID_CARD -> {
            val cardW = safeW * 0.86f
            val cardH = cardW / 1.586f
            val left = (safeW - cardW) * 0.5f
            val top = (safeH - cardH) * 0.5f - idGuideTopOffsetPx
            ScanFrameBounds(
                left = left,
                top = top,
                width = cardW,
                height = cardH,
                cornerRadiusPx = idCornerRadiusPx
            )
        }
        ScanMode.BOOK -> {
            val topY = safeH * 0.16f
            val botY = safeH * 0.74f
            ScanFrameBounds(
                left = safeW * 0.06f,
                top = topY,
                width = safeW * 0.88f,
                height = (botY - topY).coerceAtLeast(1f),
                cornerRadiusPx = bookCornerRadiusPx
            )
        }
        ScanMode.QR_BARCODE -> {
            val boxSize = safeW * 0.64f
            ScanFrameBounds(
                left = (safeW - boxSize) * 0.5f,
                top = (safeH - boxSize) * 0.5f,
                width = boxSize,
                height = boxSize,
                cornerRadiusPx = qrCornerRadiusPx
            )
        }
    }
}

/**
 * Renders a dark translucent Liquid Glass scrim outside the active scan frame while punching
 * a crystal-clear cutout ([BlendMode.Clear] on an offscreen compositing layer) strictly matching
 * the scan window bounds, framed by a subtle glowing specular Liquid Glass border.
 */
@Composable
fun ScannerCutoutDimOverlay(
    activeMode: ScanMode,
    isEdgesLocked: Boolean,
    idGuideTopOffsetPx: Float,
    modifier: Modifier = Modifier
) {
    val cyan = ScannerGlassPalette.EdgeOverlayCyan
    val purple = ScannerGlassPalette.EdgeOverlayPurple
    val emerald = ScannerGlassPalette.EmeraldGlow

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .testTag("scanner_cutout_dim_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val bounds = computeScanFrameBounds(
            mode = activeMode,
            viewportWidth = w,
            viewportHeight = h,
            idGuideTopOffsetPx = idGuideTopOffsetPx,
            idCornerRadiusPx = 18.dp.toPx(),
            bookCornerRadiusPx = 22.dp.toPx(),
            qrCornerRadiusPx = 22.dp.toPx()
        )
        val cornerRadius = CornerRadius(bounds.cornerRadiusPx, bounds.cornerRadiusPx)

        // 1. Dark Liquid Glass ambient dim overlay across the full camera viewfinder
        drawRect(color = Color(0xFF050A16).copy(alpha = 0.62f))
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF020612).copy(alpha = 0.36f),
                    0.22f to Color.Transparent,
                    0.70f to Color.Transparent,
                    1.00f to Color(0xFF020612).copy(alpha = 0.48f)
                )
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cyan.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(w * 0.14f, h * 0.14f),
                radius = w * 0.62f
            ),
            center = Offset(w * 0.14f, h * 0.14f),
            radius = w * 0.62f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(purple.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(w * 0.86f, h * 0.86f),
                radius = w * 0.64f
            ),
            center = Offset(w * 0.86f, h * 0.86f),
            radius = w * 0.64f
        )

        // 2. Punch clean unobstructed window matching the active scan frame
        val cutoutPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = bounds.left,
                    top = bounds.top,
                    right = bounds.right,
                    bottom = bounds.bottom,
                    cornerRadius = cornerRadius
                )
            )
        }
        drawPath(
            path = cutoutPath,
            color = Color.Black,
            blendMode = BlendMode.Clear
        )

        // 3. Soft ambient outer glow + crisp specular Liquid Glass rim along the cutout edge
        val topLeft = Offset(bounds.left, bounds.top)
        val rectSize = Size(bounds.width, bounds.height)
        val primaryEdge = if (isEdgesLocked && activeMode != ScanMode.QR_BARCODE) emerald else cyan
        val secondaryEdge = if (isEdgesLocked && activeMode != ScanMode.QR_BARCODE) cyan else purple

        val ambientGlowBrush = Brush.linearGradient(
            colors = listOf(
                primaryEdge.copy(alpha = 0.16f),
                secondaryEdge.copy(alpha = 0.14f)
            ),
            start = topLeft,
            end = Offset(bounds.right, bounds.bottom)
        )
        drawRoundRect(
            brush = ambientGlowBrush,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = cornerRadius,
            style = Stroke(width = 9.dp.toPx())
        )

        val innerHaloBrush = Brush.linearGradient(
            colors = listOf(
                primaryEdge.copy(alpha = 0.28f),
                secondaryEdge.copy(alpha = 0.24f)
            ),
            start = topLeft,
            end = Offset(bounds.right, bounds.bottom)
        )
        drawRoundRect(
            brush = innerHaloBrush,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = cornerRadius,
            style = Stroke(width = 4.dp.toPx())
        )

        val specularRimAlpha = when (activeMode) {
            ScanMode.QR_BARCODE -> 0.45f
            ScanMode.BOOK -> 0.68f
            ScanMode.ID_CARD -> 0.88f
        }
        val specularBorderBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.80f * specularRimAlpha + 0.10f),
                0.34f to primaryEdge.copy(alpha = specularRimAlpha),
                0.68f to secondaryEdge.copy(alpha = specularRimAlpha * 0.90f),
                1.00f to Color.White.copy(alpha = 0.55f * specularRimAlpha + 0.08f)
            ),
            start = topLeft,
            end = Offset(bounds.right, bounds.bottom)
        )
        drawRoundRect(
            brush = specularBorderBrush,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = cornerRadius,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}
