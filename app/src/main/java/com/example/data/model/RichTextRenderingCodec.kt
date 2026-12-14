package com.example.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.EditorFontFamily

internal object RichTextRenderingCodec {

    val numberedPrefixRegex = Regex("""^(\d+)\. """)
    val tableDividerRegex = Regex("""^\|?(\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?$""")
    val imageLineRegex = Regex("""^!\[([^\]]*)\]\(([^)]+)\)$""")

    fun parsePipeRow(line: String): List<String> {
        val trimmed = line.trim().removePrefix("|").removeSuffix("|")
        val cells = mutableListOf<String>()
        val cur = StringBuilder()
        var idx = 0
        while (idx < trimmed.length) {
            val ch = trimmed[idx]
            if (ch == '\\' && idx + 1 < trimmed.length && trimmed[idx + 1] == '|') {
                cur.append('|')
                idx += 2
            } else if (ch == '|') {
                cells.add(cur.toString().trim())
                cur.setLength(0)
                idx++
            } else {
                cur.append(ch)
                idx++
            }
        }
        cells.add(cur.toString().trim())
        return cells
    }

    fun parseInlineSpans(line: String, baseOffset: Int = 0): List<InlineSpan> {
        val result = mutableListOf<InlineSpan>()
        var i = 0
        while (i < line.length) {
            when {
                line.startsWith("***", i) -> {
                    val close = findClosingTripleAsterisk(line, i + 3)
                    if (close >= 0) {
                        result.add(InlineSpan(InlineKind.BOLD_ITALIC, "***", "***", baseOffset + i, baseOffset + i + 3, baseOffset + close, baseOffset + close + 3))
                        result.addAll(parseInlineSpans(line.substring(i + 3, close), baseOffset + i + 3))
                        i = close + 3
                        continue
                    }
                    val closeBold = findClosingBold(line, i + 2)
                    if (closeBold >= 0) {
                        result.add(InlineSpan(InlineKind.BOLD, "**", "**", baseOffset + i, baseOffset + i + 2, baseOffset + closeBold, baseOffset + closeBold + 2))
                        result.addAll(parseInlineSpans(line.substring(i + 2, closeBold), baseOffset + i + 2))
                        i = closeBold + 2
                        continue
                    }
                }
                line.startsWith("**", i) -> {
                    val close = findClosingBold(line, i + 2)
                    if (close >= 0) {
                        result.add(InlineSpan(InlineKind.BOLD, "**", "**", baseOffset + i, baseOffset + i + 2, baseOffset + close, baseOffset + close + 2))
                        result.addAll(parseInlineSpans(line.substring(i + 2, close), baseOffset + i + 2))
                        i = close + 2
                        continue
                    }
                }
                line.startsWith("<u>", i) -> {
                    val close = line.indexOf("</u>", i + 3)
                    if (close >= 0) {
                        result.add(InlineSpan(InlineKind.UNDERLINE, "<u>", "</u>", baseOffset + i, baseOffset + i + 3, baseOffset + close, baseOffset + close + 4))
                        result.addAll(parseInlineSpans(line.substring(i + 3, close), baseOffset + i + 3))
                        i = close + 4
                        continue
                    }
                }
                line.startsWith("~~", i) -> {
                    val close = line.indexOf("~~", i + 2)
                    if (close >= 0) {
                        result.add(InlineSpan(InlineKind.STRIKETHROUGH, "~~", "~~", baseOffset + i, baseOffset + i + 2, baseOffset + close, baseOffset + close + 2))
                        result.addAll(parseInlineSpans(line.substring(i + 2, close), baseOffset + i + 2))
                        i = close + 2
                        continue
                    }
                }
                line.startsWith("==", i) -> {
                    val close = line.indexOf("==", i + 2)
                    if (close >= 0) {
                        result.add(InlineSpan(InlineKind.HIGHLIGHT, "==", "==", baseOffset + i, baseOffset + i + 2, baseOffset + close, baseOffset + close + 2))
                        result.addAll(parseInlineSpans(line.substring(i + 2, close), baseOffset + i + 2))
                        i = close + 2
                        continue
                    }
                }
                line[i] == '`' -> {
                    val close = line.indexOf('`', i + 1)
                    if (close >= 0) {
                        result.add(InlineSpan(InlineKind.CODE, "`", "`", baseOffset + i, baseOffset + i + 1, baseOffset + close, baseOffset + close + 1))
                        i = close + 1
                        continue
                    }
                }
                line[i] == '*' && !line.startsWith("**", i) -> {
                    val close = findClosingSingleAsterisk(line, i + 1)
                    if (close > i) {
                        result.add(InlineSpan(InlineKind.ITALIC, "*", "*", baseOffset + i, baseOffset + i + 1, baseOffset + close, baseOffset + close + 1))
                        result.addAll(parseInlineSpans(line.substring(i + 1, close), baseOffset + i + 1))
                        i = close + 1
                        continue
                    }
                }
            }
            i++
        }
        return result
    }

