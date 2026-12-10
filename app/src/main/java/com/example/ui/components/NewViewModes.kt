package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteBackgroundCatalog
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.VaultItemEntity
import com.example.data.storage.AudioCloudPolicy
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.glass.liquidGlassOverlayContainerColor
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val STANDARD_KANBAN_COLUMNS = listOf("Ideas", "Work", "Personal", "Other")

private fun normalizeKanbanColumn(rawCategory: String?): String {
    val c = rawCategory?.trim().orEmpty()
    return when {
        c.equals("Ideas", true) || c == "أفكار" || c == "Idées" -> "Ideas"
        c.equals("Work", true) || c == "عمل" || c == "Travail" -> "Work"
        c.equals("Personal", true) || c == "شخصي" || c == "Personnel" -> "Personal"
        c.isBlank() || c.equals("Notes", true) || c.equals("Vault", true) -> "Other"
        else -> c
    }
}

private fun kanbanAccentColor(column: String, fallback: Color, isDark: Boolean): Color = when {
    column.equals("Ideas", true) -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
    column.equals("Work", true) -> if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309)
    column.equals("Personal", true) -> if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    column.equals("Audio", true) || column == "تسجيل صوتي" -> if (isDark) Color(0xFFF472B6) else Color(0xFFBE185D)
    else -> fallback
}

