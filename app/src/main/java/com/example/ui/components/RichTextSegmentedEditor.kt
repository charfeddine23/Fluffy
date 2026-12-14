package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EditorPageSegment
import com.example.data.model.MarkdownTableData
import com.example.data.model.RichFormatAction
import com.example.data.model.RichTextCodec
import com.example.ui.theme.LocalAppFontOption

data class SegmentedEditResult(
    val updatedPageText: String,
    val targetSegmentIndex: Int,
    val updatedSelection: TextRange,
    val updatedPendingStyles: Set<RichFormatAction>
)

fun resolveActiveTextSegment(
    segments: List<EditorPageSegment>,
    preferredSegmentIndex: Int
): Pair<Int, EditorPageSegment.TextSegment> {
    val preferred = segments.getOrNull(preferredSegmentIndex) as? EditorPageSegment.TextSegment
    if (preferred != null) return preferredSegmentIndex to preferred
    val lastTextIdx = segments.indexOfLast { it is EditorPageSegment.TextSegment }
    if (lastTextIdx >= 0) {
        return lastTextIdx to (segments[lastTextIdx] as EditorPageSegment.TextSegment)
    }
    return 0 to EditorPageSegment.TextSegment(0, 0, "")
}

fun applyActionToSegmentedPage(
    pageText: String,
    preferredSegmentIndex: Int,
    segmentSelections: Map<Int, TextRange>,
    segmentCompositions: Map<Int, TextRange?>,
    pendingStyles: Set<RichFormatAction>,
    action: RichFormatAction
): SegmentedEditResult {
    val segments = RichTextCodec.splitPageIntoEditorSegments(pageText)
    val (segIdx, seg) = resolveActiveTextSegment(segments, preferredSegmentIndex)
    val localSel = (segmentSelections[segIdx] ?: TextRange(seg.text.length)).let {
        TextRange(it.start.coerceIn(0, seg.text.length), it.end.coerceIn(0, seg.text.length))
    }
    val localComp = segmentCompositions[segIdx]?.takeIf { comp ->
        !comp.collapsed && comp.min >= 0 && comp.max <= seg.text.length
    }
    val curVal = TextFieldValue(seg.text, localSel, localComp)
    val outcome = RichTextCodec.toggleFormatForEditor(curVal, action, pendingStyles)
    val hasTableBefore = segIdx > 0 && segments.getOrNull(segIdx - 1) !is EditorPageSegment.TextSegment
    val hasTableAfter = segIdx < segments.lastIndex && segments.getOrNull(segIdx + 1) !is EditorPageSegment.TextSegment
    val updatedPageText = RichTextCodec.replaceSegmentInPage(
        rawText = pageText,
        segStart = seg.startOffset,
        segEnd = seg.endOffset,
        newSegmentText = outcome.fieldValue.text,
        hasTableBefore = hasTableBefore,
        hasTableAfter = hasTableAfter
    )
    return SegmentedEditResult(
        updatedPageText = updatedPageText,
        targetSegmentIndex = segIdx,
        updatedSelection = outcome.fieldValue.selection,
        updatedPendingStyles = outcome.pendingStyles
    )
}

fun insertSnippetInSegmentedPage(
    pageText: String,
    preferredSegmentIndex: Int,
    segmentSelections: Map<Int, TextRange>,
    snippet: String,
    ensureNewLinePrefix: Boolean
): SegmentedEditResult {
    val segments = RichTextCodec.splitPageIntoEditorSegments(pageText)
    val (segIdx, seg) = resolveActiveTextSegment(segments, preferredSegmentIndex)
    val localSel = (segmentSelections[segIdx] ?: TextRange(seg.text.length)).let {
        TextRange(it.start.coerceIn(0, seg.text.length), it.end.coerceIn(0, seg.text.length))
    }
    val nextSegVal = RichTextCodec.insertSnippetAtSelection(
        value = TextFieldValue(seg.text, localSel),
        snippet = snippet,
        ensureNewLinePrefix = ensureNewLinePrefix
    )
    val hasTableBefore = segIdx > 0 && segments.getOrNull(segIdx - 1) !is EditorPageSegment.TextSegment
    val hasTableAfter = segIdx < segments.lastIndex && segments.getOrNull(segIdx + 1) !is EditorPageSegment.TextSegment
    val updatedPageText = RichTextCodec.replaceSegmentInPage(
        rawText = pageText,
        segStart = seg.startOffset,
        segEnd = seg.endOffset,
        newSegmentText = nextSegVal.text,
        hasTableBefore = hasTableBefore,
        hasTableAfter = hasTableAfter
    )
    return SegmentedEditResult(
        updatedPageText = updatedPageText,
        targetSegmentIndex = segIdx,
        updatedSelection = nextSegVal.selection,
        updatedPendingStyles = emptySet()
    )
}

