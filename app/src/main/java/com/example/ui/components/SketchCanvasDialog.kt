package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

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
    val isEraser: Boolean
)

private val SKETCH_INK_COLORS = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF0F172A),
    Color(0xFF38BDF8),
    Color(0xFFA855F7),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEF4444),
    Color(0xFFEC4899)
)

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
        mutableStateOf(if (isDark) Color.White else Color(0xFF0F172A))
    }
    var strokeWidthPx by remember { mutableFloatStateOf(7f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isSaving by remember { mutableStateOf(false) }

    val strokes = remember { mutableStateListOf<SketchStroke>() }
    val redoStack = remember { mutableStateListOf<SketchStroke>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }

    val paperBg = when (paperStyle) {
        SketchPaperStyle.DARK_OBSIDIAN -> Color(0xFF090D18)
        SketchPaperStyle.WHITE_PAPER,
        SketchPaperStyle.RULED_LINES,
        SketchPaperStyle.DOT_GRID -> Color(0xFFFAFBFD)
    }
    val guideColor = if (paperStyle == SketchPaperStyle.DARK_OBSIDIAN) {
        Color(0x2294A3B8)
    } else {
        Color(0x2264748B)
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isDark) Color(0xF5050812) else Color(0xF5E2E8F0))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 18.dp)
                .testTag("sketch_canvas_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top action bar (2 compact rows so title, history icons, and Insert CTA never collide or wrap)
                val headerTextColor = if (isDark) Color.White else Color(0xFF0F172A)
                val insertEnabled = strokes.isNotEmpty() && !isSaving
                val insertBgColor = if (insertEnabled) accentColor else accentColor.copy(alpha = 0.34f)
                val insertFgColor = if (insertEnabled && accentColor.luminance() > 0.56f) {
                    Color(0xFF0F172A)
                } else {
                    Color.White.copy(alpha = if (insertEnabled) 1f else 0.72f)
                }

                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(20.dp),
                    borderWidth = 1.dp,
                    isOverlaySurface = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Row 1: Close + Title + Insert Pill CTA
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                enabled = !isSaving,
                                modifier = Modifier.testTag("sketch_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                                    tint = headerTextColor
                                )
                            }

                            Text(
                                text = tr("لوحة الرسم الحر", "Dessin libre", "Freehand Sketch", "Asuneɣ ilelli"),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = headerTextColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(CircleShape)
                                    .background(insertBgColor)
                                    .clickable(enabled = insertEnabled) {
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
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = insertFgColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = tr("إدراج", "Insérer", "Insert", "Sekcem"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = insertFgColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        // Row 2: Undo / Redo / Clear + Stroke count status pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (strokes.isNotEmpty()) {
                                            redoStack.add(strokes.removeAt(strokes.lastIndex))
                                        }
                                    },
                                    enabled = strokes.isNotEmpty() && !isSaving,
                                    modifier = Modifier.testTag("sketch_undo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = tr("تراجع", "Annuler", "Undo", "Uɣal"),
                                        tint = if (strokes.isNotEmpty()) headerTextColor else Color.Gray.copy(alpha = 0.4f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (redoStack.isNotEmpty()) {
                                            strokes.add(redoStack.removeAt(redoStack.lastIndex))
                                        }
                                    },
                                    enabled = redoStack.isNotEmpty() && !isSaving,
                                    modifier = Modifier.testTag("sketch_redo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = tr("إعادة", "Rétablir", "Redo", "Err-d"),
                                        tint = if (redoStack.isNotEmpty()) headerTextColor else Color.Gray.copy(alpha = 0.4f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        strokes.clear()
                                        redoStack.clear()
                                        currentPoints.clear()
                                    },
                                    enabled = strokes.isNotEmpty() && !isSaving,
                                    modifier = Modifier.testTag("sketch_clear_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = tr("مسح الكل", "Tout effacer", "Clear all", "Sfeḍ akk"),
                                        tint = if (strokes.isNotEmpty()) Color(0xFFF43F5E) else Color.Gray.copy(alpha = 0.4f)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0x1EFFFFFF) else Color(0x10000000))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (strokes.isEmpty()) {
                                        tr("ارسم بحرية", "Zone prête", "Ready to draw", "Yewjed")
                                    } else {
                                        "${strokes.size} " + tr("خط", "traits", "strokes", "ijerriḍen")
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Drawing Canvas Surface (compactly framed to avoid crowding top/bottom panels)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.86f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(paperBg)
                            .border(1.2.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                            .onSizeChanged { canvasSize = it }
                        .pointerInput(selectedTool, selectedColor, strokeWidthPx, paperBg) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentPoints.clear()
                                    currentPoints.add(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentPoints.add(change.position)
                                },
                                onDragEnd = {
                                    if (currentPoints.isNotEmpty()) {
                                        val toolWidth = when (selectedTool) {
                                            SketchTool.PEN -> strokeWidthPx
                                            SketchTool.MARKER -> strokeWidthPx * 2.0f
                                            SketchTool.HIGHLIGHTER -> strokeWidthPx * 3.4f
                                            SketchTool.ERASER -> strokeWidthPx * 3.0f
                                        }
                                        val toolAlpha = when (selectedTool) {
                                            SketchTool.HIGHLIGHTER -> 0.36f
                                            else -> 1.0f
                                        }
                                        strokes.add(
                                            SketchStroke(
                                                points = currentPoints.toList(),
                                                color = if (selectedTool == SketchTool.ERASER) paperBg else selectedColor,
                                                strokeWidth = toolWidth,
                                                alpha = toolAlpha,
                                                isEraser = selectedTool == SketchTool.ERASER
                                            )
                                        )
                                        redoStack.clear()
                                        currentPoints.clear()
                                    }
                                },
                                onDragCancel = { currentPoints.clear() }
                            )
                        }
                        .testTag("sketch_drawing_surface")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        when (paperStyle) {
                            SketchPaperStyle.RULED_LINES -> {
                                val step = 52f
                                var y = step
                                while (y < size.height) {
                                    drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.4f)
                                    y += step
                                }
                            }
                            SketchPaperStyle.DOT_GRID -> {
                                val step = 42f
                                var y = step
                                while (y < size.height) {
                                    var x = step
                                    while (x < size.width) {
                                        drawCircle(guideColor, radius = 2.6f, center = Offset(x, y))
                                        x += step
                                    }
                                    y += step
                                }
                            }
                            else -> Unit
                        }

                        fun drawSingleStroke(stroke: SketchStroke) {
                            if (stroke.points.isEmpty()) return
                            val drawColor = if (stroke.isEraser) paperBg else stroke.color.copy(alpha = stroke.alpha)
                            if (stroke.points.size == 1) {
                                drawCircle(
                                    color = drawColor,
                                    radius = stroke.strokeWidth / 2f,
                                    center = stroke.points.first()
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
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }

                        strokes.forEach { drawSingleStroke(it) }

                        if (currentPoints.isNotEmpty()) {
                            val liveWidth = when (selectedTool) {
                                SketchTool.PEN -> strokeWidthPx
                                SketchTool.MARKER -> strokeWidthPx * 2.0f
                                SketchTool.HIGHLIGHTER -> strokeWidthPx * 3.4f
                                SketchTool.ERASER -> strokeWidthPx * 3.0f
                            }
                            val liveAlpha = if (selectedTool == SketchTool.HIGHLIGHTER) 0.36f else 1f
                            drawSingleStroke(
                                SketchStroke(
                                    points = currentPoints,
                                    color = if (selectedTool == SketchTool.ERASER) paperBg else selectedColor,
                                    strokeWidth = liveWidth,
                                    alpha = liveAlpha,
                                    isEraser = selectedTool == SketchTool.ERASER
                                )
                            )
                        }
                    }
                }
                }

                // Bottom Tools, Paper, Colors & Stroke Width Deck
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(22.dp),
                    borderWidth = 1.dp,
                    isOverlaySurface = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Row 1: Drawing Tools
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SketchToolChip(
                                label = tr("قلم", "Stylo", "Pen", "Imru"),
                                icon = Icons.Default.Draw,
                                selected = selectedTool == SketchTool.PEN,
                                accentColor = accentColor,
                                isDark = isDark,
                                onClick = { selectedTool = SketchTool.PEN }
                            )
                            SketchToolChip(
                                label = tr("ماركر", "Feutre", "Marker", "Marker"),
                                icon = Icons.Default.Brush,
                                selected = selectedTool == SketchTool.MARKER,
                                accentColor = accentColor,
                                isDark = isDark,
                                onClick = { selectedTool = SketchTool.MARKER }
                            )
                            SketchToolChip(
                                label = tr("تظليل", "Surligneur", "Highlight", "Surligneur"),
                                icon = Icons.Default.FormatPaint,
                                selected = selectedTool == SketchTool.HIGHLIGHTER,
                                accentColor = accentColor,
                                isDark = isDark,
                                onClick = { selectedTool = SketchTool.HIGHLIGHTER }
                            )
                            SketchToolChip(
                                label = tr("ممحاة", "Gomme", "Eraser", "Tasfaḍt"),
                                icon = Icons.Rounded.AutoFixHigh,
                                selected = selectedTool == SketchTool.ERASER,
                                accentColor = Color(0xFFF43F5E),
                                isDark = isDark,
                                onClick = { selectedTool = SketchTool.ERASER }
                            )
                        }

                        // Row 2: Paper Styles
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SketchPaperChip(
                                label = tr("داكن", "Sombre", "Dark", "Aberkan"),
                                selected = paperStyle == SketchPaperStyle.DARK_OBSIDIAN,
                                accentColor = accentColor,
                                isDark = isDark
                            ) {
                                paperStyle = SketchPaperStyle.DARK_OBSIDIAN
                                if (selectedColor == Color(0xFF0F172A)) selectedColor = Color.White
                            }
                            SketchPaperChip(
                                label = tr("أبيض", "Blanc", "White", "Amellal"),
                                selected = paperStyle == SketchPaperStyle.WHITE_PAPER,
                                accentColor = accentColor,
                                isDark = isDark
                            ) {
                                paperStyle = SketchPaperStyle.WHITE_PAPER
                                if (selectedColor == Color.White) selectedColor = Color(0xFF0F172A)
                            }
                            SketchPaperChip(
                                label = tr("مسطر", "Ligné", "Ruled", "Ijerriḍen"),
                                selected = paperStyle == SketchPaperStyle.RULED_LINES,
                                accentColor = accentColor,
                                isDark = isDark
                            ) {
                                paperStyle = SketchPaperStyle.RULED_LINES
                                if (selectedColor == Color.White) selectedColor = Color(0xFF0F172A)
                            }
                            SketchPaperChip(
                                label = tr("منقط", "Points", "Dots", "Tineqqiḍin"),
                                selected = paperStyle == SketchPaperStyle.DOT_GRID,
                                accentColor = accentColor,
                                isDark = isDark
                            ) {
                                paperStyle = SketchPaperStyle.DOT_GRID
                                if (selectedColor == Color.White) selectedColor = Color(0xFF0F172A)
                            }
                        }

                        // Row 3: Full-width Ink Color Palette
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SKETCH_INK_COLORS.forEach { ink ->
                                val isSel = selectedColor == ink && selectedTool != SketchTool.ERASER
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(ink)
                                        .border(
                                            width = if (isSel) 2.5.dp else 1.dp,
                                            color = if (isSel) accentColor else Color.Gray.copy(alpha = 0.55f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            selectedColor = ink
                                            if (selectedTool == SketchTool.ERASER) selectedTool = SketchTool.PEN
                                        }
                                )
                            }
                        }

                        // Row 4: Full-width Stroke Width Slider with live size dot preview
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0x1FFFFFFF) else Color(0x10000000)),
                                contentAlignment = Alignment.Center
                            ) {
                                val dotColor = if (selectedTool == SketchTool.ERASER) Color(0xFFF43F5E) else selectedColor
                                Box(
                                    modifier = Modifier
                                        .size(strokeWidthPx.dp.coerceIn(4.dp, 18.dp))
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .border(
                                            width = 0.8.dp,
                                            color = if (dotColor == Color.White) Color.Gray else Color.Transparent,
                                            shape = CircleShape
                                        )
                                )
                            }

                            Slider(
                                value = strokeWidthPx,
                                onValueChange = { strokeWidthPx = it },
                                valueRange = 3f..18f,
                                colors = SliderDefaults.colors(
                                    thumbColor = accentColor,
                                    activeTrackColor = accentColor,
                                    inactiveTrackColor = if (isDark) Color(0x33FFFFFF) else Color(0x22000000)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                            )

                            Text(
                                text = "${strokeWidthPx.toInt()}px",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SketchToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(
                if (selected) accentColor.copy(alpha = 0.24f)
                else if (isDark) Color(0x22FFFFFF) else Color(0x14000000)
            )
            .border(
                width = 1.dp,
                color = if (selected) accentColor else Color.Transparent,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) accentColor else if (isDark) Color.White else Color(0xFF0F172A),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) accentColor else if (isDark) Color.White else Color(0xFF0F172A),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SketchPaperChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) accentColor else (if (isDark) Color(0x33FFFFFF) else Color(0x22000000)),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accentColor else if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
            maxLines = 1,
            softWrap = false
        )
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
        val outH = (outW * ratio).toInt().coerceIn(700, 2200)
        val sx = outW.toFloat() / canvasW.toFloat()
        val sy = outH.toFloat() / canvasH.toFloat()

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(paperBg.toArgb())

        val guidePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = if (paperStyle == SketchPaperStyle.DARK_OBSIDIAN) {
                android.graphics.Color.argb(38, 148, 163, 184)
            } else {
                android.graphics.Color.argb(40, 100, 116, 139)
            }
            strokeWidth = 1.5f * sx
        }
        when (paperStyle) {
            SketchPaperStyle.RULED_LINES -> {
                val step = 52f * sy
                var y = step
                while (y < outH) {
                    canvas.drawLine(0f, y, outW.toFloat(), y, guidePaint)
                    y += step
                }
            }
            SketchPaperStyle.DOT_GRID -> {
                val stepX = 42f * sx
                val stepY = 42f * sy
                var y = stepY
                while (y < outH) {
                    var x = stepX
                    while (x < outW) {
                        canvas.drawCircle(x, y, 2.5f * sx, guidePaint)
                        x += stepX
                    }
                    y += stepY
                }
            }
            else -> Unit
        }

        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val colorInt = (if (stroke.isEraser) paperBg else stroke.color.copy(alpha = stroke.alpha)).toArgb()
            paint.color = colorInt
            paint.strokeWidth = stroke.strokeWidth * sx
            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                paint.style = AndroidPaint.Style.FILL
                canvas.drawCircle(pt.x * sx, pt.y * sy, (stroke.strokeWidth * sx) / 2f, paint)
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
                canvas.drawPath(path, paint)
            }
        }

        val dir = NoteImageStorageManager.imagesDir(context)
        val outFile = File(dir, "sketch_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()

        if (outFile.exists() && outFile.length() > 0L) {
            outFile.absolutePath to outFile.length()
        } else null
    }.getOrNull()
}
