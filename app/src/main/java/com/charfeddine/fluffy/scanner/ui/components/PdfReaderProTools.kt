package com.charfeddine.fluffy.scanner.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.charfeddine.fluffy.scanner.ui.theme.ScannerGlassPalette
import com.charfeddine.fluffy.scanner.ui.theme.iosLiquidGlass

// ---------------------------------------------------------------------------
// 1. Markup Ink Models & Pure Helpers
// ---------------------------------------------------------------------------

enum class PdfMarkupTool {
    PEN,
    HIGHLIGHTER
}

data class PdfInkStroke(
    val pointsNormalized: List<Offset>,
    val colorArgb: Long,
    val isHighlighter: Boolean,
    val strokeWidthFraction: Float = if (isHighlighter) 0.028f else 0.006f
)

data class PdfSearchHit(
    val pageIndex: Int,
    val snippet: String
)

fun undoLastStrokeForPage(
    strokesByPage: MutableMap<Int, List<PdfInkStroke>>,
    pageIndex: Int
): Boolean {
    val existing = strokesByPage[pageIndex] ?: return false
    if (existing.isEmpty()) return false
    strokesByPage[pageIndex] = existing.dropLast(1)
    return true
}

fun clearStrokesForPage(
    strokesByPage: MutableMap<Int, List<PdfInkStroke>>,
    pageIndex: Int
) {
    strokesByPage.remove(pageIndex)
}

