package com.example.data.model

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

internal object RichTextInlineEditingCodec {

    private val linePrefixRegex = Regex(
        """^(### |## |# |- \[[ xX]] |- |\* |• |\d+\. |> 💡 |> )"""
    )

    fun applyRichAction(value: TextFieldValue, action: RichFormatAction): TextFieldValue {
        return when (action) {
            RichFormatAction.BOLD -> toggleInlineWrap(value, "**", "**", isBold = true)
            RichFormatAction.ITALIC -> toggleItalicWrap(value)
            RichFormatAction.UNDERLINE -> toggleInlineWrap(value, "<u>", "</u>")
            RichFormatAction.STRIKETHROUGH -> toggleInlineWrap(value, "~~", "~~")
            RichFormatAction.CODE -> toggleInlineWrap(value, "`", "`")
            RichFormatAction.HIGHLIGHT -> toggleInlineWrap(value, "==", "==")
            RichFormatAction.PARAGRAPH -> applyLinePrefix(value, targetPrefix = "", toggleOffIfSame = false)
            RichFormatAction.H1 -> applyLinePrefix(value, targetPrefix = "# ", toggleOffIfSame = true)
            RichFormatAction.H2 -> applyLinePrefix(value, targetPrefix = "## ", toggleOffIfSame = true)
            RichFormatAction.H3 -> applyLinePrefix(value, targetPrefix = "### ", toggleOffIfSame = true)
            RichFormatAction.BULLET_LIST -> applyLinePrefix(value, targetPrefix = "- ", toggleOffIfSame = true)
            RichFormatAction.NUMBERED_LIST -> applyNumberedList(value)
            RichFormatAction.CHECKBOX -> applyLinePrefix(value, targetPrefix = "- [ ] ", toggleOffIfSame = true)
            RichFormatAction.QUOTE -> applyLinePrefix(value, targetPrefix = "> ", toggleOffIfSame = true)
            RichFormatAction.CALLOUT -> applyLinePrefix(value, targetPrefix = "> 💡 ", toggleOffIfSame = true)
            RichFormatAction.CODE_BLOCK -> applyCodeBlock(value)
            RichFormatAction.DIVIDER -> insertDivider(value)
            RichFormatAction.TOGGLE_BLOCK -> applyToggleBlock(value)
            RichFormatAction.CLEAR_FORMATTING -> clearFormattingAtSelection(value)
        }
    }

    fun toggleFormatForEditor(
        value: TextFieldValue,
        action: RichFormatAction,
        pendingStyles: Set<RichFormatAction>
    ): EditorFormatOutcome {
        if (action !in inlineActionSet) {
            val next = applyRichAction(value, action)
            val nextPending = if (action == RichFormatAction.CLEAR_FORMATTING) emptySet() else pendingStyles
            return EditorFormatOutcome(next, nextPending)
        }

        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(0, text.length)

        if (start != end) {
            return EditorFormatOutcome(applyRichAction(value, action), pendingStyles)
        }

        val kind = kindForAction(action)
        if (action in pendingStyles && kind != null) {
            val endSpan = findSpanEndingAtCursor(text, start, kind)
            if (endSpan != null) {
                val exitCursor = (lineOffsetOf(text, start) + endSpan.rawEnd).coerceIn(0, text.length)
                return EditorFormatOutcome(
                    fieldValue = TextFieldValue(text, TextRange(exitCursor)),
                    pendingStyles = pendingStyles - action
                )
            }
        }

        if (kind != null && isCursorInsideInlineKind(text, start, kind)) {
            return EditorFormatOutcome(applyRichAction(value, action), pendingStyles - action)
        }

        if (start > 0 && start < text.length && isWordChar(text[start - 1]) && isWordChar(text[start])) {
            return EditorFormatOutcome(applyRichAction(value, action), pendingStyles)
        }

        val updatedPending = if (action in pendingStyles) pendingStyles - action else pendingStyles + action
        return EditorFormatOutcome(value, updatedPending)
    }

    private fun lineOffsetOf(text: String, cursor: Int): Int {
        if (cursor <= 0 || text.isEmpty()) return 0
        val searchFrom = (cursor - 1).coerceIn(0, text.length - 1)
        val nl = text.lastIndexOf('\n', searchFrom)
        return if (nl < 0) 0 else nl + 1
    }

    private fun findSpanEndingAtCursor(text: String, cursor: Int, kind: InlineKind): InlineSpan? {
        val lineStart = lineOffsetOf(text, cursor)
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        if (cursor < lineStart || cursor > lineEnd) return null
        val lineCursor = cursor - lineStart
        val spans = RichTextRenderingCodec.parseInlineSpans(text.substring(lineStart, lineEnd))
        return spans.firstOrNull { span ->
            matchesInlineKind(span.kind, kind) &&
                (lineCursor == span.innerEnd || lineCursor == span.rawEnd)
        }
    }

    private fun matchesInlineKind(spanKind: InlineKind, target: InlineKind): Boolean =
        spanKind == target ||
            (spanKind == InlineKind.BOLD_ITALIC && (target == InlineKind.BOLD || target == InlineKind.ITALIC))

