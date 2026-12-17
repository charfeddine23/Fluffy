package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Toc
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.data.model.RichTextCodec
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppFontFamily
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr

// ---------------------------------------------------------------------------
// 1. Multi-step Undo / Redo Snapshot Controller
// ---------------------------------------------------------------------------

data class EditorPageSnapshot(
    val title: String,
    val pages: List<String>,
    val pageTitles: List<String>,
    val activePageIndex: Int
)

class EditorUndoRedoController(
    initial: EditorPageSnapshot,
    private val maxCapacity: Int = 40
) {
    private val past = mutableStateListOf<EditorPageSnapshot>()
    private val future = mutableStateListOf<EditorPageSnapshot>()
    var present by mutableStateOf(initial)
        private set

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun recordChange(next: EditorPageSnapshot) {
        if (next.title == present.title &&
            next.pages == present.pages &&
            next.pageTitles == present.pageTitles
        ) {
            return
        }
        past.add(present)
        if (past.size > maxCapacity) {
            past.removeAt(0)
        }
        present = next
        future.clear()
    }

    fun undo(): EditorPageSnapshot? {
        if (past.isEmpty()) return null
        future.add(present)
        val previous = past.removeAt(past.lastIndex)
        present = previous
        return previous
    }

    fun redo(): EditorPageSnapshot? {
        if (future.isEmpty()) return null
        past.add(present)
        val next = future.removeAt(future.lastIndex)
        present = next
        return next
    }
}

// ---------------------------------------------------------------------------
// 2. Cross-Page Find & Replace Logic + Bar
// ---------------------------------------------------------------------------

data class EditorTextMatch(
    val pageIndex: Int,
    val startOffset: Int,
    val endOffset: Int
)

fun findEditorMatches(pages: List<String>, query: String): List<EditorTextMatch> {
    if (query.isEmpty()) return emptyList()
    val out = mutableListOf<EditorTextMatch>()
    pages.forEachIndexed { pageIdx, body ->
        if (body.isEmpty()) return@forEachIndexed
        var searchFrom = 0
        while (searchFrom <= body.length - query.length) {
            val hit = body.indexOf(query, startIndex = searchFrom, ignoreCase = true)
            if (hit < 0) break
            out.add(EditorTextMatch(pageIdx, hit, hit + query.length))
            searchFrom = (hit + query.length).coerceAtLeast(hit + 1)
        }
    }
    return out
}

fun replaceSingleMatch(
    pages: List<String>,
    match: EditorTextMatch,
    replacement: String
): List<String> {
    if (match.pageIndex !in pages.indices) return pages
    val body = pages[match.pageIndex]
    val s = match.startOffset.coerceIn(0, body.length)
    val e = match.endOffset.coerceIn(s, body.length)
    val updated = body.substring(0, s) + replacement + body.substring(e)
    return pages.mapIndexed { idx, existing -> if (idx == match.pageIndex) updated else existing }
}

fun replaceAllMatches(
    pages: List<String>,
    query: String,
    replacement: String
): Pair<List<String>, Int> {
    if (query.isEmpty()) return pages to 0
    var totalCount = 0
    val updated = pages.map { body ->
        if (body.isEmpty()) {
            body
        } else {
            val sb = StringBuilder()
            var cursor = 0
            while (cursor <= body.length - query.length) {
                val hit = body.indexOf(query, startIndex = cursor, ignoreCase = true)
                if (hit < 0) break
                sb.append(body, cursor, hit)
                sb.append(replacement)
                cursor = hit + query.length
                totalCount++
            }
            if (cursor < body.length) sb.append(body, cursor, body.length)
            sb.toString()
        }
    }
    return updated to totalCount
}