fun findMatchesInCachedPdfText(
    cachedPageText: Map<Int, String>,
    query: String
): List<PdfSearchHit> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    return cachedPageText.keys.sorted().mapNotNull { pageIdx ->
        val raw = cachedPageText[pageIdx].orEmpty()
        val hitIdx = raw.indexOf(q, ignoreCase = true)
        if (hitIdx < 0) null
        else {
            val start = (hitIdx - 22).coerceAtLeast(0)
            val end = (hitIdx + q.length + 34).coerceAtMost(raw.length)
            val snippet = raw.substring(start, end).replace('\n', ' ').trim()
            PdfSearchHit(pageIdx, snippet)
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Thumbnail Scrubber Strip
// ---------------------------------------------------------------------------

@Composable
fun PdfThumbnailScrubberBar(
    pdfKey: String,
    pageCount: Int,
    currentPage: Int,
    bookmarkedPages: Set<Int>,
    renderThumbnail: suspend (Int) -> Bitmap?,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pageCount <= 1) return
    val rowState = rememberLazyListState()
    val indices = remember(pageCount) { (0 until pageCount).toList() }

    LaunchedEffect(currentPage, pageCount) {
        if (currentPage in 0 until pageCount) {
            rowState.animateScrollToItem(currentPage)
        }
    }

    LazyRow(
        state = rowState,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .iosLiquidGlass(
                shape = RoundedCornerShape(18.dp),
                glowAccent = false,
                fillAlpha = 0.86f
            )
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("pdf_thumbnail_scrubber"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(indices, key = { "${pdfKey}_thumb_$it" }) { idx ->
            val isSelected = idx == currentPage
            val isSaved = idx in bookmarkedPages
            val thumb by produceState<Bitmap?>(initialValue = null, key1 = pdfKey, key2 = idx) {
                value = renderThumbnail(idx)
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(0.74f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White.copy(alpha = 0.90f))
                    .border(
                        width = if (isSelected) 2.dp else 0.8.dp,
                        color = when {
                            isSelected -> ScannerGlassPalette.CyanGlow
                            isSaved -> ScannerGlassPalette.AmberGlow
                            else -> ScannerGlassPalette.SubtleStroke
                        },
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { onSelectPage(idx) }
                    .testTag("pdf_thumb_item_$idx"),
                contentAlignment = Alignment.BottomCenter
            ) {
                val safeThumb = thumb
                if (safeThumb != null && !safeThumb.isRecycled) {
                    Image(
                        bitmap = safeThumb.asImageBitmap(),
                        contentDescription = "Page ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelected) ScannerGlassPalette.CyanGlow.copy(alpha = 0.88f)
                            else Color.Black.copy(alpha = 0.56f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${idx + 1}",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. In-PDF OCR Search Bar
// ---------------------------------------------------------------------------

@Composable
fun PdfTextSearchBar(
    query: String,
    isIndexing: Boolean,
    scannedCount: Int,
    totalPages: Int,
    hits: List<PdfSearchHit>,
    activeHitIndex: Int,
    isArabic: Boolean,
    onQueryChange: (String) -> Unit,
    onRunSearch: () -> Unit,
    onPrevHit: () -> Unit,
    onNextHit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .iosLiquidGlass(
                shape = RoundedCornerShape(20.dp),
                glowAccent = true,
                fillAlpha = 0.94f
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("pdf_search_bar"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = ScannerGlassPalette.CyanGlow,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_search_input"),
                    textStyle = TextStyle(
                        fontSize = 13.sp,
                        color = ScannerGlassPalette.TextPrimary
                    ),
                    cursorBrush = SolidColor(ScannerGlassPalette.CyanGlow),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = if (isArabic) "ابحث في صفحات PDF..." else "Search PDF text (OCR)...",
                                fontSize = 12.5.sp,
                                color = ScannerGlassPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                )
            }

            if (isIndexing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CircularProgressIndicator(
                        color = ScannerGlassPalette.CyanGlow,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$scannedCount/$totalPages",
                        fontSize = 11.sp,
                        color = ScannerGlassPalette.CyanGlow,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 32.dp)
                        .clip(CircleShape)
                        .background(ScannerGlassPalette.CyanGlow.copy(alpha = 0.20f))
                        .clickable { onRunSearch() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("pdf_search_trigger_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) "بحث" else "Go",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScannerGlassPalette.CyanGlow
                    )
                }
            }

            val counter = if (hits.isEmpty()) "0" else "${activeHitIndex + 1}/${hits.size}"
            Text(
                text = counter,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (hits.isNotEmpty()) ScannerGlassPalette.EmeraldGlow else ScannerGlassPalette.TextSecondary
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hits.isNotEmpty(), onClick = onPrevHit)
                    .testTag("pdf_search_prev"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = if (isArabic) "السابق" else "Previous",
                    tint = if (hits.isNotEmpty()) ScannerGlassPalette.TextPrimary else ScannerGlassPalette.TextSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hits.isNotEmpty(), onClick = onNextHit)
                    .testTag("pdf_search_next"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isArabic) "التالي" else "Next",
                    tint = if (hits.isNotEmpty()) ScannerGlassPalette.TextPrimary else ScannerGlassPalette.TextSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .testTag("pdf_search_close"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = if (isArabic) "إغلاق" else "Close",
                    tint = ScannerGlassPalette.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        val currentHit = hits.getOrNull(activeHitIndex)
        if (currentHit != null) {
            Text(
                text = if (isArabic) {
                    "ص ${currentHit.pageIndex + 1}: ...${currentHit.snippet}..."
                } else {
                    "P${currentHit.pageIndex + 1}: ...${currentHit.snippet}..."
                },
                fontSize = 11.sp,
                color = ScannerGlassPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Per-Page Ink & Highlighter Markup Toolbar + Overlay Canvas
// ---------------------------------------------------------------------------

private val markupSwatchColors = listOf(
    0xFF38BDF8L, // Cyan
    0xFFFACC15L, // Yellow
    0xFFF43F5EL, // Rose
    0xFF10B981L  // Emerald
)

@Composable
fun PdfMarkupToolbar(
    activeTool: PdfMarkupTool,
    activeColorArgb: Long,
    canUndo: Boolean,
    isArabic: Boolean,
    onSelectTool: (PdfMarkupTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onUndo: () -> Unit,
    onClearPage: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .iosLiquidGlass(
                shape = CircleShape,
                glowAccent = true,
                fillAlpha = 0.94f
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .horizontalScroll(rememberScrollState())
            .testTag("pdf_markup_toolbar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MarkupToolPill(
            icon = Icons.Default.Draw,
            label = if (isArabic) "قلم" else "Pen",
            selected = activeTool == PdfMarkupTool.PEN,
            onClick = { onSelectTool(PdfMarkupTool.PEN) },
            testTag = "pdf_markup_tool_pen"
        )
        MarkupToolPill(
            icon = Icons.Default.BorderColor,
            label = if (isArabic) "تظليل" else "Highlight",
            selected = activeTool == PdfMarkupTool.HIGHLIGHTER,
            onClick = { onSelectTool(PdfMarkupTool.HIGHLIGHTER) },
            testTag = "pdf_markup_tool_highlighter"
        )

        Spacer(modifier = Modifier.width(2.dp))

        markupSwatchColors.forEachIndexed { idx, argb ->
            val selected = activeColorArgb == argb
            Box(
                modifier = Modifier
                    .size(if (selected) 26.dp else 22.dp)
                    .clip(CircleShape)
                    .background(Color(argb.toInt()))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.4f),
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(argb) }
                    .testTag("pdf_markup_swatch_$idx")
            )
        }

        Spacer(modifier = Modifier.width(2.dp))

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (canUndo) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                .clickable(enabled = canUndo, onClick = onUndo)
                .testTag("pdf_markup_undo"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Undo,
                contentDescription = if (isArabic) "تراجع" else "Undo",
                tint = if (canUndo) ScannerGlassPalette.TextPrimary else ScannerGlassPalette.TextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFFF43F5E).copy(alpha = 0.16f))
                .clickable(enabled = canUndo, onClick = onClearPage)
                .testTag("pdf_markup_clear"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DeleteSweep,
                contentDescription = if (isArabic) "مسح الصفحة" else "Clear Page",
                tint = if (canUndo) Color(0xFFF43F5E) else ScannerGlassPalette.TextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 34.dp)
                .clip(CircleShape)
                .background(ScannerGlassPalette.EmeraldGlow)
                .clickable(onClick = onDone)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("pdf_markup_done"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color(0xFF042F2E),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isArabic) "تم" else "Done",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF042F2E)
                )
            }
        }
    }
}

@Composable
private fun MarkupToolPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(CircleShape)
            .background(
                if (selected) ScannerGlassPalette.CyanGlow.copy(alpha = 0.25f)
                else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = 1.dp,
                color = if (selected) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.SubtleStroke,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.TextPrimary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.TextPrimary
        )
    }
}

@Composable
fun PdfMarkupOverlayCanvas(
    pageIndex: Int,
    strokes: List<PdfInkStroke>,
    isMarkupActive: Boolean,
    activeTool: PdfMarkupTool,
    activeColorArgb: Long,
    onCommitStroke: (PdfInkStroke) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePoints = remember(pageIndex, isMarkupActive) { mutableStateListOf<Offset>() }

    Canvas(
        modifier = modifier
            .then(
                if (isMarkupActive) {
                    Modifier.pointerInput(pageIndex, activeTool, activeColorArgb) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints.clear()
                                if (size.width > 0 && size.height > 0) {
                                    activePoints.add(
                                        Offset(
                                            (start.x / size.width.toFloat()).coerceIn(0f, 1f),
                                            (start.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        )
                                    )
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (size.width > 0 && size.height > 0) {
                                    activePoints.add(
                                        Offset(
                                            (change.position.x / size.width.toFloat()).coerceIn(0f, 1f),
                                            (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        )
                                    )
                                }
                            },
                            onDragEnd = {
                                if (activePoints.size >= 2) {
                                    onCommitStroke(
                                        PdfInkStroke(
                                            pointsNormalized = activePoints.toList(),
                                            colorArgb = activeColorArgb,
                                            isHighlighter = activeTool == PdfMarkupTool.HIGHLIGHTER
                                        )
                                    )
                                }
                                activePoints.clear()
                            },
                            onDragCancel = {
                                activePoints.clear()
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .testTag("pdf_markup_canvas_$pageIndex")
    ) {
        fun drawStroke(pts: List<Offset>, colorArgb: Long, isHighlighter: Boolean, widthFrac: Float) {
            if (pts.size < 2) return
            val path = Path().apply {
                moveTo(pts.first().x * size.width, pts.first().y * size.height)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x * size.width, pts[i].y * size.height)
                }
            }
            val baseColor = Color(colorArgb.toInt())
            drawPath(
                path = path,
                color = if (isHighlighter) baseColor.copy(alpha = 0.36f) else baseColor,
                style = Stroke(
                    width = (size.width * widthFrac).coerceAtLeast(if (isHighlighter) 14f else 4f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        strokes.forEach { stroke ->
            drawStroke(
                pts = stroke.pointsNormalized,
                colorArgb = stroke.colorArgb,
                isHighlighter = stroke.isHighlighter,
                widthFrac = stroke.strokeWidthFraction
            )
        }
        if (activePoints.size >= 2) {
            drawStroke(
                pts = activePoints,
                colorArgb = activeColorArgb,
                isHighlighter = activeTool == PdfMarkupTool.HIGHLIGHTER,
                widthFrac = if (activeTool == PdfMarkupTool.HIGHLIGHTER) 0.028f else 0.006f
            )
        }
    }
}