    fun applyPendingStylesOnEdit(
        prevText: String,
        nextVal: TextFieldValue,
        pendingStyles: Set<RichFormatAction>
    ): EditorFormatOutcome {
        val nextText = nextVal.text
        if (nextText == prevText) {
            return EditorFormatOutcome(nextVal, pendingStyles)
        }

        var prefix = 0
        val minLen = kotlin.math.min(prevText.length, nextText.length)
        while (prefix < minLen && prevText[prefix] == nextText[prefix]) {
            prefix++
        }
        var suffix = 0
        while (suffix < (minLen - prefix) &&
            prevText[prevText.length - 1 - suffix] == nextText[nextText.length - 1 - suffix]
        ) {
            suffix++
        }

        val deletedLen = (prevText.length - suffix - prefix).coerceAtLeast(0)
        val insertEnd = (nextText.length - suffix).coerceIn(prefix, nextText.length)
        val inserted = nextText.substring(prefix, insertEnd)

        if (inserted.isEmpty() && deletedLen > 0) {
            val repaired = repairTextAfterDeletion(
                prevText = prevText,
                nextVal = nextVal,
                delStart = prefix,
                delEndPrev = prevText.length - suffix
            )
            return EditorFormatOutcome(repaired, pendingStyles)
        }

        if (inserted.contains('\n')) {
            if (inserted == "\n" && deletedLen == 0) {
                val prevLineStart = lineOffsetOf(prevText, prefix)
                val lineBeforeCursor = prevText.substring(prevLineStart, prefix)
                val continuationPrefix = when {
                    lineBeforeCursor.startsWith("- [ ] ") ||
                        lineBeforeCursor.startsWith("- [x] ") ||
                        lineBeforeCursor.startsWith("- [X] ") -> "- [ ] "
                    lineBeforeCursor.startsWith("- ") -> "- "
                    lineBeforeCursor.startsWith("* ") -> "* "
                    lineBeforeCursor.startsWith("• ") -> "• "
                    else -> {
                        val numMatch = RichTextRenderingCodec.numberedPrefixRegex.find(lineBeforeCursor)
                        if (numMatch != null && numMatch.range.first == 0) {
                            val currentNum = numMatch.groupValues[1].toIntOrNull() ?: 1
                            "${currentNum + 1}. "
                        } else {
                            null
                        }
                    }
                }
                if (continuationPrefix != null) {
                    val continuedText = nextText.substring(0, insertEnd) +
                        continuationPrefix +
                        nextText.substring(insertEnd)
                    val continuedCursor = (insertEnd + continuationPrefix.length)
                        .coerceIn(0, continuedText.length)
                    val cleaned = cleanupOrphanInlineMarkers(continuedText, continuedCursor)
                    return EditorFormatOutcome(cleaned, emptySet())
                }
            }
            val cleaned = cleanupOrphanInlineMarkers(nextText, nextVal.selection.max)
            return EditorFormatOutcome(cleaned, emptySet())
        }

        var workingText = nextText
        val workingInsertEnd = insertEnd
        var workingVal = nextVal
        if (deletedLen > 0 && inserted.isNotEmpty()) {
            val delEndPrev = prevText.length - suffix
            val prevLineStart = lineOffsetOf(prevText, prefix)
            val prevLineEnd = prevText.indexOf('\n', prefix).let { if (it < 0) prevText.length else it }
            if (delEndPrev <= prevLineEnd) {
                val prevLine = prevText.substring(prevLineStart, prevLineEnd)
                val clippedSpans = RichTextRenderingCodec.parseInlineSpans(prevLine)
                    .filter { span ->
                        val absRawStart = prevLineStart + span.rawStart
                        val absInnerStart = prevLineStart + span.innerStart
                        val absInnerEnd = prevLineStart + span.innerEnd
                        val absRawEnd = prevLineStart + span.rawEnd
                        absRawStart < prefix &&
                            absInnerStart <= prefix &&
                            absInnerEnd < delEndPrev &&
                            delEndPrev <= absRawEnd
                    }
                    .sortedByDescending { it.rawStart }

                if (clippedSpans.isNotEmpty()) {
                    var restoredClosing = ""
                    val nextLineEnd = workingText.indexOf('\n', workingInsertEnd).let { if (it < 0) workingText.length else it }
                    val tailAfterInsert = workingText.substring(workingInsertEnd, nextLineEnd)
                    for (span in clippedSpans) {
                        val expectedSoFar = restoredClosing
                        if (!tailAfterInsert.startsWith(expectedSoFar + span.closeTag)) {
                            restoredClosing += span.closeTag
                        }
                    }
                    if (restoredClosing.isNotEmpty()) {
                        workingText = workingText.substring(0, workingInsertEnd) +
                            restoredClosing +
                            workingText.substring(workingInsertEnd)
                        val oldSelMax = nextVal.selection.max.coerceIn(0, nextText.length)
                        val adjustedCursor = if (oldSelMax >= workingInsertEnd) {
                            (oldSelMax + restoredClosing.length).coerceIn(0, workingText.length)
                        } else {
                            oldSelMax.coerceIn(0, workingText.length)
                        }
                        workingVal = TextFieldValue(
                            text = workingText,
                            selection = TextRange(adjustedCursor),
                            composition = null
                        )
                    }
                }
            }
        }

        if (pendingStyles.isEmpty()) {
            val cleaned = if (deletedLen > 0) cleanupOrphanInlineMarkers(workingVal) else workingVal
            return EditorFormatOutcome(cleaned, emptySet())
        }

        if (inserted.isBlank()) {
            return EditorFormatOutcome(workingVal, pendingStyles)
        }

        val existingAtPoint = inspectActiveInlineActionsAtOffset(workingText, workingInsertEnd)
        val missingStyles = pendingStyles - existingAtPoint
        if (missingStyles.isEmpty()) {
            return EditorFormatOutcome(workingVal, pendingStyles)
        }

        val wrapped = wrapTextWithStyles(inserted, missingStyles)
        val leftText = workingText.substring(0, prefix)
        val rightText = workingText.substring(workingInsertEnd)
        val (mergedText, mergedCursor) = mergeSeamInlineMarkers(
            leftText = leftText,
            wrapped = wrapped,
            rightText = rightText,
            pendingStyles = missingStyles
        )
        return EditorFormatOutcome(
            fieldValue = TextFieldValue(
                text = mergedText,
                selection = TextRange(mergedCursor.coerceIn(0, mergedText.length)),
                composition = null
            ),
            pendingStyles = pendingStyles
        )
    }

    private fun inspectActiveInlineActionsAtOffset(text: String, offset: Int): Set<RichFormatAction> {
        val lineStart = lineOffsetOf(text, offset)
        val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
        if (offset < lineStart || offset > lineEnd) return emptySet()
        val lineCursor = offset - lineStart
        val spans = RichTextRenderingCodec.parseInlineSpans(text.substring(lineStart, lineEnd))
        val out = mutableSetOf<RichFormatAction>()
        for (span in spans) {
            if (lineCursor in span.innerStart..span.innerEnd) {
                when (span.kind) {
                    InlineKind.BOLD_ITALIC -> {
                        out.add(RichFormatAction.BOLD)
                        out.add(RichFormatAction.ITALIC)
                    }
                    InlineKind.BOLD -> out.add(RichFormatAction.BOLD)
                    InlineKind.ITALIC -> out.add(RichFormatAction.ITALIC)
                    InlineKind.UNDERLINE -> out.add(RichFormatAction.UNDERLINE)
                    InlineKind.STRIKETHROUGH -> out.add(RichFormatAction.STRIKETHROUGH)
                    InlineKind.CODE -> out.add(RichFormatAction.CODE)
                    InlineKind.HIGHLIGHT -> out.add(RichFormatAction.HIGHLIGHT)
                }
            }
        }
        return out
    }

