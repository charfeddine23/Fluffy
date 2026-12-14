package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlaybackController
import com.example.data.model.ChecklistItem
import com.example.data.model.EditorPageSegment
import com.example.data.model.GlassTint
import com.example.data.model.MarkdownTableData
import com.example.data.model.RichFormatAction
import com.example.data.model.RichTextCodec
import com.example.ui.components.AudioPlayerCard
import com.example.ui.components.EditorPageTitleField
import com.example.ui.components.RichContentView
import com.example.ui.components.SegmentedRichPageEditor
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.LocalAppFontOption
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun EditorPagesPagerViewport(
    pagerState: PagerState,
    pages: List<String>,
    pageTitles: List<String>,
    checklistItems: MutableList<ChecklistItem>,
    noteId: Long,
    noteSyncId: String,
    title: String,
    audioDurationSec: Int,
    audioFilePath: String,
    audioByteSize: Long,
    playbackController: AudioPlaybackController,
    isEditMode: Boolean,
    isFocusMode: Boolean,
    effectiveDark: Boolean,
    isArabic: Boolean,
    selectedTint: GlassTint,
    accentColor: Color,
    textColor: Color,
    bodyColor: Color,
    metaColor: Color,
    readZoomScale: Float,
    readPanOffset: Offset,
    writingFontSizeSp: Float,
    editorTextAlign: TextAlign,
    textPayloadBytes: Long,
    activeSegmentByPage: Map<Int, Int>,
    pendingStylesByPage: Map<Int, Set<RichFormatAction>>,
    pageSegmentSelections: (Int) -> Map<Int, TextRange>,
    pageSegmentCompositions: (Int) -> Map<Int, TextRange?>,
    onReadViewportSizeChanged: (IntSize) -> Unit,
    onReadZoomPanChanged: (Float, Offset) -> Unit,
    onWritingFontSizeChanged: (Float) -> Unit,
    onResetWritingFontSize: () -> Unit,
    onDeleteAudio: () -> Unit,
    onTriggerLimitWarning: (Boolean) -> Unit,
    onPageTitleChange: (Int, String) -> Unit,
    onSegmentTextChanged: (
        pageIndex: Int,
        updatedPageText: String,
        segIdx: Int,
        newSegSel: TextRange,
        newSegComp: TextRange?,
        nextPending: Set<RichFormatAction>
    ) -> Unit,
    onSegmentFocused: (Int, Int) -> Unit,
    onEditTable: (MarkdownTableData) -> Unit,
    onDeleteTable: (Int, MarkdownTableData) -> Unit,
    onDeleteImage: (Int, EditorPageSegment.ImageSegment) -> Unit,
    onToggleChecklistLine: (Int, Int) -> Unit,
    onExtractImageOcr: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        userScrollEnabled = isEditMode || readZoomScale <= 1.02f,
        modifier = modifier
            .fillMaxWidth()
            .testTag("editor_pages_pager")
    ) { pageIndex ->
        if (pageIndex < pages.size) {
            val pageScrollState = rememberScrollState()
            val latestReadZoomScale by rememberUpdatedState(readZoomScale)
            val latestReadPanOffset by rememberUpdatedState(readPanOffset)
            val latestWritingFontSizeSp by rememberUpdatedState(writingFontSizeSp)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { onReadViewportSizeChanged(it) }
                    .pointerInput(isEditMode, pageIndex) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var currentZoom = latestReadZoomScale
                            var currentPan = latestReadPanOffset
                            var currentFontSp = latestWritingFontSizeSp
                            var wasMultiTouch = false
                            do {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (isEditMode) {
                                    if (pressedChanges.size >= 2) {
                                        wasMultiTouch = true
                                        val zoomChange = event.calculateZoom()
                                        if (zoomChange.isFinite() && zoomChange > 0f && abs(zoomChange - 1f) > 0.001f) {
                                            currentFontSp = (currentFontSp * zoomChange).coerceIn(12f, 32f)
                                            onWritingFontSizeChanged(currentFontSp)
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else if (wasMultiTouch && pressedChanges.isNotEmpty()) {
                                        event.changes.forEach { it.consume() }
                                    }
                                } else {
                                    if (pressedChanges.size >= 2) {
                                        wasMultiTouch = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val previousCentroid = event.calculateCentroid(useCurrent = false)
                                        val oldScale = currentZoom
                                        val newScale = (oldScale * zoomChange).coerceIn(1f, 3.0f)
                                        if (newScale <= 1.01f) {
                                            currentZoom = 1f
                                            currentPan = Offset.Zero
                                        } else {
                                            val zoomFactor = newScale / oldScale
                                            val stageW = size.width.toFloat().coerceAtLeast(1f)
                                            val stageH = size.height.toFloat().coerceAtLeast(1f)
                                            val center = Offset(stageW / 2f, stageH / 2f)
                                            val focal = if (previousCentroid.isSpecified) previousCentroid - center else Offset.Zero
                                            val candidate = (currentPan - focal) * zoomFactor + focal + panChange
                                            val maxX = (stageW * (newScale - 1f)) / 2f
                                            val maxY = (stageH * (newScale - 1f)) / 2f
                                            currentZoom = newScale
                                            currentPan = Offset(
                                                x = candidate.x.coerceIn(-maxX, maxX),
                                                y = candidate.y.coerceIn(-maxY, maxY)
                                            )
                                        }
                                        onReadZoomPanChanged(currentZoom, currentPan)
                                        event.changes.forEach { it.consume() }
                                    } else if (pressedChanges.size == 1 && !wasMultiTouch && currentZoom > 1.02f) {
                                        val change = pressedChanges.first()
                                        val delta = change.position - change.previousPosition
                                        if (delta.getDistanceSquared() > 2f) {
                                            val stageW = size.width.toFloat().coerceAtLeast(1f)
                                            val stageH = size.height.toFloat().coerceAtLeast(1f)
                                            val maxX = (stageW * (currentZoom - 1f)) / 2f
                                            val maxY = (stageH * (currentZoom - 1f)) / 2f
                                            val candidate = currentPan + delta
                                            currentPan = Offset(
                                                x = candidate.x.coerceIn(-maxX, maxX),
                                                y = candidate.y.coerceIn(-maxY, maxY)
                                            )
                                            onReadZoomPanChanged(currentZoom, currentPan)
                                            change.consume()
                                        }
                                    } else if (wasMultiTouch && pressedChanges.isNotEmpty()) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            if (!isEditMode && currentZoom <= 1.03f) {
                                onReadZoomPanChanged(1f, Offset.Zero)
                            }
                        }
                    }
            ) {
                val minCanvasHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minCanvasHeight)
                        .graphicsLayer {
                            val activeScale = if (!isEditMode) readZoomScale else 1f
                            scaleX = activeScale
                            scaleY = activeScale
                            translationX = if (!isEditMode) readPanOffset.x else 0f
                            translationY = if (!isEditMode) readPanOffset.y else 0f
                        }
                        .verticalScroll(pageScrollState)
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    if (pageIndex == 0) {
                        if (audioDurationSec > 0 || audioFilePath.isNotBlank()) {
                            val stableAudioTrackId = remember(noteSyncId, noteId) {
                                "editor_${noteSyncId.ifBlank { noteId.toString() }}"
                            }
                            AudioPlayerCard(
                                trackId = stableAudioTrackId,
                                title = title.ifBlank {
                                    if (isArabic) "تسجيل صوتي مرفق" else "Attached Voice Memo"
                                },
                                filePathOrUri = audioFilePath,
                                durationSec = audioDurationSec,
                                byteSize = audioByteSize,
                                playbackController = playbackController,
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                canDelete = isEditMode,
                                onDelete = onDeleteAudio,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }

                        EditorPageChecklistSection(
                            checklistItems = checklistItems,
                            isEditMode = isEditMode,
                            isArabic = isArabic,
                            writingFontSizeSp = writingFontSizeSp,
                            textPayloadBytes = textPayloadBytes,
                            selectedTint = selectedTint,
                            textColor = textColor,
                            metaColor = metaColor,
                            onTriggerLimitWarning = onTriggerLimitWarning
                        )
                    }

                    val currentPageTitle = pageTitles.getOrElse(pageIndex) { "" }
                    EditorPageTitleField(
                        pageIndex = pageIndex,
                        currentPageTitle = currentPageTitle,
                        isEditMode = isEditMode,
                        isFocusMode = isFocusMode,
                        isDark = effectiveDark,
                        isArabic = isArabic,
                        accentColor = accentColor,
                        textColor = textColor,
                        metaColor = metaColor,
                        onPageTitleChange = { onPageTitleChange(pageIndex, it) }
                    )

                    val activeFontOption = LocalAppFontOption.current
                    val pageText = pages[pageIndex]
                    val richVisualTransformation = remember(accentColor, metaColor, effectiveDark, activeFontOption) {
                        RichTextCodec.createRichVisualTransformation(
                            accentColor = accentColor,
                            metaColor = metaColor,
                            isDark = effectiveDark,
                            fontOption = activeFontOption
                        )
                    }
                    val remainingMinHeight = (minCanvasHeight - 130.dp).coerceAtLeast(180.dp)
                    val fieldTestTag = if (pageIndex == 0) {
                        if (isEditMode) "editor_content_input" else "editor_content_readonly"
                    } else {
                        if (isEditMode) "editor_content_input_page_$pageIndex" else "editor_content_readonly_page_$pageIndex"
                    }

                    if (isEditMode) {
                        val activeSegIdx = activeSegmentByPage[pageIndex] ?: 0
                        val pageSegSels = pageSegmentSelections(pageIndex)
                        val pageSegComps = pageSegmentCompositions(pageIndex)
                        val pendingStyles = pendingStylesByPage[pageIndex] ?: emptySet()

                        SegmentedRichPageEditor(
                            pageText = pageText,
                            activeSegmentIndex = activeSegIdx,
                            segmentSelections = pageSegSels,
                            segmentCompositions = pageSegComps,
                            pendingInlineStyles = pendingStyles,
                            richVisualTransformation = richVisualTransformation,
                            fontSizeSp = writingFontSizeSp,
                            minHeight = remainingMinHeight,
                            placeholderText = if (pageIndex == 0) {
                                if (isArabic) "اكتب أفكارك وملاحظاتك هنا بحرية..." else "Write your thoughts and notes freely..."
                            } else {
                                if (isArabic) "اكتب محتوى الصفحة ${pageIndex + 1} هنا..." else "Write page ${pageIndex + 1} here..."
                            },
                            fieldTestTag = fieldTestTag,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            accentColor = accentColor,
                            textColor = textColor,
                            bodyColor = bodyColor,
                            metaColor = metaColor,
                            onSegmentTextChanged = { updatedPageText, segIdx, newSegSel, newSegComp, nextPending ->
                                onSegmentTextChanged(pageIndex, updatedPageText, segIdx, newSegSel, newSegComp, nextPending)
                            },
                            onSegmentFocused = { segIdx ->
                                onSegmentFocused(pageIndex, segIdx)
                            },
                            onEditTable = onEditTable,
                            onDeleteTable = { tbl -> onDeleteTable(pageIndex, tbl) },
                            onDeleteImage = { imgSeg -> onDeleteImage(pageIndex, imgSeg) },
                            textAlign = editorTextAlign,
                            onExtractImageOcr = onExtractImageOcr
                        )
                    } else {
                        SelectionContainer {
                            RichContentView(
                                rawText = pageText,
                                fontSizeSp = writingFontSizeSp,
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                accentColor = accentColor,
                                textColor = textColor,
                                bodyColor = bodyColor,
                                metaColor = metaColor,
                                onToggleChecklistLine = { lineOffset ->
                                    onToggleChecklistLine(pageIndex, lineOffset)
                                },
                                onExtractImageOcr = onExtractImageOcr,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = remainingMinHeight)
                                    .testTag(fieldTestTag),
                                textAlign = editorTextAlign
                            )
                        }
                    }
                }

                if (!isEditMode && readZoomScale > 1.02f && pageIndex == pagerState.currentPage) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("editor_read_zoom_reset")
                            .liquidGlass(
                                isDark = effectiveDark,
                                tint = selectedTint,
                                shape = CircleShape,
                                borderWidth = 1.dp,
                                customFill = accentColor.copy(alpha = if (effectiveDark) 0.28f else 0.18f)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) {
                                onReadZoomPanChanged(1f, Offset.Zero)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.1fx", readZoomScale)} ↺",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                } else if (isEditMode && abs(writingFontSizeSp - 16f) > 0.4f && pageIndex == pagerState.currentPage) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("editor_font_size_pill")
                            .liquidGlass(
                                isDark = effectiveDark,
                                tint = selectedTint,
                                shape = CircleShape,
                                borderWidth = 1.dp,
                                customFill = accentColor.copy(alpha = if (effectiveDark) 0.28f else 0.18f)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) {
                                onResetWritingFontSize()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${writingFontSizeSp.roundToInt()} sp ↺",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }
            }
        } else {
            // Trailing virtual swipe slot -> settles seamlessly into Page N+1
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = if (isArabic) "جاري فتح الصفحة ${pages.size + 1}..." else "Opening Page ${pages.size + 1}...",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
