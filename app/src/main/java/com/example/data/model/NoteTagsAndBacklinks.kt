package com.example.data.model

/**
 * Smart `#tag` extraction and `[[Wiki-Style Backlinks]]` codec for Fluffy Notes.
 */
object NoteTagExtractor {

    private val TAG_REGEX = Regex("""(?:^|(?<=[\s(\[{"'،,:;]))#([\p{L}\p{M}\p{N}_-]{1,32})""")
    private val HEX_COLOR_REGEX = Regex("""^[0-9a-fA-F]{3}([0-9a-fA-F]{3})?([0-9a-fA-F]{2})?$""")
    private val IMAGE_LINE_REGEX = Regex("""^!\[([^\]]*)\]\(([^)]+)\)$""")

    fun extractTagsFromText(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val seenLower = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        var inCodeFence = false

        for (rawLine in text.split('\n')) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence) continue
            if (IMAGE_LINE_REGEX.matches(trimmed)) continue

            // Strip internal Fluffy page-title tags before scanning
            val cleaned = rawLine.replace(Regex("""\[\[FLUFFY_PAGE_TITLE:.*?\]\]"""), "")
            TAG_REGEX.findAll(cleaned).forEach { match ->
                val rawTag = match.groupValues[1].trim('-', '_')
                if (rawTag.isEmpty()) return@forEach
                // Ignore 6/8-char pure hex color literals like #0F172A or #AABBCC
                val looksLikeHexColor = (rawTag.length == 6 || rawTag.length == 8) &&
                    HEX_COLOR_REGEX.matches(rawTag)
                if (looksLikeHexColor) return@forEach
                val lower = rawTag.lowercase()
                if (seenLower.add(lower)) {
                    result.add(rawTag)
                }
            }
        }
        return result
    }

    fun extractTags(note: NoteEntity): List<String> {
        val seenLower = LinkedHashSet<String>()
        val out = mutableListOf<String>()
        fun addAll(items: List<String>) {
            for (tag in items) {
                val lower = tag.lowercase()
                if (seenLower.add(lower)) out.add(tag)
            }
        }
        addAll(extractTagsFromText(note.title))
        NotePagesCodec.decodeDraftPages(note.content, note.pagesJson).forEach { page ->
            addAll(extractTagsFromText(page.title))
            addAll(extractTagsFromText(page.body))
        }
        ChecklistItem.jsonToList(note.checklistJson).forEach { item ->
            addAll(extractTagsFromText(item.text))
        }
        return out
    }

    fun hasTag(note: NoteEntity, tagName: String): Boolean {
        val target = tagName.trim().removePrefix("#").lowercase()
        if (target.isEmpty()) return false
        return extractTags(note).any { it.equals(target, ignoreCase = true) }
    }

    fun collectAllTags(notes: List<NoteEntity>): List<Pair<String, Int>> {
        val counts = LinkedHashMap<String, Pair<String, Int>>()
        for (note in notes) {
            if (note.isDeleted || note.isArchived) continue
            val tags = extractTags(note)
            for (tag in tags) {
                val key = tag.lowercase()
                val existing = counts[key]
                if (existing == null) {
                    counts[key] = tag to 1
                } else {
                    counts[key] = existing.first to (existing.second + 1)
                }
            }
        }
        return counts.values.sortedWith(
            compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() }
        )
    }
}

object NoteBacklinkCodec {

    private val BACKLINK_REGEX = Regex("""\[\[([^\]\n]{1,120})\]\]""")

    data class BacklinkQueryMatch(
        val bracketStartInSegment: Int,
        val cursorInSegment: Int,
        val query: String
    )

    fun extractOutgoingLinks(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val seenLower = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        BACKLINK_REGEX.findAll(text).forEach { match ->
            val inner = match.groupValues[1].trim()
            if (inner.isEmpty() || inner.startsWith("FLUFFY_PAGE_TITLE:")) return@forEach
            val key = inner.lowercase()
            if (seenLower.add(key)) {
                result.add(inner)
            }
        }
        return result
    }

    fun extractOutgoingLinks(note: NoteEntity): List<String> {
        val seenLower = LinkedHashSet<String>()
        val out = mutableListOf<String>()
        fun addAll(items: List<String>) {
            for (link in items) {
                val key = link.lowercase()
                if (seenLower.add(key)) out.add(link)
            }
        }
        addAll(extractOutgoingLinks(note.title))
        NotePagesCodec.decodeDraftPages(note.content, note.pagesJson).forEach { page ->
            addAll(extractOutgoingLinks(page.body))
        }
        ChecklistItem.jsonToList(note.checklistJson).forEach { item ->
            addAll(extractOutgoingLinks(item.text))
        }
        return out
    }

    fun resolveLinkedNotes(
        links: List<String>,
        currentNoteId: Long,
        allNotes: List<NoteEntity>
    ): List<Pair<String, NoteEntity?>> {
        val active = allNotes.filter { !it.isDeleted && it.id != currentNoteId }
        return links.map { rawLink ->
            val target = active.firstOrNull {
                it.title.trim().equals(rawLink.trim(), ignoreCase = true)
            }
            rawLink to target
        }
    }

    fun findIncomingBacklinks(
        currentNoteId: Long,
        currentNoteTitle: String,
        allNotes: List<NoteEntity>
    ): List<NoteEntity> {
        val cleanTitle = currentNoteTitle.trim()
        if (cleanTitle.isEmpty()) return emptyList()
        return allNotes.filter { candidate ->
            if (candidate.isDeleted || candidate.id == currentNoteId) return@filter false
            extractOutgoingLinks(candidate).any { it.trim().equals(cleanTitle, ignoreCase = true) }
        }
    }

    fun extractActiveBacklinkQuery(segText: String, cursorOffset: Int): BacklinkQueryMatch? {
        val safeCursor = cursorOffset.coerceIn(0, segText.length)
        val lineStart = if (safeCursor == 0) 0 else {
            val nl = segText.lastIndexOf('\n', safeCursor - 1)
            if (nl < 0) 0 else nl + 1
        }
        val beforeCursor = segText.substring(lineStart, safeCursor)
        val openIdx = beforeCursor.lastIndexOf("[[")
        if (openIdx < 0) return null
        val afterOpen = beforeCursor.substring(openIdx + 2)
        if (afterOpen.contains("]]") || afterOpen.startsWith("FLUFFY_PAGE_TITLE:")) return null
        if (afterOpen.length > 50) return null
        return BacklinkQueryMatch(
            bracketStartInSegment = lineStart + openIdx,
            cursorInSegment = safeCursor,
            query = afterOpen
        )
    }

    fun filterCandidateNotes(
        query: String,
        currentNoteId: Long,
        allNotes: List<NoteEntity>
    ): List<NoteEntity> {
        val q = query.trim().lowercase()
        return allNotes
            .filter { !it.isDeleted && !it.isArchived && it.id != currentNoteId && it.title.isNotBlank() }
            .filter { n -> q.isEmpty() || n.title.lowercase().contains(q) }
            .take(6)
    }
}