    private fun findClosingTripleAsterisk(line: String, from: Int): Int {
        var idx = from
        while (idx <= line.length - 3) {
            if (line.startsWith("***", idx)) return idx
            idx++
        }
        return -1
    }

    private fun findClosingBold(line: String, from: Int): Int {
        var idx = from
        var unmatchedSingle = false
        while (idx < line.length - 1) {
            if (line[idx] == '*') {
                var count = 0
                while (idx + count < line.length && line[idx + count] == '*') count++
                if (count == 1) {
                    unmatchedSingle = !unmatchedSingle
                    idx += 1
                    continue
                }
                if (count == 3 && unmatchedSingle) {
                    return idx + 1
                }
                return idx
            }
            idx++
        }
        return -1
    }

    private fun findClosingSingleAsterisk(line: String, from: Int): Int {
        var idx = from
        while (idx < line.length) {
            if (line[idx] == '*') {
                val nextIsAsterisk = idx + 1 < line.length && line[idx + 1] == '*'
                if (!nextIsAsterisk) return idx
                idx += 2
                continue
            }
            idx++
        }
        return -1
    }

    private fun encodeObliqueColor(color: Color): String =
        if (color == Color.Unspecified) "default" else color.value.toString()

    fun decodeObliqueColor(raw: String, fallback: Color): Color =
        if (raw == "default") fallback else raw.toULongOrNull()?.let { Color(it) } ?: fallback

    private fun spanStyleForKind(
        kind: InlineKind,
        accentColor: Color,
        isDark: Boolean,
        editorFontFamily: FontFamily = EditorFontFamily
    ): SpanStyle {
        return when (kind) {
            InlineKind.BOLD_ITALIC -> SpanStyle(
                fontFamily = editorFontFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSynthesis = FontSynthesis.All
            )
            InlineKind.BOLD -> SpanStyle(
                fontFamily = editorFontFamily,
                fontWeight = FontWeight.Bold,
                fontSynthesis = FontSynthesis.All
            )
            InlineKind.ITALIC -> SpanStyle(
                fontFamily = editorFontFamily,
                fontStyle = FontStyle.Italic,
                fontSynthesis = FontSynthesis.All
            )
            InlineKind.UNDERLINE -> SpanStyle(
                fontFamily = editorFontFamily,
                textDecoration = TextDecoration.Underline
            )
            InlineKind.STRIKETHROUGH -> SpanStyle(
                fontFamily = editorFontFamily,
                textDecoration = TextDecoration.LineThrough
            )
            InlineKind.CODE -> SpanStyle(
                fontFamily = FontFamily.Monospace,
                background = accentColor.copy(alpha = if (isDark) 0.24f else 0.14f),
                color = accentColor
            )
            InlineKind.HIGHLIGHT -> SpanStyle(
                fontFamily = editorFontFamily,
                background = Color(0xFFFBBF24).copy(alpha = if (isDark) 0.34f else 0.42f),
                fontWeight = FontWeight.Medium
            )
        }
    }

    private fun appendTextWithObliqueCheck(
        builder: AnnotatedString.Builder,
        text: String,
        style: SpanStyle?,
        fontOption: AppFontOption
    ) {
        if (text.isEmpty()) return
        if (style != null && style.fontStyle == FontStyle.Italic) {
            val runs = AppFontCatalog.splitObliqueRuns(text, fontOption)
            for (run in runs) {
                val outStart = builder.length
                builder.append(run.text)
                if (builder.length > outStart) {
                    if (run.needsObliqueSynthesis) {
                        builder.addStyle(
                            style.copy(fontStyle = FontStyle.Normal, color = Color.Transparent),
                            outStart,
                            builder.length
                        )
                        builder.addStringAnnotation(
                            tag = RichTextCodec.OBLIQUE_SPAN_TAG,
                            annotation = encodeObliqueColor(style.color),
                            start = outStart,
                            end = builder.length
                        )
                    } else {
                        builder.addStyle(style, outStart, builder.length)
                    }
                }
            }
            return
        }
        val outStart = builder.length
        builder.append(text)
        if (style != null && builder.length > outStart) {
            builder.addStyle(style, outStart, builder.length)
        }
    }

