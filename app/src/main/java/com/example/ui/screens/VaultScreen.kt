package com.example.ui.screens

import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.example.audio.rememberAudioPlaybackController
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.utils.AppLockSuppression
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.model.VaultItemEntity
import com.example.data.model.sortVaultItemsList
import com.example.ui.components.CategoryChips
import com.example.ui.components.NoteReminderDialog
import com.example.ui.components.SpotlightCommandSheet
import com.example.ui.components.StatsBottomSheet
import com.example.ui.components.SyncStatusActionStrip
import com.example.ui.components.TimelineSectionHeader
import com.example.ui.components.VaultCalendarAgendaView
import com.example.ui.components.VaultCompactCard
import com.example.ui.components.VaultFocusDeckView
import com.example.ui.components.VaultGalleryCard
import com.example.ui.components.VaultKanbanBoardView
import com.example.ui.components.VaultLoadingSkeleton
import com.example.ui.components.VaultMagazineCard
import com.example.ui.components.VaultNoteStyleCard
import com.example.ui.components.VaultSmartStacksView
import com.example.ui.components.VaultTimelineRow
import com.example.ui.components.VaultTopBar
import com.example.ui.components.groupChronologically
import com.example.ui.components.rememberDebouncedLoading
import com.example.ui.components.resolveSkeletonItemCount
import com.example.viewmodel.FeedRenderPhase
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import com.example.viewmodel.SyncState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay

private data class VaultEditorTarget(
    val itemId: String,
    val initialEditMode: Boolean
)