fun insertTableInSegmentedPage(
    pageText: String,
    preferredSegmentIndex: Int,
    segmentSelections: Map<Int, TextRange>,
    tableMarkdown: String
): String {
    val segments = RichTextCodec.splitPageIntoEditorSegments(pageText)
    val (segIdx, seg) = resolveActiveTextSegment(segments, preferredSegmentIndex)
    val localSel = (segmentSelections[segIdx] ?: TextRange(seg.text.length)).let {
        TextRange(it.start.coerceIn(0, seg.text.length), it.end.coerceIn(0, seg.text.length))
    }
    val nextSegVal = RichTextCodec.insertTableAtSelection(seg.text, localSel, tableMarkdown)
    val hasTableBefore = segIdx > 0 && segments.getOrNull(segIdx - 1) !is EditorPageSegment.TextSegment
    val hasTableAfter = segIdx < segments.lastIndex && segments.getOrNull(segIdx + 1) !is EditorPageSegment.TextSegment
    return RichTextCodec.replaceSegmentInPage(
        rawText = pageText,
        segStart = seg.startOffset,
        segEnd = seg.endOffset,
        newSegmentText = nextSegVal.text,
        hasTableBefore = hasTableBefore,
        hasTableAfter = hasTableAfter
    )
}

fun insertImageInSegmentedPage(
    pageText: String,
    preferredSegmentIndex: Int,
    segmentSelections: Map<Int, TextRange>,
    imagePath: String,
    alt: String = "Image"
): String {
    val segments = RichTextCodec.splitPageIntoEditorSegments(pageText)
    val (segIdx, seg) = resolveActiveTextSegment(segments, preferredSegmentIndex)
    val localSel = (segmentSelections[segIdx] ?: TextRange(seg.text.length)).let {
        TextRange(it.start.coerceIn(0, seg.text.length), it.end.coerceIn(0, seg.text.length))
    }
    val nextSegVal = RichTextCodec.insertImageAtSelection(
        text = seg.text,
        selection = localSel,
        imagePath = imagePath,
        alt = alt
    )
    val hasBlockBefore = segIdx > 0 && segments.getOrNull(segIdx - 1) !is EditorPageSegment.TextSegment
    val hasBlockAfter = segIdx < segments.lastIndex && segments.getOrNull(segIdx + 1) !is EditorPageSegment.TextSegment
    return RichTextCodec.replaceSegmentInPage(
        rawText = pageText,
        segStart = seg.startOffset,
        segEnd = seg.endOffset,
        newSegmentText = nextSegVal.text,
        hasTableBefore = hasBlockBefore,
        hasTableAfter = hasBlockAfter
    )
}

