package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs

enum class SketchTool {
    PEN, MARKER, HIGHLIGHTER, ERASER
}

enum class SketchPaperStyle(val id: String) {
    DARK_OBSIDIAN("dark"),
    WHITE_PAPER("white"),
    RULED_LINES("ruled"),
    DOT_GRID("dots")
}

private data class SketchStroke(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float,
    val alpha: Float,
    val isEraser: Boolean,
    val isSquareCap: Boolean = false
)

private val KEEP_INK_COLORS = listOf(
    Color(0xFF111827), // Charcoal Black
    Color(0xFFFFFFFF), // Pure White
    Color(0xFF64748B), // Cool Slate
    Color(0xFFEF4444), // Coral Red
    Color(0xFFF97316), // Tangerine
    Color(0xFFF59E0B), // Amber Gold
    Color(0xFF10B981), // Emerald
    Color(0xFF14B8A6), // Teal
    Color(0xFF0EA5E9), // Sky Blue
    Color(0xFF3B82F6), // Cobalt Blue
    Color(0xFFA855F7), // Violet
    Color(0xFFEC4899)  // Rose Pink
)

private val KEEP_STROKE_PRESETS = listOf(4f, 7f, 11f, 16f, 22f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SketchCanvasDialog(
    isDark: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSaveSketch: (filePath: String, byteSize: Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTool by remember { mutableStateOf(SketchTool.PEN) }
    var paperStyle by remember {
        mutableStateOf(if (isDark) SketchPaperStyle.DARK_OBSIDIAN else SketchPaperStyle.WHITE_PAPER)
    }
    var selectedColor by remember {
        mutableStateOf(if (isDark) Color(0xFFFFFFFF) else Color(0xFF111827))
    }
    var strokeWidthPx by remember { mutableFloatStateOf(7f) }
    var eraserWidthPx by remember { mutableFloatStateOf(22f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isSaving by remember { mutableStateOf(false) }

    var showToolOptions by remember { mutableStateOf(false) }
    var showPaperMenu by remember { mutableStateOf(false) }

    // 2-finger pinch zoom & pan state (canvas stays full-size in logical coords)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val strokes = remember { mutableStateListOf<SketchStroke>() }
    val redoStack = remember { mutableStateListOf<SketchStroke>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }

    val studioBg = if (isDark) Color(0xFF0B0F17) else Color(0xFFF1F4F9)
    val barTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val barSubtleColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val dockSurface = if (isDark) Color(0xFF171C28) else Color(0xFFFFFFFF)
    val dockBorder = if (isDark) Color(0x28FFFFFF) else Color(0x180F172A)

    val paperBg = when (paperStyle) {
        SketchPaperStyle.DARK_OBSIDIAN -> Color(0xFF0F1420)
        SketchPaperStyle.WHITE_PAPER,
        SketchPaperStyle.RULED_LINES,
        SketchPaperStyle.DOT_GRID -> Color(0xFFFCFDFE)
    }
    val guideColor = if (paperStyle == SketchPaperStyle.DARK_OBSIDIAN) {
        Color(0x2894A3B8)
    } else {
        Color(0x2A64748B)
    }

    fun activeToolWidth(): Float = when (selectedTool) {
        SketchTool.PEN -> strokeWidthPx
        SketchTool.MARKER -> strokeWidthPx * 2.0f
        SketchTool.HIGHLIGHTER -> strokeWidthPx * 3.5f
        SketchTool.ERASER -> eraserWidthPx * 1.4f
    }

    fun activeToolAlpha(): Float = when (selectedTool) {
        SketchTool.HIGHLIGHTER -> 0.34f
        SketchTool.MARKER -> 0.94f
        else -> 1f
    }

    fun selectToolOrTogglePopover(tool: SketchTool) {
        showPaperMenu = false
        if (selectedTool == tool) {
            showToolOptions = !showToolOptions
        } else {
            selectedTool = tool
            showToolOptions = false
        }
    }

    fun applyPaperStyle(next: SketchPaperStyle) {
        val darkInk = Color(0xFF111827)
        val lightInk = Color(0xFFFFFFFF)
        if (next == SketchPaperStyle.DARK_OBSIDIAN && selectedColor == darkInk) {
            selectedColor = lightInk
        } else if (next != SketchPaperStyle.DARK_OBSIDIAN && selectedColor == lightInk) {
            selectedColor = darkInk
        }
        paperStyle = next
        showPaperMenu = false
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = true
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { w ->
                w.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                w.setBackgroundDrawable(ColorDrawable(studioBg.toArgb()))
                w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                @Suppress("DEPRECATION")
                w.statusBarColor = studioBg.toArgb()
                @Suppress("DEPRECATION")
                w.navigationBarColor = studioBg.toArgb()
                WindowCompat.setDecorFitsSystemWindows(w, true)
                WindowInsetsControllerCompat(w, dialogView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(studioBg)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("sketch_canvas_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Minimal Google Keep–style Top Bar
                val insertEnabled = strokes.isNotEmpty() && !isSaving
                val insertBgColor = if (insertEnabled) accentColor else accentColor.copy(alpha = 0.32f)
                val insertFgColor = if (insertEnabled && accentColor.luminance() > 0.56f) {
                    Color(0xFF0F172A)
                } else {
                    Color.White.copy(alpha = if (insertEnabled) 1f else 0.72f)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sketch_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                            tint = barTextColor
                        )
                    }

                    // Undo / Redo / Clear / Paper Style cluster
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        IconButton(
                            onClick = {
                                showToolOptions = false
                                showPaperMenu = false
                                if (strokes.isNotEmpty()) {
                                    redoStack.add(strokes.removeAt(strokes.lastIndex))
                                }
                            },
                            enabled = strokes.isNotEmpty() && !isSaving,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sketch_undo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = tr("تراجع", "Annuler", "Undo", "Uɣal"),
                                tint = if (strokes.isNotEmpty()) barTextColor else barSubtleColor.copy(alpha = 0.38f)
                            )
                        }

                        IconButton(
                            onClick = {
                                showToolOptions = false
                                showPaperMenu = false
                                if (redoStack.isNotEmpty()) {
                                    strokes.add(redoStack.removeAt(redoStack.lastIndex))
                                }
                            },
                            enabled = redoStack.isNotEmpty() && !isSaving,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sketch_redo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = tr("إعادة", "Rétablir", "Redo", "Err-d"),
                                tint = if (redoStack.isNotEmpty()) barTextColor else barSubtleColor.copy(alpha = 0.38f)
                            )
                        }

                        IconButton(
                            onClick = {
                                showToolOptions = false
                                showPaperMenu = false
                                strokes.clear()
                                redoStack.clear()
                                currentPoints.clear()
                            },
                            enabled = strokes.isNotEmpty() && !isSaving,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sketch_clear_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = tr("مسح الكل", "Tout effacer", "Clear all", "Sfeḍ akk"),
                                tint = if (strokes.isNotEmpty()) Color(0xFFF43F5E) else barSubtleColor.copy(alpha = 0.38f)
                            )
                        }

                        IconButton(
                            onClick = {
                                showToolOptions = false
                                showPaperMenu = !showPaperMenu
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sketch_paper_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GridOn,
                                contentDescription = tr("نمط الورق", "Style de papier", "Paper style", "Talmest n lkaɣeḍ"),
                                tint = if (showPaperMenu) accentColor else barTextColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Horizontal Insert CTA pill (kept wide > height for clear affordance & test contract)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 84.dp, minHeight = 40.dp)
                            .clip(CircleShape)
                            .background(insertBgColor)
                            .clickable(enabled = insertEnabled) {
                                showToolOptions = false
                                showPaperMenu = false
                                isSaving = true
                                val snapshot = strokes.toList()
                                val w = canvasSize.width.coerceAtLeast(320)
                                val h = canvasSize.height.coerceAtLeast(320)
                                val paper = paperStyle
                                scope.launch {
                                    val saved = exportSketchToInternalPng(
                                        context = context,
                                        strokes = snapshot,
                                        canvasW = w,
                                        canvasH = h,
                                        paperStyle = paper,
                                        paperBg = paperBg
                                    )
                                    isSaving = false
                                    if (saved != null) {
                                        onSaveSketch(saved.first, saved.second)
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("sketch_save_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = insertFgColor
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = insertFgColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("إدراج", "Insérer", "Insert", "Sekcem"),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = insertFgColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Full-Bleed Edge-to-Edge Drawing Canvas Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(paperBg)
                        .border(
                            width = 1.dp,
                            color = if (isDark) Color(0x1EFFFFFF) else Color(0x160F172A),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clipToBounds()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(selectedTool, selectedColor, strokeWidthPx, eraserWidthPx) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                showToolOptions = false
                                showPaperMenu = false

                                var isPinchZoom = false
                                val startLogical = Offset(
                                    x = (firstDown.position.x - panOffset.x) / zoomScale,
                                    y = (firstDown.position.y - panOffset.y) / zoomScale
                                )
                                currentPoints.clear()
                                currentPoints.add(startLogical)

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val activePointers = event.changes.count { it.pressed }

                                    if (activePointers >= 2) {
                                        if (!isPinchZoom && currentPoints.size <= 5) {
                                            currentPoints.clear()
                                        }
                                        isPinchZoom = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val newZoom = (zoomScale * zoomChange).coerceIn(1f, 4f)
                                        val zoomRatio = newZoom / zoomScale
                                        val rawPan = centroid - (centroid - panOffset) * zoomRatio + panChange
                                        zoomScale = newZoom
                                        panOffset = if (newZoom <= 1.02f) {
                                            zoomScale = 1f
                                            Offset.Zero
                                        } else {
                                            val maxNegX = -(canvasSize.width * (newZoom - 1f)) - 48f
                                            val maxNegY = -(canvasSize.height * (newZoom - 1f)) - 48f
                                            Offset(
                                                x = rawPan.x.coerceIn(maxNegX, 48f),
                                                y = rawPan.y.coerceIn(maxNegY, 48f)
                                            )
                                        }
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else if (activePointers == 1 && !isPinchZoom) {
                                        val change = event.changes.firstOrNull { it.pressed }
                                        if (change != null) {
                                            change.consume()
                                            val logical = Offset(
                                                x = (change.position.x - panOffset.x) / zoomScale,
                                                y = (change.position.y - panOffset.y) / zoomScale
                                            )
                                            val last = currentPoints.lastOrNull()
                                            if (last == null ||
                                                abs(logical.x - last.x) >= 1.2f ||
                                                abs(logical.y - last.y) >= 1.2f
                                            ) {
                                                currentPoints.add(logical)
                                            }
                                        }
                                    } else if (activePointers == 0) {
                                        break
                                    }
                                }

                                if (!isPinchZoom && currentPoints.isNotEmpty()) {
                                    strokes.add(
                                        SketchStroke(
                                            points = currentPoints.toList(),
                                            color = selectedColor,
                                            strokeWidth = activeToolWidth(),
                                            alpha = activeToolAlpha(),
                                            isEraser = selectedTool == SketchTool.ERASER,
                                            isSquareCap = selectedTool == SketchTool.HIGHLIGHTER
                                        )
                                    )
                                    redoStack.clear()
                                    currentPoints.clear()
                                } else {
                                    currentPoints.clear()
                                }
                            }
                        }
                        .testTag("sketch_drawing_surface")
                ) {
                    // Transformed Canvas Layers (Paper Underneath + Offscreen Composited Ink Above)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                    ) {
                        // Layer 1: Paper Background & Guides
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawSketchPaperGuides(
                                paperStyle = paperStyle,
                                guideColor = guideColor,
                                width = size.width,
                                height = size.height
                            )
                        }

                        // Layer 2: Offscreen Composited Ink Layer so ERASER preserves paper lines/dots
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        ) {
                            fun drawSingleStroke(stroke: SketchStroke) {
                                if (stroke.points.isEmpty()) return
                                val blendMode = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
                                val drawColor = if (stroke.isEraser) {
                                    Color.Black
                                } else {
                                    stroke.color.copy(alpha = stroke.alpha)
                                }
                                val cap = if (stroke.isSquareCap) StrokeCap.Square else StrokeCap.Round
                                if (stroke.points.size == 1) {
                                    drawCircle(
                                        color = drawColor,
                                        radius = stroke.strokeWidth / 2f,
                                        center = stroke.points.first(),
                                        blendMode = blendMode
                                    )
                                } else {
                                    val path = Path().apply {
                                        moveTo(stroke.points.first().x, stroke.points.first().y)
                                        for (i in 1 until stroke.points.size) {
                                            val prev = stroke.points[i - 1]
                                            val curr = stroke.points[i]
                                            val midX = (prev.x + curr.x) / 2f
                                            val midY = (prev.y + curr.y) / 2f
                                            quadraticTo(prev.x, prev.y, midX, midY)
                                        }
                                        val last = stroke.points.last()
                                        lineTo(last.x, last.y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = drawColor,
                                        style = Stroke(
                                            width = stroke.strokeWidth,
                                            cap = cap,
                                            join = StrokeJoin.Round
                                        ),
                                        blendMode = blendMode
                                    )
                                }
                            }

                            strokes.forEach { drawSingleStroke(it) }

                            if (currentPoints.isNotEmpty()) {
                                drawSingleStroke(
                                    SketchStroke(
                                        points = currentPoints,
                                        color = selectedColor,
                                        strokeWidth = activeToolWidth(),
                                        alpha = activeToolAlpha(),
                                        isEraser = selectedTool == SketchTool.ERASER,
                                        isSquareCap = selectedTool == SketchTool.HIGHLIGHTER
                                    )
                                )
                            }
                        }
                    }

                    // Subtle "Ready to draw" hint when canvas is empty (non-blocking)
                    if (strokes.isEmpty() && currentPoints.isEmpty()) {
                        Text(
                            text = tr("ابدأ الرسم هنا", "Dessinez ici", "Draw here", "Bdu asuneɣ da"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (paperStyle == SketchPaperStyle.DARK_OBSIDIAN) {
                                Color(0x5594A3B8)
                            } else {
                                Color(0x5564748B)
                            },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Reset Zoom Pill (appears cleanly only when zoomed in)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = zoomScale > 1.04f,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = dockSurface.copy(alpha = 0.92f),
                            tonalElevation = 4.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .border(1.dp, dockBorder, CircleShape)
                                .clip(CircleShape)
                                .clickable {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                }
                                .testTag("sketch_reset_zoom_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomOutMap,
                                    contentDescription = tr("إعادة ضبط التكبير", "Réinitialiser le zoom", "Reset zoom", "Err-d azum"),
                                    tint = barTextColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${"%.1f".format(zoomScale)}x",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = barTextColor
                                )
                            }
                        }
                    }
                }

                // Bottom Keep-Style Floating Tool Dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp, start = 12.dp, end = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = dockSurface,
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .border(1.dp, dockBorder, RoundedCornerShape(28.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KeepToolNibButton(
                                tool = SketchTool.ERASER,
                                selected = selectedTool == SketchTool.ERASER,
                                inkColor = selectedColor,
                                accentColor = accentColor,
                                isDark = isDark,
                                label = tr("ممحاة", "Gomme", "Eraser", "Tasfaḍt"),
                                modifier = Modifier.testTag("sketch_tool_eraser"),
                                onClick = { selectToolOrTogglePopover(SketchTool.ERASER) }
                            )

                            KeepToolNibButton(
                                tool = SketchTool.PEN,
                                selected = selectedTool == SketchTool.PEN,
                                inkColor = selectedColor,
                                accentColor = accentColor,
                                isDark = isDark,
                                label = tr("قلم", "Stylo", "Pen", "Imru"),
                                modifier = Modifier.testTag("sketch_tool_pen"),
                                onClick = { selectToolOrTogglePopover(SketchTool.PEN) }
                            )

                            KeepToolNibButton(
                                tool = SketchTool.MARKER,
                                selected = selectedTool == SketchTool.MARKER,
                                inkColor = selectedColor,
                                accentColor = accentColor,
                                isDark = isDark,
                                label = tr("ماركر", "Feutre", "Marker", "Marker"),
                                modifier = Modifier.testTag("sketch_tool_marker"),
                                onClick = { selectToolOrTogglePopover(SketchTool.MARKER) }
                            )

                            KeepToolNibButton(
                                tool = SketchTool.HIGHLIGHTER,
                                selected = selectedTool == SketchTool.HIGHLIGHTER,
                                inkColor = selectedColor,
                                accentColor = accentColor,
                                isDark = isDark,
                                label = tr("تظليل", "Surligneur", "Highlighter", "Surligneur"),
                                modifier = Modifier.testTag("sketch_tool_highlighter"),
                                onClick = { selectToolOrTogglePopover(SketchTool.HIGHLIGHTER) }
                            )

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(dockBorder)
                            )

                            // Color & Thickness Swatch Trigger
                            val previewWidth = if (selectedTool == SketchTool.ERASER) eraserWidthPx else strokeWidthPx
                            val previewColor = if (selectedTool == SketchTool.ERASER) Color(0xFFF472B6) else selectedColor
                            val ringColor = if (showToolOptions) accentColor else dockBorder
                            val colorSizeDesc = tr(
                                "اللون وحجم الخط",
                                "Couleur et épaisseur",
                                "Color & stroke size",
                                "Ini d tiddi"
                            )

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        showPaperMenu = false
                                        showToolOptions = !showToolOptions
                                    }
                                    .semantics {
                                        contentDescription = colorSizeDesc
                                    }
                                    .testTag("sketch_color_size_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF232A3B) else Color(0xFFF1F5F9))
                                        .border(
                                            width = if (showToolOptions) 2.2.dp else 1.4.dp,
                                            color = ringColor,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size((previewWidth * 0.9f + 4f).dp.coerceIn(7.dp, 22.dp))
                                            .clip(CircleShape)
                                            .background(previewColor)
                                            .border(
                                                width = if (previewColor == Color.White) 0.9.dp else 0.dp,
                                                color = if (previewColor == Color.White) Color(0x6664748B) else Color.Transparent,
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Paper Style Picker Popover (below top bar)
            AnimatedVisibility(
                visible = showPaperMenu,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                    scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(0.5f, 0f)),
                exit = fadeOut() + scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = dockSurface,
                    tonalElevation = 8.dp,
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .border(1.dp, dockBorder, RoundedCornerShape(22.dp))
                        .testTag("sketch_paper_popover")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = tr("نمط الورقة", "Type de papier", "Canvas background", "Talmest n lkaɣeḍ"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = barSubtleColor
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaperStylePreviewTile(
                                style = SketchPaperStyle.DARK_OBSIDIAN,
                                label = tr("داكن", "Sombre", "Dark", "Aberkan"),
                                selected = paperStyle == SketchPaperStyle.DARK_OBSIDIAN,
                                accentColor = accentColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f),
                                onClick = { applyPaperStyle(SketchPaperStyle.DARK_OBSIDIAN) }
                            )
                            PaperStylePreviewTile(
                                style = SketchPaperStyle.WHITE_PAPER,
                                label = tr("أبيض", "Blanc", "Light", "Amellal"),
                                selected = paperStyle == SketchPaperStyle.WHITE_PAPER,
                                accentColor = accentColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f),
                                onClick = { applyPaperStyle(SketchPaperStyle.WHITE_PAPER) }
                            )
                            PaperStylePreviewTile(
                                style = SketchPaperStyle.RULED_LINES,
                                label = tr("مسطر", "Ligné", "Ruled", "Ijerriḍen"),
                                selected = paperStyle == SketchPaperStyle.RULED_LINES,
                                accentColor = accentColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f),
                                onClick = { applyPaperStyle(SketchPaperStyle.RULED_LINES) }
                            )
                            PaperStylePreviewTile(
                                style = SketchPaperStyle.DOT_GRID,
                                label = tr("منقط", "Points", "Dots", "Tineqqiḍin"),
                                selected = paperStyle == SketchPaperStyle.DOT_GRID,
                                accentColor = accentColor,
                                isDark = isDark,
                                modifier = Modifier.weight(1f),
                                onClick = { applyPaperStyle(SketchPaperStyle.DOT_GRID) }
                            )
                        }
                    }
                }
            }

            // Floating Color & Thickness Popover (above bottom dock — Google Keep style)
            AnimatedVisibility(
                visible = showToolOptions,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                    slideInVertically(initialOffsetY = { it / 4 }) +
                    scaleIn(initialScale = 0.94f, transformOrigin = TransformOrigin(0.5f, 1f)),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 4 }) + scaleOut(targetScale = 0.94f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = dockSurface,
                    tonalElevation = 10.dp,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .border(1.dp, dockBorder, RoundedCornerShape(24.dp))
                        .testTag("sketch_tool_options_popover")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Keep-style Preset Size Dots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KEEP_STROKE_PRESETS.forEach { preset ->
                                val activeSize = if (selectedTool == SketchTool.ERASER) eraserWidthPx else strokeWidthPx
                                val isPresetSelected = abs(activeSize - preset) < 1.5f
                                val dotColor = if (selectedTool == SketchTool.ERASER) {
                                    if (isDark) Color(0xFFF472B6) else Color(0xFFEC4899)
                                } else {
                                    selectedColor
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isPresetSelected) accentColor.copy(alpha = 0.16f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (isPresetSelected) 1.5.dp else 0.dp,
                                            color = if (isPresetSelected) accentColor else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            if (selectedTool == SketchTool.ERASER) {
                                                eraserWidthPx = preset
                                            } else {
                                                strokeWidthPx = preset
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size((preset * 0.9f + 3f).dp.coerceIn(6.dp, 24.dp))
                                            .clip(CircleShape)
                                            .background(dotColor)
                                            .border(
                                                width = if (dotColor == Color.White) 1.dp else 0.dp,
                                                color = if (dotColor == Color.White) Color(0x7764748B) else Color.Transparent,
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }
                        }

                        if (selectedTool != SketchTool.ERASER) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(dockBorder)
                            )

                            // Curated 12-Color Ink Grid
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                maxItemsInEachRow = 6,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KEEP_INK_COLORS.forEach { ink ->
                                    val isColorSel = selectedColor == ink
                                    val checkTint = if (ink.luminance() > 0.56f) Color(0xFF0F172A) else Color.White
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedColor = ink
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(ink)
                                                .border(
                                                    width = if (isColorSel) 2.2.dp else 1.dp,
                                                    color = if (isColorSel) accentColor else Color.Gray.copy(alpha = 0.45f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isColorSel) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = checkTint,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeepToolNibButton(
    tool: SketchTool,
    selected: Boolean,
    inkColor: Color,
    accentColor: Color,
    isDark: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val liftOffset by animateDpAsState(
        targetValue = if (selected) (-6).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "tool_lift"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tool_scale"
    )

    val bodyColor = if (isDark) Color(0xFF2D3548) else Color(0xFFE2E8F0)
    val bodyShade = if (isDark) Color(0xFF1F2534) else Color(0xFFCBD5E1)
    val nibInk = if (tool == SketchTool.ERASER) Color(0xFFF472B6) else inkColor

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(width = 50.dp, height = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 32.dp, height = 38.dp)
                .offset(y = liftOffset)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val w = size.width
            val h = size.height
            when (tool) {
                SketchTool.ERASER -> {
                    // Beveled 2-tone Keep eraser
                    val topH = h * 0.42f
                    drawRoundRect(
                        color = nibInk,
                        topLeft = Offset(w * 0.16f, h * 0.10f),
                        size = Size(w * 0.68f, topH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.14f, h * 0.44f),
                        size = Size(w * 0.72f, h * 0.52f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    drawLine(
                        color = bodyShade,
                        start = Offset(w * 0.14f, h * 0.46f),
                        end = Offset(w * 0.86f, h * 0.46f),
                        strokeWidth = 2f
                    )
                }

                SketchTool.PEN -> {
                    // Fine-tip stylus/pen silhouette
                    val tipPath = Path().apply {
                        moveTo(w * 0.50f, h * 0.06f)
                        lineTo(w * 0.68f, h * 0.36f)
                        lineTo(w * 0.32f, h * 0.36f)
                        close()
                    }
                    drawPath(tipPath, color = nibInk)
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.28f, h * 0.36f),
                        size = Size(w * 0.44f, h * 0.60f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRect(
                        color = nibInk,
                        topLeft = Offset(w * 0.28f, h * 0.52f),
                        size = Size(w * 0.44f, h * 0.10f)
                    )
                }

                SketchTool.MARKER -> {
                    // Bold felt-tip marker silhouette
                    drawRoundRect(
                        color = nibInk,
                        topLeft = Offset(w * 0.34f, h * 0.08f),
                        size = Size(w * 0.32f, h * 0.24f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    val collar = Path().apply {
                        moveTo(w * 0.32f, h * 0.30f)
                        lineTo(w * 0.68f, h * 0.30f)
                        lineTo(w * 0.78f, h * 0.44f)
                        lineTo(w * 0.22f, h * 0.44f)
                        close()
                    }
                    drawPath(collar, color = bodyShade)
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.22f, h * 0.43f),
                        size = Size(w * 0.56f, h * 0.53f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRect(
                        color = nibInk,
                        topLeft = Offset(w * 0.22f, h * 0.58f),
                        size = Size(w * 0.56f, h * 0.13f)
                    )
                }

                SketchTool.HIGHLIGHTER -> {
                    // Chisel-tip angled highlighter silhouette
                    val chisel = Path().apply {
                        moveTo(w * 0.34f, h * 0.14f)
                        lineTo(w * 0.66f, h * 0.06f)
                        lineTo(w * 0.66f, h * 0.30f)
                        lineTo(w * 0.34f, h * 0.30f)
                        close()
                    }
                    drawPath(chisel, color = nibInk.copy(alpha = 0.85f))
                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(w * 0.20f, h * 0.32f),
                        size = Size(w * 0.60f, h * 0.64f),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                    drawRect(
                        color = nibInk.copy(alpha = 0.72f),
                        topLeft = Offset(w * 0.20f, h * 0.48f),
                        size = Size(w * 0.60f, h * 0.18f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PaperStylePreviewTile(
    style: SketchPaperStyle,
    label: String,
    selected: Boolean,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tileBg = if (style == SketchPaperStyle.DARK_OBSIDIAN) Color(0xFF0F1420) else Color(0xFFFCFDFE)
    val tileGuide = if (style == SketchPaperStyle.DARK_OBSIDIAN) Color(0x3394A3B8) else Color(0x4464748B)
    val labelColor = if (selected) accentColor else if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tileBg)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accentColor else Color.Gray.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (style) {
                    SketchPaperStyle.RULED_LINES -> {
                        val step = size.height / 4f
                        for (i in 1..3) {
                            drawLine(
                                color = tileGuide,
                                start = Offset(6f, step * i),
                                end = Offset(size.width - 6f, step * i),
                                strokeWidth = 1.5f
                            )
                        }
                    }
                    SketchPaperStyle.DOT_GRID -> {
                        val cols = 4
                        val rows = 3
                        for (r in 1..rows) {
                            for (c in 1..cols) {
                                drawCircle(
                                    color = tileGuide,
                                    radius = 2.1f,
                                    center = Offset(
                                        x = size.width * c / (cols + 1),
                                        y = size.height * r / (rows + 1)
                                    )
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSketchPaperGuides(
    paperStyle: SketchPaperStyle,
    guideColor: Color,
    width: Float,
    height: Float
) {
    when (paperStyle) {
        SketchPaperStyle.RULED_LINES -> {
            val step = 56f
            var y = step
            while (y < height) {
                drawLine(guideColor, Offset(0f, y), Offset(width, y), strokeWidth = 1.4f)
                y += step
            }
        }
        SketchPaperStyle.DOT_GRID -> {
            val step = 44f
            var y = step
            while (y < height) {
                var x = step
                while (x < width) {
                    drawCircle(guideColor, radius = 2.4f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        else -> Unit
    }
}

private suspend fun exportSketchToInternalPng(
    context: android.content.Context,
    strokes: List<SketchStroke>,
    canvasW: Int,
    canvasH: Int,
    paperStyle: SketchPaperStyle,
    paperBg: Color
): Pair<String, Long>? = withContext(Dispatchers.IO) {
    runCatching {
        val outW = 1400
        val ratio = canvasH.toFloat() / canvasW.toFloat()
        val outH = (outW * ratio).toInt().coerceIn(700, 2400)
        val sx = outW.toFloat() / canvasW.toFloat()
        val sy = outH.toFloat() / canvasH.toFloat()

        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val outCanvas = AndroidCanvas(outBitmap)
        outCanvas.drawColor(paperBg.toArgb())

        val guidePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = if (paperStyle == SketchPaperStyle.DARK_OBSIDIAN) {
                android.graphics.Color.argb(40, 148, 163, 184)
            } else {
                android.graphics.Color.argb(42, 100, 116, 139)
            }
            strokeWidth = 1.5f * sx
        }
        when (paperStyle) {
            SketchPaperStyle.RULED_LINES -> {
                val step = 56f * sy
                var y = step
                while (y < outH) {
                    outCanvas.drawLine(0f, y, outW.toFloat(), y, guidePaint)
                    y += step
                }
            }
            SketchPaperStyle.DOT_GRID -> {
                val stepX = 44f * sx
                val stepY = 44f * sy
                var y = stepY
                while (y < outH) {
                    var x = stepX
                    while (x < outW) {
                        outCanvas.drawCircle(x, y, 2.4f * sx, guidePaint)
                        x += stepX
                    }
                    y += stepY
                }
            }
            else -> Unit
        }

        // Separate transparent ink layer so PorterDuff.Mode.CLEAR erases only ink, keeping guides intact
        val inkBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val inkCanvas = AndroidCanvas(inkBitmap)
        val clearXfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeJoin = AndroidPaint.Join.ROUND
        }

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            paint.xfermode = if (stroke.isEraser) clearXfermode else null
            paint.color = if (stroke.isEraser) {
                android.graphics.Color.BLACK
            } else {
                stroke.color.copy(alpha = stroke.alpha).toArgb()
            }
            paint.strokeCap = if (stroke.isSquareCap) AndroidPaint.Cap.SQUARE else AndroidPaint.Cap.ROUND
            paint.strokeWidth = stroke.strokeWidth * sx

            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                paint.style = AndroidPaint.Style.FILL
                inkCanvas.drawCircle(pt.x * sx, pt.y * sy, (stroke.strokeWidth * sx) / 2f, paint)
                paint.style = AndroidPaint.Style.STROKE
            } else {
                val path = AndroidPath().apply {
                    moveTo(stroke.points.first().x * sx, stroke.points.first().y * sy)
                    for (i in 1 until stroke.points.size) {
                        val prev = stroke.points[i - 1]
                        val curr = stroke.points[i]
                        val mx = ((prev.x + curr.x) / 2f) * sx
                        val my = ((prev.y + curr.y) / 2f) * sy
                        quadTo(prev.x * sx, prev.y * sy, mx, my)
                    }
                    val last = stroke.points.last()
                    lineTo(last.x * sx, last.y * sy)
                }
                inkCanvas.drawPath(path, paint)
            }
        }

        outCanvas.drawBitmap(inkBitmap, 0f, 0f, null)
        inkBitmap.recycle()

        val dir = NoteImageStorageManager.imagesDir(context)
        val outFile = File(dir, "sketch_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
        FileOutputStream(outFile).use { fos ->
            outBitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        outBitmap.recycle()

        if (outFile.exists() && outFile.length() > 0L) {
            outFile.absolutePath to outFile.length()
        } else null
    }.getOrNull()
}
