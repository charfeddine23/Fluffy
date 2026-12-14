package com.example.data.model

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue

enum class InsertFeatureType {
    IMAGE,
    TABLE,
    TODO_CHECKBOX,
    CHECKLIST_CARD,
    VOICE_MEMO,
    NEW_PAGE,
    BULLET_LIST,
    NUMBERED_LIST,
    QUOTE,
    CALLOUT,
    CODE_BLOCK,
    INLINE_CODE,
    DIVIDER,
    DATE_STAMP,
    TIME_STAMP,
    DAILY_HEADER,
    STAR_RATING,
    PROGRESS_BAR,
    STATUS_BADGE,
    MEETING_TEMPLATE,
    TOGGLE_BLOCK
}

enum class RichFormatAction {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
    CODE,
    HIGHLIGHT,
    PARAGRAPH,
    H1,
    H2,
    H3,
    BULLET_LIST,
    NUMBERED_LIST,
    CHECKBOX,
    QUOTE,
    CALLOUT,
    CODE_BLOCK,
    DIVIDER,
    TOGGLE_BLOCK,
    CLEAR_FORMATTING
}

data class MarkdownTableData(
    val rows: List<List<String>>,
    val startOffset: Int = -1,
    val endOffset: Int = -1
) {
    val rowCount: Int get() = rows.size
    val colCount: Int get() = rows.firstOrNull()?.size ?: 0
}

sealed interface EditorPageSegment {
    data class TextSegment(val startOffset: Int, val endOffset: Int, val text: String) : EditorPageSegment
    data class TableSegment(val index: Int, val table: MarkdownTableData) : EditorPageSegment
    data class ImageSegment(
        val index: Int,
        val alt: String,
        val path: String,
        val startOffset: Int,
        val endOffset: Int
    ) : EditorPageSegment
}

data class EditorFormatOutcome(
    val fieldValue: TextFieldValue,
    val pendingStyles: Set<RichFormatAction>
)

internal val inlineStyleOrder = listOf(
    RichFormatAction.HIGHLIGHT,
    RichFormatAction.STRIKETHROUGH,
    RichFormatAction.UNDERLINE,
    RichFormatAction.BOLD,
    RichFormatAction.ITALIC,
    RichFormatAction.CODE
)

internal val inlineActionSet = setOf(
    RichFormatAction.BOLD,
    RichFormatAction.ITALIC,
    RichFormatAction.UNDERLINE,
    RichFormatAction.STRIKETHROUGH,
    RichFormatAction.HIGHLIGHT,
    RichFormatAction.CODE
)

sealed interface RichBlock {
    data class Heading(val level: Int, val text: AnnotatedString) : RichBlock
    data class Paragraph(val text: AnnotatedString) : RichBlock
    data class BulletItem(val text: AnnotatedString) : RichBlock
    data class NumberedItem(val numberLabel: String, val text: AnnotatedString) : RichBlock
    data class ChecklistBlockItem(
        val checked: Boolean,
        val lineStartOffset: Int,
        val text: AnnotatedString
    ) : RichBlock
    data class Quote(val isCallout: Boolean, val text: AnnotatedString) : RichBlock
    data class CodeBlock(val code: String) : RichBlock
    data object Divider : RichBlock
    data class Table(val data: MarkdownTableData) : RichBlock
    data class Image(val alt: String, val path: String, val startOffset: Int) : RichBlock
    data class ToggleBlock(
        val title: AnnotatedString,
        val rawTitle: String,
        val bodyBlocks: List<RichBlock>,
        val startOffset: Int
    ) : RichBlock
}

internal enum class InlineKind {
    BOLD_ITALIC, BOLD, ITALIC, UNDERLINE, STRIKETHROUGH, CODE, HIGHLIGHT
}

internal data class InlineSpan(
    val kind: InlineKind,
    val openTag: String,
    val closeTag: String,
    val rawStart: Int,
    val innerStart: Int,
    val innerEnd: Int,
    val rawEnd: Int
)
