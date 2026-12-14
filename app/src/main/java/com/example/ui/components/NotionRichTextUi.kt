package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MarkdownTableData
import com.example.data.model.RichBlock
import com.example.data.model.RichTextCodec
import com.example.ui.theme.LocalAppFontOption

/**
 * Full Rich Content Renderer for Read / View-Only Mode & Vault Draft Browser.
 * Renders Bold, Italic, Underline, Strikethrough, Inline Code, Highlight,
 * H1/H2/H3 Headings, Quotes, Notion Callouts, Bullet/Numbered/Todo Lists,
 * Code Blocks, Dividers, Images, Toggle Blocks, and Styled Tables.
 */
@Composable
fun RichContentView(
    rawText: String,
    fontSizeSp: Float,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    bodyColor: Color,
    metaColor: Color,
    onToggleChecklistLine: ((Int) -> Unit)? = null,
    onEditTable: ((MarkdownTableData) -> Unit)? = null,
    onExtractImageOcr: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    val activeFontOption = LocalAppFontOption.current
    val activeFontFamily = activeFontOption.fontFamily
    val blocks = remember(rawText, accentColor, isDark, activeFontOption) {
        RichTextCodec.parseRichBlocks(rawText, accentColor, isDark, activeFontOption)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is RichBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> (fontSizeSp + 8f).coerceIn(18f, 36f)
                        2 -> (fontSizeSp + 5f).coerceIn(16f, 32f)
                        else -> (fontSizeSp + 2.5f).coerceIn(15f, 28f)
                    }
                    ObliqueAwareText(
                        text = block.text,
                        style = TextStyle(
                            fontFamily = activeFontFamily,
                            fontSynthesis = FontSynthesis.All,
                            fontSize = size.sp,
                            fontWeight = if (block.level == 1) FontWeight.Black else FontWeight.ExtraBold,
                            color = if (block.level == 3) accentColor else textColor,
                            lineHeight = (size * 1.32f).sp,
                            textAlign = textAlign
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                is RichBlock.Paragraph -> {
                    if (block.text.isEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                    } else {
                        ObliqueAwareText(
                            text = block.text,
                            style = TextStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = fontSizeSp.sp,
                                color = bodyColor,
                                lineHeight = (fontSizeSp * 1.55f).sp,
                                textAlign = textAlign
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                is RichBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            fontSize = (fontSizeSp + 2f).sp,
                            fontWeight = FontWeight.Black,
                            color = accentColor
                        )
                        ObliqueAwareText(
                            text = block.text,
                            style = TextStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = fontSizeSp.sp,
                                color = bodyColor,
                                lineHeight = (fontSizeSp * 1.48f).sp
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RichBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.numberLabel,
                            fontSize = fontSizeSp.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        ObliqueAwareText(
                            text = block.text,
                            style = TextStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = fontSizeSp.sp,
                                color = bodyColor,
                                lineHeight = (fontSizeSp * 1.48f).sp
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RichBlock.ChecklistBlockItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = onToggleChecklistLine != null) {
                                onToggleChecklistLine?.invoke(block.lineStartOffset)
                            }
                            .padding(vertical = 3.dp, horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = if (block.checked) accentColor else metaColor,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(19.dp)
                        )
                        ObliqueAwareText(
                            text = block.text,
                            style = TextStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = fontSizeSp.sp,
                                color = if (block.checked) metaColor else bodyColor,
                                textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None,
                                lineHeight = (fontSizeSp * 1.48f).sp
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RichBlock.Quote -> {
                    if (block.isCallout) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = if (isDark) 0.18f else 0.11f))
                                .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(text = "💡", fontSize = (fontSizeSp + 1f).sp)
                            ObliqueAwareText(
                                text = block.text,
                                style = TextStyle(
                                    fontFamily = activeFontFamily,
                                    fontSynthesis = FontSynthesis.All,
                                    fontSize = fontSizeSp.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textColor,
                                    lineHeight = (fontSizeSp * 1.48f).sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
                                .padding(vertical = 8.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            ObliqueAwareText(
                                text = block.text,
                                style = TextStyle(
                                    fontFamily = activeFontFamily,
                                    fontSynthesis = FontSynthesis.All,
                                    fontSize = fontSizeSp.sp,
                                    color = metaColor,
                                    lineHeight = (fontSizeSp * 1.46f).sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                is RichBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDark) Color(0xFF0B1220) else Color(0xFFF1F5F9))
                            .border(1.dp, metaColor.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = block.code,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = (fontSizeSp - 2f).coerceIn(11f, 20f).sp,
                                color = if (isDark) Color(0xFFBAE6FD) else Color(0xFF0F172A),
                                lineHeight = ((fontSizeSp - 1f) * 1.45f).sp
                            )
                        )
                    }
                }

                RichBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        thickness = 1.dp,
                        color = metaColor.copy(alpha = 0.28f)
                    )
                }

                is RichBlock.Table -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onEditTable != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = if (isArabic) "تعديل الجدول" else "Edit Table",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onEditTable(block.data) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        StyledMarkdownTable(
                            table = block.data,
                            isDark = isDark,
                            accentColor = accentColor,
                            textColor = textColor,
                            metaColor = metaColor
                        )
                    }
                }

                is RichBlock.Image -> {
                    InlineMarkdownImageCard(
                        alt = block.alt,
                        path = block.path,
                        isDark = isDark,
                        isArabic = isArabic,
                        accentColor = accentColor,
                        metaColor = metaColor,
                        onDelete = null,
                        onExtractOcr = onExtractImageOcr?.let { cb -> { cb(block.path) } }
                    )
                }

                is RichBlock.ToggleBlock -> {
                    ToggleBlockViewCard(
                        block = block,
                        fontSizeSp = fontSizeSp,
                        isDark = isDark,
                        isArabic = isArabic,
                        accentColor = accentColor,
                        textColor = textColor,
                        bodyColor = bodyColor,
                        metaColor = metaColor,
                        textAlign = textAlign,
                        onToggleChecklistLine = onToggleChecklistLine,
                        onEditTable = onEditTable
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleBlockViewCard(
    block: RichBlock.ToggleBlock,
    fontSizeSp: Float,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    bodyColor: Color,
    metaColor: Color,
    textAlign: TextAlign,
    onToggleChecklistLine: ((Int) -> Unit)?,
    onEditTable: ((MarkdownTableData) -> Unit)?
) {
    var expanded by remember(block.startOffset, block.rawTitle) { mutableStateOf(false) }
    val activeFontFamily = LocalAppFontOption.current.fontFamily
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.035f))
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .testTag("toggle_block_${block.startOffset}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) (if (isArabic) "طي" else "Collapse") else (if (isArabic) "توسيع" else "Expand"),
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            ObliqueAwareText(
                text = block.title,
                style = TextStyle(
                    fontFamily = activeFontFamily,
                    fontSynthesis = FontSynthesis.All,
                    fontSize = (fontSizeSp + 0.5f).sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    textAlign = textAlign
                ),
                modifier = Modifier.weight(1f)
            )
        }
        if (expanded && block.bodyBlocks.isNotEmpty()) {
            HorizontalDivider(thickness = 0.7.dp, color = metaColor.copy(alpha = 0.18f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                block.bodyBlocks.forEach { child ->
                    when (child) {
                        is RichBlock.Paragraph -> if (child.text.isNotEmpty()) {
                            ObliqueAwareText(
                                text = child.text,
                                style = TextStyle(
                                    fontFamily = activeFontFamily,
                                    fontSynthesis = FontSynthesis.All,
                                    fontSize = fontSizeSp.sp,
                                    color = bodyColor,
                                    lineHeight = (fontSizeSp * 1.5f).sp,
                                    textAlign = textAlign
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is RichBlock.BulletItem -> Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("•", fontSize = (fontSizeSp + 2f).sp, fontWeight = FontWeight.Black, color = accentColor)
                            ObliqueAwareText(
                                text = child.text,
                                style = TextStyle(
                                    fontFamily = activeFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    color = bodyColor
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        is RichBlock.ChecklistBlockItem -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = onToggleChecklistLine != null) {
                                    onToggleChecklistLine?.invoke(child.lineStartOffset)
                                },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (child.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (child.checked) accentColor else metaColor,
                                modifier = Modifier.size(18.dp)
                            )
                            ObliqueAwareText(
                                text = child.text,
                                style = TextStyle(
                                    fontFamily = activeFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    color = if (child.checked) metaColor else bodyColor,
                                    textDecoration = if (child.checked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        is RichBlock.Heading -> ObliqueAwareText(
                            text = child.text,
                            style = TextStyle(
                                fontFamily = activeFontFamily,
                                fontSize = (fontSizeSp + 2f).sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        is RichBlock.Table -> StyledMarkdownTable(
                            table = child.data,
                            isDark = isDark,
                            accentColor = accentColor,
                            textColor = textColor,
                            metaColor = metaColor
                        )
                        is RichBlock.Image -> InlineMarkdownImageCard(
                            alt = child.alt,
                            path = child.path,
                            isDark = isDark,
                            isArabic = isArabic,
                            accentColor = accentColor,
                            metaColor = metaColor,
                            onDelete = null
                        )
                        else -> Unit
                    }
                }
            }
        }
    }
}