@Composable
fun VaultScreen(
    vaultItems: List<VaultItemEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    viewMode: NotesViewMode = NotesViewMode.GRID,
    onSelectViewMode: (NotesViewMode) -> Unit = {},
    vaultNoteMetaMap: Map<String, NoteEntity> = emptyMap(),
    isPremium: Boolean = false,
    onRequestPremiumUpgrade: () -> Unit = {},
    onSaveLiteralText: (title: String, literalContent: String) -> Unit = { _, _ -> },
    onCreateRichNote: (
        title: String,
        content: String,
        pagesJson: String,
        category: String,
        colorPreset: String,
        backgroundId: String,
        customColorArgb: Long,
        isPinned: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String,
        audioByteSize: Long
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateVaultNote: (
        existingItem: VaultItemEntity,
        existingMeta: NoteEntity?,
        title: String,
        content: String,
        pagesJson: String,
        category: String,
        colorPreset: String,
        backgroundId: String,
        customColorArgb: Long,
        isPinned: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String,
        audioByteSize: Long
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateVaultNoteFull: (
        existingItem: VaultItemEntity,
        existingMeta: NoteEntity?,
        title: String,
        content: String,
        pagesJson: String,
        category: String,
        colorPreset: String,
        backgroundId: String,
        customColorArgb: Long,
        isPinned: Boolean,
        isFavorite: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String,
        audioByteSize: Long,
        reminderAt: Long,
        showFeedback: Boolean
    ) -> Unit = { item, meta, title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, _, checklist, audioDurationSec, audioFilePath, audioByteSize, _, _ ->
        onUpdateVaultNote(
            item, meta, title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb,
            isPinned, checklist, audioDurationSec, audioFilePath, audioByteSize
        )
    },
    onReorderVaultItems: (List<VaultItemEntity>) -> Unit = {},
    onTogglePinItem: ((VaultItemEntity) -> Unit)? = null,
    onToggleFavoriteItem: ((VaultItemEntity) -> Unit)? = null,
    onToggleChecklistItem: ((VaultItemEntity, Int) -> Unit)? = null,
    onSetItemReminder: ((VaultItemEntity, Long) -> Unit)? = null,
    onSaveFileUri: (Uri) -> Unit = {},
    onExportItemToUri: (VaultItemEntity, Uri) -> Unit,
    onMoveToNotes: (VaultItemEntity) -> Unit = {},
    onMoveOutOfVaultWithEdits: ((VaultItemEntity, NoteEntity) -> Unit)? = null,
    onDeleteItem: (VaultItemEntity) -> Unit = {},
    sortOrder: NotesSortOrder = NotesSortOrder.CUSTOM,
    onSelectSortOrder: (NotesSortOrder) -> Unit = {},
    onBatchPin: (List<VaultItemEntity>, Boolean) -> Unit = { _, _ -> },
    onBatchFavorite: (List<VaultItemEntity>, Boolean) -> Unit = { _, _ -> },
    onBatchCategory: (List<VaultItemEntity>, String) -> Unit = { _, _ -> },
    onBatchMoveToNotes: (List<VaultItemEntity>) -> Unit = {},
    onBatchDelete: (List<VaultItemEntity>) -> Unit = {},
    scannedDocuments: List<ScannedDocumentEntity> = emptyList(),
    onOpenScannedDocument: (ScannedDocumentEntity) -> Unit = {},
    onOpenPdfStudio: () -> Unit = {},
    onBack: () -> Unit,
    isVaultLockEnabled: Boolean = false,
    isVaultUnlocked: Boolean = true,
    isVaultActive: Boolean = true,
    vaultSessionId: Long = 0L,
    hasVaultPasskey: Boolean = false,
    vaultLockoutUntilMs: Long = 0L,
    snackbarMessage: String? = null,
    onClearSnackbar: () -> Unit = {},
    onShowSnackbar: (String) -> Unit = {},
    onTriggerBiometricUnlock: () -> Unit = {},
    onVerifyPasskey: (String) -> Boolean = { false },
    editorFontSizeSp: Float = 16f,
    editorTextAlign: TextAlign = TextAlign.Start,
    onEditorFontSizeChanged: (Float) -> Unit = {},
    onEditorTextAlignChanged: (TextAlign) -> Unit = {},
    onOpenScanner: () -> Unit = {},
    isOnline: Boolean = true,
    isSynced: Boolean = true,
    isSyncing: Boolean = false,
    syncState: SyncState = SyncState.IDLE,
    isCloudSignedIn: Boolean = false,
    isInitialLoading: Boolean = false,
    lastKnownItemCount: Int = -1,
    onRetrySync: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val playbackController = rememberAudioPlaybackController()
    DisposableEffect(Unit) {
        onDispose { playbackController.stop() }
    }

    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val primaryAccent = activePreset.primary
    val textColor = activePreset.onSurface
    val metaColor = activePreset.onSurfaceVariant

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gridState = rememberLazyStaggeredGridState()
    val galleryState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showSpotlightSheet by remember { mutableStateOf(false) }

    var pendingExportItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var previewBinaryItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var activeEditorState by remember { mutableStateOf<VaultEditorTarget?>(null) }
    var selectedItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reminderTargetItem by remember { mutableStateOf<VaultItemEntity?>(null) }

    var passkeyAttempt by remember { mutableStateOf("") }
    var passkeyError by remember { mutableStateOf(false) }
    var promptedSessionId by rememberSaveable { mutableLongStateOf(-1L) }

    val filteredItems = remember(vaultItems, vaultNoteMetaMap, searchQuery, selectedCategory, isArabic, sortOrder) {
        val base = filterVaultItems(
            items = vaultItems,
            metaMap = vaultNoteMetaMap,
            searchQuery = searchQuery,
            selectedCategory = selectedCategory,
            isArabic = isArabic
        )
        sortVaultItemsList(base, vaultNoteMetaMap, sortOrder)
    }

    val selectedActionItem = remember(selectedItemIds, filteredItems) {
        if (selectedItemIds.size == 1) {
            val targetId = selectedItemIds.first()
            filteredItems.firstOrNull { it.id == targetId }
        } else null
    }
    val selectedItemsList = remember(selectedItemIds, filteredItems) {
        filteredItems.filter { it.id in selectedItemIds }
    }

    fun toggleItemSelection(item: VaultItemEntity) {
        selectedItemIds = if (item.id in selectedItemIds) {
            selectedItemIds - item.id
        } else {
            selectedItemIds + item.id
        }
    }

    var displayedItems by remember { mutableStateOf(filteredItems) }
    var draggedItemId by remember { mutableStateOf<String?>(null) }
    var currentPointerPos by remember { mutableStateOf(Offset.Zero) }
    var grabOffsetInsideCard by remember { mutableStateOf(Offset.Zero) }
    var pendingCommitOrderIds by remember { mutableStateOf<List<String>?>(null) }
    var lastSwappedKey by remember { mutableStateOf<String?>(null) }
    var lastSwapTimeMs by remember { mutableLongStateOf(0L) }
    var lastSwapPointerPos by remember { mutableStateOf(Offset.Zero) }
    val lastKnownTranslationXY = remember { floatArrayOf(0f, 0f) }

    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val gridPhysicalRects = remember { mutableMapOf<String, Rect>() }
    val galleryPhysicalRects = remember { mutableMapOf<String, Rect>() }
    val listPhysicalRects = remember { mutableMapOf<String, Rect>() }

    val currentDisplayedItems by rememberUpdatedState(displayedItems)
    val currentViewMode by rememberUpdatedState(viewMode)
    val currentFilteredItems by rememberUpdatedState(filteredItems)
    val currentMetaMap by rememberUpdatedState(vaultNoteMetaMap)
    val currentSelectedItemIds by rememberUpdatedState(selectedItemIds)
    val swapHysteresisPx = with(density) { 28.dp.toPx() }

    fun performQuickMetaUpdate(
        item: VaultItemEntity,
        transform: (NoteEntity) -> NoteEntity
    ) {
        val currentMeta = currentMetaMap[item.id]
        val baseNote = vaultItemToNoteEntity(item, currentMeta, isArabic)
        val nextNote = transform(baseNote)
        onUpdateVaultNoteFull(
            item,
            currentMeta,
            nextNote.title,
            nextNote.content,
            nextNote.pagesJson,
            nextNote.category,
            nextNote.colorPreset,
            nextNote.backgroundId,
            nextNote.customColorArgb,
            nextNote.isPinned,
            nextNote.isFavorite,
            ChecklistItem.jsonToList(nextNote.checklistJson),
            nextNote.audioDurationSec,
            nextNote.audioFilePath,
            nextNote.audioByteSize,
            nextNote.reminderAt,
            false
        )
    }

    fun performTogglePin(item: VaultItemEntity) {
        if (onTogglePinItem != null) {
            onTogglePinItem(item)
        } else {
            performQuickMetaUpdate(item) { it.copy(isPinned = !it.isPinned) }
        }
    }

    fun performToggleFavorite(item: VaultItemEntity) {
        if (onToggleFavoriteItem != null) {
            onToggleFavoriteItem(item)
        } else {
            performQuickMetaUpdate(item) { it.copy(isFavorite = !it.isFavorite) }
        }
    }

    fun performToggleChecklist(item: VaultItemEntity, itemIndex: Int) {
        if (onToggleChecklistItem != null) {
            onToggleChecklistItem(item, itemIndex)
        } else {
            performQuickMetaUpdate(item) { note ->
                val list = ChecklistItem.jsonToList(note.checklistJson).toMutableList()
                if (itemIndex !in list.indices) return@performQuickMetaUpdate note
                list[itemIndex] = list[itemIndex].copy(isDone = !list[itemIndex].isDone)
                note.copy(checklistJson = ChecklistItem.listToJson(list))
            }
        }
    }

    fun performSetReminder(item: VaultItemEntity, millis: Long) {
        if (onSetItemReminder != null) {
            onSetItemReminder(item, millis)
        } else {
            performQuickMetaUpdate(item) { it.copy(reminderAt = millis.coerceAtLeast(0L)) }
        }
    }

    fun openVaultItem(item: VaultItemEntity, initialEditMode: Boolean) {
        if (isVaultItemEditable(item, currentMetaMap[item.id])) {
            activeEditorState = VaultEditorTarget(itemId = item.id, initialEditMode = initialEditMode)
        } else {
            previewBinaryItem = item
        }
    }

    LaunchedEffect(isVaultUnlocked) {
        if (!isVaultUnlocked) {
            activeEditorState = null
            previewBinaryItem = null
            pendingDeleteItem = null
            selectedItemIds = emptySet()
            reminderTargetItem = null
            showStatsSheet = false
            showSpotlightSheet = false
        }
    }

    LaunchedEffect(filteredItems, draggedItemId, pendingCommitOrderIds) {
        if (draggedItemId == null) {
            val pending = pendingCommitOrderIds
            if (pending == null || filteredItems.map { it.id } == pending) {
                displayedItems = filteredItems
                pendingCommitOrderIds = null
            }
        }
        val activeIds = filteredItems.map { it.id }.toHashSet()
        if (selectedItemIds.any { it !in activeIds }) {
            selectedItemIds = selectedItemIds.intersect(activeIds)
        }
    }

    LaunchedEffect(pendingCommitOrderIds) {
        if (pendingCommitOrderIds != null) {
            delay(600L)
            if (draggedItemId == null) {
                displayedItems = currentFilteredItems
                pendingCommitOrderIds = null
            }
        }
    }

    fun visibleKeysForMode(mode: NotesViewMode): Set<String> {
        return when (mode) {
            NotesViewMode.GRID -> gridState.layoutInfo.visibleItemsInfo.mapNotNullTo(HashSet()) { it.key as? String }
            NotesViewMode.GALLERY -> galleryState.layoutInfo.visibleItemsInfo.mapNotNullTo(HashSet()) { it.key as? String }
            NotesViewMode.LIST,
            NotesViewMode.MAGAZINE,
            NotesViewMode.COMPACT,
            NotesViewMode.TIMELINE,
            NotesViewMode.KANBAN,
            NotesViewMode.CALENDAR,
            NotesViewMode.FOCUS_DECK,
            NotesViewMode.STACKS ->
                listState.layoutInfo.visibleItemsInfo.mapNotNullTo(HashSet()) { it.key as? String }
        }
    }

    fun rectsForMode(mode: NotesViewMode): MutableMap<String, Rect> {
        return when (mode) {
            NotesViewMode.GRID -> gridPhysicalRects
            NotesViewMode.GALLERY -> galleryPhysicalRects
            NotesViewMode.LIST,
            NotesViewMode.MAGAZINE,
            NotesViewMode.COMPACT,
            NotesViewMode.TIMELINE,
            NotesViewMode.KANBAN,
            NotesViewMode.CALENDAR,
            NotesViewMode.FOCUS_DECK,
            NotesViewMode.STACKS -> listPhysicalRects
        }
    }

    fun trySwapDraggedItem(pointerPos: Offset, activeDragId: String, mode: NotesViewMode) {
        val currentList = currentDisplayedItems
        val draggedItem = currentList.firstOrNull { it.id == activeDragId } ?: return
        val visibleKeys = visibleKeysForMode(mode)
        val rects = rectsForMode(mode)
        val isTwoCol = mode.isGridLike

        val candidateKey: String? = rects.entries.firstOrNull { (id, rect) ->
            if (id == activeDragId || id !in visibleKeys) return@firstOrNull false
            if (isTwoCol) {
                rect.contains(pointerPos)
            } else {
                pointerPos.y in rect.top..rect.bottom
            }
        }?.key

        if (candidateKey == null) return

        val candidateItem = currentList.firstOrNull { it.id == candidateKey } ?: return
        val metaMap = currentMetaMap
        // Keep pinned Vault items in their top pinned section, matching Home behavior
        if ((metaMap[draggedItem.id]?.isPinned == true) != (metaMap[candidateItem.id]?.isPinned == true)) return

        val now = SystemClock.uptimeMillis()
        val elapsed = now - lastSwapTimeMs
        val movedDist = (pointerPos - lastSwapPointerPos).getDistance()
        val allowSwap = candidateKey != lastSwappedKey || (elapsed > 260L && movedDist > swapHysteresisPx)
        if (!allowSwap) return

        val fromIdx = currentList.indexOfFirst { it.id == activeDragId }
        val toIdx = currentList.indexOfFirst { it.id == candidateKey }
        if (fromIdx != -1 && toIdx != -1 && fromIdx != toIdx) {
            val mutable = currentList.toMutableList()
            val moved = mutable.removeAt(fromIdx)
            mutable.add(toIdx, moved)
            displayedItems = mutable
            lastSwappedKey = candidateKey
            lastSwapTimeMs = now
            lastSwapPointerPos = pointerPos
        }
    }

    // Smooth edge auto-scrolling while holding & dragging a Vault card near top/bottom edges
    LaunchedEffect(draggedItemId, viewMode) {
        val activeDragId = draggedItemId ?: return@LaunchedEffect
        val edgeZonePx = with(density) { 64.dp.toPx() }
        val maxScrollStep = with(density) { 14.dp.toPx() }

        while (draggedItemId == activeDragId) {
            val activeMode = currentViewMode
            val viewportHeight = when (activeMode) {
                NotesViewMode.GRID -> gridState.layoutInfo.viewportSize.height.toFloat()
                NotesViewMode.GALLERY -> galleryState.layoutInfo.viewportSize.height.toFloat()
                NotesViewMode.LIST,
                NotesViewMode.MAGAZINE,
                NotesViewMode.COMPACT,
                NotesViewMode.TIMELINE,
                NotesViewMode.KANBAN,
                NotesViewMode.CALENDAR,
                NotesViewMode.FOCUS_DECK,
                NotesViewMode.STACKS ->
                    listState.layoutInfo.viewportSize.height.toFloat()
            }

            val y = currentPointerPos.y
            val scrollDelta = when {
                viewportHeight <= 0f -> 0f
                y < edgeZonePx -> -((edgeZonePx - y) / edgeZonePx).coerceIn(0f, 1f) * maxScrollStep
                y > viewportHeight - edgeZonePx -> ((y - (viewportHeight - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f) * maxScrollStep
                else -> 0f
            }

            if (scrollDelta != 0f) {
                when (activeMode) {
                    NotesViewMode.GRID -> gridState.scrollBy(scrollDelta)
                    NotesViewMode.GALLERY -> galleryState.scrollBy(scrollDelta)
                    NotesViewMode.LIST,
                    NotesViewMode.MAGAZINE,
                    NotesViewMode.COMPACT,
                    NotesViewMode.TIMELINE,
                    NotesViewMode.KANBAN,
                    NotesViewMode.CALENDAR,
                    NotesViewMode.FOCUS_DECK,
                    NotesViewMode.STACKS ->
                        listState.scrollBy(scrollDelta)
                }
                trySwapDraggedItem(currentPointerPos, activeDragId, activeMode)
            }
            withFrameNanos { }
        }
    }

    val noOverlayOpen = activeEditorState == null &&
        previewBinaryItem == null &&
        pendingDeleteItem == null &&
        reminderTargetItem == null &&
        !showSpotlightSheet

    BackHandler(enabled = noOverlayOpen && selectedItemIds.isNotEmpty()) {
        selectedItemIds = emptySet()
    }

    BackHandler(enabled = noOverlayOpen && selectedItemIds.isEmpty()) {
        playbackController.stop()
        onBack()
    }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onClearSnackbar()
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val item = pendingExportItem
        pendingExportItem = null
        if (destUri != null && item != null) {
            onExportItemToUri(item, destUri)
        }
    }

    LaunchedEffect(vaultSessionId, isVaultActive, isVaultLockEnabled, isVaultUnlocked) {
        if (isVaultActive && isVaultLockEnabled && !isVaultUnlocked && promptedSessionId != vaultSessionId) {
            promptedSessionId = vaultSessionId
            passkeyAttempt = ""
            passkeyError = false
            onTriggerBiometricUnlock()
        }
    }

    if (isVaultLockEnabled && !isVaultUnlocked) {
        VaultLockGate(
            effectiveDark = effectiveDark,
            primaryAccent = primaryAccent,
            textColor = textColor,
            metaColor = metaColor,
            hasVaultPasskey = hasVaultPasskey,
            passkeyAttempt = passkeyAttempt,
            passkeyError = passkeyError,
            lockoutUntilMs = vaultLockoutUntilMs,
            onPasskeyChange = {
                passkeyAttempt = it
                passkeyError = false
            },
            onSubmitPasskey = {
                if (!onVerifyPasskey(passkeyAttempt)) {
                    passkeyError = true
                }
            },
            onTriggerBiometricUnlock = onTriggerBiometricUnlock,
            onBack = onBack,
            modifier = modifier
        )
        return
    }

    val resolvedEditorItem = activeEditorState?.let { target ->
        vaultItems.firstOrNull { it.id == target.itemId }
    }
    LaunchedEffect(activeEditorState?.itemId, vaultItems) {
        if (activeEditorState != null && resolvedEditorItem == null) {
            activeEditorState = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val editorState = activeEditorState
        val currentItem = resolvedEditorItem
        if (editorState != null && currentItem != null) {
            val currentMeta = vaultNoteMetaMap[currentItem.id]
            key(editorState.itemId) {
                val initialEditorNote = remember(editorState.itemId) {
                    vaultItemToNoteEntity(currentItem, currentMeta, isArabic)
                }
                NoteEditorScreen(
                    note = initialEditorNote,
                    isCreatingNew = false,
                    initialEditMode = editorState.initialEditMode,
                    isVaultNote = true,
                    isDark = isDark,
                    isArabic = isArabic,
                    isPremium = isPremium,
                    onRequestPremiumUpgrade = onRequestPremiumUpgrade,
                    onBack = { activeEditorState = null },
                    onSave = { title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, isFavorite, checklist, audioDurationSec, audioFilePath, audioByteSize, reminderAt ->
                        val latestItem = vaultItems.firstOrNull { it.id == currentItem.id } ?: currentItem
                        val latestMeta = vaultNoteMetaMap[currentItem.id] ?: currentMeta
                        onUpdateVaultNoteFull(
                            latestItem,
                            latestMeta,
                            title,
                            content,
                            pagesJson,
                            category,
                            colorPreset,
                            backgroundId,
                            customColorArgb,
                            isPinned,
                            isFavorite,
                            checklist,
                            audioDurationSec,
                            audioFilePath,
                            audioByteSize,
                            reminderAt,
                            true
                        )
                        activeEditorState = null
                    },
                    onDelete = {
                        pendingDeleteItem = vaultItems.firstOrNull { it.id == currentItem.id } ?: currentItem
                    },
                    onMoveToVault = { updatedNote ->
                        val latestItem = vaultItems.firstOrNull { it.id == currentItem.id } ?: currentItem
                        activeEditorState = null
                        if (onMoveOutOfVaultWithEdits != null) {
                            onMoveOutOfVaultWithEdits(latestItem, updatedNote)
                        } else {
                            onMoveToNotes(latestItem)
                        }
                    },
                    onAutoSave = { title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, isFavorite, checklist, audioDurationSec, audioFilePath, audioByteSize, reminderAt ->
                        val latestItem = vaultItems.firstOrNull { it.id == currentItem.id } ?: currentItem
                        val latestMeta = vaultNoteMetaMap[currentItem.id] ?: currentMeta
                        onUpdateVaultNoteFull(
                            latestItem,
                            latestMeta,
                            title,
                            content,
                            pagesJson,
                            category,
                            colorPreset,
                            backgroundId,
                            customColorArgb,
                            isPinned,
                            isFavorite,
                            checklist,
                            audioDurationSec,
                            audioFilePath,
                            audioByteSize,
                            reminderAt,
                            false
                        )
                    },
                    onOpenScanner = {
                        activeEditorState = null
                        onOpenScanner()
                    },
                    initialFontSizeSp = editorFontSizeSp,
                    initialTextAlign = editorTextAlign,
                    onFontSizeChanged = onEditorFontSizeChanged,
                    onTextAlignChanged = onEditorTextAlignChanged
                )
            }
        } else {
            FrostedBackdrop(isDark = effectiveDark) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val listTopPadding = 8.dp
                    val listBottomPadding = 28.dp

                    val vaultHeaderContent: @Composable (Modifier) -> Unit = { headerMod ->
                        Column(modifier = headerMod, horizontalAlignment = Alignment.CenterHorizontally) {
                            val selectedMeta = selectedActionItem?.let { vaultNoteMetaMap[it.id] }
                            val selectedEditable = selectedActionItem?.let {
                                isVaultItemEditable(it, selectedMeta)
                            } ?: false

                            VaultTopBar(
                                itemCount = vaultItems.size,
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                viewMode = viewMode,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onSelectViewMode = onSelectViewMode,
                                onOpenStats = { showStatsSheet = true },
                                onBack = {
                                    playbackController.stop()
                                    onBack()
                                },
                                selectedItem = selectedActionItem,
                                selectedItemMeta = selectedMeta,
                                selectedItemEditable = selectedEditable,
                                selectedCount = selectedItemIds.size,
                                totalItemsCount = displayedItems.size,
                                sortOrder = sortOrder,
                                onSelectSortOrder = onSelectSortOrder,
                                onOpenSpotlight = { showSpotlightSheet = true },
                                onClearSelection = { selectedItemIds = emptySet() },
                                onSelectAll = {
                                    selectedItemIds = if (selectedItemIds.size >= displayedItems.size) {
                                        emptySet()
                                    } else {
                                        displayedItems.map { it.id }.toSet()
                                    }
                                },
                                onToggleSelectedPin = { target ->
                                    selectedItemIds = emptySet()
                                    performTogglePin(target)
                                },
                                onToggleSelectedFavorite = { target ->
                                    selectedItemIds = emptySet()
                                    performToggleFavorite(target)
                                },
                                onReminderSelected = { target ->
                                    selectedItemIds = emptySet()
                                    reminderTargetItem = target
                                },
                                onMoveSelectedToNotes = { target ->
                                    selectedItemIds = emptySet()
                                    onMoveToNotes(target)
                                },
                                onEditSelected = { target ->
                                    selectedItemIds = emptySet()
                                    openVaultItem(target, initialEditMode = true)
                                },
                                onExportSelected = { target ->
                                    selectedItemIds = emptySet()
                                    val exportName = target.fileName.ifBlank {
                                        target.title.ifBlank { "vault_note" } + ".txt"
                                    }
                                    pendingExportItem = target
                                    AppLockSuppression.markExternalSystemFlow()
                                    exportFileLauncher.launch(exportName)
                                },
                                onDeleteSelected = { target ->
                                    selectedItemIds = emptySet()
                                    pendingDeleteItem = target
                                },
                                onBatchPin = {
                                    val targets = selectedItemsList
                                    val nextPinned = targets.any { vaultNoteMetaMap[it.id]?.isPinned != true }
                                    selectedItemIds = emptySet()
                                    onBatchPin(targets, nextPinned)
                                },
                                onBatchFavorite = {
                                    val targets = selectedItemsList
                                    val nextFav = targets.any { vaultNoteMetaMap[it.id]?.isFavorite != true }
                                    selectedItemIds = emptySet()
                                    onBatchFavorite(targets, nextFav)
                                },
                                onBatchCategory = { cat ->
                                    val targets = selectedItemsList
                                    selectedItemIds = emptySet()
                                    onBatchCategory(targets, cat)
                                },
                                onBatchMoveToNotes = {
                                    val targets = selectedItemsList
                                    selectedItemIds = emptySet()
                                    onBatchMoveToNotes(targets)
                                },
                                onBatchDelete = {
                                    val targets = selectedItemsList
                                    selectedItemIds = emptySet()
                                    onBatchDelete(targets)
                                }
                            )

                            CategoryChips(
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                selectedCategory = selectedCategory,
                                onSelectCategory = { selectedCategory = it }
                            )

                            SyncStatusActionStrip(
                                isDark = effectiveDark,
                                isOnline = isOnline,
                                isSynced = isSynced,
                                isSyncing = isSyncing,
                                syncState = syncState,
                                onRetrySync = onRetrySync,
                                isCloudSignedIn = isCloudSignedIn,
                                badgeTestTag = "vault_offline_unsynced_badge",
                                retryTestTag = "vault_sync_retry_button",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val vaultFeedContent: @Composable (Modifier) -> Unit = { feedModifier ->
                        if (vaultItems.isEmpty()) {
                            VaultEmptyPlaceholder(
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                textColor = textColor,
                                metaColor = metaColor,
                                modifier = feedModifier
                            )
                        } else if (displayedItems.isEmpty()) {
                            Box(
                                modifier = feedModifier
                                    .padding(32.dp)
                                    .testTag("vault_empty_filter_message"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tr(
                                        "لا توجد نتائج مطابقة",
                                        "Aucune note correspondante",
                                        "No matching notes found",
                                        "Ulac tira yemṣadan"
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = metaColor,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        } else {
                            Box(
                                modifier = feedModifier
                                    .onGloballyPositioned { coords ->
                                        containerCoords = coords
                                    }
                                    .pointerInput(Unit) {
                                        val touchSlop = viewConfiguration.touchSlop

                                        fun findHitItemAndOrigin(pos: Offset): Pair<String, Offset>? {
                                            val mode = currentViewMode
                                            val visibleKeys = visibleKeysForMode(mode)
                                            val rects = rectsForMode(mode)
                                            for ((id, rect) in rects) {
                                                if (id in visibleKeys && rect.contains(pos)) {
                                                    return id to rect.topLeft
                                                }
                                            }
                                            return null
                                        }

                                        awaitEachGesture {
                                            val initialEvent = awaitPointerEvent(PointerEventPass.Initial)
                                            val firstDown = initialEvent.changes.firstOrNull {
                                                it.changedToDownIgnoreConsumed()
                                            } ?: return@awaitEachGesture
                                            if (initialEvent.changes.count { it.pressed } != 1) {
                                                return@awaitEachGesture
                                            }

                                            val pointerId = firstDown.id
                                            val downPos = firstDown.position
                                            val initialHit = findHitItemAndOrigin(downPos)
                                                ?: return@awaitEachGesture

                                            // Hold stationary for 500 ms before activating Contextual Bar / Drag
                                            var latestPos = downPos
                                            var holdActivated = false
                                            val startTime = SystemClock.uptimeMillis()

                                            while (true) {
                                                val remaining = 500L - (SystemClock.uptimeMillis() - startTime)
                                                if (remaining <= 0L) {
                                                    holdActivated = true
                                                    break
                                                }
                                                val nextEvent = withTimeoutOrNull(remaining) {
                                                    awaitPointerEvent(PointerEventPass.Initial)
                                                }
                                                if (nextEvent == null) {
                                                    holdActivated = true
                                                    break
                                                }
                                                val activeCount = nextEvent.changes.count { it.pressed }
                                                val change = nextEvent.changes.firstOrNull { it.id == pointerId }
                                                if (change == null || !change.pressed || activeCount != 1) {
                                                    return@awaitEachGesture
                                                }
                                                latestPos = change.position
                                                if ((latestPos - downPos).getDistance() > touchSlop) {
                                                    return@awaitEachGesture
                                                }
                                            }

                                            if (!holdActivated) return@awaitEachGesture
                                            val hit = findHitItemAndOrigin(latestPos) ?: initialHit
                                            val (hitItemId, cardOrigin) = hit
                                            val listSnapshot = currentDisplayedItems
                                            val hitItem = listSnapshot.firstOrNull { it.id == hitItemId }
                                                ?: return@awaitEachGesture
                                            val metaSnapshot = currentMetaMap
                                            val hitPinned = metaSnapshot[hitItem.id]?.isPinned == true
                                            val canReorderInGroup = sortOrder == NotesSortOrder.CUSTOM &&
                                                currentViewMode in setOf(
                                                    NotesViewMode.GRID,
                                                    NotesViewMode.LIST,
                                                    NotesViewMode.GALLERY,
                                                    NotesViewMode.MAGAZINE,
                                                    NotesViewMode.COMPACT
                                                ) &&
                                                listSnapshot.count {
                                                    (metaSnapshot[it.id]?.isPinned == true) == hitPinned
                                                } > 1

                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            selectedItemIds = if (currentSelectedItemIds.isNotEmpty()) {
                                                currentSelectedItemIds + hitItem.id
                                            } else {
                                                setOf(hitItem.id)
                                            }

                                            val grabRootPos = containerCoords?.takeIf { it.isAttached }
                                                ?.localToRoot(latestPos) ?: latestPos
                                            val dragStartSlop = maxOf(
                                                touchSlop * 1.35f,
                                                with(density) { 12.dp.toPx() }
                                            )
                                            var startedDragging = false

                                            try {
                                                while (true) {
                                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                                    val ch = ev.changes.firstOrNull { it.id == pointerId }
                                                    ev.changes.forEach { it.consume() }
                                                    if (ch == null || !ch.pressed || ev.changes.none { it.pressed }) {
                                                        break
                                                    }
                                                    latestPos = ch.position
                                                    val currentRootPos = containerCoords?.takeIf { it.isAttached }
                                                        ?.localToRoot(latestPos) ?: latestPos
                                                    if (canReorderInGroup && (currentRootPos - grabRootPos).getDistance() > dragStartSlop) {
                                                        startedDragging = true
                                                        break
                                                    }
                                                }

                                                if (!startedDragging) return@awaitEachGesture

                                                val freshOrigin = rectsForMode(currentViewMode)[hitItemId]?.topLeft
                                                    ?: cardOrigin
                                                val freshOriginRoot = containerCoords?.takeIf { it.isAttached }
                                                    ?.localToRoot(freshOrigin) ?: freshOrigin
                                                val computedGrabOffset = grabRootPos - freshOriginRoot

                                                selectedItemIds = emptySet()
                                                draggedItemId = hitItemId
                                                grabOffsetInsideCard = computedGrabOffset
                                                currentPointerPos = latestPos
                                                lastSwappedKey = null
                                                lastSwapTimeMs = 0L
                                                lastSwapPointerPos = latestPos
                                                lastKnownTranslationXY[0] = (latestPos.x - freshOrigin.x - computedGrabOffset.x)
                                                lastKnownTranslationXY[1] = (latestPos.y - freshOrigin.y - computedGrabOffset.y)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                trySwapDraggedItem(latestPos, hitItemId, currentViewMode)

                                                while (true) {
                                                    val dragEvent = awaitPointerEvent(PointerEventPass.Initial)
                                                    val change = dragEvent.changes.firstOrNull { it.id == pointerId }
                                                    dragEvent.changes.forEach { it.consume() }
                                                    if (change == null || !change.pressed || dragEvent.changes.none { it.pressed }) {
                                                        break
                                                    }
                                                    latestPos = change.position
                                                    currentPointerPos = latestPos
                                                    trySwapDraggedItem(latestPos, hitItemId, currentViewMode)
                                                }

                                                val committed = currentDisplayedItems.toList()
                                                pendingCommitOrderIds = committed.map { it.id }
                                                draggedItemId = null
                                                lastKnownTranslationXY[0] = 0f
                                                lastKnownTranslationXY[1] = 0f
                                                onReorderVaultItems(committed)
                                            } finally {
                                                if (draggedItemId != null) {
                                                    draggedItemId = null
                                                    lastKnownTranslationXY[0] = 0f
                                                    lastKnownTranslationXY[1] = 0f
                                                }
                                            }
                                        }
                                    }
                            ) {
                                when (viewMode) {
                                    NotesViewMode.GRID -> {
                                        LazyVerticalStaggeredGrid(
                                            state = gridState,
                                            columns = StaggeredGridCells.Fixed(2),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("vault_notes_grid"),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = listTopPadding,
                                                bottom = listBottomPadding
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalItemSpacing = 12.dp
                                        ) {
                                            staggeredItems(displayedItems, key = { it.id }) { item ->
                                                val metaNote = vaultNoteMetaMap[item.id]
                                                val isDragging = draggedItemId == item.id
                                                val isSelected = item.id in selectedItemIds
                                                val dragScale by animateFloatAsState(
                                                    targetValue = if (isDragging) 1.04f else 1f,
                                                    label = "vault_grid_drag_scale"
                                                )
                                                val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                                DisposableEffect(item.id) {
                                                    onDispose {
                                                        gridPhysicalRects.remove(item.id)
                                                    }
                                                }

                                                val outerSlotModifier = (if (isDragging) {
                                                    Modifier.zIndex(10f)
                                                } else {
                                                    Modifier.animateItem()
                                                }).onGloballyPositioned { coords ->
                                                    val container = containerCoords
                                                    if (container != null && container.isAttached && coords.isAttached) {
                                                        val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                        val rect = Rect(topLeft, coords.size.toSize())
                                                        if (gridPhysicalRects[item.id] != rect) {
                                                            gridPhysicalRects[item.id] = rect
                                                        }
                                                        if (isDragging && slotRectState.value != rect) {
                                                            slotRectState.value = rect
                                                        }
                                                    }
                                                }

                                                val cardDragModifier = if (isDragging) {
                                                    Modifier.graphicsLayer {
                                                        val origin = slotRectState.value?.topLeft
                                                            ?: gridPhysicalRects[item.id]?.topLeft
                                                        val tx: Float
                                                        val ty: Float
                                                        if (origin != null) {
                                                            val computed = currentPointerPos - origin - grabOffsetInsideCard
                                                            lastKnownTranslationXY[0] = computed.x
                                                            lastKnownTranslationXY[1] = computed.y
                                                            tx = computed.x
                                                            ty = computed.y
                                                        } else {
                                                            tx = lastKnownTranslationXY[0]
                                                            ty = lastKnownTranslationXY[1]
                                                        }
                                                        translationX = tx
                                                        translationY = ty
                                                        scaleX = dragScale
                                                        scaleY = dragScale
                                                        shape = RoundedCornerShape(22.dp)
                                                        shadowElevation = 24.dp.toPx()
                                                    }
                                                } else {
                                                    Modifier
                                                }

                                                Box(modifier = outerSlotModifier) {
                                                    VaultNoteStyleCard(
                                                        item = item,
                                                        metaNote = metaNote,
                                                        isDark = effectiveDark,
                                                        isArabic = isArabic,
                                                        isDragging = isDragging,
                                                        isSelected = isSelected,
                                                        onClick = {
                                                            if (selectedItemIds.isNotEmpty()) {
                                                                toggleItemSelection(item)
                                                            } else {
                                                                openVaultItem(item, initialEditMode = false)
                                                            }
                                                        },
                                                        onToggleChecklistItem = { idx -> performToggleChecklist(item, idx) },
                                                        modifier = cardDragModifier
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    NotesViewMode.LIST -> {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("vault_notes_list"),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = listTopPadding,
                                                bottom = listBottomPadding
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            listItems(displayedItems, key = { it.id }) { item ->
                                                val metaNote = vaultNoteMetaMap[item.id]
                                                val isDragging = draggedItemId == item.id
                                                val isSelected = item.id in selectedItemIds
                                                val dragScale by animateFloatAsState(
                                                    targetValue = if (isDragging) 1.03f else 1f,
                                                    label = "vault_list_drag_scale"
                                                )
                                                val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                                DisposableEffect(item.id) {
                                                    onDispose {
                                                        listPhysicalRects.remove(item.id)
                                                    }
                                                }

                                                val outerSlotModifier = (if (isDragging) {
                                                    Modifier.zIndex(10f)
                                                } else {
                                                    Modifier.animateItem()
                                                }).onGloballyPositioned { coords ->
                                                    val container = containerCoords
                                                    if (container != null && container.isAttached && coords.isAttached) {
                                                        val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                        val rect = Rect(topLeft, coords.size.toSize())
                                                        if (listPhysicalRects[item.id] != rect) {
                                                            listPhysicalRects[item.id] = rect
                                                        }
                                                        if (isDragging && slotRectState.value != rect) {
                                                            slotRectState.value = rect
                                                        }
                                                    }
                                                }

                                                val cardDragModifier = if (isDragging) {
                                                    Modifier.graphicsLayer {
                                                        val origin = slotRectState.value?.topLeft
                                                            ?: listPhysicalRects[item.id]?.topLeft
                                                        val tx: Float
                                                        val ty: Float
                                                        if (origin != null) {
                                                            val computed = currentPointerPos - origin - grabOffsetInsideCard
                                                            lastKnownTranslationXY[0] = computed.x
                                                            lastKnownTranslationXY[1] = computed.y
                                                            tx = computed.x
                                                            ty = computed.y
                                                        } else {
                                                            tx = lastKnownTranslationXY[0]
                                                            ty = lastKnownTranslationXY[1]
                                                        }
                                                        translationX = tx
                                                        translationY = ty
                                                        scaleX = dragScale
                                                        scaleY = dragScale
                                                        shape = RoundedCornerShape(22.dp)
                                                        shadowElevation = 24.dp.toPx()
                                                    }
                                                } else {
                                                    Modifier
                                                }

                                                Box(modifier = outerSlotModifier) {
                                                    VaultNoteStyleCard(
                                                        item = item,
                                                        metaNote = metaNote,
                                                        isDark = effectiveDark,
                                                        isArabic = isArabic,
                                                        isDragging = isDragging,
                                                        isSelected = isSelected,
                                                        onClick = {
                                                            if (selectedItemIds.isNotEmpty()) {
                                                                toggleItemSelection(item)
                                                            } else {
                                                                openVaultItem(item, initialEditMode = false)
                                                            }
                                                        },
                                                        onToggleChecklistItem = { idx -> performToggleChecklist(item, idx) },
                                                        modifier = cardDragModifier
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    NotesViewMode.GALLERY -> {
                                        LazyVerticalGrid(
                                            state = galleryState,
                                            columns = GridCells.Adaptive(minSize = 158.dp),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("vault_notes_gallery"),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = listTopPadding,
                                                bottom = listBottomPadding
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            gridItems(displayedItems, key = { it.id }) { item ->
                                                val metaNote = vaultNoteMetaMap[item.id]
                                                val isDragging = draggedItemId == item.id
                                                val isSelected = item.id in selectedItemIds
                                                val dragScale by animateFloatAsState(
                                                    targetValue = if (isDragging) 1.04f else 1f,
                                                    label = "vault_gallery_drag_scale"
                                                )
                                                val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                                DisposableEffect(item.id) {
                                                    onDispose {
                                                        galleryPhysicalRects.remove(item.id)
                                                    }
                                                }

                                                val outerSlotModifier = (if (isDragging) {
                                                    Modifier.zIndex(10f)
                                                } else {
                                                    Modifier.animateItem()
                                                }).onGloballyPositioned { coords ->
                                                    val container = containerCoords
                                                    if (container != null && container.isAttached && coords.isAttached) {
                                                        val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                        val rect = Rect(topLeft, coords.size.toSize())
                                                        if (galleryPhysicalRects[item.id] != rect) {
                                                            galleryPhysicalRects[item.id] = rect
                                                        }
                                                        if (isDragging && slotRectState.value != rect) {
                                                            slotRectState.value = rect
                                                        }
                                                    }
                                                }

                                                val cardDragModifier = if (isDragging) {
                                                    Modifier.graphicsLayer {
                                                        val origin = slotRectState.value?.topLeft
                                                            ?: galleryPhysicalRects[item.id]?.topLeft
                                                        val tx: Float
                                                        val ty: Float
                                                        if (origin != null) {
                                                            val computed = currentPointerPos - origin - grabOffsetInsideCard
                                                            lastKnownTranslationXY[0] = computed.x
                                                            lastKnownTranslationXY[1] = computed.y
                                                            tx = computed.x
                                                            ty = computed.y
                                                        } else {
                                                            tx = lastKnownTranslationXY[0]
                                                            ty = lastKnownTranslationXY[1]
                                                        }
                                                        translationX = tx
                                                        translationY = ty
                                                        scaleX = dragScale
                                                        scaleY = dragScale
                                                        shape = RoundedCornerShape(24.dp)
                                                        shadowElevation = 24.dp.toPx()
                                                    }
                                                } else {
                                                    Modifier
                                                }

                                                Box(modifier = outerSlotModifier) {
                                                    VaultGalleryCard(
                                                        item = item,
                                                        metaNote = metaNote,
                                                        isDark = effectiveDark,
                                                        isArabic = isArabic,
                                                        isDragging = isDragging,
                                                        isSelected = isSelected,
                                                        onClick = {
                                                            if (selectedItemIds.isNotEmpty()) {
                                                                toggleItemSelection(item)
                                                            } else {
                                                                openVaultItem(item, initialEditMode = false)
                                                            }
                                                        },
                                                        modifier = cardDragModifier
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    NotesViewMode.MAGAZINE -> {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("vault_notes_magazine"),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = listTopPadding,
                                                bottom = listBottomPadding
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            itemsIndexed(displayedItems, key = { _, item -> item.id }) { index, item ->
                                                val metaNote = vaultNoteMetaMap[item.id]
                                                val isDragging = draggedItemId == item.id
                                                val isSelected = item.id in selectedItemIds
                                                val dragScale by animateFloatAsState(
                                                    targetValue = if (isDragging) 1.03f else 1f,
                                                    label = "vault_magazine_drag_scale"
                                                )
                                                val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                                DisposableEffect(item.id) {
                                                    onDispose {
                                                        listPhysicalRects.remove(item.id)
                                                    }
                                                }

                                                val outerSlotModifier = (if (isDragging) {
                                                    Modifier.zIndex(10f)
                                                } else {
                                                    Modifier.animateItem()
                                                }).onGloballyPositioned { coords ->
                                                    val container = containerCoords
                                                    if (container != null && container.isAttached && coords.isAttached) {
                                                        val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                        val rect = Rect(topLeft, coords.size.toSize())
                                                        if (listPhysicalRects[item.id] != rect) {
                                                            listPhysicalRects[item.id] = rect
                                                        }
                                                        if (isDragging && slotRectState.value != rect) {
                                                            slotRectState.value = rect
                                                        }
                                                    }
                                                }

                                                val cardDragModifier = if (isDragging) {
                                                    Modifier.graphicsLayer {
                                                        val origin = slotRectState.value?.topLeft
                                                            ?: listPhysicalRects[item.id]?.topLeft
                                                        val tx: Float
                                                        val ty: Float
                                                        if (origin != null) {
                                                            val computed = currentPointerPos - origin - grabOffsetInsideCard
                                                            lastKnownTranslationXY[0] = computed.x
                                                            lastKnownTranslationXY[1] = computed.y
                                                            tx = computed.x
                                                            ty = computed.y
                                                        } else {
                                                            tx = lastKnownTranslationXY[0]
                                                            ty = lastKnownTranslationXY[1]
                                                        }
                                                        translationX = tx
                                                        translationY = ty
                                                        scaleX = dragScale
                                                        scaleY = dragScale
                                                        shape = RoundedCornerShape(24.dp)
                                                        shadowElevation = 24.dp.toPx()
                                                    }
                                                } else {
                                                    Modifier
                                                }

                                                Box(modifier = outerSlotModifier) {
                                                    VaultMagazineCard(
                                                        item = item,
                                                        metaNote = metaNote,
                                                        issueIndex = index,
                                                        isLeadFeature = index == 0,
                                                        isDark = effectiveDark,
                                                        isArabic = isArabic,
                                                        isDragging = isDragging,
                                                        isSelected = isSelected,
                                                        onClick = {
                                                            if (selectedItemIds.isNotEmpty()) {
                                                                toggleItemSelection(item)
                                                            } else {
                                                                openVaultItem(item, initialEditMode = false)
                                                            }
                                                        },
                                                        modifier = cardDragModifier
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    NotesViewMode.COMPACT -> {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("vault_notes_compact"),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = listTopPadding,
                                                bottom = listBottomPadding
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listItems(displayedItems, key = { it.id }) { item ->
                                                val metaNote = vaultNoteMetaMap[item.id]
                                                val isDragging = draggedItemId == item.id
                                                val isSelected = item.id in selectedItemIds
                                                val dragScale by animateFloatAsState(
                                                    targetValue = if (isDragging) 1.02f else 1f,
                                                    label = "vault_compact_drag_scale"
                                                )
                                                val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                                DisposableEffect(item.id) {
                                                    onDispose {
                                                        listPhysicalRects.remove(item.id)
                                                    }
                                                }

                                                val outerSlotModifier = (if (isDragging) {
                                                    Modifier.zIndex(10f)
                                                } else {
                                                    Modifier.animateItem()
                                                }).onGloballyPositioned { coords ->
                                                    val container = containerCoords
                                                    if (container != null && container.isAttached && coords.isAttached) {
                                                        val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                        val rect = Rect(topLeft, coords.size.toSize())
                                                        if (listPhysicalRects[item.id] != rect) {
                                                            listPhysicalRects[item.id] = rect
                                                        }
                                                        if (isDragging && slotRectState.value != rect) {
                                                            slotRectState.value = rect
                                                        }
                                                    }
                                                }

                                                val cardDragModifier = if (isDragging) {
                                                    Modifier.graphicsLayer {
                                                        val origin = slotRectState.value?.topLeft
                                                            ?: listPhysicalRects[item.id]?.topLeft
                                                        val tx: Float
                                                        val ty: Float
                                                        if (origin != null) {
                                                            val computed = currentPointerPos - origin - grabOffsetInsideCard
                                                            lastKnownTranslationXY[0] = computed.x
                                                            lastKnownTranslationXY[1] = computed.y
                                                            tx = computed.x
                                                            ty = computed.y
                                                        } else {
                                                            tx = lastKnownTranslationXY[0]
                                                            ty = lastKnownTranslationXY[1]
                                                        }
                                                        translationX = tx
                                                        translationY = ty
                                                        scaleX = dragScale
                                                        scaleY = dragScale
                                                        shape = RoundedCornerShape(16.dp)
                                                        shadowElevation = 20.dp.toPx()
                                                    }
                                                } else {
                                                    Modifier
                                                }

                                                Box(modifier = outerSlotModifier) {
                                                    VaultCompactCard(
                                                        item = item,
                                                        metaNote = metaNote,
                                                        isDark = effectiveDark,
                                                        isArabic = isArabic,
                                                        isDragging = isDragging,
                                                        isSelected = isSelected,
                                                        onClick = {
                                                            if (selectedItemIds.isNotEmpty()) {
                                                                toggleItemSelection(item)
                                                            } else {
                                                                openVaultItem(item, initialEditMode = false)
                                                            }
                                                        },
                                                        modifier = cardDragModifier
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    NotesViewMode.TIMELINE -> {
                                        val timelineAccent = activePreset.primary
                                        val todayLabel = tr("اليوم", "Aujourd'hui", "Today", "Ass-a")
                                        val yesterdayLabel = tr("أمس", "Hier", "Yesterday", "Iḍelli")
                                        val thisWeekLabel = tr("هذا الأسبوع", "Cette semaine", "This Week", "Imalas-a")
                                        val timelineBuckets = remember(displayedItems, vaultNoteMetaMap, isArabic, todayLabel, yesterdayLabel, thisWeekLabel) {
                                            groupChronologically(
                                                items = displayedItems,
                                                isArabic = isArabic,
                                                todayLabel = todayLabel,
                                                yesterdayLabel = yesterdayLabel,
                                                thisWeekLabel = thisWeekLabel,
                                                timestampOf = { item -> vaultNoteMetaMap[item.id]?.updatedAt ?: item.createdAt }
                                            )
                                        }
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("vault_notes_timeline"),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = listTopPadding,
                                                bottom = listBottomPadding
                                            )
                                        ) {
                                            timelineBuckets.forEach { bucket ->
                                                item(key = "vault_timeline_header_${bucket.key}") {
                                                    TimelineSectionHeader(
                                                        label = bucket.label,
                                                        count = bucket.items.size,
                                                        accentColor = timelineAccent,
                                                        isDark = effectiveDark,
                                                        sectionKey = bucket.key
                                                    )
                                                }
                                                itemsIndexed(bucket.items, key = { _, item -> item.id }) { idx, item ->
                                                    val metaNote = vaultNoteMetaMap[item.id]
                                                    val isSelected = item.id in selectedItemIds
                                                    DisposableEffect(item.id) {
                                                        onDispose {
                                                            listPhysicalRects.remove(item.id)
                                                        }
                                                    }
                                                    val slotModifier = Modifier
                                                        .animateItem()
                                                        .onGloballyPositioned { coords ->
                                                            val container = containerCoords
                                                            if (container != null && container.isAttached && coords.isAttached) {
                                                                val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                                val rect = Rect(topLeft, coords.size.toSize())
                                                                if (listPhysicalRects[item.id] != rect) {
                                                                    listPhysicalRects[item.id] = rect
                                                                }
                                                            }
                                                        }
                                                    Box(modifier = slotModifier) {
                                                        VaultTimelineRow(
                                                            item = item,
                                                            metaNote = metaNote,
                                                            isDark = effectiveDark,
                                                            isArabic = isArabic,
                                                            isRecentDayBucket = bucket.isRecentDayBucket,
                                                            showTopConnector = idx > 0,
                                                            showBottomConnector = idx < bucket.items.lastIndex,
                                                            isSelected = isSelected,
                                                            onClick = {
                                                                if (selectedItemIds.isNotEmpty()) {
                                                                    toggleItemSelection(item)
                                                                } else {
                                                                    openVaultItem(item, initialEditMode = false)
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    NotesViewMode.KANBAN -> {
                                        VaultKanbanBoardView(
                                            items = displayedItems,
                                            metaMap = vaultNoteMetaMap,
                                            selectedIds = selectedItemIds,
                                            isDark = effectiveDark,
                                            isArabic = isArabic,
                                            topPadding = listTopPadding,
                                            bottomPadding = listBottomPadding,
                                            onItemClick = { item ->
                                                if (selectedItemIds.isNotEmpty()) toggleItemSelection(item)
                                                else openVaultItem(item, initialEditMode = false)
                                            },
                                            onItemLongPress = { item ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedItemIds = selectedItemIds + item.id
                                            }
                                        )
                                    }

                                    NotesViewMode.CALENDAR -> {
                                        VaultCalendarAgendaView(
                                            items = displayedItems,
                                            metaMap = vaultNoteMetaMap,
                                            selectedIds = selectedItemIds,
                                            isDark = effectiveDark,
                                            isArabic = isArabic,
                                            topPadding = listTopPadding,
                                            bottomPadding = listBottomPadding,
                                            onItemClick = { item ->
                                                if (selectedItemIds.isNotEmpty()) toggleItemSelection(item)
                                                else openVaultItem(item, initialEditMode = false)
                                            },
                                            onItemLongPress = { item ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedItemIds = selectedItemIds + item.id
                                            }
                                        )
                                    }

                                    NotesViewMode.FOCUS_DECK -> {
                                        VaultFocusDeckView(
                                            items = displayedItems,
                                            metaMap = vaultNoteMetaMap,
                                            selectedIds = selectedItemIds,
                                            isDark = effectiveDark,
                                            isArabic = isArabic,
                                            topPadding = listTopPadding,
                                            bottomPadding = listBottomPadding,
                                            onItemClick = { item ->
                                                if (selectedItemIds.isNotEmpty()) toggleItemSelection(item)
                                                else openVaultItem(item, initialEditMode = false)
                                            },
                                            onItemLongPress = { item ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedItemIds = selectedItemIds + item.id
                                            }
                                        )
                                    }

                                    NotesViewMode.STACKS -> {
                                        VaultSmartStacksView(
                                            items = displayedItems,
                                            metaMap = vaultNoteMetaMap,
                                            selectedIds = selectedItemIds,
                                            isDark = effectiveDark,
                                            isArabic = isArabic,
                                            topPadding = listTopPadding,
                                            bottomPadding = listBottomPadding,
                                            onItemClick = { item ->
                                                if (selectedItemIds.isNotEmpty()) toggleItemSelection(item)
                                                else openVaultItem(item, initialEditMode = false)
                                            },
                                            onItemLongPress = { item ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedItemIds = selectedItemIds + item.id
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val vaultSkeletonItemCount = resolveSkeletonItemCount(lastKnownItemCount, defaultCount = 6)
                    val isVaultInitialLoading = vaultItems.isEmpty() && isInitialLoading
                    val showDebouncedVaultSkeleton = rememberDebouncedLoading(
                        isLoading = isVaultInitialLoading && vaultSkeletonItemCount > 0,
                        delayMs = 150L
                    )
                    val vaultRenderPhase = when {
                        isVaultInitialLoading && vaultSkeletonItemCount > 0 && showDebouncedVaultSkeleton -> FeedRenderPhase.LOADING
                        isVaultInitialLoading -> FeedRenderPhase.WAITING
                        displayedItems.isNotEmpty() -> FeedRenderPhase.CONTENT
                        else -> FeedRenderPhase.EMPTY
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(
                            modifier = modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .testTag("vault_screen"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            vaultHeaderContent(Modifier.fillMaxWidth())
                            Crossfade(
                                targetState = vaultRenderPhase,
                                animationSpec = tween(durationMillis = 220),
                                label = "vault_feed_crossfade",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) { phase ->
                                when (phase) {
                                    FeedRenderPhase.WAITING -> Box(modifier = Modifier.fillMaxSize())
                                    FeedRenderPhase.LOADING -> VaultLoadingSkeleton(
                                        isDark = effectiveDark,
                                        isOnline = isOnline,
                                        isSynced = isSynced,
                                        isSyncing = isSyncing,
                                        syncState = syncState,
                                        onRetrySync = onRetrySync,
                                        isCloudSignedIn = isCloudSignedIn,
                                        showTopBar = false,
                                        viewMode = viewMode,
                                        itemCount = vaultSkeletonItemCount,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    FeedRenderPhase.CONTENT,
                                    FeedRenderPhase.EMPTY -> vaultFeedContent(Modifier.fillMaxSize())
                                }
                            }
                        }
                    }

                    // Custom Frosted Glass Snackbar Host
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 20.dp, start = 20.dp, end = 20.dp)
                    ) { data ->
                        LiquidGlassCard(
                            isDark = effectiveDark,
                            tint = GlassTint.FROST,
                            shape = RoundedCornerShape(18.dp),
                            borderWidth = 1.2.dp
                        ) {
                            Text(
                                text = data.visuals.message,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (effectiveDark) Color.White else Color(0xFF0F172A)
                                )
                            )
                        }
                    }
                }
            }
        }

        // Stats Bottom Sheet
        if (showStatsSheet) {
            val statsNotes = remember(vaultItems, vaultNoteMetaMap, isArabic) {
                vaultItems.map { vaultItemToNoteEntity(it, vaultNoteMetaMap[it.id], isArabic) }
            }
            StatsBottomSheet(
                notes = statsNotes,
                isDark = effectiveDark,
                isArabic = isArabic,
                vaultItemCount = vaultItems.size,
                onSelectCategoryFilter = { category ->
                    selectedCategory = category
                    showStatsSheet = false
                },
                onDismiss = { showStatsSheet = false }
            )
        }

        // Spotlight Quick Command & Vault Search Sheet
        if (showSpotlightSheet) {
            SpotlightCommandSheet(
                isDark = effectiveDark,
                isArabic = isArabic,
                notes = emptyList(),
                archivedNotes = emptyList(),
                vaultItems = vaultItems,
                vaultUnlocked = isVaultUnlocked,
                scannedDocuments = scannedDocuments,
                onDismiss = { showSpotlightSheet = false },
                onOpenNote = { _ -> onBack() },
                onOpenVaultItem = { item -> openVaultItem(item, initialEditMode = false) },
                onOpenScannedDocument = { doc -> onOpenScannedDocument(doc) },
                onNewNote = { onBack() },
                onNewChecklist = { onBack() },
                onNewVoiceMemo = { onBack() },
                onOpenScanner = { onOpenScanner() },
                onOpenPdfStudio = onOpenPdfStudio,
                onOpenVault = {},
                onOpenStats = { showStatsSheet = true },
                onOpenThemes = { onBack() }
            )
        }

        // Draft Reminder Picker Dialog
        reminderTargetItem?.let { target ->
            val currentReminderAt = vaultNoteMetaMap[target.id]?.reminderAt ?: 0L
            val permDeniedMsg = tr(
                "تم حفظ التذكير — فعّل الإشعارات من إعدادات الهاتف لتصلك التنبيهات",
                "Rappel enregistré — activez les notifications pour recevoir l'alerte",
                "Reminder saved — enable notifications in settings to receive alerts",
                "Asmekti yettwasekles — rmed ilɣuten i wakken ad k-d-awḍen"
            )
            NoteReminderDialog(
                currentReminderAt = currentReminderAt,
                isDark = effectiveDark,
                isArabic = isArabic,
                onConfirmReminder = { millis ->
                    performSetReminder(target, millis)
                    reminderTargetItem = null
                },
                onClearReminder = {
                    performSetReminder(target, 0L)
                    reminderTargetItem = null
                },
                onPermissionDenied = {
                    onShowSnackbar(permDeniedMsg)
                },
                onDismiss = { reminderTargetItem = null }
            )
        }

        // Fallback dialog ONLY for non-text binary files (PDFs, images, archives)
        previewBinaryItem?.let { item ->
            VaultBinaryPreviewDialog(
                item = item,
                effectiveDark = effectiveDark,
                primaryAccent = primaryAccent,
                textColor = textColor,
                metaColor = metaColor,
                onMoveToNotes = {
                    previewBinaryItem = null
                    onMoveToNotes(item)
                },
                onExport = {
                    previewBinaryItem = null
                    pendingExportItem = item
                    val exportName = item.fileName.ifBlank { item.title.ifBlank { "vault_item" } + ".bin" }
                    AppLockSuppression.markExternalSystemFlow()
                    exportFileLauncher.launch(exportName)
                },
                onDelete = {
                    previewBinaryItem = null
                    pendingDeleteItem = item
                },
                onDismiss = { previewBinaryItem = null }
            )
        }

        // Confirm Permanent Delete Dialog
        pendingDeleteItem?.let { item ->
            VaultDeleteConfirmDialog(
                item = item,
                effectiveDark = effectiveDark,
                textColor = textColor,
                metaColor = metaColor,
                onConfirmDelete = {
                    pendingDeleteItem = null
                    if (activeEditorState?.itemId == item.id) {
                        activeEditorState = null
                    }
                    onDeleteItem(item)
                },
                onDismiss = { pendingDeleteItem = null }
            )
        }
    }
}