    private fun repairTextAfterDeletion(
        prevText: String,
        nextVal: TextFieldValue,
        delStart: Int,
        delEndPrev: Int
    ): TextFieldValue {
        val nextText = nextVal.text
        val rawCursor = nextVal.selection.max.coerceIn(0, nextText.length)
        val delLen = delEndPrev - delStart

        if (delLen in 1..4) {
            val prevLineStart = lineOffsetOf(prevText, delStart)
            val prevLineEnd = prevText.indexOf('\n', delStart).let { if (it < 0) prevText.length else it }
                .coerceAtLeast(prevLineStart)
            if (delEndPrev <= prevLineEnd) {
                val prevLine = prevText.substring(prevLineStart, prevLineEnd)
                val spans = RichTextRenderingCodec.parseInlineSpans(prevLine)
                val hitSpan = spans.lastOrNull { span ->
                    val absRawStart = prevLineStart + span.rawStart
                    val absInnerStart = prevLineStart + span.innerStart
                    val absInnerEnd = prevLineStart + span.innerEnd
                    val absRawEnd = prevLineStart + span.rawEnd
                    val clippedClose = delStart >= absInnerEnd && delEndPrev <= absRawEnd && absInnerEnd < absRawEnd
                    val clippedOpen = delStart >= absRawStart && delEndPrev <= absInnerStart && absRawStart < absInnerStart
                    clippedClose || clippedOpen
                }
                if (hitSpan != null) {
                    val absRawStart = prevLineStart + hitSpan.rawStart
                    val absInnerStart = prevLineStart + hitSpan.innerStart
                    val absInnerEnd = prevLineStart + hitSpan.innerEnd
                    val absRawEnd = prevLineStart + hitSpan.rawEnd
                    val inner = prevText.substring(absInnerStart, absInnerEnd)
                    val updated = prevText.substring(0, absRawStart) + inner + prevText.substring(absRawEnd)
                    val targetCursor = if (delStart >= absInnerEnd) {
                        absRawStart + inner.length
                    } else {
                        absRawStart
                    }
                    return cleanupOrphanInlineMarkers(updated, targetCursor.coerceIn(0, updated.length))
                }
            }
        }

        val prevLineStart = lineOffsetOf(prevText, delStart)
        val prevLineEnd = prevText.indexOf('\n', delStart).let { if (it < 0) prevText.length else it }
            .coerceAtLeast(prevLineStart)
        val prevLine = prevText.substring(prevLineStart, prevLineEnd)

        val nextLineStart = lineOffsetOf(nextText, rawCursor)
        val nextLineEnd = nextText.indexOf('\n', nextLineStart).let { if (it < 0) nextText.length else it }
            .coerceAtLeast(nextLineStart)
        val nextLine = nextText.substring(nextLineStart, nextLineEnd)

        if (prevLine.trim() == "---" || prevLine.trim() == "***" || prevLine.trim().startsWith("```")) {
            if (nextLine.trim() != prevLine.trim() && nextLine.isNotEmpty() && delStart in prevLineStart..prevLineEnd) {
                val updated = nextText.removeRange(nextLineStart, nextLineEnd)
                return cleanupOrphanInlineMarkers(updated, nextLineStart)
            }
        }

        val prevPrefixMatch = linePrefixRegex.find(prevLine)
        if (prevPrefixMatch != null && prevPrefixMatch.range.first == 0) {
            val prefixLen = prevPrefixMatch.value.length
            if (delStart >= prevLineStart &&
                delStart < prevLineStart + prefixLen &&
                delEndPrev <= prevLineStart + prefixLen
            ) {
                val targetLineStart = lineOffsetOf(nextText, delStart.coerceIn(0, nextText.length))
                val targetLineEnd = nextText.indexOf('\n', targetLineStart).let { if (it < 0) nextText.length else it }
                    .coerceAtLeast(targetLineStart)
                val targetLine = nextText.substring(targetLineStart, targetLineEnd)
                val stillHasSamePrefix = linePrefixRegex.find(targetLine)?.value == prevPrefixMatch.value
                if (!stillHasSamePrefix) {
                    val cleanRemainder = prevLine.substring(prefixLen)
                    val rebuilt = nextText.substring(0, targetLineStart) + cleanRemainder + nextText.substring(targetLineEnd)
                    return cleanupOrphanInlineMarkers(rebuilt, targetLineStart)
                }
            }
        }

        if (delEndPrev > prevLineEnd && delEndPrev > delStart) {
            val endTouchOffset = (delEndPrev - 1).coerceIn(0, prevText.length)
            val endPrevLineStart = lineOffsetOf(prevText, endTouchOffset)
            val endPrevLineEnd = prevText.indexOf('\n', endTouchOffset).let { if (it < 0) prevText.length else it }
                .coerceAtLeast(endPrevLineStart)
            val endPrevLine = prevText.substring(endPrevLineStart, endPrevLineEnd)
            val endPrefixMatch = linePrefixRegex.find(endPrevLine)
            if (endPrefixMatch != null && endPrefixMatch.range.first == 0) {
                val pLen = endPrefixMatch.value.length
                val clipEndInEndPrefix = (delEndPrev - endPrevLineStart).coerceIn(0, pLen)
                if (clipEndInEndPrefix in 1 until pLen) {
                    val brokenPrefixTail = endPrevLine.substring(clipEndInEndPrefix, pLen)
                    val safeDelStart = delStart.coerceIn(0, nextText.length)
                    if (brokenPrefixTail.isNotEmpty() &&
                        safeDelStart + brokenPrefixTail.length <= nextText.length &&
                        nextText.startsWith(brokenPrefixTail, safeDelStart)
                    ) {
                        val rebuilt = nextText.removeRange(safeDelStart, safeDelStart + brokenPrefixTail.length)
                        return sanitizeDamagedLineMarkers(
                            prevText = prevText,
                            nextVal = TextFieldValue(rebuilt, TextRange(safeDelStart))
                        )
                    }
                }
            }
        }

        return sanitizeDamagedLineMarkers(
            prevText = prevText,
            nextVal = nextVal
        )
    }

    private fun sanitizeDamagedLineMarkers(
        prevText: String,
        nextVal: TextFieldValue
    ): TextFieldValue {
        val baseCleaned = cleanupOrphanInlineMarkers(nextVal)
        val text = baseCleaned.text
        var cur = baseCleaned.selection.max.coerceIn(0, text.length)
        val lineStart = lineOffsetOf(text, cur)
        val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            .coerceAtLeast(lineStart)
        var line = text.substring(lineStart, lineEnd)
        var lineCur = (cur - lineStart).coerceIn(0, line.length)

        fun removeRangeFromLine(start: Int, endExclusive: Int) {
            if (start < 0 || endExclusive <= start || endExclusive > line.length) return
            val removed = endExclusive - start
            line = line.removeRange(start, endExclusive)
            if (lineCur > start) {
                lineCur = (lineCur - removed).coerceAtLeast(start)
            }
        }

        val trimmedLine = line.trim()
        if ((trimmedLine == "--" && prevText.contains("---")) ||
            ((trimmedLine == "``" || trimmedLine == "`") && prevText.contains("```") && !prevText.lines().any { it.trim() == trimmedLine })
        ) {
            line = ""
            lineCur = 0
        }

        val halfTagRegex = Regex("""</u(?![>])|</(?![u>])|<u(?![>])""")
        while (true) {
            val m = halfTagRegex.find(line) ?: break
            removeRangeFromLine(m.range.first, m.range.last + 1)
        }
        if (prevText.contains("<u>") || prevText.contains("</u>")) {
            val clippedOpenEnd = Regex("""(?<![<])/u>|(?<![</])u>""")
            while (true) {
                val m = clippedOpenEnd.find(line) ?: break
                removeRangeFromLine(m.range.first, m.range.last + 1)
            }
        }

        if (prevText.contains("<u>") || prevText.contains("</u>")) {
            val openStack = ArrayDeque<Int>()
            val orphanCloseIndices = mutableListOf<Int>()
            var idx = 0
            while (idx < line.length) {
                when {
                    line.startsWith("<u>", idx) -> {
                        openStack.addLast(idx)
                        idx += 3
                    }
                    line.startsWith("</u>", idx) -> {
                        if (openStack.isNotEmpty()) {
                            openStack.removeLast()
                        } else {
                            orphanCloseIndices.add(idx)
                        }
                        idx += 4
                    }
                    else -> idx++
                }
            }
            val orphanRemovals = (openStack.map { it to (it + 3) } + orphanCloseIndices.map { it to (it + 4) })
                .sortedByDescending { it.first }
            for ((s, e) in orphanRemovals) {
                removeRangeFromLine(s, e)
            }
        }

        for ((tok, singleChar) in listOf("~~" to '~', "==" to '=')) {
            val countPrev = countOccurrences(prevText, tok)
            val countNow = countOccurrences(line, tok)
            if (countPrev % 2 == 0 && countNow % 2 == 1) {
                val idx = line.lastIndexOf(tok)
                if (idx >= 0) removeRangeFromLine(idx, idx + tok.length)
            }
            if (prevText.contains(tok) && !prevText.replace(tok, "").contains(singleChar)) {
                while (true) {
                    val badIdx = line.indices.firstOrNull { i ->
                        line[i] == singleChar &&
                            (i == 0 || line[i - 1] != singleChar) &&
                            (i + 1 >= line.length || line[i + 1] != singleChar)
                    } ?: break
                    removeRangeFromLine(badIdx, badIdx + 1)
                }
            }
        }
        if (!trimmedLine.startsWith("```")) {
            val countPrevCode = countOccurrences(prevText, "`")
            val countNowCode = countOccurrences(line, "`")
            if (countPrevCode % 2 == 0 && countNowCode % 2 == 1) {
                val idx = line.lastIndexOf('`')
                if (idx >= 0) removeRangeFromLine(idx, idx + 1)
            }
        }

        val prevHadAsteriskSyntax = RichTextRenderingCodec.parseInlineSpans(prevText).any { it.openTag.contains('*') } ||
            prevText.contains("**") || prevText.contains("***")
        if (prevHadAsteriskSyntax && line.contains('*') && trimmedLine != "***" && !line.startsWith("* ")) {
            val validSpans = RichTextRenderingCodec.parseInlineSpans(line)
            val protectedMask = BooleanArray(line.length)
            for (span in validSpans) {
                if (span.kind == InlineKind.CODE) {
                    for (k in span.rawStart until span.rawEnd.coerceAtMost(line.length)) {
                        protectedMask[k] = true
                    }
                } else {
                    for (k in span.rawStart until span.innerStart.coerceAtMost(line.length)) {
                        protectedMask[k] = true
                    }
                    for (k in span.innerEnd until span.rawEnd.coerceAtMost(line.length)) {
                        protectedMask[k] = true
                    }
                }
            }
            val orphanStars = line.indices.filter { k -> line[k] == '*' && !protectedMask[k] }
                .sortedDescending()
            for (starIdx in orphanStars) {
                removeRangeFromLine(starIdx, starIdx + 1)
            }
        }

        val out = text.substring(0, lineStart) + line + text.substring(lineEnd)
        if (out == nextVal.text) {
            return nextVal
        }
        cur = (lineStart + lineCur).coerceIn(0, out.length)
        return cleanupOrphanInlineMarkers(out, cur)
    }

