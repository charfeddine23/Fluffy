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
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.components.rememberDebouncedLoading
import com.example.ui.components.resolveSkeletonItemCount
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import com.example.viewmodel.FeedRenderPhase
import com.example.viewmodel.FluffyViewModel
import com.example.viewmodel.SyncState
import kotlin.math.ceil

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    trashedNotes: List<NoteEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    onRestoreNote: (NoteEntity) -> Unit,
    onDeletePermanently: (NoteEntity) -> Unit,
    onRestoreBatch: ((List<NoteEntity>) -> Unit)? = null,
    onDeleteForeverBatch: ((List<NoteEntity>) -> Unit)? = null,
    onEmptyTrash: () -> Unit,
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

    var showEmptyConfirm by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(NotesSortOrder.UPDATED_DESC) }
    var trashViewMode by remember {
        mutableStateOf(
            NotesViewMode.fromId(
                id = prefs.getString("trash_view_mode", NotesViewMode.LIST.id),
                fallbackGrid = false
            )
        )
    }
    var showSortMenu by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val displayedNotes = remember(trashedNotes, searchQuery, sortOrder) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) trashedNotes else trashedNotes.filter { note ->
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

    val trashSkeletonItemCount = resolveSkeletonItemCount(lastKnownItemCount, defaultCount = 5)
    val isTrashInitialLoading = trashedNotes.isEmpty() && isInitialLoading
    val showDebouncedTrashSkeleton = rememberDebouncedLoading(
        isLoading = isTrashInitialLoading && trashSkeletonItemCount > 0,
        delayMs = 150L
    )
    val trashRenderPhase = when {
        isTrashInitialLoading && trashSkeletonItemCount > 0 && showDebouncedTrashSkeleton -> FeedRenderPhase.LOADING
        isTrashInitialLoading -> FeedRenderPhase.WAITING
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
                    onRestoreSelected = {
                        val targets = selectedNotes
                        selectedIds = emptySet()
                        if (onRestoreBatch != null) onRestoreBatch(targets)
                        else targets.forEach(onRestoreNote)
                    },
                    onDeleteSelected = {
                        val targets = selectedNotes
                        selectedIds = emptySet()
                        if (onDeleteForeverBatch != null) onDeleteForeverBatch(targets)
                        else targets.forEach(onDeletePermanently)
                    },
                    isPermanentDelete = true,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            } else {
                // Top Bar with Back, Title, View Mode, Sort, and Empty Trash button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!embeddedInDrawer) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .testTag("trash_back_button")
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

                        Column {
                            Text(
                                text = tr("سلة المهملات", "Corbeille", "Trash", "Taqecwalt"),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textColor
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tr(
                                    "${trashedNotes.size} عنصر",
                                    "${trashedNotes.size} éléments",
                                    "${trashedNotes.size} items",
                                    "${trashedNotes.size} n iferdisen"
                                ),
                                fontSize = 11.5.sp,
                                color = metaColor
                            )
                        }
                    }

                    // View mode toggle
                    Box {
                        val modeIcon = when (trashViewMode) {
                            NotesViewMode.GRID -> Icons.Default.GridView
                            NotesViewMode.COMPACT -> Icons.Default.ViewHeadline
                            NotesViewMode.TIMELINE -> Icons.Default.Timeline
                            else -> Icons.Default.ViewAgenda
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("trash_view_mode_toggle")
                                .liquidGlass(isDark = isDark, tint = GlassTint.FROST, shape = CircleShape, borderWidth = 1.dp)
                                .clickable { showViewMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(modeIcon, tr("طريقة العرض", "Affichage", "View Mode", "Timeẓri"), tint = textColor, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(
                            expanded = showViewMenu,
                            onDismissRequest = { showViewMenu = false },
                            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(activePreset.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            listOf(NotesViewMode.LIST, NotesViewMode.GRID, NotesViewMode.COMPACT, NotesViewMode.TIMELINE).forEach { mode ->
                                val selected = trashViewMode == mode
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("trash_view_option_${mode.id}"),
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
                                        trashViewMode = mode
                                        prefs.edit().putString("trash_view_mode", mode.id).apply()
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
                                .testTag("trash_sort_toggle")
                                .liquidGlass(isDark = isDark, tint = GlassTint.FROST, shape = CircleShape, borderWidth = 1.dp)
                                .clickable { showSortMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.SwapVert, tr("ترتيب", "Trier", "Sort", "Smizzwer"), tint = activePreset.primary, modifier = Modifier.size(18.dp))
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
                                    modifier = Modifier.testTag("trash_sort_option_${order.id}"),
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

                    if (trashedNotes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .testTag("empty_trash_button")
                                .adaptiveGlassButtonSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    isDark = isDark,
                                    accentTint = Color(0xFFEF4444),
                                    fallbackBackground = Color(0xFFEF4444).copy(alpha = 0.20f)
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true)
                                ) { showEmptyConfirm = true }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = tr("تفريغ السلة", "Vider", "Empty Trash", "Sfeḍ taqecwalt"),
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = tr("تفريغ", "Vider", "Empty", "Sfeḍ"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF4444)
                            )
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
                badgeTestTag = "trash_offline_unsynced_badge",
                retryTestTag = "trash_sync_retry_button",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // 30-day automatic deletion policy banner
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(16.dp),
                borderWidth = 1.dp,
                customFill = activePreset.surface.copy(alpha = if (isDark) 0.65f else 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoDelete,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tr(
                            "تُحذف الملاحظات المحذوفة تلقائياً ونهائياً بعد مرور 30 يوماً إذا لم يتم تفريغ السلة يدوياً.",
                            "Les éléments de la corbeille sont supprimés définitivement après 30 jours.",
                            "Items in Trash are automatically permanently deleted after 30 days.",
                            "Iferdisen deg tqecwalt ttwakksen i lebda seld 30 n wussan."
                        ),
                        fontSize = 11.5.sp,
                        color = metaColor,
                        lineHeight = 16.sp
                    )
                }
            }

            if (trashedNotes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(42.dp)
                        .liquidGlass(isDark = isDark, tint = GlassTint.FROST, shape = RoundedCornerShape(21.dp), borderWidth = 1.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = metaColor, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = tr("ابحث في المهملات...", "Rechercher dans la corbeille...", "Search trash...", "Nadi deg tqecwalt..."),
                                fontSize = 13.sp,
                                color = metaColor
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = textColor),
                            cursorBrush = SolidColor(activePreset.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trash_search_field")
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
                            "اضغط أو مطولاً لتحديد العناصر واستعادتها أو حذفها نهائياً",
                            "Appuyez pour sélectionner et restaurer ou supprimer",
                            "Tap or hold items to restore or delete permanently",
                            "Senned i tririt neɣ tukksa"
                        ),
                        fontSize = 11.sp,
                        color = metaColor.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Crossfade(
                targetState = trashRenderPhase,
                animationSpec = tween(durationMillis = 220),
                label = "trash_feed_crossfade",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { phase ->
                when (phase) {
                    FeedRenderPhase.WAITING -> Box(modifier = Modifier.fillMaxSize())
                    FeedRenderPhase.LOADING -> CollectionNotesLoadingSkeleton(
                        isDark = isDark,
                        isTrashMode = true,
                        isOnline = isOnline,
                        isSynced = isSynced,
                        isSyncing = isSyncing,
                        syncState = syncState,
                        onRetrySync = onRetrySync,
                        isCloudSignedIn = isCloudSignedIn,
                        showTopBar = false,
                        viewMode = trashViewMode,
                        itemCount = trashSkeletonItemCount,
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
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = metaColor.copy(alpha = 0.55f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = if (trashedNotes.isEmpty()) {
                                tr("سلة المهملات فارغة", "La corbeille est vide", "Trash is empty", "Taqecwalt d tilemt")
                            } else {
                                tr("لا توجد نتائج مطابقة", "Aucun résultat", "No matching items", "Ulac tira")
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        if (trashedNotes.isEmpty()) {
                            Text(
                                text = tr(
                                    "أي ملاحظة تقوم بحذفها ستظهر هنا لمدة 30 يوماً قبل المسح النهائي.",
                                    "Les notes supprimées restent ici pendant 30 jours avant suppression définitive.",
                                    "Deleted notes stay here for 30 days before permanent removal.",
                                    "Tira yettwakksen ttaqqiment dagi 30 n wussan send tukksa n lebda."
                                ),
                                fontSize = 12.5.sp,
                                color = metaColor,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                when (trashViewMode) {
                    NotesViewMode.GRID -> {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(2),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("trash_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalItemSpacing = 12.dp
                        ) {
                            staggeredItems(displayedNotes, key = { it.id }) { note ->
                                CleanTrashCard(
                                    note = note,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    isSelected = note.id in selectedIds,
                                    onClick = { toggleSelection(note) },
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
                                .testTag("trash_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(displayedNotes, key = { it.id }) { note ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .combinedClickable(
                                            onClick = { toggleSelection(note) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedIds = selectedIds + note.id
                                            }
                                        )
                                        .testTag("trash_note_card_${note.id}")
                                ) {
                                    CompactNoteCard(
                                        note = note,
                                        isDark = isDark,
                                        isArabic = isArabic,
                                        isSelected = note.id in selectedIds,
                                        onClick = { toggleSelection(note) }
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
                                timestampOf = { it.deletedAt.takeIf { d -> d > 0L } ?: it.updatedAt }
                            )
                        }
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("trash_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp)
                        ) {
                            buckets.forEach { bucket ->
                                item(key = "trash_tl_${bucket.key}") {
                                    TimelineSectionHeader(
                                        label = bucket.label,
                                        count = bucket.items.size,
                                        accentColor = activePreset.primary,
                                        isDark = isDark,
                                        sectionKey = "trash_${bucket.key}"
                                    )
                                }
                                items(bucket.items, key = { it.id }) { note ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { toggleSelection(note) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    selectedIds = selectedIds + note.id
                                                }
                                            )
                                            .testTag("trash_note_card_${note.id}")
                                    ) {
                                        TimelineNoteRow(
                                            note = note,
                                            isDark = isDark,
                                            isArabic = isArabic,
                                            isRecentDayBucket = bucket.isRecentDayBucket,
                                            showTopConnector = note != bucket.items.firstOrNull(),
                                            showBottomConnector = note != bucket.items.lastOrNull(),
                                            isSelected = note.id in selectedIds,
                                            onClick = { toggleSelection(note) }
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
                                .testTag("trash_notes_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(displayedNotes, key = { it.id }) { note ->
                                CleanTrashCard(
                                    note = note,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    isSelected = note.id in selectedIds,
                                    onClick = { toggleSelection(note) },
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

        if (showEmptyConfirm) {
            AlertDialog(
                onDismissRequest = { showEmptyConfirm = false },
                containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(activePreset.surface, fallbackAlpha = 1f),
                shape = RoundedCornerShape(26.dp),
                title = {
                    Text(
                        text = if (isArabic) "تفريغ سلة المهملات؟" else "Empty Trash?",
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                },
                text = {
                    Text(
                        text = if (isArabic)
                            "سيتم حذف جميع الملاحظات في سلة المهملات (${trashedNotes.size}) نهائياً ولا يمكن التراجع عن ذلك."
                        else
                            "All ${trashedNotes.size} notes in Trash will be permanently deleted.",
                        color = metaColor
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showEmptyConfirm = false
                            onEmptyTrash()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                    ) {
                        Text(
                            text = if (isArabic) "تفريغ نهائي" else "Empty Trash",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEmptyConfirm = false }) {
                        Text(
                            text = if (isArabic) "إلغاء" else "Cancel",
                            color = activePreset.primary
                        )
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CleanTrashCard(
    note: NoteEntity,
    isDark: Boolean,
    isArabic: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val now = System.currentTimeMillis()
    val remainingMs = ((note.deletedAt + FluffyViewModel.TRASH_RETENTION_MILLIS) - now).coerceAtLeast(0L)
    val daysLeft = ceil(remainingMs.toDouble() / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceIn(0, 30)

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
        testTag = "trash_note_card_${note.id}",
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Check, "Selected", tint = cardSurface.accentColor, modifier = Modifier.size(16.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFF59E0B).copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isArabic) "متبقي $daysLeft يوم" else "${daysLeft}d left",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF59E0B)
                        )
                    }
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
