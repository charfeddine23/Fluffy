package com.example.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppFontOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure Kotlin rich-text & Notion-style Markdown+ codec facade:
 * - Inline styles: **Bold**, *Italic*, <u>Underline</u>, ~~Strikethrough~~, `Code`, ==Highlight==
 * - Line/Block styles: # H1, ## H2, ### H3, - Bullet, 1. Numbered, - [ ] / - [x] Todo, > Quote, > 💡 Callout, ``` Code Block ```, --- Divider
 * - Markdown Pipe Tables & Inline Images: segmented cleanly via [splitPageIntoEditorSegments]
 * - Delegates inline/IME editing to [RichTextInlineEditingCodec] and visual rendering/parsing to [RichTextRenderingCodec].
 */
object RichTextCodec {

    const val OBLIQUE_SPAN_TAG = "fluffy_oblique_span"

    fun applyRichAction(value: TextFieldValue, action: RichFormatAction): TextFieldValue =
        RichTextInlineEditingCodec.applyRichAction(value, action)

    fun insertSnippetAtSelection(
        value: TextFieldValue,
        snippet: String,
        ensureNewLinePrefix: Boolean = false
    ): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val start = rawSel.min.coerceIn(0, text.length)
        val end = rawSel.max.coerceIn(0, text.length)
        val leading = if (ensureNewLinePrefix && start > 0 && text[start - 1] != '\n') "\n" else ""
        val inserted = leading + snippet
        val updated = text.substring(0, start) + inserted + text.substring(end)
        val nextCursor = (start + inserted.length).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(nextCursor))
    }

    data class StatusBadgePreset(
        val id: String,
        val emoji: String,
        val labelAr: String,
        val labelEn: String
    )

    val statusBadgePresets: List<StatusBadgePreset> = listOf(
        StatusBadgePreset("in_progress", "🟢", "قيد التنفيذ", "In Progress"),
        StatusBadgePreset("completed", "✅", "مكتمل", "Completed"),
        StatusBadgePreset("pending", "🟡", "قيد الانتظار", "Pending"),
        StatusBadgePreset("urgent", "🔴", "عاجل", "Urgent"),
        StatusBadgePreset("review", "🔵", "قيد المراجعة", "In Review"),
        StatusBadgePreset("paused", "⏸️", "متوقف مؤقتاً", "On Hold"),
        StatusBadgePreset("idea", "💡", "فكرة", "Idea"),
        StatusBadgePreset("cancelled", "⛔", "ملغي", "Cancelled")
    )

    fun buildStarRatingSnippet(stars: Int): String {
        val count = stars.coerceIn(1, 5)
        val filled = "★".repeat(count)
        val empty = "☆".repeat(5 - count)
        return "$filled$empty ($count/5) "
    }

    fun buildProgressBarSnippet(
        percent: Int,
        isArabic: Boolean,
        label: String = ""
    ): String {
        val clamped = percent.coerceIn(0, 100)
        val filledCount = ((clamped + 5) / 10).coerceIn(0, 10)
        val bar = "█".repeat(filledCount) + "░".repeat(10 - filledCount)
        val cleanLabel = label.trim().ifBlank { if (isArabic) "التقدم" else "Progress" }
        return "📊 $cleanLabel: [$bar] $clamped%\n"
    }

    fun buildStatusBadgeSnippet(emoji: String, label: String): String {
        val cleanLabel = label.trim().ifBlank { "Status" }
        val cleanEmoji = emoji.trim()
        return if (cleanEmoji.isNotEmpty()) "【$cleanEmoji $cleanLabel】 " else "【$cleanLabel】 "
    }

    fun buildInsertSnippet(
        type: InsertFeatureType,
        isArabic: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val locale = if (isArabic) Locale("ar") else Locale.US
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val timeStr = SimpleDateFormat("hh:mm a", locale).format(Date(nowMillis))
        return when (type) {
            InsertFeatureType.DATE_STAMP -> "📅 $dateStr"
            InsertFeatureType.TIME_STAMP -> "🕒 $timeStr"
            InsertFeatureType.DAILY_HEADER -> if (isArabic) {
                "## 📅 يومية $dateStr • $timeStr\n"
            } else {
                "## 📅 Entry $dateStr • $timeStr\n"
            }
            InsertFeatureType.STAR_RATING -> buildStarRatingSnippet(4)
            InsertFeatureType.PROGRESS_BAR -> buildProgressBarSnippet(60, isArabic)
            InsertFeatureType.STATUS_BADGE -> if (isArabic) {
                buildStatusBadgeSnippet("🟢", "قيد التنفيذ")
            } else {
                buildStatusBadgeSnippet("🟢", "In Progress")
            }
            InsertFeatureType.MEETING_TEMPLATE -> if (isArabic) {
                """
                ## 🤝 محضر اجتماع ($dateStr)
                - **الموضوع:** 
                - **الحضور:** 
                - **أهم النقاط:** 
                - [ ] المتابعة والتنفيذ
                """.trimIndent() + "\n"
            } else {
                """
                ## 🤝 Meeting Notes ($dateStr)
                - **Topic:** 
                - **Attendees:** 
                - **Key Points:** 
                - [ ] Action items
                """.trimIndent() + "\n"
            }
            InsertFeatureType.TOGGLE_BLOCK -> if (isArabic) {
                ">>> عنوان القسم القابل للطي\nاكتب التفاصيل هنا...\n<<<\n"
            } else {
                ">>> Collapsible Section\nWrite details here...\n<<<\n"
            }
            else -> ""
        }
    }

    private data class ImageLineMatch(
        val alt: String,
        val path: String,
        val startOffset: Int,
        val endOffset: Int
    )

    private fun parseAllImages(text: String, excludedTables: List<MarkdownTableData>): List<ImageLineMatch> {
        if (text.isBlank()) return emptyList()
        val lines = text.split('\n')
        val out = mutableListOf<ImageLineMatch>()
        var offsetAcc = 0
        var inCodeFence = false
        for (line in lines) {
            val lineStart = offsetAcc
            val lineEnd = (lineStart + line.length).coerceAtMost(text.length)
            offsetAcc += line.length + 1
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence) continue
            val insideTable = excludedTables.any { lineStart >= it.startOffset && lineEnd <= it.endOffset }
            if (insideTable) continue
            val m = RichTextRenderingCodec.imageLineRegex.matchEntire(trimmed)
            if (m != null) {
                val alt = m.groupValues[1]
                val path = m.groupValues[2].trim()
                if (path.isNotEmpty()) {
                    out.add(ImageLineMatch(alt = alt, path = path, startOffset = lineStart, endOffset = lineEnd))
                }
            }
        }
        return out
    }

    fun splitPageIntoEditorSegments(rawText: String): List<EditorPageSegment> {
        val tables = parseAllTables(rawText)
        val images = parseAllImages(rawText, tables)
        if (tables.isEmpty() && images.isEmpty()) {
            return listOf(EditorPageSegment.TextSegment(0, rawText.length, rawText))
        }
        data class BlockSpan(
            val startOffset: Int,
            val endOffset: Int,
            val buildSegment: () -> EditorPageSegment
        )
        val orderedBlocks = mutableListOf<BlockSpan>()
        tables.forEachIndexed { idx, table ->
            orderedBlocks.add(
                BlockSpan(table.startOffset, table.endOffset) {
                    EditorPageSegment.TableSegment(idx, table)
                }
            )
        }
        images.forEachIndexed { idx, img ->
            orderedBlocks.add(
                BlockSpan(img.startOffset, img.endOffset) {
                    EditorPageSegment.ImageSegment(
                        index = idx,
                        alt = img.alt,
                        path = img.path,
                        startOffset = img.startOffset,
                        endOffset = img.endOffset
                    )
                }
            )
        }
        orderedBlocks.sortBy { it.startOffset }

        val segments = mutableListOf<EditorPageSegment>()
        var cursor = 0
        orderedBlocks.forEachIndexed { idx, block ->
            val segStart = cursor.coerceIn(0, rawText.length)
            val segEnd = block.startOffset.coerceIn(segStart, rawText.length)
            val rawSlice = rawText.substring(segStart, segEnd)
            val trimmedDisplay = if (rawSlice.endsWith('\n')) rawSlice.dropLast(1) else rawSlice
            if (trimmedDisplay.isNotEmpty() || idx == 0) {
                segments.add(EditorPageSegment.TextSegment(segStart, segEnd, trimmedDisplay))
            }
            segments.add(block.buildSegment())
            cursor = block.endOffset
            if (cursor < rawText.length && rawText[cursor] == '\n') {
                cursor++
            }
        }
        val tailStart = cursor.coerceIn(0, rawText.length)
        val tailText = rawText.substring(tailStart)
        segments.add(EditorPageSegment.TextSegment(tailStart, rawText.length, tailText))
        return segments
    }

    fun replaceSegmentInPage(
        rawText: String,
        segStart: Int,
        segEnd: Int,
        newSegmentText: String,
        hasTableBefore: Boolean,
        hasTableAfter: Boolean
    ): String {
        val safeStart = segStart.coerceIn(0, rawText.length)
        val safeEnd = segEnd.coerceIn(safeStart, rawText.length)
        val prefix = rawText.substring(0, safeStart)
        val suffix = rawText.substring(safeEnd)
        val leadingSep = if (hasTableBefore && newSegmentText.isNotEmpty() && !prefix.endsWith("\n")) "\n" else ""
        val trailingSep = if (hasTableAfter && newSegmentText.isNotEmpty() && !suffix.startsWith("\n")) "\n" else ""
        return prefix + leadingSep + newSegmentText + trailingSep + suffix
    }

    fun toggleFormatForEditor(
        value: TextFieldValue,
        action: RichFormatAction,
        pendingStyles: Set<RichFormatAction>
    ): EditorFormatOutcome = RichTextInlineEditingCodec.toggleFormatForEditor(value, action, pendingStyles)

    fun applyPendingStylesOnEdit(
        prevText: String,
        nextVal: TextFieldValue,
        pendingStyles: Set<RichFormatAction>
    ): EditorFormatOutcome = RichTextInlineEditingCodec.applyPendingStylesOnEdit(prevText, nextVal, pendingStyles)

    fun stripLinePrefix(line: String): String = RichTextInlineEditingCodec.stripLinePrefix(line)

    fun stripInlineTokens(text: String): String = RichTextInlineEditingCodec.stripInlineTokens(text)

    fun stripFormattingForPreview(raw: String): String {
        if (raw.isBlank()) return ""
        val lines = raw.split('\n')
        val out = mutableListOf<String>()
        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.startsWith("```")) {
                i++
                continue
            }
            if (trimmed == "---" || trimmed == "***") {
                i++
                continue
            }
            if (trimmed.startsWith("|") && i + 1 < lines.size &&
                RichTextRenderingCodec.tableDividerRegex.matches(lines[i + 1].trim())
            ) {
                val tableRows = mutableListOf<String>()
                var j = i
                while (j < lines.size && lines[j].trim().startsWith("|")) {
                    val rowStr = lines[j].trim()
                    if (!RichTextRenderingCodec.tableDividerRegex.matches(rowStr)) {
                        val cells = RichTextRenderingCodec.parsePipeRow(rowStr).filter { it.isNotBlank() }
                        if (cells.isNotEmpty()) {
                            tableRows.add(cells.joinToString(" | "))
                        }
                    }
                    j++
                }
                if (tableRows.isNotEmpty()) {
                    out.add(tableRows.joinToString(" • "))
                }
                i = j
                continue
            }
            val imgMatch = RichTextRenderingCodec.imageLineRegex.matchEntire(trimmed)
            if (imgMatch != null) {
                val alt = imgMatch.groupValues[1].trim()
                out.add(if (alt.isNotEmpty() && alt != "Image") "🖼️ $alt" else "🖼️ Image")
                i++
                continue
            }
            val cleanedLine = when {
                trimmed.startsWith(">>> ") -> "▾ " + stripInlineTokens(trimmed.drop(4))
                trimmed == "<<<" -> ""
                trimmed.startsWith("- [x] ", ignoreCase = true) -> "☑ " + stripInlineTokens(trimmed.drop(6))
                trimmed.startsWith("- [ ] ") -> "☐ " + stripInlineTokens(trimmed.drop(6))
                trimmed.startsWith("> 💡 ") -> "💡 " + stripInlineTokens(trimmed.drop(5))
                trimmed.startsWith("> ") -> stripInlineTokens(trimmed.drop(2))
                trimmed.startsWith("### ") -> stripInlineTokens(trimmed.drop(4))
                trimmed.startsWith("## ") -> stripInlineTokens(trimmed.drop(3))
                trimmed.startsWith("# ") -> stripInlineTokens(trimmed.drop(2))
                trimmed.startsWith("- ") -> "• " + stripInlineTokens(trimmed.drop(2))
                else -> stripInlineTokens(lines[i])
            }
            if (cleanedLine.isNotEmpty() || trimmed != "<<<") {
                out.add(cleanedLine)
            }
            i++
        }
        return out.joinToString("\n").trim()
    }

    fun inspectActiveStyles(text: String, selection: TextRange): Set<RichFormatAction> =
        RichTextInlineEditingCodec.inspectActiveStyles(text, selection)

    fun serializeTable(rows: List<List<String>>): String {
        if (rows.isEmpty()) return ""
        val maxCols = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val norm = rows.map { row ->
            List(maxCols) { colIdx ->
                row.getOrElse(colIdx) { "" }
                    .replace("\n", " ")
                    .replace("|", "\\|")
                    .trim()
            }
        }
        val sb = StringBuilder()
        sb.append("| ").append(norm.first().joinToString(" | ")).append(" |\n")
        sb.append("| ").append(List(maxCols) { "---" }.joinToString(" | ")).append(" |")
        for (r in 1 until norm.size) {
            sb.append('\n')
            sb.append("| ").append(norm[r].joinToString(" | ")).append(" |")
        }
        return sb.toString()
    }

    fun parseAllTables(text: String): List<MarkdownTableData> {
        if (text.isBlank()) return emptyList()
        val lines = text.split('\n')
        val lineStarts = IntArray(lines.size)
        var acc = 0
        for (i in lines.indices) {
            lineStarts[i] = acc
            acc += lines[i].length + 1
        }

        val tables = mutableListOf<MarkdownTableData>()
        var i = 0
        while (i < lines.size) {
            val cur = lines[i].trim()
            if (cur.startsWith("|") && i + 1 < lines.size &&
                RichTextRenderingCodec.tableDividerRegex.matches(lines[i + 1].trim())
            ) {
                val startOffset = lineStarts[i]
                val headerCells = RichTextRenderingCodec.parsePipeRow(cur)
                val parsedRows = mutableListOf(headerCells)
                var j = i + 2
                while (j < lines.size && lines[j].trim().startsWith("|")) {
                    parsedRows.add(RichTextRenderingCodec.parsePipeRow(lines[j]))
                    j++
                }
                val lastLineIdx = j - 1
                val endOffset = (lineStarts[lastLineIdx] + lines[lastLineIdx].length).coerceAtMost(text.length)
                val maxCols = parsedRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                val normalizedRows = parsedRows.map { r ->
                    List(maxCols) { c -> r.getOrElse(c) { "" } }
                }
                tables.add(
                    MarkdownTableData(
                        rows = normalizedRows,
                        startOffset = startOffset,
                        endOffset = endOffset
                    )
                )
                i = j
            } else {
                i++
            }
        }
        return tables
    }

    fun insertTableAtSelection(
        text: String,
        selection: TextRange,
        tableMarkdown: String
    ): TextFieldValue {
        val cursor = selection.max.coerceIn(0, text.length)
        val leadingNewlines = when {
            cursor == 0 -> ""
            cursor >= 2 && text.substring(cursor - 2, cursor) == "\n\n" -> ""
            text[cursor - 1] == '\n' -> "\n"
            else -> "\n\n"
        }
        val trailingNewlines = when {
            cursor >= text.length -> "\n"
            text[cursor] == '\n' -> ""
            else -> "\n\n"
        }
        val insert = leadingNewlines + tableMarkdown + trailingNewlines
        val updated = text.substring(0, cursor) + insert + text.substring(cursor)
        val nextCursor = (cursor + insert.length).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(nextCursor))
    }

    fun replaceTableAtRange(
        text: String,
        startOffset: Int,
        endOffset: Int,
        tableMarkdown: String
    ): TextFieldValue {
        if (startOffset !in 0..text.length || endOffset !in startOffset..text.length) {
            return insertTableAtSelection(text, TextRange(text.length), tableMarkdown)
        }
        val needLeadingNl = startOffset > 0 && text[startOffset - 1] != '\n'
        val needTrailingNl = endOffset < text.length && text[endOffset] != '\n'
        val replacement = (if (needLeadingNl) "\n" else "") + tableMarkdown + (if (needTrailingNl) "\n" else "")
        val updated = text.substring(0, startOffset) + replacement + text.substring(endOffset)
        val nextCursor = (startOffset + replacement.length).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(nextCursor))
    }

    fun deleteTableAtRange(text: String, startOffset: Int, endOffset: Int): String {
        if (startOffset !in 0..text.length || endOffset !in startOffset..text.length) return text
        val cutStart = startOffset
        var cutEnd = endOffset
        while (cutEnd < text.length && text[cutEnd] == '\n' && (cutStart == 0 || text[cutStart - 1] == '\n')) {
            cutEnd++
        }
        return text.removeRange(cutStart, cutEnd).trimEnd('\n')
    }

    fun insertImageAtSelection(
        text: String,
        selection: TextRange,
        imagePath: String,
        alt: String = "Image"
    ): TextFieldValue {
        val cleanAlt = alt.replace("[", "").replace("]", "").replace("\n", " ").trim().ifEmpty { "Image" }
        val cleanPath = imagePath.replace("\n", "").replace("\r", "").trim()
        val markdown = "![$cleanAlt]($cleanPath)"
        return insertTableAtSelection(text, selection, markdown)
    }

    fun deleteImageAtRange(text: String, startOffset: Int, endOffset: Int): String =
        deleteTableAtRange(text, startOffset, endOffset)

    fun toggleChecklistLineAtOffset(text: String, lineStartOffset: Int): String {
        if (lineStartOffset !in 0..text.length) return text
        val sub = text.substring(lineStartOffset)
        return when {
            sub.startsWith("- [ ] ") -> text.substring(0, lineStartOffset) + "- [x] " + sub.drop(6)
            sub.startsWith("- [x] ") || sub.startsWith("- [X] ") -> text.substring(0, lineStartOffset) + "- [ ] " + sub.drop(6)
            else -> text
        }
    }

    fun decodeObliqueColor(raw: String, fallback: Color): Color =
        RichTextRenderingCodec.decodeObliqueColor(raw, fallback)

    fun renderInlineRichAnnotatedString(
        rawLine: String,
        accentColor: Color,
        isDark: Boolean,
        extraInnerStyle: SpanStyle? = null,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): AnnotatedString = RichTextRenderingCodec.renderInlineRichAnnotatedString(
        rawLine = rawLine,
        accentColor = accentColor,
        isDark = isDark,
        extraInnerStyle = extraInnerStyle,
        fontOption = fontOption
    )

    fun createRichVisualTransformation(
        accentColor: Color,
        metaColor: Color,
        isDark: Boolean,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): VisualTransformation = RichTextRenderingCodec.createRichVisualTransformation(
        accentColor = accentColor,
        metaColor = metaColor,
        isDark = isDark,
        fontOption = fontOption
    )

    internal fun transformForEditor(
        raw: String,
        accentColor: Color,
        metaColor: Color,
        isDark: Boolean,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): TransformedText = RichTextRenderingCodec.transformForEditor(
        raw = raw,
        accentColor = accentColor,
        metaColor = metaColor,
        isDark = isDark,
        fontOption = fontOption
    )

    fun parseRichBlocks(
        rawText: String,
        accentColor: Color,
        isDark: Boolean,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): List<RichBlock> = RichTextRenderingCodec.parseRichBlocks(
        rawText = rawText,
        accentColor = accentColor,
        isDark = isDark,
        fontOption = fontOption
    )
}