    private fun countOccurrences(haystack: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var idx = haystack.indexOf(needle)
        while (idx >= 0) {
            count++
            idx = haystack.indexOf(needle, idx + needle.length)
        }
        return count
    }

    private fun wrapTextWithStyles(raw: String, styles: Set<RichFormatAction>): String {
        var result = raw
        for (style in inlineStyleOrder) {
            if (style !in styles) continue
            result = when (style) {
                RichFormatAction.CODE -> "`$result`"
                RichFormatAction.ITALIC -> "*$result*"
                RichFormatAction.BOLD -> "**$result**"
                RichFormatAction.UNDERLINE -> "<u>$result</u>"
                RichFormatAction.STRIKETHROUGH -> "~~$result~~"
                RichFormatAction.HIGHLIGHT -> "==$result=="
                else -> result
            }
        }
        return result
    }

    private fun mergeSeamInlineMarkers(
        leftText: String,
        wrapped: String,
        rightText: String,
        pendingStyles: Set<RichFormatAction>
    ): Pair<String, Int> {
        var left = leftText
        var mid = wrapped
        var right = rightText

        val outerToInnerPairs = listOf(
            RichFormatAction.HIGHLIGHT to ("==" to "=="),
            RichFormatAction.STRIKETHROUGH to ("~~" to "~~"),
            RichFormatAction.UNDERLINE to ("</u>" to "<u>"),
            RichFormatAction.CODE to ("`" to "`")
        )
        for ((style, pair) in outerToInnerPairs) {
            if (style in pendingStyles && left.endsWith(pair.first) && mid.startsWith(pair.second)) {
                left = left.dropLast(pair.first.length)
                mid = mid.drop(pair.second.length)
            }
        }

        val leftStars = left.takeLastWhile { it == '*' }.length
        val hasBold = RichFormatAction.BOLD in pendingStyles
        val hasItalic = RichFormatAction.ITALIC in pendingStyles
        var starsToStrip = 0
        if (hasBold && (leftStars == 2 || (leftStars == 3 && hasItalic))) {
            starsToStrip += 2
        }
        if (hasItalic && (leftStars == 1 || (leftStars == 3 && hasBold))) {
            starsToStrip += 1
        }
        if (starsToStrip > 0 && mid.startsWith("*".repeat(starsToStrip))) {
            left = left.dropLast(starsToStrip)
            mid = mid.drop(starsToStrip)
        }

        for ((style, pair) in outerToInnerPairs) {
            val closeLeft = if (style == RichFormatAction.UNDERLINE) "</u>" else pair.first
            val openRight = if (style == RichFormatAction.UNDERLINE) "<u>" else pair.second
            if (style in pendingStyles && mid.endsWith(closeLeft) && right.startsWith(openRight)) {
                mid = mid.dropLast(closeLeft.length)
                right = right.drop(openRight.length)
            }
        }

        val combined = left + mid + right
        val cursor = (left.length + mid.length).coerceIn(0, combined.length)
        return combined to cursor
    }

    private fun cleanupOrphanInlineMarkers(value: TextFieldValue): TextFieldValue {
        val cleaned = cleanupOrphanInlineMarkers(value.text, value.selection.max)
        return if (cleaned.text == value.text) value else cleaned
    }

    private fun cleanupOrphanInlineMarkers(text: String, cursor: Int): TextFieldValue {
        var out = text
        var cur = cursor
        val emptyShells = listOf("******", "****", "<u></u>", "~~~~", "====", "``")
        var changed = true
        while (changed) {
            changed = false
            for (shell in emptyShells) {
                val idx = out.indexOf(shell)
                if (idx >= 0) {
                    out = out.removeRange(idx, idx + shell.length)
                    if (cur > idx) cur = (cur - shell.length).coerceAtLeast(idx)
                    changed = true
                }
            }
        }
        return TextFieldValue(out, TextRange(cur.coerceIn(0, out.length)))
    }

    private fun kindForAction(action: RichFormatAction): InlineKind? = when (action) {
        RichFormatAction.BOLD -> InlineKind.BOLD
        RichFormatAction.ITALIC -> InlineKind.ITALIC
        RichFormatAction.UNDERLINE -> InlineKind.UNDERLINE
        RichFormatAction.STRIKETHROUGH -> InlineKind.STRIKETHROUGH
        RichFormatAction.HIGHLIGHT -> InlineKind.HIGHLIGHT
        RichFormatAction.CODE -> InlineKind.CODE
        else -> null
    }

    private fun isCursorInsideInlineKind(text: String, cursor: Int, kind: InlineKind): Boolean {
        val safeCursor = cursor.coerceIn(0, text.length)
        val lineStart = lineOffsetOf(text, safeCursor)
        val lineEnd = text.indexOf('\n', safeCursor).let { if (it < 0) text.length else it }
            .coerceAtLeast(lineStart)
        if (safeCursor < lineStart || safeCursor > lineEnd) return false
        val lineCursor = safeCursor - lineStart
        val spans = RichTextRenderingCodec.parseInlineSpans(text.substring(lineStart, lineEnd))
        return spans.any { matchesInlineKind(it.kind, kind) && lineCursor in it.innerStart..it.innerEnd }
    }