    fun renderInlineRichAnnotatedString(
        rawLine: String,
        accentColor: Color,
        isDark: Boolean,
        extraInnerStyle: SpanStyle? = null,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): AnnotatedString {
        val builder = AnnotatedString.Builder()
        appendInlineSegment(
            builder = builder,
            raw = rawLine,
            start = 0,
            end = rawLine.length,
            accentColor = accentColor,
            isDark = isDark,
            inheritedStyle = extraInnerStyle,
            fontOption = fontOption
        )
        return builder.toAnnotatedString()
    }

    private fun appendInlineSegment(
        builder: AnnotatedString.Builder,
        raw: String,
        start: Int,
        end: Int,
        accentColor: Color,
        isDark: Boolean,
        inheritedStyle: SpanStyle?,
        fontOption: AppFontOption
    ) {
        var cursor = start
        while (cursor < end) {
            val sub = raw.substring(cursor, end)
            val matched = firstInlineMatch(sub)
            if (matched == null) {
                val text = raw.substring(cursor, end)
                appendTextWithObliqueCheck(builder, text, inheritedStyle, fontOption)
                return
            }
            if (matched.rawStart > 0) {
                val plain = sub.substring(0, matched.rawStart)
                appendTextWithObliqueCheck(builder, plain, inheritedStyle, fontOption)
            }
            val kindStyle = spanStyleForKind(matched.kind, accentColor, isDark, fontOption.fontFamily)
            val merged = mergeInlineStyles(inheritedStyle, kindStyle)
            val absInnerStart = cursor + matched.innerStart
            val absInnerEnd = cursor + matched.innerEnd
            if (matched.kind == InlineKind.CODE) {
                val codeText = raw.substring(absInnerStart, absInnerEnd)
                appendTextWithObliqueCheck(builder, codeText, merged, fontOption)
            } else {
                appendInlineSegment(
                    builder = builder,
                    raw = raw,
                    start = absInnerStart,
                    end = absInnerEnd,
                    accentColor = accentColor,
                    isDark = isDark,
                    inheritedStyle = merged,
                    fontOption = fontOption
                )
            }
            cursor += matched.rawEnd
        }
    }

    private fun mergeInlineStyles(parent: SpanStyle?, child: SpanStyle): SpanStyle {
        if (parent == null) return child
        val pDeco = parent.textDecoration
        val cDeco = child.textDecoration
        val combinedDeco = when {
            pDeco != null && cDeco != null -> TextDecoration.combine(listOf(pDeco, cDeco))
            else -> cDeco ?: pDeco
        }
        return parent.merge(child).copy(textDecoration = combinedDeco)
    }

    fun firstInlineMatch(sub: String): InlineSpan? {
        var i = 0
        while (i < sub.length) {
            when {
                sub.startsWith("***", i) -> {
                    val close = findClosingTripleAsterisk(sub, i + 3)
                    if (close >= 0) return InlineSpan(InlineKind.BOLD_ITALIC, "***", "***", i, i + 3, close, close + 3)
                    val closeBold = findClosingBold(sub, i + 2)
                    if (closeBold >= 0) return InlineSpan(InlineKind.BOLD, "**", "**", i, i + 2, closeBold, closeBold + 2)
                }
                sub.startsWith("**", i) -> {
                    val close = findClosingBold(sub, i + 2)
                    if (close >= 0) return InlineSpan(InlineKind.BOLD, "**", "**", i, i + 2, close, close + 2)
                }
                sub.startsWith("<u>", i) -> {
                    val close = sub.indexOf("</u>", i + 3)
                    if (close >= 0) return InlineSpan(InlineKind.UNDERLINE, "<u>", "</u>", i, i + 3, close, close + 4)
                }
                sub.startsWith("~~", i) -> {
                    val close = sub.indexOf("~~", i + 2)
                    if (close >= 0) return InlineSpan(InlineKind.STRIKETHROUGH, "~~", "~~", i, i + 2, close, close + 2)
                }
                sub.startsWith("==", i) -> {
                    val close = sub.indexOf("==", i + 2)
                    if (close >= 0) return InlineSpan(InlineKind.HIGHLIGHT, "==", "==", i, i + 2, close, close + 2)
                }
                sub[i] == '`' -> {
                    val close = sub.indexOf('`', i + 1)
                    if (close >= 0) return InlineSpan(InlineKind.CODE, "`", "`", i, i + 1, close, close + 1)
                }
                sub[i] == '*' && !sub.startsWith("**", i) -> {
                    val close = findClosingSingleAsterisk(sub, i + 1)
                    if (close > i) return InlineSpan(InlineKind.ITALIC, "*", "*", i, i + 1, close, close + 1)
                }
            }
            i++
        }
        return null
    }

