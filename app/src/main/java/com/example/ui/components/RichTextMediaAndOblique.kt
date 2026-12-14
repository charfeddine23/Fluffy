package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.MultiParagraph
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.resolveDefaults
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.MarkdownTableData
import com.example.data.model.RichTextCodec
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.theme.LocalAppFontOption
import com.example.ui.theme.tr
import java.io.File

@Composable
internal fun InlineMarkdownImageCard(
    alt: String,
    path: String,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    metaColor: Color,
    onDelete: (() -> Unit)? = null,
    onExtractOcr: (() -> Unit)? = null
) {
    var showFullscreen by remember(path) { mutableStateOf(false) }
    val modelData = remember(path) {
        val trimmed = path.trim()
        if (trimmed.startsWith("/") || trimmed.startsWith("file:")) {
            val filePath = trimmed.removePrefix("file://").removePrefix("file:")
            File(filePath)
        } else {
            trimmed
        }
    }
    val fileByteSize = remember(path) { NoteImageStorageManager.resolveLocalFileByteSize(path) }
    val formattedFileSize = remember(fileByteSize, isArabic) {
        if (fileByteSize > 0L) NoteImageStorageManager.formatByteSize(fileByteSize, isArabic) else ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
            .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .padding(8.dp)
            .testTag("editor_inline_image_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true)
                ) { showFullscreen = true }
        ) {
            SubcomposeAsyncImage(
                model = modelData,
                contentDescription = alt.ifBlank { if (isArabic) "صورة" else "Image" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 320.dp)
                    .clip(RoundedCornerShape(12.dp)),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.2.dp,
                            color = accentColor
                        )
                    }
                },
                error = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = metaColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (isArabic) "تعذر تحميل الصورة" else "Image unavailable",
                            fontSize = 12.5.sp,
                            color = metaColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )

            if (formattedFileSize.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0F172A).copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = formattedFileSize,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            if (onExtractOcr != null || onDelete != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onExtractOcr != null) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A).copy(alpha = 0.82f))
                                .border(0.9.dp, accentColor.copy(alpha = 0.72f), CircleShape)
                                .clickable { onExtractOcr() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("editor_image_ocr_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = tr("استخراج النص OCR", "Extraire texte OCR", "Extract Text OCR", "Kkes aḍris OCR"),
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "OCR",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    if (onDelete != null) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A).copy(alpha = 0.80f))
                                .border(0.9.dp, Color(0xFFEF4444).copy(alpha = 0.70f), CircleShape)
                                .clickable { onDelete() }
                                .testTag("editor_delete_image_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = if (isArabic) "حذف الصورة" else "Delete Image",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        val cleanAlt = alt.trim()
        if (cleanAlt.isNotEmpty() && cleanAlt != "Image") {
            Text(
                text = cleanAlt,
                fontSize = 11.5.sp,
                color = metaColor,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF020617).copy(alpha = 0.95f))
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
                    .padding(16.dp)
            ) {
                SubcomposeAsyncImage(
                    model = modelData,
                    contentDescription = alt.ifBlank { if (isArabic) "معاينة الصورة" else "Image Preview" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 48.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (formattedFileSize.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = formattedFileSize,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { showFullscreen = false }
                            .testTag("image_lightbox_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StyledMarkdownTable(
    table: MarkdownTableData,
    isDark: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    modifier: Modifier = Modifier
) {
    val colWidths = remember(table) {
        val cols = table.colCount.coerceAtLeast(1)
        List(cols) { cIdx ->
            val maxChars = table.rows.maxOfOrNull { it.getOrElse(cIdx) { "" }.length } ?: 0
            (96 + (maxChars - 6).coerceAtLeast(0) * 6).coerceIn(96, 200).dp
        }
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, metaColor.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
    ) {
        val tableMinWidth = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier.widthIn(min = tableMinWidth),
                contentAlignment = Alignment.Center
            ) {
                Column {
                    table.rows.forEachIndexed { rIdx, row ->
                        val isHeader = rIdx == 0
                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Max)
                                .background(
                                    when {
                                        isHeader -> accentColor.copy(alpha = if (isDark) 0.24f else 0.14f)
                                        rIdx % 2 == 1 -> Color.Transparent
                                        else -> if (isDark) Color.White.copy(alpha = 0.035f) else Color.Black.copy(alpha = 0.025f)
                                    }
                                )
                        ) {
                            row.forEachIndexed { cIdx, cell ->
                                val colW = colWidths.getOrElse(cIdx) { 104.dp }
                                Box(
                                    modifier = Modifier
                                        .width(colW)
                                        .fillMaxHeight()
                                        .border(0.6.dp, metaColor.copy(alpha = 0.20f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    val activeFontOption = LocalAppFontOption.current
                                    ObliqueAwareText(
                                        text = RichTextCodec.renderInlineRichAnnotatedString(
                                            rawLine = cell,
                                            accentColor = accentColor,
                                            isDark = isDark,
                                            fontOption = activeFontOption
                                        ),
                                        style = TextStyle(
                                            fontFamily = activeFontOption.fontFamily,
                                            fontSynthesis = FontSynthesis.All,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isHeader) accentColor else textColor
                                        ),
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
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

internal data class ObliqueOverlayState(
    val layoutResult: TextLayoutResult,
    val overlayParagraph: MultiParagraph,
    val obliqueRanges: List<AnnotatedString.Range<String>>
)

internal fun buildObliqueOverlayAnnotatedString(
    primary: AnnotatedString,
    defaultTextColor: Color
): AnnotatedString? {
    val annotations = primary.getStringAnnotations(RichTextCodec.OBLIQUE_SPAN_TAG, 0, primary.length)
    if (annotations.isEmpty()) return null
    val builder = AnnotatedString.Builder(primary.text)
    builder.addStyle(
        SpanStyle(color = Color.Transparent, background = Color.Unspecified, textDecoration = null),
        0,
        primary.length
    )
    for (range in primary.spanStyles) {
        builder.addStyle(
            range.item.copy(
                color = Color.Transparent,
                background = Color.Unspecified,
                textDecoration = null
            ),
            range.start,
            range.end
        )
    }
    for (ann in annotations) {
        val visibleColor = RichTextCodec.decodeObliqueColor(ann.item, defaultTextColor)
        val combinedDeco = primary.spanStyles
            .filter { it.start < ann.end && it.end > ann.start && it.item.textDecoration != null }
            .mapNotNull { it.item.textDecoration }
            .takeIf { it.isNotEmpty() }
            ?.let { TextDecoration.combine(it) }
        builder.addStyle(
            SpanStyle(
                color = visibleColor,
                fontStyle = FontStyle.Normal,
                textDecoration = combinedDeco
            ),
            ann.start,
            ann.end
        )
    }
    return builder.toAnnotatedString()
}

@Composable
internal fun rememberObliqueOverlayState(
    layoutResult: TextLayoutResult?,
    defaultTextColor: Color
): ObliqueOverlayState? {
    val primaryAnnotated = layoutResult?.layoutInput?.text ?: return null
    val overlayAnnotated = remember(primaryAnnotated, defaultTextColor) {
        buildObliqueOverlayAnnotatedString(primaryAnnotated, defaultTextColor)
    } ?: return null
    val obliqueRanges = remember(primaryAnnotated) {
        primaryAnnotated.getStringAnnotations(RichTextCodec.OBLIQUE_SPAN_TAG, 0, primaryAnnotated.length)
    }
    if (obliqueRanges.isEmpty()) return null

    return remember(overlayAnnotated, layoutResult, obliqueRanges) {
        val input = layoutResult.layoutInput
        val resolvedStyle = resolveDefaults(
            style = input.style.copy(color = Color.Transparent, fontStyle = FontStyle.Normal),
            direction = input.layoutDirection
        )
        val maxLines = if (input.softWrap) input.maxLines else 1
        val paragraph = MultiParagraph(
            annotatedString = overlayAnnotated,
            style = resolvedStyle,
            constraints = Constraints(maxWidth = layoutResult.size.width),
            density = input.density,
            fontFamilyResolver = input.fontFamilyResolver,
            placeholders = input.placeholders,
            maxLines = maxLines,
            ellipsis = input.overflow == TextOverflow.Ellipsis
        )
        ObliqueOverlayState(
            layoutResult = layoutResult,
            overlayParagraph = paragraph,
            obliqueRanges = obliqueRanges
        )
    }
}

internal fun Modifier.drawObliqueOverlay(state: ObliqueOverlayState?): Modifier {
    if (state == null) return this
    return drawWithContent {
        drawContent()
        val lr = state.layoutResult
        val op = state.overlayParagraph
        val ranges = state.obliqueRanges
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val lastLine = lr.lineCount - 1
            for (line in 0 until lr.lineCount) {
                val lStart = lr.getLineStart(line)
                val lEnd = lr.getLineEnd(line, visibleEnd = false)
                val hasObliqueOnLine = ranges.any { it.start < lEnd && it.end > lStart }
                if (!hasObliqueOnLine) continue
                val top = if (line == 0) lr.getLineTop(line) - 8f else lr.getLineTop(line)
                val bottom = if (line == lastLine) lr.getLineBottom(line) + 8f else lr.getLineBottom(line)
                val baseline = lr.getLineBaseline(line)
                canvas.save()
                canvas.clipRect(-64f, top, size.width + 64f, bottom)
                native.translate(0f, baseline)
                native.skew(-0.25f, 0f)
                native.translate(0f, -baseline)
                op.paint(canvas)
                canvas.restore()
            }
        }
    }
}

@Composable
internal fun ObliqueAwareText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    var layoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val overlayState = rememberObliqueOverlayState(
        layoutResult = layoutResult,
        defaultTextColor = style.color
    )
    Text(
        text = text,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = { layoutResult = it },
        modifier = modifier.drawObliqueOverlay(overlayState)
    )
}