    private fun isWordChar(c: Char): Boolean =
        c.isLetterOrDigit() || c == '_' || c.category == CharCategory.NON_SPACING_MARK

    private fun normalizeInlineSelectionRange(text: String, rawStart: Int, rawEnd: Int): Pair<Int, Int> {
        var start = rawStart
        var end = rawEnd
        val startLineStart = lineOffsetOf(text, start)
        if (start == startLineStart) {
            val restOfLine = text.substring(startLineStart, text.indexOf('\n', startLineStart).let { if (it < 0) text.length else it })
            val prefixMatch = linePrefixRegex.find(restOfLine)
            if (prefixMatch != null && prefixMatch.range.first == 0) {
                val pEnd = startLineStart + prefixMatch.value.length
                if (pEnd < end) start = pEnd
            }
        }

        val startLineEnd = text.indexOf('\n', startLineStart).let { if (it < 0) text.length else it }
        val startLineSpans = RichTextRenderingCodec.parseInlineSpans(text.substring(startLineStart, startLineEnd))
        var expanded = true
        while (expanded) {
            expanded = false
            for (span in startLineSpans) {
                val absRawStart = startLineStart + span.rawStart
                val absInnerStart = startLineStart + span.innerStart
                val absRawEnd = startLineStart + span.rawEnd
                if (absRawStart < start && start == absInnerStart && end > absRawEnd) {
                    start = absRawStart
                    expanded = true
                    break
                }
            }
        }

        val endLineStart = lineOffsetOf(text, end)
        val endLineEnd = text.indexOf('\n', endLineStart).let { if (it < 0) text.length else it }
        val endLineSpans = RichTextRenderingCodec.parseInlineSpans(text.substring(endLineStart, endLineEnd))
        var trimmed = true
        while (trimmed) {
            trimmed = false
            for (span in endLineSpans) {
                val absRawStart = endLineStart + span.rawStart
                val absInnerStart = endLineStart + span.innerStart
                val absInnerEnd = endLineStart + span.innerEnd
                val absRawEnd = endLineStart + span.rawEnd
                if (absRawStart < start && absInnerStart <= start && end == absRawEnd && absInnerEnd < absRawEnd) {
                    end = absInnerEnd
                    trimmed = true
                    break
                }
            }
        }
        return start to end.coerceAtLeast(start)
    }

    private fun toggleInlineWrap(
        value: TextFieldValue,
        openTag: String,
        closeTag: String,
        isBold: Boolean = false
    ): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val start = rawSel.min.coerceIn(0, text.length)
        val end = rawSel.max.coerceIn(0, text.length)

        if (start == end) {
            if (start >= openTag.length && start + closeTag.length <= text.length &&
                text.substring(start - openTag.length, start) == openTag &&
                text.substring(start, start + closeTag.length) == closeTag
            ) {
                val updated = text.removeRange(start - openTag.length, start + closeTag.length)
                val newCursor = (start - openTag.length).coerceIn(0, updated.length)
                return TextFieldValue(updated, TextRange(newCursor))
            }

            val enclosingSpan = findEnclosingTagSpan(text, start, openTag, closeTag, isBold)
            if (enclosingSpan != null) {
                val (spanStart, spanEnd) = enclosingSpan
                val inner = text.substring(spanStart + openTag.length, spanEnd - closeTag.length)
                val updated = text.substring(0, spanStart) + inner + text.substring(spanEnd)
                val offsetInInner = (start - (spanStart + openTag.length)).coerceIn(0, inner.length)
                val newCursor = (spanStart + offsetInInner).coerceIn(0, updated.length)
                return TextFieldValue(updated, TextRange(newCursor))
            }

            if (start > 0 && start < text.length && isWordChar(text[start - 1]) && isWordChar(text[start])) {
                var wStart = start
                while (wStart > 0 && isWordChar(text[wStart - 1])) wStart--
                var wEnd = start
                while (wEnd < text.length && isWordChar(text[wEnd])) wEnd++
                val wordSel = TextFieldValue(text, TextRange(wStart, wEnd))
                val formattedWord = toggleInlineWrap(wordSel, openTag, closeTag, isBold)
                val shiftedCursor = if (formattedWord.text.length > text.length) {
                    start + openTag.length
                } else {
                    (start - openTag.length).coerceAtLeast(wStart)
                }.coerceIn(0, formattedWord.text.length)
                return TextFieldValue(formattedWord.text, TextRange(shiftedCursor))
            }

            val updated = text.substring(0, start) + openTag + closeTag + text.substring(end)
            return TextFieldValue(updated, TextRange(start + openTag.length))
        }

        val (normStart, normEnd) = normalizeInlineSelectionRange(text, start, end)
        if (normStart >= normEnd) {
            return toggleInlineWrap(TextFieldValue(text, TextRange(normStart)), openTag, closeTag, isBold)
        }
        val selected = text.substring(normStart, normEnd)
        if (selected.contains('\n')) {
            return applyInlineAcrossLines(text, normStart, normEnd, openTag, closeTag, isBold)
        }

        val wrappedOutside = normStart >= openTag.length &&
            normEnd + closeTag.length <= text.length &&
            text.substring(normStart - openTag.length, normStart) == openTag &&
            text.substring(normEnd, normEnd + closeTag.length) == closeTag
        if (wrappedOutside) {
            val updated = text.substring(0, normStart - openTag.length) + selected + text.substring(normEnd + closeTag.length)
            val newStart = normStart - openTag.length
            return TextFieldValue(updated, TextRange(newStart, newStart + selected.length))
        }

        val wrappedInside = selected.length >= openTag.length + closeTag.length &&
            selected.startsWith(openTag) &&
            selected.endsWith(closeTag)
        if (wrappedInside) {
            val unwrapped = selected.substring(openTag.length, selected.length - closeTag.length)
            val updated = text.substring(0, normStart) + unwrapped + text.substring(normEnd)
            return TextFieldValue(updated, TextRange(normStart, normStart + unwrapped.length))
        }

        val enclosing = findEnclosingTagSpan(text, normStart, openTag, closeTag, isBold)
        if (enclosing != null && enclosing.first <= normStart && normEnd <= enclosing.second) {
            val (spanStart, spanEnd) = enclosing
            val inner = text.substring(spanStart + openTag.length, spanEnd - closeTag.length)
            val updated = text.substring(0, spanStart) + inner + text.substring(spanEnd)
            val newStart = (normStart - openTag.length).coerceIn(spanStart, updated.length)
            val newEnd = (normEnd - openTag.length).coerceIn(newStart, updated.length)
            return TextFieldValue(updated, TextRange(newStart, newEnd))
        }