    fun createRichVisualTransformation(
        accentColor: Color,
        metaColor: Color,
        isDark: Boolean,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): VisualTransformation {
        return VisualTransformation { annotatedString ->
            transformForEditor(annotatedString.text, accentColor, metaColor, isDark, fontOption)
        }
    }

    fun transformForEditor(
        raw: String,
        accentColor: Color,
        metaColor: Color,
        isDark: Boolean,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): TransformedText {
        if (raw.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }

        val activeFontFamily = fontOption.fontFamily
        val sb = StringBuilder(raw.length)
        val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
        val obliqueAnnotations = mutableListOf<AnnotatedString.Range<String>>()
        val origToTrans = IntArray(raw.length + 1)
        val transToOrigList = ArrayList<Int>(raw.length + 1)
        var cursorOrig = 0

        fun advanceHidden(upToOrig: Int) {
            val clamped = upToOrig.coerceIn(cursorOrig, raw.length)
            while (cursorOrig < clamped) {
                origToTrans[cursorOrig] = sb.length
                cursorOrig++
            }
        }

        fun emitRawSlice(start: Int, end: Int, style: SpanStyle? = null) {
            advanceHidden(start)
            val sliceText = if (end > start) raw.substring(start, end) else ""
            if (style != null && style.fontStyle == FontStyle.Italic && sliceText.isNotEmpty()) {
                val runs = AppFontCatalog.splitObliqueRuns(sliceText, fontOption)
                var localOffset = start
                for (run in runs) {
                    val runTransStart = sb.length
                    for (k in run.text.indices) {
                        origToTrans[localOffset] = sb.length
                        sb.append(raw[localOffset])
                        transToOrigList.add(localOffset)
                        localOffset++
                    }
                    if (sb.length > runTransStart) {
                        if (run.needsObliqueSynthesis) {
                            spans.add(
                                AnnotatedString.Range(
                                    style.copy(fontStyle = FontStyle.Normal, color = Color.Transparent),
                                    runTransStart,
                                    sb.length
                                )
                            )
                            obliqueAnnotations.add(
                                AnnotatedString.Range(
                                    encodeObliqueColor(style.color),
                                    runTransStart,
                                    sb.length,
                                    RichTextCodec.OBLIQUE_SPAN_TAG
                                )
                            )
                        } else {
                            spans.add(AnnotatedString.Range(style, runTransStart, sb.length))
                        }
                    }
                }
                cursorOrig = end
                return
            }
            val transStart = sb.length
            for (idx in start until end) {
                origToTrans[idx] = sb.length
                sb.append(raw[idx])
                transToOrigList.add(idx)
            }
            cursorOrig = end
            if (style != null && sb.length > transStart) {
                spans.add(AnnotatedString.Range(style, transStart, sb.length))
            }
        }

        fun emitMappedReplacement(origStart: Int, origEnd: Int, display: String, style: SpanStyle? = null) {
            advanceHidden(origStart)
            val transStart = sb.length
            for (k in display.indices) {
                sb.append(display[k])
                transToOrigList.add(if (k == 0) origStart else origEnd)
            }
            for (idx in origStart until origEnd) {
                origToTrans[idx] = if (idx == origStart) transStart else sb.length
            }
            cursorOrig = origEnd
            if (style != null && sb.length > transStart) {
                spans.add(AnnotatedString.Range(style, transStart, sb.length))
            }
        }

        fun emitInlineWithOffsets(absStart: Int, absEnd: Int, inheritedStyle: SpanStyle?) {
            var pos = absStart
            while (pos < absEnd) {
                val sub = raw.substring(pos, absEnd)
                val match = firstInlineMatch(sub)
                if (match == null) {
                    emitRawSlice(pos, absEnd, inheritedStyle)
                    return
                }
                if (match.rawStart > 0) {
                    emitRawSlice(pos, pos + match.rawStart, inheritedStyle)
                }
                val kindStyle = spanStyleForKind(match.kind, accentColor, isDark, activeFontFamily)
                val merged = mergeInlineStyles(inheritedStyle, kindStyle)
                val openAbsStart = pos + match.rawStart
                val innerAbsStart = pos + match.innerStart
                val innerAbsEnd = pos + match.innerEnd
                val closeAbsEnd = pos + match.rawEnd

                advanceHidden(innerAbsStart)
                if (match.kind == InlineKind.CODE) {
                    emitRawSlice(innerAbsStart, innerAbsEnd, merged)
                } else {
                    emitInlineWithOffsets(innerAbsStart, innerAbsEnd, merged)
                }
                advanceHidden(closeAbsEnd)
                if (cursorOrig < openAbsStart) advanceHidden(openAbsStart)
                pos = closeAbsEnd
            }
        }

        var lineStart = 0
        var inCodeFence = false
        while (lineStart <= raw.length) {
            val nl = raw.indexOf('\n', lineStart)
            val lineEnd = if (nl < 0) raw.length else nl
            val line = raw.substring(lineStart, lineEnd)

            if (line.trim().startsWith("```")) {
                inCodeFence = !inCodeFence
                emitMappedReplacement(
                    lineStart,
                    lineEnd,
                    if (inCodeFence) "⟨ Code ⟩" else "⟨/⟩",
                    SpanStyle(
                        color = if (inCodeFence) accentColor.copy(alpha = 0.78f) else metaColor.copy(alpha = 0.45f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            } else if (inCodeFence) {
                emitRawSlice(
                    lineStart,
                    lineEnd,
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = accentColor.copy(alpha = if (isDark) 0.16f else 0.08f)
                    )
                )
            } else {
                when {
                    line.startsWith("### ") -> {
                        advanceHidden(lineStart + 4)
                        emitInlineWithOffsets(
                            lineStart + 4,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        )
                    }
                    line.startsWith("## ") -> {
                        advanceHidden(lineStart + 3)
                        emitInlineWithOffsets(
                            lineStart + 3,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = 20.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                    line.startsWith("# ") -> {
                        advanceHidden(lineStart + 2)
                        emitInlineWithOffsets(
                            lineStart + 2,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Black
                            )
                        )
                    }
                    line.startsWith("- [x] ") || line.startsWith("- [X] ") -> {
                        emitMappedReplacement(
                            lineStart,
                            lineStart + 6,
                            "☑ ",
                            SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)
                        )
                        emitInlineWithOffsets(
                            lineStart + 6,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                color = metaColor,
                                textDecoration = TextDecoration.LineThrough
                            )
                        )
                    }
                    line.startsWith("- [ ] ") -> {
                        emitMappedReplacement(
                            lineStart,
                            lineStart + 6,
                            "☐ ",
                            SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)
                        )
                        emitInlineWithOffsets(lineStart + 6, lineEnd, null)
                    }
                    line.startsWith("- ") -> {
                        emitMappedReplacement(
                            lineStart,
                            lineStart + 2,
                            "• ",
                            SpanStyle(color = accentColor, fontWeight = FontWeight.Black)
                        )
                        emitInlineWithOffsets(lineStart + 2, lineEnd, null)
                    }
                    line.startsWith("> 💡 ") -> {
                        emitMappedReplacement(
                            lineStart,
                            lineStart + 5,
                            "💡 ",
                            SpanStyle(color = accentColor)
                        )
                        emitInlineWithOffsets(
                            lineStart + 5,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontWeight = FontWeight.Medium,
                                background = accentColor.copy(alpha = if (isDark) 0.16f else 0.10f)
                            )
                        )
                    }
                    line.startsWith("> ") -> {
                        emitMappedReplacement(
                            lineStart,
                            lineStart + 2,
                            "┃ ",
                            SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)
                        )
                        emitInlineWithOffsets(
                            lineStart + 2,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSynthesis = FontSynthesis.All,
                                color = metaColor
                            )
                        )
                    }
                    line.startsWith(">>> ") -> {
                        emitMappedReplacement(
                            lineStart,
                            lineStart + 4,
                            "▾ ",
                            SpanStyle(color = accentColor, fontWeight = FontWeight.ExtraBold)
                        )
                        emitInlineWithOffsets(
                            lineStart + 4,
                            lineEnd,
                            SpanStyle(
                                fontFamily = activeFontFamily,
                                fontSynthesis = FontSynthesis.All,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        )
                    }
                    line.trim() == "<<<" -> {
                        emitMappedReplacement(
                            lineStart,
                            lineEnd,
                            "▴",
                            SpanStyle(color = metaColor.copy(alpha = 0.45f), fontSize = 11.sp)
                        )
                    }
                    line.trim() == "---" || line.trim() == "***" -> {
                        emitMappedReplacement(
                            lineStart,
                            lineEnd,
                            "────────────────────",
                            SpanStyle(color = metaColor.copy(alpha = 0.42f))
                        )
                    }
                    else -> {
                        val numMatch = numberedPrefixRegex.find(line)
                        if (numMatch != null) {
                            val prefixLen = numMatch.value.length
                            emitRawSlice(
                                lineStart,
                                lineStart + prefixLen,
                                SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)
                            )
                            emitInlineWithOffsets(lineStart + prefixLen, lineEnd, null)
                        } else {
                            emitInlineWithOffsets(lineStart, lineEnd, null)
                        }
                    }
                }
            }

            if (nl >= 0) {
                emitRawSlice(nl, nl + 1, null)
                lineStart = nl + 1
            } else {
                break
            }
        }

        advanceHidden(raw.length)
        origToTrans[raw.length] = sb.length
        transToOrigList.add(raw.length)
        val transToOrig = transToOrigList.toIntArray()

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safe = offset.coerceIn(0, raw.length)
                return origToTrans[safe].coerceIn(0, sb.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val safe = offset.coerceIn(0, sb.length)
                return transToOrig[safe].coerceIn(0, raw.length)
            }
        }

        val transformedAnnotated = AnnotatedString.Builder(sb.toString()).apply {
            spans.forEach { addStyle(it.item, it.start, it.end) }
            obliqueAnnotations.forEach { addStringAnnotation(it.tag, it.item, it.start, it.end) }
        }.toAnnotatedString()

        return TransformedText(transformedAnnotated, mapping)
    }

    fun parseRichBlocks(
        rawText: String,
        accentColor: Color,
        isDark: Boolean,
        fontOption: AppFontOption = AppFontCatalog.defaultFont
    ): List<RichBlock> {
        if (rawText.isBlank()) return emptyList()
        val lines = rawText.split('\n')
        val lineStarts = IntArray(lines.size)
        var offsetAcc = 0
        for (i in lines.indices) {
            lineStarts[i] = offsetAcc
            offsetAcc += lines[i].length + 1
        }

        val blocks = mutableListOf<RichBlock>()
        var i = 0
        while (i < lines.size) {
            val rawLine = lines[i]
            val trimmed = rawLine.trim()

            if (rawLine.startsWith(">>> ")) {
                val toggleTitleRaw = rawLine.drop(4).trim()
                val toggleStart = lineStarts[i]
                val bodyLines = mutableListOf<String>()
                var j = i + 1
                while (j < lines.size && lines[j].trim() != "<<<") {
                    bodyLines.add(lines[j])
                    j++
                }
                val bodyText = bodyLines.joinToString("\n")
                val nestedBlocks = if (bodyText.isNotBlank()) {
                    parseRichBlocks(bodyText, accentColor, isDark, fontOption)
                } else {
                    emptyList()
                }
                blocks.add(
                    RichBlock.ToggleBlock(
                        title = renderInlineRichAnnotatedString(toggleTitleRaw, accentColor, isDark, fontOption = fontOption),
                        rawTitle = toggleTitleRaw,
                        bodyBlocks = nestedBlocks,
                        startOffset = toggleStart
                    )
                )
                i = if (j < lines.size) j + 1 else j
                continue
            }

            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                var j = i + 1
                while (j < lines.size && !lines[j].trim().startsWith("```")) {
                    codeLines.add(lines[j])
                    j++
                }
                blocks.add(RichBlock.CodeBlock(codeLines.joinToString("\n")))
                i = if (j < lines.size) j + 1 else j
                continue
            }

            if (trimmed.startsWith("|") && i + 1 < lines.size && tableDividerRegex.matches(lines[i + 1].trim())) {
                val tableStart = lineStarts[i]
                val rows = mutableListOf(parsePipeRow(trimmed))
                var j = i + 2
                while (j < lines.size && lines[j].trim().startsWith("|")) {
                    rows.add(parsePipeRow(lines[j]))
                    j++
                }
                val lastIdx = j - 1
                val tableEnd = (lineStarts[lastIdx] + lines[lastIdx].length).coerceAtMost(rawText.length)
                val maxCols = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                val normalized = rows.map { r -> List(maxCols) { c -> r.getOrElse(c) { "" } } }
                blocks.add(RichBlock.Table(MarkdownTableData(normalized, tableStart, tableEnd)))
                i = j
                continue
            }

            val imgMatch = imageLineRegex.matchEntire(trimmed)
            if (imgMatch != null) {
                val alt = imgMatch.groupValues[1]
                val path = imgMatch.groupValues[2].trim()
                if (path.isNotEmpty()) {
                    blocks.add(RichBlock.Image(alt = alt, path = path, startOffset = lineStarts[i]))
                    i++
                    continue
                }
            }

            when {
                trimmed == "---" || trimmed == "***" -> {
                    blocks.add(RichBlock.Divider)
                }
                rawLine.startsWith("### ") -> {
                    blocks.add(
                        RichBlock.Heading(
                            3,
                            renderInlineRichAnnotatedString(rawLine.drop(4), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("## ") -> {
                    blocks.add(
                        RichBlock.Heading(
                            2,
                            renderInlineRichAnnotatedString(rawLine.drop(3), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("# ") -> {
                    blocks.add(
                        RichBlock.Heading(
                            1,
                            renderInlineRichAnnotatedString(rawLine.drop(2), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("- [x] ") || rawLine.startsWith("- [X] ") -> {
                    blocks.add(
                        RichBlock.ChecklistBlockItem(
                            checked = true,
                            lineStartOffset = lineStarts[i],
                            text = renderInlineRichAnnotatedString(rawLine.drop(6), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("- [ ] ") -> {
                    blocks.add(
                        RichBlock.ChecklistBlockItem(
                            checked = false,
                            lineStartOffset = lineStarts[i],
                            text = renderInlineRichAnnotatedString(rawLine.drop(6), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("- ") || rawLine.startsWith("• ") -> {
                    blocks.add(
                        RichBlock.BulletItem(
                            renderInlineRichAnnotatedString(rawLine.drop(2), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("> 💡 ") -> {
                    blocks.add(
                        RichBlock.Quote(
                            isCallout = true,
                            text = renderInlineRichAnnotatedString(rawLine.drop(5), accentColor, isDark, fontOption = fontOption)
                        )
                    )
                }
                rawLine.startsWith("> ") -> {
                    blocks.add(
                        RichBlock.Quote(
                            isCallout = false,
                            text = renderInlineRichAnnotatedString(
                                rawLine.drop(2),
                                accentColor,
                                isDark,
                                extraInnerStyle = SpanStyle(
                                    fontFamily = fontOption.fontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSynthesis = FontSynthesis.All
                                ),
                                fontOption = fontOption
                            )
                        )
                    )
                }
                else -> {
                    val numMatch = numberedPrefixRegex.find(rawLine)
                    if (numMatch != null) {
                        val numberLabel = "${numMatch.groupValues[1]}."
                        blocks.add(
                            RichBlock.NumberedItem(
                                numberLabel = numberLabel,
                                text = renderInlineRichAnnotatedString(
                                    rawLine.drop(numMatch.value.length),
                                    accentColor,
                                    isDark,
                                    fontOption = fontOption
                                )
                            )
                        )
                    } else if (rawLine.isNotEmpty()) {
                        blocks.add(
                            RichBlock.Paragraph(
                                renderInlineRichAnnotatedString(rawLine, accentColor, isDark, fontOption = fontOption)
                            )
                        )
                    } else {
                        blocks.add(RichBlock.Paragraph(AnnotatedString("")))
                    }
                }
            }
            i++
        }
        return blocks
    }
}
