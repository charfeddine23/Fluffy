package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.data.model.NoteBackgroundCanvas
import com.example.data.model.NoteBackgroundCatalog
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.model.sortNotesList
import com.example.ui.components.BatchSelectionTopBar
import com.example.ui.components.CollectionNotesLoadingSkeleton
import com.example.ui.components.CompactNoteCard
import com.example.ui.components.SyncStatusActionStrip
import com.example.ui.components.TimelineNoteRow
import com.example.ui.components.TimelineSectionHeader
import com.example.ui.components.groupChronologically
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import com.example.viewmodel.FeedRenderPhase
import com.example.viewmodel.SyncState
import com.example.ui.components.rememberDebouncedLoading
import com.example.ui.components.resolveSkeletonItemCount

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArchiveScreen(
    archivedNotes: List<NoteEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    onOpenNote: (NoteEntity) -> Unit,
    onUnarchiveNote: (NoteEntity) -> Unit,
    onMoveToVault: (NoteEntity) -> Unit = {},
    onMoveToTrash: (NoteEntity) -> Unit,
    onUnarchiveBatch: ((List<NoteEntity>) -> Unit)? = null,
    onMoveToVaultBatch: ((List<NoteEntity>) -> Unit)? = null,
    onMoveToTrashBatch: ((List<NoteEntity>) -> Unit)? = null,
    onBack: () -> Unit,
    isOnline: Boolean = true,
    isSynced: Boolean = true,
    isSyncing: Boolean = false,
    syncState: SyncState = SyncState.IDLE,
    isCloudSignedIn: Boolean = false,
    isInitialLoading: Boolean = false,
    lastKnownItemCount: Int = -1,
    onRetrySync: (() -> Unit)? = null,
    embeddedInDrawer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE) }

    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(NotesSortOrder.UPDATED_DESC) }
    var archiveViewMode by remember {
        mutableStateOf(
            NotesViewMode.fromId(
                id = prefs.getString("archive_view_mode", NotesViewMode.LIST.id),
                fallbackGrid = false
            )
        )
    }
    var showSortMenu by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val displayedNotes = remember(archivedNotes, searchQuery, sortOrder) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) archivedNotes else archivedNotes.filter { note ->
            if (note.isLocked) {
                note.title.lowercase().contains(q) ||
                    note.category.lowercase().contains(q)
            } else {
                note.title.lowercase().contains(q) ||
                    NotePagesCodec.plainTextSnippet(note).lowercase().contains(q) ||
                    note.category.lowercase().contains(q)
            }
        }
        sortNotesList(filtered, sortOrder, respectPinnedFirst = false)
    }

    val selectedNotes = remember(displayedNotes, selectedIds) {
        displayedNotes.filter { it.id in selectedIds }
    }

    if (!embeddedInDrawer) {
        BackHandler {
            if (selectedIds.isNotEmpty()) {
                selectedIds = emptySet()
            } else {
                onBack()
            }
        }
    }

    fun toggleSelection(note: NoteEntity) {
        selectedIds = if (note.id in selectedIds) selectedIds - note.id else selectedIds + note.id
    }

    val archiveSkeletonItemCount = resolveSkeletonItemCount(lastKnownItemCount, defaultCount = 5)
    val isArchiveInitialLoading = archivedNotes.isEmpty() && isInitialLoading
    val showDebouncedArchiveSkeleton = rememberDebouncedLoading(
        isLoading = isArchiveInitialLoading && archiveSkeletonItemCount > 0,
        delayMs = 150L
    )
    val archiveRenderPhase = when {
        isArchiveInitialLoading && archiveSkeletonItemCount > 0 && showDebouncedArchiveSkeleton -> FeedRenderPhase.LOADING
        isArchiveInitialLoading -> FeedRenderPhase.WAITING
        displayedNotes.isNotEmpty() -> FeedRenderPhase.CONTENT
        else -> FeedRenderPhase.EMPTY
    }

    val containerWrapper: @Composable (@Composable () -> Unit) -> Unit = { content ->
        if (embeddedInDrawer) {
            content()
        } else {
            FrostedBackdrop(isDark = isDark, modifier = modifier) { content() }
        }
    }

    containerWrapper {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                modifier = if (embeddedInDrawer) {
                    modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                }
            ) {
            if (selectedIds.isNotEmpty()) {
                BatchSelectionTopBar(
                    selectedCount = selectedIds.size,
                    totalCount = displayedNotes.size,
                    isDark = isDark,
                    isArabic = isArabic,
                    onClearSelection = { selectedIds = emptySet() },
                    onSelectAll = {
                        selectedIds = if (selectedIds.size >= displayedNotes.size) emptySet()
                        else displayedNotes.map { it.id }.toSet()
                    },
                    onMoveVaultSelected = {
                        val targets = selectedNotes
                        selectedIds = emptySet()
                        if (onMoveToVaultBatch != null) onMoveToVaultBatch(targets)
                        else targets.forEach(onMoveToVault)
                    },
                    onArchiveSelected = {
                        val targets = selectedNotes
                        selectedIds = emptySet()
                        if (onUnarchiveBatch != null) onUnarchiveBatch(targets)
                        else targets.forEach(onUnarchiveNote)
                    },
                    isUnarchiveAction = true,
                    onDeleteSelected = {
                        val targets = selectedNotes
                        selectedIds = emptySet()
                        if (onMoveToTrashBatch != null) onMoveToTrashBatch(targets)
                        else targets.forEach(onMoveToTrash)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            } else {
                // Top Bar with Back, Title, View Mode Switcher & Sort Menu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!embeddedInDrawer) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .testTag("archive_back_button")
                                .liquidGlass(
                                    isDark = isDark,
                                    tint = GlassTint.FROST,
                                    shape = CircleShape,
                                    borderWidth = 1.2.dp
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClick = onBack
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("رجوع", "Retour", "Back", "Uɣal"),
                                tint = textColor,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("الأرشيف", "Archives", "Archive", "Iɣbaren"),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor
                            )
                        )
                        Text(
                            text = tr(
                                "${archivedNotes.size} ملاحظة مؤرشفة",
                                "${archivedNotes.size} notes archivées",
                                "${archivedNotes.size} archived notes",
                                "${archivedNotes.size} n tira yettwaɣebren"
                            ),
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }

                    // View mode toggle (GRID / LIST / COMPACT / TIMELINE)
                    Box {
                        val modeIcon = when (archiveViewMode) {
                            NotesViewMode.GRID -> Icons.Default.GridView
                            NotesViewMode.COMPACT -> Icons.Default.ViewHeadline
                            NotesViewMode.TIMELINE -> Icons.Default.Timeline
                            else -> Icons.Default.ViewAgenda
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("archive_view_mode_toggle")
                                .liquidGlass(isDark = isDark, tint = GlassTint.FROST, shape = CircleShape, borderWidth = 1.2.dp)
                                .clickable { showViewMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(modeIcon, tr("طريقة العرض", "Affichage", "View Mode", "Timeẓri"), tint = textColor, modifier = Modifier.size(19.dp))
                        }
                        DropdownMenu(
                            expanded = showViewMenu,
                            onDismissRequest = { showViewMenu = false },
                            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(activePreset.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            listOf(NotesViewMode.LIST, NotesViewMode.GRID, NotesViewMode.COMPACT, NotesViewMode.TIMELINE).forEach { mode ->
                                val selected = archiveViewMode == mode
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("archive_view_option_${mode.id}"),
                                    text = {
                                        Text(
                                            text = when (mode) {
                                                NotesViewMode.GRID -> tr("شبكة • Grid", "Grille", "Grid", "Taferkit")
                                                NotesViewMode.COMPACT -> tr("مضغوط • Compact", "Compact", "Compact", "Compact")
                                                NotesViewMode.TIMELINE -> tr("خط زمني • Timeline", "Chronologie", "Timeline", "Timeline")
                                                else -> tr("قائمة • List", "Liste", "List", "Tabdart")
                                            },
                                            color = if (selected) activePreset.primary else textColor,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        { Icon(Icons.Default.Check, null, tint = activePreset.primary, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        showViewMenu = false
                                        archiveViewMode = mode
                                        prefs.edit().putString("archive_view_mode", mode.id).apply()
                                    }
                                )
                            }
                        }
                    }

                    // Sort toggle
                    Box {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("archive_sort_toggle")
                                .liquidGlass(isDark = isDark, tint = GlassTint.FROST, shape = CircleShape, borderWidth = 1.2.dp)
                                .clickable { showSortMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.SwapVert, tr("ترتيب", "Trier", "Sort", "Smizzwer"), tint = activePreset.primary, modifier = Modifier.size(19.dp))
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(activePreset.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            NotesSortOrder.entries.forEach { order ->
                                val isSel = sortOrder == order
                                val label = when (order) {
                                    NotesSortOrder.CUSTOM -> tr("الافتراضي", "Par défaut", "Default", "Amezwar")
                                    NotesSortOrder.UPDATED_DESC -> tr("آخر تعديل", "Modifié récemment", "Recently Updated", "Tira tiniggura")
                                    NotesSortOrder.CREATED_DESC -> tr("الأحدث", "Plus récentes", "Newest", "Amaynut")
                                    NotesSortOrder.OLDEST_FIRST -> tr("الأقدم", "Plus anciennes", "Oldest", "Aqbur")
                                    NotesSortOrder.TITLE_ASC -> tr("أبجدي", "Titre (A-Z)", "Title (A–Z)", "Azwel (A–Z)")
                                    NotesSortOrder.MOST_CHECKLISTS -> tr("الأكثر مهام", "Plus de tâches", "Most Tasks", "Timahalin")
                                    NotesSortOrder.LARGEST_SIZE -> tr("الأكبر", "Plus grandes", "Largest", "Meqqren")
                                }
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("archive_sort_option_${order.id}"),
                                    text = {
                                        Text(
                                            text = label,
                                            color = if (isSel) activePreset.primary else textColor,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    trailingIcon = if (isSel) {
                                        { Icon(Icons.Default.Check, null, tint = activePreset.primary, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        showSortMenu = false
                                        sortOrder = order
                                    }
                                )
                            }
                        }
                    }
                }
            }

            SyncStatusActionStrip(
                isDark = isDark,
                isOnline = isOnline,
                isSynced = isSynced,
                isSyncing = isSyncing,
                syncState = syncState,
                onRetrySync = onRetrySync,
                isCloudSignedIn = isCloudSignedIn,
                badgeTestTag = "archive_offline_unsynced_badge",
                retryTestTag = "archive_sync_retry_button",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Search Pill inside Archive
            if (archivedNotes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .height(44.dp)
                        .liquidGlass(isDark = isDark, tint = GlassTint.FROST, shape = RoundedCornerShape(22.dp), borderWidth = 1.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = metaColor, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = tr("ابحث في الأرشيف...", "Rechercher dans les archives...", "Search archive...", "Nadi deg uɣbar..."),
                                fontSize = 13.5.sp,
                                color = metaColor
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.5.sp, color = textColor),
                            cursorBrush = SolidColor(activePreset.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("archive_search_field")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = metaColor,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
                if (selectedIds.isEmpty()) {
                    Text(
                        text = tr(
                            "اضغط مطولاً على أي بطاقة لتحديدها وإلغاء الأرشفة أو النقل للخزنة",
                            "Appui long sur une note pour sélectionner et agir",
                            "Hold any card to select, unarchive, move to Vault, or delete",
                            "Senned s teɣzi i ufran"
                        ),
                        fontSize = 11.sp,
                        color = metaColor.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }

            Crossfade(
                targetState = archiveRenderPhase,
                animationSpec = tween(durationMillis = 220),
                label = "archive_feed_crossfade",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { phase ->
                when (phase) {
                    FeedRenderPhase.WAITING -> Box(modifier = Modifier.fillMaxSize())
                    FeedRenderPhase.LOADING -> CollectionNotesLoadingSkeleton(
                        isDark = isDark,
                        isTrashMode = false,
                        isOnline = isOnline,
                        isSynced = isSynced,
                        isSyncing = isSyncing,
                        syncState = syncState,
                        onRetrySync = onRetrySync,
                        isCloudSignedIn = isCloudSignedIn,
                        showTopBar = false,
                        viewMode = archiveViewMode,
                        itemCount = archiveSkeletonItemCount,
                        modifier = Modifier.fillMaxSize()
                    )
                    FeedRenderPhase.CONTENT,
                    FeedRenderPhase.EMPTY -> Column(modifier = Modifier.fillMaxSize()) {
            if (displayedNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Archive,
                            contentDescription = null,
                            tint = metaColor.copy(alpha = 0.55f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = if (archivedNotes.isEmpty()) {
                                tr("الأرشيف فارغ", "Les archives sont vides", "Archive is empty", "Iɣbaren d ilem")
                            } else {
                                tr("لا توجد نتائج مطابقة", "Aucun résultat", "No matching notes", "Ulac tira yemṣadan")
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        if (archivedNotes.isEmpty()) {
                            Text(
                                text = tr(
                                    "يمكنك أرشفة أي ملاحظة لإخفائها عن الرئيسية مع الاحتفاظ بها هنا.",
                                    "Archivez des notes pour les masquer de l'accueil tout en les gardant en sécurité ici.",
                                    "Archive notes to tuck them away from Home while keeping them safe here.",
                                    "Tzemreḍ ad tɣebreḍ tira i wakken ad tent-teffreḍ seg usebter agejdan."
                                ),
                                fontSize = 12.5.sp,
                                color = metaColor,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                when (archiveViewMode) {
                    NotesViewMode.GRID -> {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(2),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("archive_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalItemSpacing = 12.dp
                        ) {
                            staggeredItems(displayedNotes, key = { it.id }) { note ->
                                CleanArchiveCard(
                                    note = note,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    isSelected = note.id in selectedIds,
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) toggleSelection(note)
                                        else onOpenNote(note)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedIds = selectedIds + note.id
                                    }
                                )
                            }
                        }
                    }
                    NotesViewMode.COMPACT -> {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("archive_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(displayedNotes, key = { it.id }) { note ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (selectedIds.isNotEmpty()) toggleSelection(note)
                                                else onOpenNote(note)
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedIds = selectedIds + note.id
                                            }
                                        )
                                        .testTag("archive_note_card_${note.id}")
                                ) {
                                    CompactNoteCard(
                                        note = note,
                                        isDark = isDark,
                                        isArabic = isArabic,
                                        isSelected = note.id in selectedIds,
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) toggleSelection(note)
                                            else onOpenNote(note)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    NotesViewMode.TIMELINE -> {
                        val todayLabel = tr("اليوم", "Aujourd'hui", "Today", "Ass-a")
                        val yesterdayLabel = tr("أمس", "Hier", "Yesterday", "Iḍelli")
                        val thisWeekLabel = tr("هذا الأسبوع", "Cette semaine", "This Week", "Imalas-a")
                        val buckets = remember(displayedNotes, isArabic, todayLabel, yesterdayLabel, thisWeekLabel) {
                            groupChronologically(
                                items = displayedNotes,
                                isArabic = isArabic,
                                todayLabel = todayLabel,
                                yesterdayLabel = yesterdayLabel,
                                thisWeekLabel = thisWeekLabel,
                                timestampOf = { it.updatedAt }
                            )
                        }
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("archive_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp)
                        ) {
                            buckets.forEach { bucket ->
                                item(key = "arch_tl_${bucket.key}") {
                                    TimelineSectionHeader(
                                        label = bucket.label,
                                        count = bucket.items.size,
                                        accentColor = activePreset.primary,
                                        isDark = isDark,
                                        sectionKey = "arch_${bucket.key}"
                                    )
                                }
                                items(bucket.items, key = { it.id }) { note ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    if (selectedIds.isNotEmpty()) toggleSelection(note)
                                                    else onOpenNote(note)
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    selectedIds = selectedIds + note.id
                                                }
                                            )
                                            .testTag("archive_note_card_${note.id}")
                                    ) {
                                        TimelineNoteRow(
                                            note = note,
                                            isDark = isDark,
                                            isArabic = isArabic,
                                            isRecentDayBucket = bucket.isRecentDayBucket,
                                            showTopConnector = note != bucket.items.firstOrNull(),
                                            showBottomConnector = note != bucket.items.lastOrNull(),
                                            isSelected = note.id in selectedIds,
                                            onClick = {
                                                if (selectedIds.isNotEmpty()) toggleSelection(note)
                                                else onOpenNote(note)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("archive_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(displayedNotes, key = { it.id }) { note ->
                                CleanArchiveCard(
                                    note = note,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    isSelected = note.id in selectedIds,
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) toggleSelection(note)
                                        else onOpenNote(note)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedIds = selectedIds + note.id
                                    }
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CleanArchiveCard(
    note: NoteEntity,
    isDark: Boolean,
    isArabic: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val cardTint = GlassTint.fromId(note.colorPreset)
    val cardBg = NoteBackgroundCatalog.findById(note.backgroundId)
    val cardFill = if (note.customColorArgb != 0L) {
        Color(note.customColorArgb.toInt()).copy(alpha = if (isDark) 0.90f else 0.95f)
    } else null
    val cardSurface = NoteBackgroundCatalog.resolveSurfaceColors(
        themeIsDark = isDark,
        tint = cardTint,
        customColorArgb = note.customColorArgb,
        backgroundId = note.backgroundId
    )
    val snippet = remember(note.content, note.pagesJson, note.isLocked, isArabic) {
        if (note.isLocked) com.example.data.model.LockedNoteMask.maskedCardSnippet(isArabic)
        else NotePagesCodec.plainTextSnippet(note)
    }

    LiquidGlassCard(
        isDark = cardSurface.effectiveDark,
        tint = cardTint,
        shape = RoundedCornerShape(20.dp),
        borderWidth = if (isSelected) 2.5.dp else 1.2.dp,
        customFill = if (cardBg != null) Color.Transparent else cardFill,
        testTag = "archive_note_card_${note.id}",
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (isSelected) Modifier.border(2.dp, cardSurface.accentColor, RoundedCornerShape(20.dp))
                else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        if (cardBg != null) {
            NoteBackgroundCanvas(
                preset = cardBg,
                isCompactCard = true,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (note.isLocked) "🔒 ${note.category}" else note.category,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = cardSurface.accentColor
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = cardSurface.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (note.title.isNotBlank()) {
                Text(
                    text = note.title,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = cardSurface.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (snippet.isNotBlank()) {
                Text(
                    text = snippet,
                    fontSize = 13.sp,
                    color = cardSurface.metaColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