@Composable
fun EditorFindReplaceBar(
    query: String,
    replaceText: String,
    matchCount: Int,
    activeMatchIndex: Int,
    isEditMode: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onQueryChange: (String) -> Unit,
    onReplaceTextChange: (String) -> Unit,
    onFindPrev: () -> Unit,
    onFindNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFontFamily = LocalAppFontFamily.current
    LiquidGlassCard(
        isDark = isDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(18.dp),
        borderWidth = 1.dp,
        testTag = "editor_find_bar",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_find_input"),
                        textStyle = TextStyle(
                            fontFamily = activeFontFamily,
                            fontSize = 13.5.sp,
                            color = textColor
                        ),
                        cursorBrush = SolidColor(accentColor),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text(
                                    text = if (isArabic) "ابحث في جميع الصفحات..." else "Find across pages...",
                                    fontSize = 13.sp,
                                    color = metaColor.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    )
                }

                // Match counter pill
                val counterText = if (query.isEmpty()) "0" else if (matchCount == 0) "0/0" else "${activeMatchIndex + 1}/$matchCount"
                Text(
                    text = counterText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (matchCount > 0) accentColor else metaColor,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("editor_find_counter")
                )

                SmallGlassIconPill(
                    icon = Icons.Default.KeyboardArrowUp,
                    contentDescription = if (isArabic) "النتيجة السابقة" else "Previous match",
                    enabled = matchCount > 0,
                    accentColor = accentColor,
                    textColor = textColor,
                    metaColor = metaColor,
                    onClick = onFindPrev,
                    testTag = "editor_find_prev"
                )
                SmallGlassIconPill(
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isArabic) "النتيجة التالية" else "Next match",
                    enabled = matchCount > 0,
                    accentColor = accentColor,
                    textColor = textColor,
                    metaColor = metaColor,
                    onClick = onFindNext,
                    testTag = "editor_find_next"
                )
                SmallGlassIconPill(
                    icon = Icons.Default.Close,
                    contentDescription = if (isArabic) "إغلاق البحث" else "Close find",
                    enabled = true,
                    accentColor = metaColor,
                    textColor = textColor,
                    metaColor = metaColor,
                    onClick = onClose,
                    testTag = "editor_find_close"
                )
            }

            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FindReplace,
                        contentDescription = null,
                        tint = metaColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        BasicTextField(
                            value = replaceText,
                            onValueChange = onReplaceTextChange,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_replace_input"),
                            textStyle = TextStyle(
                                fontFamily = activeFontFamily,
                                fontSize = 13.5.sp,
                                color = textColor
                            ),
                            cursorBrush = SolidColor(accentColor),
                            decorationBox = { inner ->
                                if (replaceText.isEmpty()) {
                                    Text(
                                        text = if (isArabic) "استبدال بـ..." else "Replace with...",
                                        fontSize = 13.sp,
                                        color = metaColor.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        )
                    }

                    SmallTextActionPill(
                        label = if (isArabic) "استبدال" else "Replace",
                        enabled = matchCount > 0,
                        accentColor = accentColor,
                        metaColor = metaColor,
                        isDark = isDark,
                        onClick = onReplaceOne,
                        testTag = "editor_replace_one"
                    )
                    SmallTextActionPill(
                        label = if (isArabic) "الكل" else "All",
                        enabled = matchCount > 0,
                        accentColor = accentColor,
                        metaColor = metaColor,
                        isDark = isDark,
                        onClick = onReplaceAll,
                        testTag = "editor_replace_all"
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallGlassIconPill(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (enabled) accentColor.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) textColor else metaColor.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SmallTextActionPill(
    label: String,
    enabled: Boolean,
    accentColor: Color,
    metaColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(CircleShape)
            .background(
                if (enabled) accentColor.copy(alpha = if (isDark) 0.24f else 0.16f)
                else metaColor.copy(alpha = 0.08f)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) accentColor else metaColor.copy(alpha = 0.45f)
        )
    }
}

// ---------------------------------------------------------------------------
// 3. Document Outline / Table of Contents
// ---------------------------------------------------------------------------

data class EditorOutlineEntry(
    val pageIndex: Int,
    val level: Int,
    val title: String,
    val isPageEntry: Boolean,
    val isToggleBlock: Boolean = false
)

fun extractDocumentOutline(
    pages: List<String>,
    pageTitles: List<String>,
    isArabic: Boolean
): List<EditorOutlineEntry> {
    val entries = mutableListOf<EditorOutlineEntry>()
    pages.forEachIndexed { pageIdx, body ->
        val pTitle = pageTitles.getOrElse(pageIdx) { "" }.trim()
        if (pages.size > 1 || pTitle.isNotEmpty()) {
            entries.add(
                EditorOutlineEntry(
                    pageIndex = pageIdx,
                    level = 0,
                    title = if (pTitle.isNotEmpty()) pTitle else if (isArabic) "صفحة ${pageIdx + 1}" else "Page ${pageIdx + 1}",
                    isPageEntry = true
                )
            )
        }
        var inCodeFence = false
        for (rawLine in body.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence) continue
            when {
                trimmed.startsWith("# ") -> {
                    val headingText = trimmed.removePrefix("# ").trim()
                    if (headingText.isNotEmpty()) {
                        entries.add(EditorOutlineEntry(pageIdx, level = 1, title = headingText, isPageEntry = false))
                    }
                }
                trimmed.startsWith("## ") -> {
                    val headingText = trimmed.removePrefix("## ").trim()
                    if (headingText.isNotEmpty()) {
                        entries.add(EditorOutlineEntry(pageIdx, level = 2, title = headingText, isPageEntry = false))
                    }
                }
                trimmed.startsWith("### ") -> {
                    val headingText = trimmed.removePrefix("### ").trim()
                    if (headingText.isNotEmpty()) {
                        entries.add(EditorOutlineEntry(pageIdx, level = 3, title = headingText, isPageEntry = false))
                    }
                }
                trimmed.startsWith(">>> ") -> {
                    val toggleTitle = trimmed.removePrefix(">>> ").trim()
                    if (toggleTitle.isNotEmpty()) {
                        entries.add(
                            EditorOutlineEntry(
                                pageIndex = pageIdx,
                                level = 2,
                                title = toggleTitle,
                                isPageEntry = false,
                                isToggleBlock = true
                            )
                        )
                    }
                }
            }
        }
    }
    return entries
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorOutlineBottomSheet(
    pages: List<String>,
    pageTitles: List<String>,
    currentPage: Int,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val entries = remember(pages, pageTitles, isArabic) {
        extractDocumentOutline(pages, pageTitles, isArabic)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBase = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val sheetCorner = 28.dp

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(sheetBase, fallbackAlpha = 1f),
        contentColor = textColor,
        shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .testTag("editor_outline_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Toc,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (isArabic) "فهرس المستند" else "Document Outline",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .adaptiveGlassButtonSurface(
                            shape = CircleShape,
                            isDark = isDark,
                            fallbackBackground = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                        )
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Close",
                        tint = metaColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) {
                            "أضف عناوين (# أو ##) أو أقساماً قابلة للطي لعرض الفهرس هنا"
                        } else {
                            "Add headings (# / ##) or toggle sections to see an outline here"
                        },
                        fontSize = 13.sp,
                        color = metaColor
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(entries) { entry ->
                        val isCurrent = entry.pageIndex == currentPage
                        val startIndent = when {
                            entry.isPageEntry -> 0.dp
                            entry.level == 1 -> 6.dp
                            entry.level == 2 -> 18.dp
                            else -> 30.dp
                        }
                        val badgeLabel = when {
                            entry.isPageEntry -> if (isArabic) "ص${entry.pageIndex + 1}" else "P${entry.pageIndex + 1}"
                            entry.isToggleBlock -> "▾"
                            else -> "H${entry.level}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = startIndent)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isCurrent && entry.isPageEntry) accentColor.copy(alpha = if (isDark) 0.22f else 0.13f)
                                    else if (isDark) Color.White.copy(alpha = 0.05f) else Color.White
                                )
                                .border(
                                    width = 0.9.dp,
                                    color = if (isCurrent && entry.isPageEntry) accentColor.copy(alpha = 0.45f) else metaColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onJumpToPage(entry.pageIndex)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = if (isDark) 0.20f else 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentColor
                                )
                            }
                            Text(
                                text = entry.title,
                                fontSize = if (entry.level <= 1 || entry.isPageEntry) 14.sp else 13.sp,
                                fontWeight = if (entry.isPageEntry || entry.level == 1) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isArabic) "ص ${entry.pageIndex + 1}" else "P${entry.pageIndex + 1}",
                                fontSize = 11.sp,
                                color = metaColor
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. `/` Slash Command Quick-Insert Palette
// ---------------------------------------------------------------------------

enum class SlashCommandId {
    ADD_IMAGE, SKETCH, TEMPLATE, POMODORO, H1, H2, H3, CHECKBOX, TOGGLE_BLOCK, TABLE, BULLET_LIST, NUMBERED_LIST,
    QUOTE, CALLOUT, CODE_BLOCK, DIVIDER, DATE_STAMP, TIME_STAMP, STATUS_BADGE, VOICE_MEMO, IMAGE_OCR
}

data class SlashCommandItem(
    val id: SlashCommandId,
    val keyword: String,
    val labelAr: String,
    val labelEn: String,
    val icon: ImageVector,
    val tint: Color
)

private val slashCommandsCatalog = listOf(
    SlashCommandItem(SlashCommandId.ADD_IMAGE, "image photo picture gallery add", "إضافة صورة", "Add Image", Icons.Default.AddPhotoAlternate, Color(0xFF38BDF8)),
    SlashCommandItem(SlashCommandId.SKETCH, "sketch draw canvas pen ink", "رسم يدوي", "Sketch", Icons.Default.Draw, Color(0xFFA855F7)),
    SlashCommandItem(SlashCommandId.TEMPLATE, "template preset structure layout", "قالب", "Template", Icons.Default.DashboardCustomize, Color(0xFF0EA5E9)),
    SlashCommandItem(SlashCommandId.POMODORO, "pomodoro timer focus clock", "مؤقت تركيز", "Pomodoro", Icons.Default.Timer, Color(0xFFF59E0B)),
    SlashCommandItem(SlashCommandId.H1, "h1 heading1 title", "عنوان 1", "Heading 1", Icons.Default.Title, Color(0xFF38BDF8)),
    SlashCommandItem(SlashCommandId.H2, "h2 heading2 subtitle", "عنوان 2", "Heading 2", Icons.Default.Title, Color(0xFF60A5FA)),
    SlashCommandItem(SlashCommandId.CHECKBOX, "todo task check checkbox", "مهمة", "Todo", Icons.Default.CheckBox, Color(0xFF10B981)),
    SlashCommandItem(SlashCommandId.TOGGLE_BLOCK, "toggle collapse accordion section", "قسم مطوي", "Toggle", Icons.Default.ExpandMore, Color(0xFFA855F7)),
    SlashCommandItem(SlashCommandId.TABLE, "table grid rows", "جدول", "Table", Icons.Default.TableChart, Color(0xFF38BDF8)),
    SlashCommandItem(SlashCommandId.BULLET_LIST, "bullet list points", "نقاط", "Bullet", Icons.AutoMirrored.Filled.FormatListBulleted, Color(0xFF60A5FA)),
    SlashCommandItem(SlashCommandId.NUMBERED_LIST, "numbered list steps", "مرقمة", "Numbered", Icons.Default.FormatListNumbered, Color(0xFF6366F1)),
    SlashCommandItem(SlashCommandId.CALLOUT, "callout tip note alert", "تنبيه", "Callout", Icons.Default.Lightbulb, Color(0xFFF59E0B)),
    SlashCommandItem(SlashCommandId.QUOTE, "quote blockquote", "اقتباس", "Quote", Icons.Default.FormatQuote, Color(0xFFC084FC)),
    SlashCommandItem(SlashCommandId.CODE_BLOCK, "code snippet", "كود", "Code", Icons.Default.DataObject, Color(0xFF06B6D4)),
    SlashCommandItem(SlashCommandId.DIVIDER, "divider line hr", "فاصل", "Divider", Icons.Default.HorizontalRule, Color(0xFF94A3B8)),
    SlashCommandItem(SlashCommandId.DATE_STAMP, "date today", "التاريخ", "Date", Icons.Default.CalendarToday, Color(0xFF22C55E)),
    SlashCommandItem(SlashCommandId.TIME_STAMP, "time clock now", "الوقت", "Time", Icons.Default.Schedule, Color(0xFF14B8A6)),
    SlashCommandItem(SlashCommandId.STATUS_BADGE, "status badge tag", "شارة", "Status", Icons.Default.Label, Color(0xFFEC4899)),
    SlashCommandItem(SlashCommandId.VOICE_MEMO, "voice audio record mic", "صوتية", "Voice", Icons.Default.Mic, Color(0xFFF43F5E)),
    SlashCommandItem(SlashCommandId.IMAGE_OCR, "ocr scan text", "مسح/OCR", "Scan/OCR", Icons.Default.DocumentScanner, Color(0xFF0EA5E9))
)

data class SlashQueryMatch(
    val slashStartInSegment: Int,
    val cursorInSegment: Int,
    val query: String
)

fun extractActiveSlashQuery(segText: String, cursorOffset: Int): SlashQueryMatch? {
    val safeCursor = cursorOffset.coerceIn(0, segText.length)
    val lineStart = if (safeCursor == 0) 0 else {
        val nl = segText.lastIndexOf('\n', safeCursor - 1)
        if (nl < 0) 0 else nl + 1
    }
    val beforeCursor = segText.substring(lineStart, safeCursor)
    val slashIdx = beforeCursor.lastIndexOf('/')
    if (slashIdx < 0) return null
    if (slashIdx > 0 && !beforeCursor[slashIdx - 1].isWhitespace()) return null
    val query = beforeCursor.substring(slashIdx + 1)
    if (query.length > 18 || query.any { it.isWhitespace() }) return null
    return SlashQueryMatch(
        slashStartInSegment = lineStart + slashIdx,
        cursorInSegment = safeCursor,
        query = query
    )
}

fun filterSlashCommands(query: String, isArabic: Boolean): List<SlashCommandItem> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return slashCommandsCatalog
    return slashCommandsCatalog.filter { cmd ->
        cmd.keyword.contains(q) ||
            cmd.labelEn.lowercase().contains(q) ||
            cmd.labelAr.contains(q)
    }
}

fun removeSlashQueryFromSegment(
    pageText: String,
    preferredSegmentIndex: Int,
    segmentSelections: Map<Int, TextRange>,
    slashQuery: SlashQueryMatch
): SegmentedEditResult {
    val segments = RichTextCodec.splitPageIntoEditorSegments(pageText)
    val (segIdx, seg) = resolveActiveTextSegment(segments, preferredSegmentIndex)
    val start = slashQuery.slashStartInSegment.coerceIn(0, seg.text.length)
    val end = slashQuery.cursorInSegment.coerceIn(start, seg.text.length)
    val strippedSeg = seg.text.substring(0, start) + seg.text.substring(end)
    val hasTableBefore = segIdx > 0 && segments.getOrNull(segIdx - 1) !is com.example.data.model.EditorPageSegment.TextSegment
    val hasTableAfter = segIdx < segments.lastIndex && segments.getOrNull(segIdx + 1) !is com.example.data.model.EditorPageSegment.TextSegment
    val updatedPage = RichTextCodec.replaceSegmentInPage(
        rawText = pageText,
        segStart = seg.startOffset,
        segEnd = seg.endOffset,
        newSegmentText = strippedSeg,
        hasTableBefore = hasTableBefore,
        hasTableAfter = hasTableAfter
    )
    return SegmentedEditResult(
        updatedPageText = updatedPage,
        targetSegmentIndex = segIdx,
        updatedSelection = TextRange(start),
        updatedPendingStyles = emptySet()
    )
}

@Composable
fun SlashCommandPalette(
    commands: List<SlashCommandItem>,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    onSelectCommand: (SlashCommandItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (commands.isEmpty()) return
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color(0xFF0F172A).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f))
            .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("slash_command_palette"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(commands, key = { it.id.name }) { cmd ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(CircleShape)
                    .background(cmd.tint.copy(alpha = if (isDark) 0.18f else 0.12f))
                    .border(0.8.dp, cmd.tint.copy(alpha = 0.35f), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onSelectCommand(cmd) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("slash_cmd_${cmd.id.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = cmd.icon,
                    contentDescription = null,
                    tint = cmd.tint,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isArabic) cmd.labelAr else cmd.labelEn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Quick Metadata & Pro Tools Strip
// ---------------------------------------------------------------------------

@Composable
fun EditorQuickMetaStrip(
    category: String,
    selectedTint: GlassTint,
    wordCount: Int,
    audioDurationSec: Int,
    isFindOpen: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    pillFill: Color,
    onOpenStyleSheet: () -> Unit,
    onToggleFind: () -> Unit,
    onOpenOutline: () -> Unit,
    onAddImage: (() -> Unit)? = null,
    imageCount: Int = 0,
    onOpenSketch: (() -> Unit)? = null,
    onOpenTemplates: (() -> Unit)? = null,
    isPomodoroOpen: Boolean = false,
    onTogglePomodoro: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMoreTools by remember { mutableStateOf(false) }
    val secondaryExpanded = showMoreTools || isPomodoroOpen

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .horizontalScroll(rememberScrollState())
            .testTag("editor_quick_meta_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (onAddImage != null) {
            MetaActionChip(
                label = if (imageCount > 0) {
                    if (isArabic) "صورة ($imageCount)" else "Photo ($imageCount)"
                } else {
                    if (isArabic) "إضافة صورة" else "Add Photo"
                },
                icon = Icons.Default.AddPhotoAlternate,
                isActive = imageCount > 0,
                accentColor = accentColor,
                textColor = textColor,
                pillFill = pillFill,
                isDark = isDark,
                onClick = onAddImage,
                testTag = "editor_add_image_chip"
            )
        }

        // Category pill
        val categoryText = category.ifBlank { if (isArabic) "بدون تصنيف" else "General" }
        MetaActionChip(
            label = categoryText,
            leadingDotColor = accentColor,
            isActive = category.isNotBlank(),
            accentColor = accentColor,
            textColor = textColor,
            pillFill = pillFill,
            isDark = isDark,
            onClick = onOpenStyleSheet,
            testTag = "editor_meta_category_chip"
        )

        // Style / Tint pill
        MetaActionChip(
            label = if (isArabic) selectedTint.nameAr else selectedTint.nameEn,
            icon = Icons.Default.Palette,
            isActive = selectedTint != GlassTint.FROST,
            accentColor = accentColor,
            textColor = textColor,
            pillFill = pillFill,
            isDark = isDark,
            onClick = onOpenStyleSheet,
            testTag = "editor_meta_style_chip"
        )

        // Find & Replace trigger pill
        MetaActionChip(
            label = if (isArabic) "بحث" else "Find",
            icon = Icons.Default.Search,
            isActive = isFindOpen,
            accentColor = accentColor,
            textColor = textColor,
            pillFill = pillFill,
            isDark = isDark,
            onClick = onToggleFind,
            testTag = "editor_find_toggle"
        )

        // Secondary Pro Tools Toggle ("أدوات +" / "More")
        MetaActionChip(
            label = if (secondaryExpanded) {
                tr("أقل", "Moins", "Less", "Drus")
            } else {
                tr("أدوات +", "Outils +", "More +", "Ifecka +")
            },
            icon = if (secondaryExpanded) Icons.Default.Close else Icons.Default.ExpandMore,
            isActive = secondaryExpanded,
            accentColor = accentColor,
            textColor = textColor,
            pillFill = pillFill,
            isDark = isDark,
            onClick = { showMoreTools = !showMoreTools },
            testTag = "editor_more_tools_toggle"
        )

        AnimatedVisibility(
            visible = secondaryExpanded,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onOpenSketch != null) {
                    MetaActionChip(
                        label = if (isArabic) "رسم" else "Sketch",
                        icon = Icons.Default.Draw,
                        isActive = false,
                        accentColor = Color(0xFFA855F7),
                        textColor = textColor,
                        pillFill = pillFill,
                        isDark = isDark,
                        onClick = onOpenSketch,
                        testTag = "editor_sketch_chip"
                    )
                }

                if (onOpenTemplates != null) {
                    MetaActionChip(
                        label = if (isArabic) "قالب" else "Template",
                        icon = Icons.Default.DashboardCustomize,
                        isActive = false,
                        accentColor = Color(0xFF0EA5E9),
                        textColor = textColor,
                        pillFill = pillFill,
                        isDark = isDark,
                        onClick = onOpenTemplates,
                        testTag = "editor_templates_chip"
                    )
                }

                if (onTogglePomodoro != null) {
                    MetaActionChip(
                        label = if (isArabic) "تركيز" else "Timer",
                        icon = Icons.Default.Timer,
                        isActive = isPomodoroOpen,
                        accentColor = Color(0xFFF59E0B),
                        textColor = textColor,
                        pillFill = pillFill,
                        isDark = isDark,
                        onClick = onTogglePomodoro,
                        testTag = "editor_pomodoro_chip"
                    )
                }

                MetaActionChip(
                    label = if (isArabic) "الفهرس" else "Outline",
                    icon = Icons.Default.Toc,
                    isActive = false,
                    accentColor = accentColor,
                    textColor = textColor,
                    pillFill = pillFill,
                    isDark = isDark,
                    onClick = onOpenOutline,
                    testTag = "editor_outline_button"
                )
            }
        }

        // Word count read-only chip
        if (wordCount > 0) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 30.dp)
                    .clip(CircleShape)
                    .background(pillFill.copy(alpha = 0.55f))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isArabic) "$wordCount كلمة" else "$wordCount words",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = metaColor
                )
            }
        }

        if (audioDurationSec > 0) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 30.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEC4899).copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = Color(0xFFEC4899),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "${audioDurationSec}s",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFEC4899)
                )
            }
        }
    }
}

@Composable
private fun MetaActionChip(
    label: String,
    icon: ImageVector? = null,
    leadingDotColor: Color? = null,
    isActive: Boolean,
    accentColor: Color,
    textColor: Color,
    pillFill: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 34.dp)
            .clip(CircleShape)
            .background(
                if (isActive) accentColor.copy(alpha = if (isDark) 0.24f else 0.15f)
                else pillFill.copy(alpha = if (isDark) 0.65f else 0.80f)
            )
            .border(
                width = 0.8.dp,
                color = if (isActive) accentColor.copy(alpha = 0.55f) else textColor.copy(alpha = 0.12f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(leadingDotColor)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) accentColor else textColor.copy(alpha = 0.82f),
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) accentColor else textColor,
            maxLines = 1
        )
    }
}