        val cleanSelected = if (openTag == closeTag) {
            selected.replace(openTag, "")
        } else {
            selected.replace(openTag, "").replace(closeTag, "")
        }
        val updated = text.substring(0, normStart) + openTag + cleanSelected + closeTag + text.substring(normEnd)
        return TextFieldValue(
            text = updated,
            selection = TextRange(normStart + openTag.length, normStart + openTag.length + cleanSelected.length)
        )
    }

    private fun applyInlineAcrossLines(
        text: String,
        selStart: Int,
        selEnd: Int,
        openTag: String,
        closeTag: String,
        isBold: Boolean,
        isItalic: Boolean = false
    ): TextFieldValue {
        val rawSlice = text.substring(selStart, selEnd)
        val lines = rawSlice.split('\n')
        val outLines = lines.mapIndexed { idx, part ->
            val trimmed = part.trim()
            if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***" || trimmed.startsWith("```") || trimmed.startsWith("|")) {
                part
            } else {
                val atLineStart = idx > 0 || selStart == 0 || text[selStart - 1] == '\n'
                val prefixLen = if (atLineStart) {
                    linePrefixRegex.find(part)?.takeIf { it.range.first == 0 }?.value?.length ?: 0
                } else {
                    0
                }
                val prefix = part.substring(0, prefixLen)
                val body = part.substring(prefixLen)
                if (body.isEmpty()) {
                    part
                } else {
                    val subVal = TextFieldValue(body, TextRange(0, body.length))
                    val res = if (isItalic) toggleItalicWrap(subVal) else toggleInlineWrap(subVal, openTag, closeTag, isBold)
                    prefix + res.text
                }
            }
        }
        val replaced = outLines.joinToString("\n")
        val updated = text.substring(0, selStart) + replaced + text.substring(selEnd)
        return TextFieldValue(updated, TextRange(selStart, (selStart + replaced.length).coerceIn(selStart, updated.length)))
    }

    private fun toggleItalicWrap(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val start = rawSel.min.coerceIn(0, text.length)
        val end = rawSel.max.coerceIn(0, text.length)

        fun hasSingleItalicAtBoundary(leftIdx: Int, rightIdx: Int): Boolean {
            var leftCount = 0
            var li = leftIdx - 1
            while (li >= 0 && text[li] == '*') {
                leftCount++
                li--
            }
            var rightCount = 0
            var ri = rightIdx
            while (ri < text.length && text[ri] == '*') {
                rightCount++
                ri++
            }
            return (leftCount % 2 == 1) && (rightCount % 2 == 1)
        }

        if (start == end) {
            if (hasSingleItalicAtBoundary(start, start)) {
                val updated = text.removeRange(start - 1, start + 1)
                return TextFieldValue(updated, TextRange((start - 1).coerceIn(0, updated.length)))
            }
            val enclosing = findEnclosingSingleAsteriskSpan(text, start)
            if (enclosing != null) {
                val (s, e) = enclosing
                val inner = text.substring(s + 1, e - 1)
                val updated = text.substring(0, s) + inner + text.substring(e)
                val rel = (start - (s + 1)).coerceIn(0, inner.length)
                return TextFieldValue(updated, TextRange((s + rel).coerceIn(0, updated.length)))
            }
            if (start > 0 && start < text.length && isWordChar(text[start - 1]) && isWordChar(text[start])) {
                var wStart = start
                while (wStart > 0 && isWordChar(text[wStart - 1])) wStart--
                var wEnd = start
                while (wEnd < text.length && isWordChar(text[wEnd])) wEnd++
                val res = toggleItalicWrap(TextFieldValue(text, TextRange(wStart, wEnd)))
                val shifted = if (res.text.length > text.length) start + 1 else (start - 1).coerceAtLeast(wStart)
                return TextFieldValue(res.text, TextRange(shifted.coerceIn(0, res.text.length)))
            }
            val updated = text.substring(0, start) + "**" + text.substring(end)
            return TextFieldValue(updated, TextRange(start + 1))
        }

        val (normStart, normEnd) = normalizeInlineSelectionRange(text, start, end)
        if (normStart >= normEnd) {
            return toggleItalicWrap(TextFieldValue(text, TextRange(normStart)))
        }
        val selected = text.substring(normStart, normEnd)
        if (selected.contains('\n')) {
            return applyInlineAcrossLines(text, normStart, normEnd, "*", "*", isBold = false, isItalic = true)
        }

        if (hasSingleItalicAtBoundary(normStart, normEnd)) {
            val updated = text.substring(0, normStart - 1) + selected + text.substring(normEnd + 1)
            return TextFieldValue(updated, TextRange(normStart - 1, normStart - 1 + selected.length))
        }

        val selSpans = RichTextRenderingCodec.parseInlineSpans(selected)
        val fullItalicSpan = selSpans.firstOrNull {
            (it.kind == InlineKind.ITALIC || it.kind == InlineKind.BOLD_ITALIC) &&
                it.rawStart == 0 && it.rawEnd == selected.length
        }
        if (fullItalicSpan != null) {
            val unwrapped = selected.substring(1, selected.length - 1)
            val updated = text.substring(0, normStart) + unwrapped + text.substring(normEnd)
            return TextFieldValue(updated, TextRange(normStart, normStart + unwrapped.length))
        }

        val enclosing = findEnclosingSingleAsteriskSpan(text, normStart)
        if (enclosing != null && enclosing.first <= normStart && normEnd <= enclosing.second) {
            val (s, e) = enclosing
            val inner = text.substring(s + 1, e - 1)
            val updated = text.substring(0, s) + inner + text.substring(e)
            val newStart = (normStart - 1).coerceIn(s, updated.length)
            val newEnd = (normEnd - 1).coerceIn(newStart, updated.length)
            return TextFieldValue(updated, TextRange(newStart, newEnd))
        }

        val italicSpansInSel = selSpans.filter { it.kind == InlineKind.ITALIC || it.kind == InlineKind.BOLD_ITALIC }
        var cleanSelected = selected
        if (italicSpansInSel.isNotEmpty()) {
            val covered = BooleanArray(selected.length)
            for (sp in italicSpansInSel) {
                for (k in sp.rawStart until sp.rawEnd.coerceAtMost(selected.length)) {
                    covered[k] = true
                }
            }
            val hasNonWs = selected.any { !it.isWhitespace() }
            val allAlreadyItalic = hasNonWs && selected.indices.all { selected[it].isWhitespace() || covered[it] }

            val starRemovals = italicSpansInSel
                .flatMap { listOf(it.rawStart, it.innerEnd) }
                .distinct()
                .sortedDescending()
            val sb = StringBuilder(selected)
            for (idx in starRemovals) {
                if (idx in 0 until sb.length && sb[idx] == '*') {
                    sb.deleteCharAt(idx)
                }
            }
            cleanSelected = sb.toString()

            if (allAlreadyItalic) {
                val updated = text.substring(0, normStart) + cleanSelected + text.substring(normEnd)
                return TextFieldValue(updated, TextRange(normStart, normStart + cleanSelected.length))
            }
        }

        val cleanSpans = RichTextRenderingCodec.parseInlineSpans(cleanSelected)
        val fullBold = cleanSpans.any { it.kind == InlineKind.BOLD && it.rawStart == 0 && it.rawEnd == cleanSelected.length }
        val wrapped = if (!fullBold && (cleanSelected.startsWith("**") || cleanSelected.endsWith("**"))) {
            wrapRunsSafelyWithItalic(cleanSelected)
        } else {
            "*$cleanSelected*"
        }
        val updated = text.substring(0, normStart) + wrapped + text.substring(normEnd)
        val selStart = if (wrapped.startsWith("*") && !cleanSelected.startsWith("**")) normStart + 1 else normStart
        val selEnd = if (wrapped.endsWith("*") && !cleanSelected.endsWith("**") && selStart > normStart) {
            normStart + wrapped.length - 1
        } else {
            normStart + wrapped.length
        }
        return TextFieldValue(updated, TextRange(selStart, selEnd.coerceIn(selStart, updated.length)))
    }

    private fun wrapRunsSafelyWithItalic(segment: String): String {
        val sb = StringBuilder(segment.length + 8)
        var idx = 0
        while (idx < segment.length) {
            val sub = segment.substring(idx)
            val m = RichTextRenderingCodec.firstInlineMatch(sub)
            if (m != null && m.rawStart == 0 && m.kind == InlineKind.BOLD) {
                sb.append("***").append(segment.substring(idx + 2, idx + m.innerEnd)).append("***")
                idx += m.rawEnd
            } else {
                val nextBold = if (m != null && m.kind == InlineKind.BOLD) idx + m.rawStart else segment.length
                val plain = segment.substring(idx, nextBold)
                if (plain.isNotBlank()) {
                    val leadWs = plain.takeWhile { it.isWhitespace() }
                    val trailWs = plain.takeLastWhile { it.isWhitespace() }
                    val core = plain.substring(leadWs.length, plain.length - trailWs.length)
                    sb.append(leadWs).append('*').append(core).append('*').append(trailWs)
                } else {
                    sb.append(plain)
                }
                idx = nextBold
            }
        }
        return sb.toString()
    }

    private fun findEnclosingTagSpan(
        text: String,
        cursor: Int,
        openTag: String,
        closeTag: String,
        isBold: Boolean
    ): Pair<Int, Int>? {
        val safeCursor = cursor.coerceIn(0, text.length)
        val lineStart = lineOffsetOf(text, safeCursor)
        val lineEnd = text.indexOf('\n', safeCursor).let { if (it < 0) text.length else it }
            .coerceAtLeast(lineStart)
        if (safeCursor < lineStart || safeCursor > lineEnd) return null
        val spans = RichTextRenderingCodec.parseInlineSpans(text.substring(lineStart, lineEnd))
        for (span in spans) {
            val absInnerStart = lineStart + span.innerStart
            val absInnerEnd = lineStart + span.innerEnd
            if (safeCursor in absInnerStart..absInnerEnd) {
                if (span.openTag == openTag && span.closeTag == closeTag && (!isBold || openTag == "**")) {
                    return (lineStart + span.rawStart) to (lineStart + span.rawEnd)
                }
                if (isBold && span.kind == InlineKind.BOLD_ITALIC) {
                    return (lineStart + span.rawStart) to (lineStart + span.rawEnd)
                }
            }
        }
        return null
    }

    private fun findEnclosingSingleAsteriskSpan(text: String, cursor: Int): Pair<Int, Int>? {
        val safeCursor = cursor.coerceIn(0, text.length)
        val lineStart = lineOffsetOf(text, safeCursor)
        val lineEnd = text.indexOf('\n', safeCursor).let { if (it < 0) text.length else it }
            .coerceAtLeast(lineStart)
        if (safeCursor < lineStart || safeCursor > lineEnd) return null
        val spans = RichTextRenderingCodec.parseInlineSpans(text.substring(lineStart, lineEnd))
        for (span in spans) {
            if (span.kind == InlineKind.ITALIC || span.kind == InlineKind.BOLD_ITALIC) {
                val absInnerStart = lineStart + span.innerStart
                val absInnerEnd = lineStart + span.innerEnd
                if (safeCursor in absInnerStart..absInnerEnd) {
                    return (lineStart + span.rawStart) to (lineStart + span.rawEnd)
                }
            }
        }
        return null
    }

    private fun applyLinePrefix(
        value: TextFieldValue,
        targetPrefix: String,
        toggleOffIfSame: Boolean
    ): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val selMin = rawSel.min.coerceIn(0, text.length)
        val selMax = rawSel.max.coerceIn(0, text.length)

        val blockStart = if (selMin == 0) 0 else text.lastIndexOf('\n', selMin - 1).let { if (it < 0) 0 else it + 1 }
        val blockEnd = text.indexOf('\n', selMax).let { if (it < 0) text.length else it }

        val slice = text.substring(blockStart, blockEnd)
        val lines = slice.split('\n')
        val allAlreadyHavePrefix = targetPrefix.isNotEmpty() && lines.all { it.startsWith(targetPrefix) }

        val updatedLines = lines.map { line ->
            val clean = stripLinePrefix(line)
            if (toggleOffIfSame && allAlreadyHavePrefix) {
                clean
            } else if (targetPrefix.isEmpty()) {
                clean
            } else {
                targetPrefix + clean
            }
        }
        val replacedSlice = updatedLines.joinToString("\n")
        val updatedText = text.substring(0, blockStart) + replacedSlice + text.substring(blockEnd)

        val delta = replacedSlice.length - slice.length
        val newCursor = if (selMin == selMax) {
            (selMax + delta).coerceIn(blockStart, (blockStart + replacedSlice.length).coerceAtMost(updatedText.length))
        } else {
            (blockStart + replacedSlice.length).coerceIn(0, updatedText.length)
        }
        val newStart = if (selMin == selMax) newCursor else blockStart
        return TextFieldValue(updatedText, TextRange(newStart, newCursor))
    }

    private fun applyNumberedList(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val selMin = rawSel.min.coerceIn(0, text.length)
        val selMax = rawSel.max.coerceIn(0, text.length)

        val blockStart = if (selMin == 0) 0 else text.lastIndexOf('\n', selMin - 1).let { if (it < 0) 0 else it + 1 }
        val blockEnd = text.indexOf('\n', selMax).let { if (it < 0) text.length else it }

        val slice = text.substring(blockStart, blockEnd)
        val lines = slice.split('\n')
        val allNumbered = lines.all { RichTextRenderingCodec.numberedPrefixRegex.containsMatchIn(it) }

        var startNum = 1
        if (!allNumbered && blockStart > 1) {
            val prevLineStart = text.lastIndexOf('\n', blockStart - 2).let { if (it < 0) 0 else it + 1 }
            val prevLine = text.substring(prevLineStart, blockStart - 1)
            val match = RichTextRenderingCodec.numberedPrefixRegex.find(prevLine)
            if (match != null) {
                startNum = (match.groupValues[1].toIntOrNull() ?: 0) + 1
            }
        }

        val updatedLines = lines.mapIndexed { idx, line ->
            val clean = stripLinePrefix(line)
            if (allNumbered) clean else "${startNum + idx}. $clean"
        }
        val replacedSlice = updatedLines.joinToString("\n")
        val updatedText = text.substring(0, blockStart) + replacedSlice + text.substring(blockEnd)
        val delta = replacedSlice.length - slice.length
        val newCursor = if (selMin == selMax) {
            (selMax + delta).coerceIn(blockStart, (blockStart + replacedSlice.length).coerceAtMost(updatedText.length))
        } else {
            blockStart + replacedSlice.length
        }
        val newStart = if (selMin == selMax) newCursor else blockStart
        return TextFieldValue(updatedText, TextRange(newStart, newCursor))
    }

    private fun applyCodeBlock(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val start = rawSel.min.coerceIn(0, text.length)
        val end = rawSel.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        return if (selected.isEmpty()) {
            val prefix = if (start > 0 && text[start - 1] != '\n') "\n" else ""
            val insert = "$prefix```\n\n```\n"
            val updated = text.substring(0, start) + insert + text.substring(end)
            val cursorPos = start + prefix.length + 4
            TextFieldValue(updated, TextRange(cursorPos))
        } else if (selected.startsWith("```\n") && selected.endsWith("\n```")) {
            val unwrapped = selected.removePrefix("```\n").removeSuffix("\n```")
            val updated = text.substring(0, start) + unwrapped + text.substring(end)
            TextFieldValue(updated, TextRange(start, start + unwrapped.length))
        } else {
            val wrap = "```\n$selected\n```"
            val updated = text.substring(0, start) + wrap + text.substring(end)
            TextFieldValue(updated, TextRange(start + 4, start + 4 + selected.length))
        }
    }

    private fun insertDivider(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.max.coerceIn(0, text.length)
        val needLeadingNewline = cursor > 0 && text[cursor - 1] != '\n'
        val insert = buildString {
            if (needLeadingNewline) append('\n')
            append("---\n")
        }
        val updated = text.substring(0, cursor) + insert + text.substring(cursor)
        return TextFieldValue(updated, TextRange((cursor + insert.length).coerceIn(0, updated.length)))
    }

    private fun applyToggleBlock(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val start = rawSel.min.coerceIn(0, text.length)
        val end = rawSel.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val prefix = if (start > 0 && text[start - 1] != '\n') "\n" else ""
        return if (selected.isEmpty()) {
            val insert = "$prefix>>> Section Title\nDetails...\n<<<\n"
            val updated = text.substring(0, start) + insert + text.substring(end)
            TextFieldValue(updated, TextRange(start + prefix.length + 4, start + prefix.length + 17))
        } else {
            val wrap = "$prefix>>> $selected\nDetails...\n<<<\n"
            val updated = text.substring(0, start) + wrap + text.substring(end)
            val bodyStart = start + prefix.length + 4 + selected.length + 1
            TextFieldValue(updated, TextRange(bodyStart, bodyStart + 10))
        }
    }

    private fun clearFormattingAtSelection(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val rawSel = value.selection
        val start = rawSel.min.coerceIn(0, text.length)
        val end = rawSel.max.coerceIn(0, text.length)
        if (start == end) {
            val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1).let { if (it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            val line = text.substring(lineStart, lineEnd)
            val cleaned = stripInlineTokens(stripLinePrefix(line))
            val updated = text.substring(0, lineStart) + cleaned + text.substring(lineEnd)
            val newCursor = (lineStart + cleaned.length).coerceIn(0, updated.length)
            return TextFieldValue(updated, TextRange(newCursor))
        } else {
            val selected = text.substring(start, end)
            val cleaned = selected.split('\n').joinToString("\n") { stripInlineTokens(stripLinePrefix(it)) }
            val updated = text.substring(0, start) + cleaned + text.substring(end)
            return TextFieldValue(updated, TextRange(start, start + cleaned.length))
        }
    }

    fun stripLinePrefix(line: String): String {
        val m = linePrefixRegex.find(line)
        return if (m != null && m.range.first == 0) line.substring(m.range.last + 1) else line
    }

    fun stripInlineTokens(text: String): String {
        return text
            .replace("<u>", "")
            .replace("</u>", "")
            .replace("**", "")
            .replace("~~", "")
            .replace("==", "")
            .replace(Regex("""(?<!\*)\*(?!\*)"""), "")
            .replace("`", "")
    }

    fun inspectActiveStyles(text: String, selection: TextRange): Set<RichFormatAction> {
        val active = mutableSetOf<RichFormatAction>()
        if (text.isEmpty()) return active
        val cursor = selection.max.coerceIn(0, text.length)
        val lineStart = lineOffsetOf(text, cursor)
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
            .coerceAtLeast(lineStart)
        val currentLine = text.substring(lineStart, lineEnd)

        when {
            currentLine.startsWith("### ") -> active.add(RichFormatAction.H3)
            currentLine.startsWith("## ") -> active.add(RichFormatAction.H2)
            currentLine.startsWith("# ") -> active.add(RichFormatAction.H1)
            currentLine.startsWith("- [ ] ") || currentLine.startsWith("- [x] ") || currentLine.startsWith("- [X] ") -> active.add(RichFormatAction.CHECKBOX)
            currentLine.startsWith("- ") || currentLine.startsWith("• ") -> active.add(RichFormatAction.BULLET_LIST)
            RichTextRenderingCodec.numberedPrefixRegex.containsMatchIn(currentLine) -> active.add(RichFormatAction.NUMBERED_LIST)
            currentLine.startsWith("> 💡 ") -> active.add(RichFormatAction.CALLOUT)
            currentLine.startsWith("> ") -> active.add(RichFormatAction.QUOTE)
        }

        val lineCursor = (cursor - lineStart).coerceIn(0, currentLine.length)
        if (cursor >= 2 && cursor + 2 <= text.length && text.substring(cursor - 2, cursor + 2) == "****") {
            active.add(RichFormatAction.BOLD)
        } else if (cursor >= 1 && cursor + 1 <= text.length &&
            text[cursor - 1] == '*' && text[cursor] == '*' &&
            !(cursor >= 2 && text[cursor - 2] == '*') &&
            !(cursor + 1 < text.length && text[cursor + 1] == '*')
        ) {
            active.add(RichFormatAction.ITALIC)
        }
        if (cursor >= 3 && cursor + 4 <= text.length && text.substring(cursor - 3, cursor + 4) == "<u></u>") {
            active.add(RichFormatAction.UNDERLINE)
        }
        if (cursor >= 2 && cursor + 2 <= text.length && text.substring(cursor - 2, cursor + 2) == "~~~~") {
            active.add(RichFormatAction.STRIKETHROUGH)
        }
        if (cursor >= 2 && cursor + 2 <= text.length && text.substring(cursor - 2, cursor + 2) == "====") {
            active.add(RichFormatAction.HIGHLIGHT)
        }
        if (cursor >= 1 && cursor + 1 <= text.length && text.substring(cursor - 1, cursor + 1) == "``") {
            active.add(RichFormatAction.CODE)
        }

        val inlineSpans = RichTextRenderingCodec.parseInlineSpans(currentLine)
        for (span in inlineSpans) {
            if (lineCursor in span.innerStart..span.innerEnd) {
                when (span.kind) {
                    InlineKind.BOLD_ITALIC -> {
                        active.add(RichFormatAction.BOLD)
                        active.add(RichFormatAction.ITALIC)
                    }
                    InlineKind.BOLD -> active.add(RichFormatAction.BOLD)
                    InlineKind.ITALIC -> active.add(RichFormatAction.ITALIC)
                    InlineKind.UNDERLINE -> active.add(RichFormatAction.UNDERLINE)
                    InlineKind.STRIKETHROUGH -> active.add(RichFormatAction.STRIKETHROUGH)
                    InlineKind.CODE -> active.add(RichFormatAction.CODE)
                    InlineKind.HIGHLIGHT -> active.add(RichFormatAction.HIGHLIGHT)
                }
            }
        }
        return active
    }
}