@Composable
fun SegmentedRichPageEditor(
    pageText: String,
    activeSegmentIndex: Int,
    segmentSelections: Map<Int, TextRange>,
    segmentCompositions: Map<Int, TextRange?>,
    pendingInlineStyles: Set<RichFormatAction>,
    richVisualTransformation: VisualTransformation,
    fontSizeSp: Float,
    minHeight: Dp,
    placeholderText: String,
    fieldTestTag: String,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    bodyColor: Color,
    metaColor: Color,
    onSegmentTextChanged: (
        newPageText: String,
        segmentIndex: Int,
        newSegSelection: TextRange,
        newSegComposition: TextRange?,
        nextPendingStyles: Set<RichFormatAction>
    ) -> Unit,
    onSegmentFocused: (Int) -> Unit,
    onEditTable: (MarkdownTableData) -> Unit,
    onDeleteTable: (MarkdownTableData) -> Unit,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    onDeleteImage: ((EditorPageSegment.ImageSegment) -> Unit)? = null,
    onExtractImageOcr: ((String) -> Unit)? = null
) {
    val segments = remember(pageText) { RichTextCodec.splitPageIntoEditorSegments(pageText) }
    val hasTables = segments.any { it !is EditorPageSegment.TextSegment }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        segments.forEachIndexed { segIdx, seg ->
            when (seg) {
                is EditorPageSegment.TextSegment -> {
                    val hasTableBefore = segIdx > 0 && segments[segIdx - 1] !is EditorPageSegment.TextSegment
                    val hasTableAfter = segIdx < segments.lastIndex && segments[segIdx + 1] !is EditorPageSegment.TextSegment
                    val localSel = (segmentSelections[segIdx] ?: TextRange(seg.text.length)).let {
                        TextRange(it.start.coerceIn(0, seg.text.length), it.end.coerceIn(0, seg.text.length))
                    }
                    val localComp = segmentCompositions[segIdx]?.takeIf { comp ->
                        !comp.collapsed && comp.min >= 0 && comp.max <= seg.text.length
                    }
                    val fieldValue = TextFieldValue(
                        text = seg.text,
                        selection = localSel,
                        composition = localComp
                    )
                    val segMinHeight = when {
                        !hasTables -> minHeight
                        segIdx == segments.lastIndex -> 96.dp
                        else -> 32.dp
                    }
                    val segPlaceholder = when {
                        !hasTables -> placeholderText
                        hasTableBefore -> if (isArabic) "أكمل الكتابة هنا..." else "Continue writing here..."
                        else -> placeholderText
                    }

                    val activeFontFamily = LocalAppFontOption.current.fontFamily
                    var fieldLayoutResult by remember(segIdx) { mutableStateOf<TextLayoutResult?>(null) }
                    val fieldOverlay = rememberObliqueOverlayState(
                        layoutResult = fieldLayoutResult,
                        defaultTextColor = bodyColor
                    )

                    BasicTextField(
                        value = fieldValue,
                        onValueChange = { updatedVal ->
                            val activePending = if (segIdx == activeSegmentIndex) pendingInlineStyles else emptySet()
                            val outcome = RichTextCodec.applyPendingStylesOnEdit(
                                prevText = seg.text,
                                nextVal = updatedVal,
                                pendingStyles = activePending
                            )
                            val updatedPage = RichTextCodec.replaceSegmentInPage(
                                rawText = pageText,
                                segStart = seg.startOffset,
                                segEnd = seg.endOffset,
                                newSegmentText = outcome.fieldValue.text,
                                hasTableBefore = hasTableBefore,
                                hasTableAfter = hasTableAfter
                            )
                            onSegmentTextChanged(
                                updatedPage,
                                segIdx,
                                outcome.fieldValue.selection,
                                outcome.fieldValue.composition,
                                outcome.pendingStyles
                            )
                        },
                        visualTransformation = richVisualTransformation,
                        onTextLayout = { fieldLayoutResult = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = segMinHeight)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) onSegmentFocused(segIdx)
                            }
                            .testTag(if (segIdx == 0) fieldTestTag else "${fieldTestTag}_seg_$segIdx"),
                        textStyle = TextStyle(
                            fontFamily = activeFontFamily,
                            fontSynthesis = FontSynthesis.All,
                            fontSize = fontSizeSp.sp,
                            color = bodyColor,
                            lineHeight = (fontSizeSp * 1.55f).sp,
                            textAlign = textAlign
                        ),
                        cursorBrush = SolidColor(accentColor),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawObliqueOverlay(fieldOverlay)
                            ) {
                                if (seg.text.isEmpty() && (!hasTables || segIdx == segments.lastIndex || segIdx == 0)) {
                                    Text(
                                        text = segPlaceholder,
                                        modifier = Modifier.fillMaxWidth(),
                                        style = TextStyle(
                                            fontFamily = activeFontFamily,
                                            fontSynthesis = FontSynthesis.All,
                                            fontSize = fontSizeSp.sp,
                                            color = metaColor.copy(alpha = 0.56f),
                                            lineHeight = (fontSizeSp * 1.55f).sp,
                                            textAlign = textAlign
                                        )
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                is EditorPageSegment.TableSegment -> {
                    val table = seg.table
                    val clipboard = LocalClipboardManager.current
                    fun commitTableRows(newRows: List<List<String>>) {
                        val markdown = RichTextCodec.serializeTable(newRows)
                        val updated = RichTextCodec.replaceTableAtRange(
                            text = pageText,
                            startOffset = table.startOffset,
                            endOffset = table.endOffset,
                            tableMarkdown = markdown
                        )
                        onSegmentTextChanged(updated.text, segIdx, TextRange.Zero, null, emptySet())
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
                            .border(1.dp, accentColor.copy(alpha = 0.34f), RoundedCornerShape(16.dp))
                            .padding(10.dp)
                            .testTag("inline_table_card_${seg.index}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TableChart,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isArabic) {
                                        "جدول ${seg.index + 1} (${table.rowCount}×${table.colCount})"
                                    } else {
                                        "Table ${seg.index + 1} (${table.rowCount}×${table.colCount})"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.14f))
                                        .clickable {
                                            if (table.rowCount < 12) {
                                                val cols = table.colCount.coerceAtLeast(1)
                                                commitTableRows(table.rows + listOf(List(cols) { "" }))
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("table_inline_add_row_${seg.index}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isArabic) "+صف" else "+Row",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.14f))
                                        .clickable {
                                            if (table.colCount < 7) {
                                                val nextRows = table.rows.mapIndexed { rIdx, row ->
                                                    row + if (rIdx == 0) {
                                                        if (isArabic) "عمود ${row.size + 1}" else "Col ${row.size + 1}"
                                                    } else ""
                                                }
                                                commitTableRows(nextRows)
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("table_inline_add_col_${seg.index}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isArabic) "+عمود" else "+Col",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.12f))
                                        .clickable {
                                            val csv = table.rows.joinToString("\n") { row ->
                                                row.joinToString(",") { cell ->
                                                    "\"${cell.replace("\"", "\"\"")}\""
                                                }
                                            }
                                            clipboard.setText(AnnotatedString(csv))
                                        }
                                        .testTag("table_inline_copy_csv_${seg.index}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = if (isArabic) "نسخ CSV" else "Copy CSV",
                                        tint = accentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.16f))
                                        .clickable { onEditTable(table) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "تعديل" else "Edit",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                        .clickable { onDeleteTable(table) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = if (isArabic) "حذف الجدول" else "Delete Table",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        EditableInlineMarkdownTable(
                            table = table,
                            isDark = isDark,
                            isArabic = isArabic,
                            accentColor = accentColor,
                            textColor = textColor,
                            metaColor = metaColor,
                            tableIndex = seg.index,
                            onCommitRows = ::commitTableRows
                        )
                    }
                }

                is EditorPageSegment.ImageSegment -> {
                    InlineMarkdownImageCard(
                        alt = seg.alt,
                        path = seg.path,
                        isDark = isDark,
                        isArabic = isArabic,
                        accentColor = accentColor,
                        metaColor = metaColor,
                        onDelete = {
                            if (onDeleteImage != null) {
                                onDeleteImage(seg)
                            } else {
                                val updated = RichTextCodec.deleteImageAtRange(
                                    pageText,
                                    seg.startOffset,
                                    seg.endOffset
                                )
                                onSegmentTextChanged(updated, 0, TextRange.Zero, null, emptySet())
                            }
                        },
                        onExtractOcr = onExtractImageOcr?.let { cb -> { cb(seg.path) } }
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditableInlineMarkdownTable(
    table: MarkdownTableData,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    tableIndex: Int,
    onCommitRows: (List<List<String>>) -> Unit
) {
    val cols = table.colCount.coerceAtLeast(1)
    val colWidths = remember(table.rows) {
        List(cols) { cIdx ->
            val maxChars = table.rows.maxOfOrNull { it.getOrElse(cIdx) { "" }.length } ?: 0
            (108 + (maxChars - 6).coerceAtLeast(0) * 6).coerceIn(108, 210).dp
        }
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, metaColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
    ) {
        val minW = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Box(modifier = Modifier.widthIn(min = minW)) {
                Column {
                    table.rows.forEachIndexed { rIdx, row ->
                        val isHeader = rIdx == 0
                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Max)
                                .background(
                                    when {
                                        isHeader -> accentColor.copy(alpha = if (isDark) 0.22f else 0.13f)
                                        rIdx % 2 == 1 -> Color.Transparent
                                        else -> if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.025f)
                                    }
                                )
                        ) {
                            row.forEachIndexed { cIdx, cellVal ->
                                val colW = colWidths.getOrElse(cIdx) { 112.dp }
                                Box(
                                    modifier = Modifier
                                        .width(colW)
                                        .fillMaxHeight()
                                        .defaultMinSize(minHeight = 38.dp)
                                        .border(0.6.dp, metaColor.copy(alpha = 0.20f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    BasicTextField(
                                        value = cellVal,
                                        onValueChange = { updated ->
                                            val clean = updated.replace('\n', ' ')
                                            val nextRows = table.rows.mapIndexed { rr, existingRow ->
                                                if (rr == rIdx) {
                                                    existingRow.mapIndexed { cc, existingCell ->
                                                        if (cc == cIdx) clean else existingCell
                                                    }
                                                } else existingRow
                                            }
                                            onCommitRows(nextRows)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("inline_table_${tableIndex}_cell_${rIdx}_$cIdx"),
                                        textStyle = TextStyle(
                                            fontFamily = LocalAppFontOption.current.fontFamily,
                                            fontSynthesis = FontSynthesis.All,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isHeader) accentColor else textColor
                                        ),
                                        cursorBrush = SolidColor(accentColor),
                                        decorationBox = { inner ->
                                            if (cellVal.isEmpty()) {
                                                Text(
                                                    text = if (isHeader) (if (isArabic) "عنوان" else "Header") else "—",
                                                    fontSize = 11.5.sp,
                                                    color = metaColor.copy(alpha = 0.42f)
                                                )
                                            }
                                            inner()
                                        }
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