// =========================================================================
// 1. KANBAN BOARD VIEW (Home & Vault)
// =========================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KanbanBoardView(
    notes: List<NoteEntity>,
    selectedNoteIds: Set<Long>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 120.dp,
    onNoteClick: (NoteEntity) -> Unit,
    onNoteLongPress: (NoteEntity) -> Unit,
    onChangeCategory: (NoteEntity, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val grouped = remember(notes) {
        val map = LinkedHashMap<String, MutableList<NoteEntity>>()
        STANDARD_KANBAN_COLUMNS.forEach { map[it] = mutableListOf() }
        notes.forEach { note ->
            val key = normalizeKanbanColumn(note.category)
            map.getOrPut(key) { mutableListOf() }.add(note)
        }
        map.entries.filter { it.key in STANDARD_KANBAN_COLUMNS || it.value.isNotEmpty() }
    }
    val allTargets = remember(grouped) { grouped.map { it.key } }

    LazyRow(
        modifier = modifier
            .fillMaxSize()
            .testTag("notes_kanban"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(grouped, key = { it.key }) { (columnName, columnNotes) ->
            val colAccent = kanbanAccentColor(columnName, preset.primary, preset.isDark)
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(LocalAppearanceConfig.current.cardCornerStyle.cardRadius),
                borderWidth = 1.2.dp,
                modifier = Modifier
                    .width(276.dp)
                    .fillMaxSize()
                    .testTag("kanban_column_$columnName")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(colAccent)
                            )
                            Text(
                                text = columnName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colAccent.copy(alpha = if (isDark) 0.24f else 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = columnNotes.size.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colAccent
                            )
                        }
                    }

                    if (columnNotes.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr("لا توجد ملاحظات هنا", "Vide", "Empty column", "Yella d ilem"),
                                fontSize = 12.sp,
                                color = preset.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(columnNotes, key = { it.id }) { note ->
                                var showMoveMenu by remember { mutableStateOf(false) }
                                val isSelected = note.id in selectedNoteIds
                                val tint = GlassTint.fromId(note.colorPreset)
                                val surfaceColors = NoteBackgroundCatalog.resolveSurfaceColors(
                                    themeIsDark = isDark,
                                    tint = tint,
                                    customColorArgb = note.customColorArgb,
                                    backgroundId = note.backgroundId
                                )
                                val snippet = remember(note.content, note.checklistJson, note.isLocked, isArabic) {
                                    if (note.isLocked) {
                                        com.example.data.model.LockedNoteMask.maskedCardSnippet(isArabic)
                                    } else {
                                        NotePagesCodec.plainTextSnippet(note).ifBlank {
                                            ChecklistItem.jsonToList(note.checklistJson)
                                                .firstOrNull()?.text.orEmpty()
                                        }
                                    }
                                }
                                val kanbanRadius = 16.dp
                                LiquidGlassCard(
                                    isDark = surfaceColors.effectiveDark,
                                    tint = tint,
                                    shape = RoundedCornerShape(kanbanRadius),
                                    borderWidth = if (isSelected) 2.4.dp else 1.2.dp,
                                    customFill = if (note.customColorArgb != 0L) Color(note.customColorArgb.toInt()).copy(alpha = 0.9f) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(kanbanRadius))
                                        .combinedClickable(
                                            onClick = { onNoteClick(note) },
                                            onLongClick = { onNoteLongPress(note) }
                                        )
                                        .testTag("kanban_note_card_${note.id}")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (note.isLocked) {
                                                    Icon(
                                                        imageVector = Icons.Default.Lock,
                                                        contentDescription = null,
                                                        tint = Color(0xFFF59E0B),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Text(
                                                    text = note.title.ifBlank {
                                                        if (note.isLocked) com.example.data.model.LockedNoteMask.lockedShortLabel(isArabic)
                                                        else snippet.lineSequence().firstOrNull().orEmpty()
                                                    }.ifBlank { tr("بدون عنوان", "Sans titre", "Untitled", "War azwel") },
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = surfaceColors.titleColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box {
                                                IconButton(
                                                    onClick = { showMoveMenu = true },
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .testTag("kanban_move_note_${note.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DriveFileMove,
                                                        contentDescription = tr("نقل القسم", "Déplacer", "Move column", "Smutti"),
                                                        tint = colAccent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = showMoveMenu,
                                                    onDismissRequest = { showMoveMenu = false },
                                                    containerColor = liquidGlassOverlayContainerColor(preset.surface, fallbackAlpha = 1f),
                                                    shape = RoundedCornerShape(18.dp)
                                                ) {
                                                    allTargets.filter { !it.equals(columnName, true) }.forEach { target ->
                                                        DropdownMenuItem(
                                                            text = { Text("${tr("نقل إلى", "Vers", "Move to", "Ɣer")} $target") },
                                                            onClick = {
                                                                showMoveMenu = false
                                                                onChangeCategory(note, target)
                                                            },
                                                            modifier = Modifier.testTag("kanban_move_${note.id}_to_$target")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (snippet.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = snippet,
                                                fontSize = 12.sp,
                                                color = surfaceColors.bodyColor,
                                                maxLines = 2,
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
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultKanbanBoardView(
    items: List<VaultItemEntity>,
    metaMap: Map<String, NoteEntity>,
    selectedIds: Set<String>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 100.dp,
    onItemClick: (VaultItemEntity) -> Unit,
    onItemLongPress: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val grouped = remember(items, metaMap) {
        val map = LinkedHashMap<String, MutableList<VaultItemEntity>>()
        STANDARD_KANBAN_COLUMNS.forEach { map[it] = mutableListOf() }
        items.forEach { item ->
            val rawCat = metaMap[item.id]?.category ?: when {
                AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) -> "Audio"
                item.fileName.isNotBlank() -> "Files"
                else -> "Other"
            }
            val key = normalizeKanbanColumn(rawCat)
            map.getOrPut(key) { mutableListOf() }.add(item)
        }
        map.entries.filter { it.key in STANDARD_KANBAN_COLUMNS || it.value.isNotEmpty() }
    }

    LazyRow(
        modifier = modifier
            .fillMaxSize()
            .testTag("vault_notes_kanban"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(grouped, key = { it.key }) { (columnName, colItems) ->
            val preset = LocalAppThemePreset.current
            val fallbackVault = if (preset.isDark) Color(0xFFC084FC) else Color(0xFF7E22CE)
            val colAccent = kanbanAccentColor(columnName, fallbackVault, preset.isDark)
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.AMETHYST,
                shape = RoundedCornerShape(LocalAppearanceConfig.current.cardCornerStyle.cardRadius),
                borderWidth = 1.2.dp,
                modifier = Modifier
                    .width(276.dp)
                    .fillMaxSize()
                    .testTag("vault_kanban_column_$columnName")
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(colAccent))
                            Text(
                                text = columnName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colAccent.copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = colItems.size.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colAccent
                            )
                        }
                    }

                    if (colItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = tr("لا توجد عناصر هنا", "Vide", "Empty column", "Yella d ilem"),
                                fontSize = 12.sp,
                                color = preset.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(colItems, key = { it.id }) { item ->
                                val visuals = rememberVaultVisuals(item, metaMap[item.id], isDark, isArabic)
                                val isSelected = item.id in selectedIds
                                // Keep Vault cards 100% pure (zero inline buttons)
                                val vaultKanbanRadius = 16.dp
                                LiquidGlassCard(
                                    isDark = visuals.surfaceColors.effectiveDark,
                                    tint = visuals.glassTint,
                                    shape = RoundedCornerShape(vaultKanbanRadius),
                                    borderWidth = if (isSelected) 2.4.dp else 1.2.dp,
                                    customFill = visuals.customFillColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(vaultKanbanRadius))
                                        .combinedClickable(
                                            onClick = { onItemClick(item) },
                                            onLongClick = { onItemLongPress(item) }
                                        )
                                        .testTag("vault_kanban_card_${item.id}")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shield,
                                                contentDescription = null,
                                                tint = visuals.surfaceColors.accentColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = visuals.displayTitle,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = visuals.surfaceColors.titleColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (visuals.displayBody.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = visuals.displayBody,
                                                fontSize = 12.sp,
                                                color = visuals.surfaceColors.bodyColor,
                                                maxLines = 2,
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
    }
}

// =========================================================================
// 2. CALENDAR & AGENDA VIEW (Home & Vault)
// =========================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarAgendaView(
    notes: List<NoteEntity>,
    selectedNoteIds: Set<Long>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 120.dp,
    onNoteClick: (NoteEntity) -> Unit,
    onNoteLongPress: (NoteEntity) -> Unit,
    onCreateNoteOnDate: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CalendarAgendaShell(
        items = notes,
        itemKey = { it.id },
        primaryTimestamp = { if (it.reminderAt > 0L) it.reminderAt else it.updatedAt },
        hasReminder = { it.reminderAt > 0L },
        isDark = isDark,
        isArabic = isArabic,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        testTag = "notes_calendar",
        onCreateForSelectedDate = onCreateNoteOnDate,
        renderItemCard = { note ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onNoteClick(note) },
                        onLongClick = { onNoteLongPress(note) }
                    )
            ) {
                CompactNoteCard(
                    note = note,
                    isDark = isDark,
                    isArabic = isArabic,
                    isSelected = note.id in selectedNoteIds,
                    onClick = { onNoteClick(note) }
                )
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultCalendarAgendaView(
    items: List<VaultItemEntity>,
    metaMap: Map<String, NoteEntity>,
    selectedIds: Set<String>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 100.dp,
    onItemClick: (VaultItemEntity) -> Unit,
    onItemLongPress: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    CalendarAgendaShell(
        items = items,
        itemKey = { it.id },
        primaryTimestamp = { item ->
            val meta = metaMap[item.id]
            when {
                meta != null && meta.reminderAt > 0L -> meta.reminderAt
                meta != null -> meta.updatedAt
                else -> item.createdAt
            }
        },
        hasReminder = { (metaMap[it.id]?.reminderAt ?: 0L) > 0L },
        isDark = isDark,
        isArabic = isArabic,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        testTag = "vault_notes_calendar",
        renderItemCard = { item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongPress(item) }
                    )
            ) {
                VaultCompactCard(
                    item = item,
                    metaNote = metaMap[item.id],
                    isDark = isDark,
                    isArabic = isArabic,
                    isSelected = item.id in selectedIds,
                    onClick = { onItemClick(item) }
                )
            }
        },
        modifier = modifier
    )
}

@Composable
private fun <T> CalendarAgendaShell(
    items: List<T>,
    itemKey: (T) -> Any,
    primaryTimestamp: (T) -> Long,
    hasReminder: (T) -> Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    testTag: String,
    onCreateForSelectedDate: ((Long) -> Unit)? = null,
    renderItemCard: @Composable (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val todayCal = remember { Calendar.getInstance() }
    var displayedYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDayOfMonth by remember { mutableIntStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }

    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val itemsByDay = remember(items) {
        items.groupBy { dayFmt.format(Date(primaryTimestamp(it))) }
    }

    val monthCal = remember(displayedYear, displayedMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val startOffset = (monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    val selectedDateKey = remember(displayedYear, displayedMonth, selectedDayOfMonth, daysInMonth) {
        val clampedDay = selectedDayOfMonth.coerceIn(1, daysInMonth)
        String.format(Locale.US, "%04d-%02d-%02d", displayedYear, displayedMonth + 1, clampedDay)
    }
    val dayItems = itemsByDay[selectedDateKey].orEmpty()
    val monthTitle = remember(displayedYear, displayedMonth, isArabic) {
        SimpleDateFormat("MMMM yyyy", if (isArabic) Locale("ar") else Locale.ENGLISH)
            .format(monthCal.time)
    }
    val weekdayLabels = remember(isArabic) {
        if (isArabic) listOf("أح", "إث", "ثل", "أر", "خم", "جم", "سب")
        else listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "calendar_grid") {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(LocalAppearanceConfig.current.cardCornerStyle.cardRadius),
                borderWidth = 1.3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (displayedMonth == 0) {
                                    displayedMonth = 11
                                    displayedYear -= 1
                                } else {
                                    displayedMonth -= 1
                                }
                                selectedDayOfMonth = 1
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = tr("الشهر السابق", "Mois précédent", "Previous month", "Ayyur yezrin"),
                                tint = preset.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = preset.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = monthTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .adaptiveGlassButtonSurface(
                                        shape = CircleShape,
                                        isDark = preset.isDark,
                                        accentTint = preset.primary,
                                        fallbackBackground = preset.primary.copy(alpha = 0.16f)
                                    )
                                    .clickable {
                                        displayedYear = todayCal.get(Calendar.YEAR)
                                        displayedMonth = todayCal.get(Calendar.MONTH)
                                        selectedDayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("calendar_today_btn")
                            ) {
                                Text(
                                    text = tr("اليوم", "Auj.", "Today", "Ass-a"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = preset.primary
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (displayedMonth == 11) {
                                    displayedMonth = 0
                                    displayedYear += 1
                                } else {
                                    displayedMonth += 1
                                }
                                selectedDayOfMonth = 1
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = tr("الشهر التالي", "Mois suivant", "Next month", "Ayyur d-itteddun"),
                                tint = preset.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekdayLabels.forEach { wd ->
                            Text(
                                text = wd,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = preset.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val totalCells = startOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (c in 0 until 7) {
                                    val cellIdx = r * 7 + c
                                    val day = cellIdx - startOffset + 1
                                    if (day in 1..daysInMonth) {
                                        val key = String.format(
                                            Locale.US,
                                            "%04d-%02d-%02d",
                                            displayedYear,
                                            displayedMonth + 1,
                                            day
                                        )
                                        val count = itemsByDay[key]?.size ?: 0
                                        val reminderHere = itemsByDay[key]?.any { hasReminder(it) } == true
                                        val isSelectedDay = day == selectedDayOfMonth.coerceIn(1, daysInMonth)
                                        val isToday = displayedYear == todayCal.get(Calendar.YEAR) &&
                                            displayedMonth == todayCal.get(Calendar.MONTH) &&
                                            day == todayCal.get(Calendar.DAY_OF_MONTH)

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    when {
                                                        isSelectedDay -> preset.primary.copy(alpha = if (isDark) 0.30f else 0.18f)
                                                        isToday -> preset.primary.copy(alpha = 0.09f)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .border(
                                                    width = if (isSelectedDay) 1.4.dp else 0.dp,
                                                    color = if (isSelectedDay) preset.primary else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedDayOfMonth = day }
                                                .padding(vertical = 4.dp)
                                                .testTag("calendar_day_$day"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = day.toString(),
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelectedDay || isToday) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (isSelectedDay) preset.primary else preset.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            if (count > 0) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    repeat(count.coerceAtMost(3)) { idx ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(4.5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (reminderHere && idx == 0) Color(0xFFF59E0B)
                                                                    else preset.primary
                                                                )
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.height(4.5.dp))
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "calendar_agenda_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    TimelineSectionHeader(
                        label = if (dayItems.isNotEmpty()) {
                            "${tr("جدول", "Agenda", "Schedule", "Ahil")} • $selectedDateKey"
                        } else {
                            selectedDateKey
                        },
                        count = dayItems.size,
                        accentColor = preset.primary,
                        isDark = isDark,
                        sectionKey = "calendar_agenda"
                    )
                }
                if (onCreateForSelectedDate != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = preset.primary,
                                fallbackBackground = preset.primary.copy(alpha = 0.16f)
                            )
                            .clickable {
                                val targetCal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, displayedYear)
                                    set(Calendar.MONTH, displayedMonth)
                                    set(Calendar.DAY_OF_MONTH, selectedDayOfMonth.coerceIn(1, daysInMonth))
                                    set(Calendar.HOUR_OF_DAY, 9)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onCreateForSelectedDate(targetCal.timeInMillis)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("calendar_quick_add_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = tr("ملاحظة لهذا اليوم", "Ajouter ce jour", "Add for this day", "Rnu i wass-a"),
                            tint = preset.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("إضافة", "Ajouter", "Add", "Rnu"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = preset.primary
                        )
                    }
                }
            }
        }

        if (dayItems.isEmpty()) {
            item(key = "calendar_agenda_empty") {
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = tr(
                            "لا توجد ملاحظات أو تذكيرات في هذا اليوم",
                            "Aucune note ce jour",
                            "No notes or reminders on this day",
                            "Ulac tira deg wass-a"
                        ),
                        fontSize = 13.sp,
                        color = preset.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    )
                }
            }
        } else {
            items(dayItems, key = itemKey) { item ->
                renderItemCard(item)
            }
        }
    }
}

// =========================================================================
// 3. FOCUS DECK VIEW (Home & Vault)
// =========================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusDeckView(
    notes: List<NoteEntity>,
    selectedNoteIds: Set<Long>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 120.dp,
    onNoteClick: (NoteEntity) -> Unit,
    onNoteLongPress: (NoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val pagerState = rememberPagerState(pageCount = { notes.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding, bottom = bottomPadding)
            .testTag("notes_focus_deck"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (notes.isEmpty()) return@Column

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 14.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val note = notes[page]
            val tint = GlassTint.fromId(note.colorPreset)
            val surfaceColors = NoteBackgroundCatalog.resolveSurfaceColors(
                themeIsDark = isDark,
                tint = tint,
                customColorArgb = note.customColorArgb,
                backgroundId = note.backgroundId
            )
            val checklist = remember(note.checklistJson, note.isLocked) {
                if (note.isLocked) emptyList() else ChecklistItem.jsonToList(note.checklistJson)
            }
            val snippet = remember(note.content, note.pagesJson, note.isLocked, isArabic) {
                if (note.isLocked) com.example.data.model.LockedNoteMask.maskedCardSnippet(isArabic)
                else NotePagesCodec.plainTextSnippet(note)
            }
            val isSelected = note.id in selectedNoteIds

            val focusRadius = 28.dp
            LiquidGlassCard(
                isDark = surfaceColors.effectiveDark,
                tint = tint,
                shape = RoundedCornerShape(focusRadius),
                borderWidth = if (isSelected) 2.8.dp else 1.5.dp,
                customFill = if (note.customColorArgb != 0L) Color(note.customColorArgb.toInt()).copy(alpha = 0.92f) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 460.dp)
                    .clip(RoundedCornerShape(focusRadius))
                    .combinedClickable(
                        onClick = { onNoteClick(note) },
                        onLongClick = { onNoteLongPress(note) }
                    )
                    .testTag("focus_deck_card_${note.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(surfaceColors.accentColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = note.category,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = surfaceColors.accentColor
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (note.isLocked) {
                                    Icon(Icons.Default.Lock, "Locked", tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                                }
                                if (note.isPinned) {
                                    Icon(Icons.Default.PushPin, "Pinned", tint = if (preset.isDark) Color(0xFFFBBF24) else Color(0xFFB45309), modifier = Modifier.size(16.dp))
                                }
                                if (note.isFavorite) {
                                    Icon(Icons.Default.Favorite, "Favorite", tint = if (preset.isDark) Color(0xFFF43F5E) else Color(0xFFBE123C), modifier = Modifier.size(16.dp))
                                }
                                if (note.reminderAt > 0L) {
                                    Icon(Icons.Default.NotificationsActive, "Reminder", tint = if (preset.isDark) Color(0xFFF59E0B) else Color(0xFFD97706), modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = note.title.ifBlank {
                                if (note.isLocked) com.example.data.model.LockedNoteMask.lockedShortLabel(isArabic)
                                else tr("مسودة بدون عنوان", "Sans titre", "Untitled Draft", "Tira war azwel")
                            },
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = surfaceColors.titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (snippet.isNotBlank()) {
                            Text(
                                text = snippet,
                                fontSize = 14.5.sp,
                                color = surfaceColors.bodyColor,
                                lineHeight = 21.sp,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (checklist.isNotEmpty()) {
                            val done = checklist.count { it.isDone }
                            Text(
                                text = "${tr("المهام", "Tâches", "Checklist", "Timahalin")}: $done / ${checklist.size}",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = surfaceColors.accentColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            checklist.take(5).forEach { item ->
                                Text(
                                    text = "${if (item.isDone) "✓" else "○"} ${item.text}",
                                    fontSize = 13.5.sp,
                                    color = surfaceColors.bodyColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = SimpleDateFormat("dd MMM yyyy • HH:mm", if (isArabic) Locale("ar") else Locale.ENGLISH)
                                .format(Date(note.updatedAt)),
                            fontSize = 11.5.sp,
                            color = surfaceColors.metaColor
                        )
                        Text(
                            text = tr("اضغط للفتح", "Ouvrir", "Tap to open", "Senned i ldi"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = surfaceColors.accentColor
                        )
                    }
                }
            }
        }

        FocusDeckPagerControls(
            currentPage = pagerState.currentPage,
            totalPages = notes.size,
            accentColor = preset.primary,
            onPrev = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) } },
            onNext = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(notes.lastIndex)) } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultFocusDeckView(
    items: List<VaultItemEntity>,
    metaMap: Map<String, NoteEntity>,
    selectedIds: Set<String>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 100.dp,
    onItemClick: (VaultItemEntity) -> Unit,
    onItemLongPress: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { items.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding, bottom = bottomPadding)
            .testTag("vault_notes_focus_deck"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (items.isEmpty()) return@Column

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 14.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val item = items[page]
            val visuals = rememberVaultVisuals(item, metaMap[item.id], isDark, isArabic)
            val isSelected = item.id in selectedIds
            val vaultFocusRadius = 28.dp
            // Keep Vault cards button-free
            LiquidGlassCard(
                isDark = visuals.surfaceColors.effectiveDark,
                tint = visuals.glassTint,
                shape = RoundedCornerShape(vaultFocusRadius),
                borderWidth = if (isSelected) 2.8.dp else 1.5.dp,
                customFill = visuals.customFillColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 460.dp)
                    .clip(RoundedCornerShape(vaultFocusRadius))
                    .combinedClickable(
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongPress(item) }
                    )
                    .testTag("vault_focus_deck_card_${item.id}")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(22.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(visuals.surfaceColors.accentColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Shield, null, tint = visuals.surfaceColors.accentColor, modifier = Modifier.size(13.dp))
                                Text(
                                    text = visuals.categoryLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = visuals.surfaceColors.accentColor
                                )
                            }
                            val vaultPreset = LocalAppThemePreset.current
                            if (visuals.isPinned) {
                                Icon(Icons.Default.PushPin, "Pinned", tint = if (vaultPreset.isDark) Color(0xFFFBBF24) else Color(0xFFB45309), modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = visuals.displayTitle,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = visuals.surfaceColors.titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (visuals.displayBody.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = visuals.displayBody,
                                fontSize = 14.5.sp,
                                color = visuals.surfaceColors.bodyColor,
                                lineHeight = 21.sp,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = formatVaultDate(visuals.updatedAt, isArabic),
                        fontSize = 11.5.sp,
                        color = visuals.surfaceColors.metaColor
                    )
                }
            }
        }

        val vaultControlPreset = LocalAppThemePreset.current
        FocusDeckPagerControls(
            currentPage = pagerState.currentPage,
            totalPages = items.size,
            accentColor = if (vaultControlPreset.isDark) Color(0xFFC084FC) else Color(0xFF7E22CE),
            onPrev = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) } },
            onNext = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(items.lastIndex)) } }
        )
    }
}

@Composable
private fun FocusDeckPagerControls(
    currentPage: Int,
    totalPages: Int,
    accentColor: Color,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val preset = LocalAppThemePreset.current
    Row(
        modifier = Modifier
            .adaptiveGlassButtonSurface(
                shape = CircleShape,
                isDark = preset.isDark,
                accentTint = accentColor,
                fallbackBackground = preset.surface.copy(alpha = 0.85f),
                fallbackBorderColor = accentColor.copy(alpha = 0.35f)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconButton(
            onClick = onPrev,
            enabled = currentPage > 0,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("focus_deck_prev")
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", tint = accentColor)
        }
        Text(
            text = "${currentPage + 1} / $totalPages",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = preset.onSurface
        )
        IconButton(
            onClick = onNext,
            enabled = currentPage < totalPages - 1,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("focus_deck_next")
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = accentColor)
        }
    }
}

// =========================================================================
// 4. SMART STACKS VIEW (Home & Vault)
// =========================================================================

private data class SmartStackBucket<T>(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val items: List<T>
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartStacksView(
    notes: List<NoteEntity>,
    selectedNoteIds: Set<Long>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 120.dp,
    onNoteClick: (NoteEntity) -> Unit,
    onNoteLongPress: (NoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveDark = LocalAppThemePreset.current.isDark
    val lblPinned = tr("المثبتة", "Épinglées", "Pinned", "Yentḍen")
    val lblChecklists = tr("قوائم المهام", "Listes", "Checklists", "Tibdarin")
    val lblAudio = tr("التسجيلات الصوتية", "Vocaux", "Voice Memos", "Imesli")
    val lblReminders = tr("التذكيرات", "Rappels", "Reminders", "Ismektiyen")
    val lblNotes = tr("ملاحظات نصية", "Notes", "Text Notes", "Tira")
    val buckets = remember(notes, effectiveDark, lblPinned, lblChecklists, lblAudio, lblReminders, lblNotes) {
        val pinned = notes.filter { it.isPinned }
        val checklists = notes.filter { ChecklistItem.jsonToList(it.checklistJson).isNotEmpty() }
        val audio = notes.filter { it.audioDurationSec > 0 || it.audioFilePath.isNotBlank() }
        val reminders = notes.filter { it.reminderAt > 0L }
        val plain = notes.filter {
            !it.isPinned &&
                ChecklistItem.jsonToList(it.checklistJson).isEmpty() &&
                it.audioDurationSec == 0 && it.audioFilePath.isBlank() &&
                it.reminderAt <= 0L
        }
        listOf(
            SmartStackBucket("pinned", lblPinned, Icons.Default.PushPin, if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309), pinned),
            SmartStackBucket("checklists", lblChecklists, Icons.Default.CheckBox, if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857), checklists),
            SmartStackBucket("audio", lblAudio, Icons.Default.GraphicEq, if (effectiveDark) Color(0xFFF472B6) else Color(0xFFBE185D), audio),
            SmartStackBucket("reminders", lblReminders, Icons.Default.NotificationsActive, if (effectiveDark) Color(0xFF38BDF8) else Color(0xFF0369A1), reminders),
            SmartStackBucket("notes", lblNotes, Icons.Default.Description, if (effectiveDark) Color(0xFFC084FC) else Color(0xFF7E22CE), plain)
        ).filter { it.items.isNotEmpty() }
    }

    SmartStacksShell(
        buckets = buckets,
        itemKey = { it.id },
        isDark = isDark,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        testTag = "notes_stacks",
        renderRow = { note ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onNoteClick(note) },
                        onLongClick = { onNoteLongPress(note) }
                    )
            ) {
                CompactNoteCard(
                    note = note,
                    isDark = isDark,
                    isArabic = isArabic,
                    isSelected = note.id in selectedNoteIds,
                    onClick = { onNoteClick(note) }
                )
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultSmartStacksView(
    items: List<VaultItemEntity>,
    metaMap: Map<String, NoteEntity>,
    selectedIds: Set<String>,
    isDark: Boolean,
    isArabic: Boolean,
    topPadding: Dp,
    bottomPadding: Dp = 100.dp,
    onItemClick: (VaultItemEntity) -> Unit,
    onItemLongPress: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveDark = LocalAppThemePreset.current.isDark
    val lblVaultPinned = tr("المثبتة", "Épinglées", "Pinned", "Yentḍen")
    val lblVaultChecklists = tr("قوائم المهام", "Listes", "Checklists", "Tibdarin")
    val lblVaultAudio = tr("التسجيلات الصوتية", "Vocaux", "Voice Memos", "Imesli")
    val lblVaultFiles = tr("الملفات المحمية", "Fichiers", "Encrypted Files", "Ifuyla")
    val lblVaultNotes = tr("ملاحظات مشفرة", "Notes", "Encrypted Notes", "Tira")
    val buckets = remember(items, metaMap, effectiveDark, lblVaultPinned, lblVaultChecklists, lblVaultAudio, lblVaultFiles, lblVaultNotes) {
        val pinned = items.filter { metaMap[it.id]?.isPinned == true }
        val audio = items.filter {
            AudioCloudPolicy.isAudioFile(it.mimeType, it.fileName) ||
                ((metaMap[it.id]?.audioDurationSec ?: 0) > 0)
        }
        val files = items.filter {
            it.fileName.isNotBlank() && !AudioCloudPolicy.isAudioFile(it.mimeType, it.fileName)
        }
        val checklists = items.filter {
            val json = metaMap[it.id]?.checklistJson.orEmpty()
            ChecklistItem.jsonToList(json).isNotEmpty()
        }
        val notesOnly = items.filter { item ->
            item !in pinned && item !in audio && item !in files && item !in checklists
        }
        listOf(
            SmartStackBucket("pinned", lblVaultPinned, Icons.Default.PushPin, if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309), pinned),
            SmartStackBucket("checklists", lblVaultChecklists, Icons.Default.CheckBox, if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857), checklists),
            SmartStackBucket("audio", lblVaultAudio, Icons.Default.GraphicEq, if (effectiveDark) Color(0xFFF472B6) else Color(0xFFBE185D), audio),
            SmartStackBucket("files", lblVaultFiles, Icons.Default.AttachFile, if (effectiveDark) Color(0xFF38BDF8) else Color(0xFF0369A1), files),
            SmartStackBucket("notes", lblVaultNotes, Icons.Default.Shield, if (effectiveDark) Color(0xFFC084FC) else Color(0xFF7E22CE), notesOnly)
        ).filter { it.items.isNotEmpty() }
    }

    SmartStacksShell(
        buckets = buckets,
        itemKey = { it.id },
        isDark = isDark,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        testTag = "vault_notes_stacks",
        renderRow = { item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongPress(item) }
                    )
            ) {
                VaultCompactCard(
                    item = item,
                    metaNote = metaMap[item.id],
                    isDark = isDark,
                    isArabic = isArabic,
                    isSelected = item.id in selectedIds,
                    onClick = { onItemClick(item) }
                )
            }
        },
        modifier = modifier
    )
}

@Composable
private fun <T> SmartStacksShell(
    buckets: List<SmartStackBucket<T>>,
    itemKey: (T) -> Any,
    isDark: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    testTag: String,
    renderRow: @Composable (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    var collapsedIds by remember { mutableStateOf(setOf<String>()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        buckets.forEach { bucket ->
            val isExpanded = bucket.id !in collapsedIds
            item(key = "stack_hdr_${bucket.id}") {
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(18.dp),
                    borderWidth = 1.2.dp,
                    onClick = {
                        collapsedIds = if (isExpanded) collapsedIds + bucket.id else collapsedIds - bucket.id
                    },
                    testTag = "smart_stack_header_${bucket.id}",
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(bucket.tint.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(bucket.icon, null, tint = bucket.tint, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = bucket.label,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(bucket.tint.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = bucket.items.size.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = bucket.tint
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                            tint = preset.onSurfaceVariant
                        )
                    }
                }
            }
            if (isExpanded) {
                items(bucket.items, key = { "${bucket.id}_${itemKey(it)}" }) { item ->
                    AnimatedVisibility(visible = true) {
                        renderRow(item)
                    }
                }
            }
        }
    }
}
