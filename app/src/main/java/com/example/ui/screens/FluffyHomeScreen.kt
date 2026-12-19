package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.ui.components.AppearanceCallbacks
import com.example.ui.components.CalendarAgendaView
import com.example.ui.components.FluffyBottomBar
import com.example.ui.components.FloatingGlassDock
import com.example.ui.components.FocusDeckView
import com.example.ui.components.CompactNoteCard
import com.example.ui.components.FluffyTopBar
import com.example.ui.components.FolderManagerAndPickerDialog
import com.example.ui.components.GalleryNoteCard
import com.example.ui.components.HomeCardsSkeletonGrid
import com.example.ui.components.KanbanBoardView
import com.example.ui.components.MagazineNoteCard
import com.example.ui.components.NoteCard
import com.example.ui.components.NoteReminderDialog
import com.example.ui.components.NoteTemplatesDialog
import com.example.ui.components.SettingsDrawer
import com.example.ui.components.SmartStacksView
import com.example.ui.components.SpotlightCommandSheet
import com.example.ui.components.StatsBottomSheet
import com.example.ui.components.TimelineNoteRow
import com.example.ui.components.TimelineSectionHeader
import com.example.ui.components.VoiceRecorderDialog
import com.example.ui.components.groupChronologically
import com.example.ui.components.rememberDebouncedLoading
import com.example.ui.components.resolveSkeletonItemCount
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import com.example.update.UpdateUiState
import com.example.viewmodel.FeedRenderPhase
import com.example.viewmodel.FeedUiState
import com.example.viewmodel.FluffyViewModel
import com.example.viewmodel.SyncState
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FluffyHomeScreen(
    viewModel: FluffyViewModel,
    onToggleBiometricAuth: (Boolean) -> Unit,
    scannedDocuments: List<ScannedDocumentEntity> = emptyList(),
    onOpenScannedDocument: (ScannedDocumentEntity) -> Unit = {},
    onOpenPdfStudio: () -> Unit = {},
    onOpenKnowledgeGraph: () -> Unit = {},
    onOpenFreeAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalAppThemePreset.current.isDark
    val isArabic by viewModel.isArabic.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val isGridView by viewModel.isGridView.collectAsState()
    val selectedThemeId by viewModel.selectedThemeId.collectAsState()
    val isColoredBordersEnabled by viewModel.isColoredBordersEnabled.collectAsState()
    val isFloatingGlassDockEnabled by viewModel.isFloatingGlassDockEnabled.collectAsState()
    val fabMenuStyle by viewModel.fabMenuStyle.collectAsState()
    val selectedFontId by viewModel.selectedFontId.collectAsState()
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val isScreenshotProtectionEnabled by viewModel.isScreenshotProtectionEnabled.collectAsState()
    val isVaultLockEnabled by viewModel.isVaultLockEnabled.collectAsState()
    val hasVaultPasskey by viewModel.hasVaultPasskey.collectAsState()
    val isSettingsDrawerOpen by viewModel.isSettingsDrawerOpen.collectAsState()
    val requestedSettingsPage by viewModel.requestedSettingsPage.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val notesSortOrder by viewModel.notesSortOrder.collectAsState()
    val notes by viewModel.filteredNotes.collectAsState()
    val vaultItems by viewModel.vaultItems.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlockedForSession.collectAsState()
    val showStats by viewModel.showStatsSheet.collectAsState()
    val showVoiceRecorder by viewModel.showVoiceRecorder.collectAsState()
    val snackbarMsg by viewModel.snackbarMessage.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsState()
    val driveBackupState by viewModel.driveBackupState.collectAsState()
    val localBackupState by viewModel.localBackupState.collectAsState()
    val isGuestMode by viewModel.isGuestMode.collectAsState()
    val isPremium by viewModel.isPremium.collectAsState()
    val pendingAdminRequestsCount by viewModel.pendingAdminRequestsCount.collectAsState()
    val profileFirstName by viewModel.profileFirstName.collectAsState()
    val profileLastName by viewModel.profileLastName.collectAsState()
    val profileAvatarChoice by viewModel.profileAvatarChoice.collectAsState()
    val useGoogleAccountName by viewModel.useGoogleAccountName.collectAsState()
    val appearanceConfig by viewModel.appearanceConfig.collectAsState()
    val discoveredTags by viewModel.allDiscoveredTags.collectAsState()
    val systemIsDark = androidx.compose.foundation.isSystemInDarkTheme()
    val archivedNotes by viewModel.archivedNotes.collectAsState()
    val trashedNotes by viewModel.trashedNotes.collectAsState()
    val folders by viewModel.allFolders.collectAsState()
    val selectedFolderId by viewModel.selectedFolderId.collectAsState()
    val allActiveNotes by viewModel.allActiveNotes.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val isSynced by viewModel.isSynced.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val hasLoadedInitialNotes by viewModel.hasLoadedInitialNotes.collectAsState()
    val hasLoadedInitialArchive by viewModel.hasLoadedInitialArchive.collectAsState()
    val hasLoadedInitialTrash by viewModel.hasLoadedInitialTrash.collectAsState()
    val lastKnownHomeNotesCount by viewModel.lastKnownHomeNotesCount.collectAsState()
    val lastKnownArchiveNotesCount by viewModel.lastKnownArchiveNotesCount.collectAsState()
    val lastKnownTrashNotesCount by viewModel.lastKnownTrashNotesCount.collectAsState()
    val homeSkeletonItemCount = resolveSkeletonItemCount(lastKnownHomeNotesCount, defaultCount = 6)
    val homeFeedUiState by viewModel.homeFeedUiState.collectAsState()
    val isHomeInitialLoading = homeFeedUiState is FeedUiState.Loading
    val showDebouncedHomeSkeleton = rememberDebouncedLoading(
        isLoading = isHomeInitialLoading && homeSkeletonItemCount > 0,
        delayMs = 150L
    )
    val homeRenderPhase = when {
        isHomeInitialLoading && homeSkeletonItemCount > 0 && showDebouncedHomeSkeleton -> FeedRenderPhase.LOADING
        isHomeInitialLoading -> FeedRenderPhase.WAITING
        homeFeedUiState is FeedUiState.Content -> FeedRenderPhase.CONTENT
        else -> FeedRenderPhase.EMPTY
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gridState = rememberLazyStaggeredGridState()
    val galleryState = rememberLazyGridState()
    val listState = rememberLazyListState()

    var displayedNotes by remember { mutableStateOf(notes) }
    var draggedNoteId by remember { mutableStateOf<Long?>(null) }
    var selectedNoteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var reminderTargetNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showSpotlightSheet by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showFolderManagerDialog by remember { mutableStateOf(false) }
    var folderMoveTargets by remember { mutableStateOf<List<NoteEntity>>(emptyList()) }
    var currentPointerPos by remember { mutableStateOf(Offset.Zero) }
    var grabOffsetInsideCard by remember { mutableStateOf(Offset.Zero) }
    var pendingCommitOrderIds by remember { mutableStateOf<List<Long>?>(null) }
    var lastSwappedKey by remember { mutableStateOf<Long?>(null) }
    var lastSwapTimeMs by remember { mutableLongStateOf(0L) }
    var lastSwapPointerPos by remember { mutableStateOf(Offset.Zero) }
    val lastKnownTranslationXY = remember { floatArrayOf(0f, 0f) }

    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val gridPhysicalRects = remember { mutableMapOf<Long, Rect>() }
    val galleryPhysicalRects = remember { mutableMapOf<Long, Rect>() }
    val listPhysicalRects = remember { mutableMapOf<Long, Rect>() }

    val currentDisplayedNotes by rememberUpdatedState(displayedNotes)
    val currentViewMode by rememberUpdatedState(viewMode)
    val currentNotes by rememberUpdatedState(notes)
    val currentSelectedNoteIds by rememberUpdatedState(selectedNoteIds)

    val selectedNotesList = remember(displayedNotes, notes, selectedNoteIds) {
        if (selectedNoteIds.isEmpty()) emptyList()
        else (displayedNotes + notes).distinctBy { it.id }.filter { it.id in selectedNoteIds }
    }
    val selectedActionNote = if (selectedNoteIds.size == 1) selectedNotesList.firstOrNull() else null

    fun toggleNoteSelection(note: NoteEntity) {
        selectedNoteIds = if (note.id in selectedNoteIds) {
            selectedNoteIds - note.id
        } else {
            selectedNoteIds + note.id
        }
    }

    val swapHysteresisPx = with(density) { 28.dp.toPx() }

    BackHandler(enabled = selectedNoteIds.isNotEmpty()) {
        selectedNoteIds = emptySet()
    }

    val effectiveDisplayedNotes = if (draggedNoteId == null && pendingCommitOrderIds == null) notes else displayedNotes

    LaunchedEffect(notes, draggedNoteId, pendingCommitOrderIds) {
        if (draggedNoteId == null) {
            val pending = pendingCommitOrderIds
            if (pending == null || notes.map { it.id } == pending) {
                displayedNotes = notes
                pendingCommitOrderIds = null
            }
        }
        val availableIds = notes.map { it.id }.toSet()
        if (selectedNoteIds.any { it !in availableIds }) {
            selectedNoteIds = selectedNoteIds.intersect(availableIds)
        }
    }

    LaunchedEffect(pendingCommitOrderIds) {
        if (pendingCommitOrderIds != null) {
            delay(600L)
            if (draggedNoteId == null) {
                displayedNotes = currentNotes
                pendingCommitOrderIds = null
            }
        }
    }

    fun visibleKeysForMode(mode: NotesViewMode): Set<Long> {
        return when (mode) {
            NotesViewMode.GRID -> gridState.layoutInfo.visibleItemsInfo.mapNotNullTo(HashSet()) { it.key as? Long }
            NotesViewMode.GALLERY -> galleryState.layoutInfo.visibleItemsInfo.mapNotNullTo(HashSet()) { it.key as? Long }
            NotesViewMode.LIST, NotesViewMode.MAGAZINE, NotesViewMode.COMPACT, NotesViewMode.TIMELINE ->
                listState.layoutInfo.visibleItemsInfo.mapNotNullTo(HashSet()) { it.key as? Long }
            NotesViewMode.KANBAN, NotesViewMode.CALENDAR, NotesViewMode.FOCUS_DECK, NotesViewMode.STACKS -> emptySet()
        }
    }

    fun rectsForMode(mode: NotesViewMode): MutableMap<Long, Rect> {
        return when (mode) {
            NotesViewMode.GRID -> gridPhysicalRects
            NotesViewMode.GALLERY -> galleryPhysicalRects
            NotesViewMode.LIST, NotesViewMode.MAGAZINE, NotesViewMode.COMPACT, NotesViewMode.TIMELINE -> listPhysicalRects
            NotesViewMode.KANBAN, NotesViewMode.CALENDAR, NotesViewMode.FOCUS_DECK, NotesViewMode.STACKS -> listPhysicalRects
        }
    }

    fun trySwapDraggedNote(pointerPos: Offset, activeDragId: Long, mode: NotesViewMode) {
        val currentList = currentDisplayedNotes
        val draggedNote = currentList.firstOrNull { it.id == activeDragId } ?: return
        val visibleKeys = visibleKeysForMode(mode)
        val rects = rectsForMode(mode)
        val isTwoCol = mode.isGridLike

        val candidateKey: Long? = rects.entries.firstOrNull { (id, rect) ->
            if (id == activeDragId || id !in visibleKeys) return@firstOrNull false
            if (isTwoCol) {
                rect.contains(pointerPos)
            } else {
                pointerPos.y in rect.top..rect.bottom
            }
        }?.key

        if (candidateKey == null) return

        val candidateNote = currentList.firstOrNull { it.id == candidateKey } ?: return
        // Pinned notes ALWAYS remain in the pinned top section and only swap with other pinned notes
        if (draggedNote.isPinned != candidateNote.isPinned) return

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
            displayedNotes = mutable
            lastSwappedKey = candidateKey
            lastSwapTimeMs = now
            lastSwapPointerPos = pointerPos
        }
    }

    // Smooth edge auto-scrolling while holding & dragging a note near the top/bottom edges
    LaunchedEffect(draggedNoteId, viewMode) {
        val activeDragId = draggedNoteId ?: return@LaunchedEffect
        val edgeZonePx = with(density) { 64.dp.toPx() }
        val maxScrollStep = with(density) { 14.dp.toPx() }

        while (draggedNoteId == activeDragId) {
            val activeMode = currentViewMode
            val viewportHeight = when (activeMode) {
                NotesViewMode.GRID -> gridState.layoutInfo.viewportSize.height.toFloat()
                NotesViewMode.GALLERY -> galleryState.layoutInfo.viewportSize.height.toFloat()
                NotesViewMode.LIST, NotesViewMode.MAGAZINE, NotesViewMode.COMPACT, NotesViewMode.TIMELINE ->
                    listState.layoutInfo.viewportSize.height.toFloat()
                NotesViewMode.KANBAN, NotesViewMode.CALENDAR, NotesViewMode.FOCUS_DECK, NotesViewMode.STACKS -> 0f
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
                    NotesViewMode.LIST, NotesViewMode.MAGAZINE, NotesViewMode.COMPACT, NotesViewMode.TIMELINE ->
                        listState.scrollBy(scrollDelta)
                    NotesViewMode.KANBAN, NotesViewMode.CALENDAR, NotesViewMode.FOCUS_DECK, NotesViewMode.STACKS -> Unit
                }
                trySwapDraggedNote(currentPointerPos, activeDragId, activeMode)
            }
            withFrameNanos { }
        }
    }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        FrostedBackdrop(isDark = isDark) {
            var dragStartX by remember { mutableFloatStateOf(0f) }
            var totalDragX by remember { mutableFloatStateOf(0f) }
            var drawerTriggered by remember { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Settings drawer swipe gesture: reaches all the way from the edge up to the midpoint of the screen
                .pointerInput(isArabic) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragStartX = offset.x
                            totalDragX = 0f
                            drawerTriggered = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (draggedNoteId != null) return@detectHorizontalDragGestures
                            totalDragX += dragAmount
                            if (!drawerTriggered) {
                                val halfWidth = size.width / 2f
                                if (isArabic) {
                                    // In Arabic: right half (from right edge up to center of screen) swiping left
                                    if (dragStartX >= halfWidth && totalDragX < -24f) {
                                        drawerTriggered = true
                                        viewModel.openSettingsDrawer()
                                    }
                                } else {
                                    // In English: left half (from left edge up to center of screen) swiping right
                                    if (dragStartX <= halfWidth && totalDragX > 24f) {
                                        drawerTriggered = true
                                        viewModel.openSettingsDrawer()
                                    }
                                }
                            }
                        }
                    )
                }
                // Two-finger downward swipe in the middle of the screen opens Vault
                .pointerInput(isSettingsDrawerOpen, showStats, showVoiceRecorder) {
                    if (isSettingsDrawerOpen || showStats || showVoiceRecorder) return@pointerInput
                    val triggerDistancePx = 36.dp.toPx()
                    awaitEachGesture {
                        var twoFingerStartedInCenter = false
                        var startX1 = 0f
                        var startY1 = 0f
                        var startX2 = 0f
                        var startY2 = 0f
                        var id1 = PointerId(-1L)
                        var id2 = PointerId(-1L)
                        var triggered = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (draggedNoteId != null) {
                                twoFingerStartedInCenter = false
                                continue
                            }

                            if (!twoFingerStartedInCenter && pressed.size == 2) {
                                val p1 = pressed[0]
                                val p2 = pressed[1]
                                val avgX = (p1.position.x + p2.position.x) / 2f
                                val avgY = (p1.position.y + p2.position.y) / 2f
                                val width = size.width.toFloat()
                                val height = size.height.toFloat()

                                val inCenterX = avgX in (width * 0.15f)..(width * 0.85f)
                                val inCenterY = avgY in (height * 0.15f)..(height * 0.85f)
                                if (inCenterX && inCenterY) {
                                    twoFingerStartedInCenter = true
                                    id1 = p1.id
                                    id2 = p2.id
                                    startX1 = p1.position.x
                                    startY1 = p1.position.y
                                    startX2 = p2.position.x
                                    startY2 = p2.position.y
                                }
                            } else if (twoFingerStartedInCenter && !triggered) {
                                val c1 = event.changes.firstOrNull { it.id == id1 }
                                val c2 = event.changes.firstOrNull { it.id == id2 }
                                if (c1 == null || c2 == null || !c1.pressed || !c2.pressed || pressed.size != 2) {
                                    twoFingerStartedInCenter = false
                                } else {
                                    val dy1 = c1.position.y - startY1
                                    val dy2 = c2.position.y - startY2
                                    val dx1 = abs(c1.position.x - startX1)
                                    val dx2 = abs(c2.position.x - startX2)

                                    if (dy1 > 10f && dy2 > 10f) {
                                        c1.consume()
                                        c2.consume()
                                    }
                                    if (dy1 >= triggerDistancePx && dy2 >= triggerDistancePx &&
                                        dx1 < dy1 * 1.2f && dx2 < dy2 * 1.2f
                                    ) {
                                        triggered = true
                                        viewModel.openVault()
                                    }
                                }
                            } else if (triggered) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
        ) {
            val listTopPadding = 8.dp

            val topHeaderContent: @Composable (Modifier) -> Unit = { headerMod ->
                Column(modifier = headerMod) {
                    // Top Liquid Glass Bar
                    FluffyTopBar(
                        isDark = isDark,
                        isArabic = isArabic,
                        isGridView = isGridView,
                        viewMode = viewMode,
                        searchQuery = searchQuery,
                        onSearchChange = { viewModel.setSearch(it) },
                        onOpenProfile = { viewModel.openAccountScreen() },
                        onToggleLanguage = { viewModel.toggleLanguage() },
                        onToggleViewMode = { viewModel.toggleViewMode() },
                        onSelectViewMode = { mode -> viewModel.setViewMode(mode) },
                        updateState = updateState,
                        onOpenUpdate = { viewModel.openUpdateDialog() },
                        onOpenSettings = { viewModel.openSettingsDrawer() },
                        profilePhotoUrl = currentUser?.photoUrl,
                        profileAvatarChoice = profileAvatarChoice,
                        profileFirstName = profileFirstName,
                        profileLastName = profileLastName,
                        profileDisplayName = currentUser?.displayName,
                        profileEmail = currentUser?.email,
                        isCloudSignedIn = currentUser != null,
                        isGuestMode = isGuestMode,
                        isOnline = isOnline,
                        isSynced = isSynced,
                        isSyncing = isSyncing,
                        syncState = syncState,
                        onRetrySync = { viewModel.retrySync() },
                        pendingAdminRequestsCount = pendingAdminRequestsCount,
                        onOpenCloudAuth = { viewModel.openAccountScreen() },
                        selectedNote = selectedActionNote,
                        selectedCount = selectedNoteIds.size,
                        totalNotesCount = effectiveDisplayedNotes.size,
                        sortOrder = notesSortOrder,
                        onSelectSortOrder = { viewModel.setNotesSortOrder(it) },
                        selectedCategory = selectedCategory,
                        onSelectCategory = { cat ->
                            if (cat == "ALL" && selectedCategory == "ALL" && selectedFolderId != null) {
                                viewModel.selectFolder(null)
                            }
                            viewModel.selectCategory(cat)
                        },
                        discoveredTags = discoveredTags,
                        folders = folders,
                        folderNotes = allActiveNotes,
                        selectedFolderId = selectedFolderId,
                        onSelectFolder = { viewModel.selectFolder(it) },
                        onOpenFolderManager = { showFolderManagerDialog = true },
                        onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                        onClearSelection = { selectedNoteIds = emptySet() },
                        onSelectAll = {
                            selectedNoteIds = if (selectedNoteIds.size >= effectiveDisplayedNotes.size) {
                                emptySet()
                            } else {
                                effectiveDisplayedNotes.map { it.id }.toSet()
                            }
                        },
                        onToggleSelectedPin = { target ->
                            selectedNoteIds = emptySet()
                            viewModel.togglePin(target)
                        },
                        onReminderSelected = { target ->
                            selectedNoteIds = emptySet()
                            reminderTargetNote = target
                        },
                        onMoveSelectedToFolder = { target ->
                            selectedNoteIds = emptySet()
                            folderMoveTargets = listOf(target)
                        },
                        onToggleSelectedLock = { target ->
                            selectedNoteIds = emptySet()
                            viewModel.requestToggleNoteLock(target)
                        },
                        onMoveSelectedToVault = { target ->
                            selectedNoteIds = emptySet()
                            viewModel.moveNoteToVault(target)
                        },
                        onArchiveSelected = { target ->
                            selectedNoteIds = emptySet()
                            viewModel.toggleArchive(target)
                        },
                        onDeleteSelected = { target ->
                            selectedNoteIds = emptySet()
                            viewModel.deleteNoteDirectly(target)
                        },
                        onBatchPin = {
                            val targets = selectedNotesList
                            val nextPinned = targets.any { !it.isPinned }
                            selectedNoteIds = emptySet()
                            viewModel.pinNotesBatch(targets, pinned = nextPinned)
                        },
                        onBatchFavorite = {
                            val targets = selectedNotesList
                            val nextFavorite = targets.any { !it.isFavorite }
                            selectedNoteIds = emptySet()
                            viewModel.favoriteNotesBatch(targets, favorite = nextFavorite)
                        },
                        onBatchCategory = { category ->
                            val targets = selectedNotesList
                            selectedNoteIds = emptySet()
                            viewModel.changeNotesCategoryBatch(targets, category)
                        },
                        onBatchMoveToFolder = {
                            val targets = selectedNotesList
                            selectedNoteIds = emptySet()
                            folderMoveTargets = targets
                        },
                        onBatchMoveToVault = {
                            val targets = selectedNotesList
                            selectedNoteIds = emptySet()
                            viewModel.moveNotesToVaultBatch(targets)
                        },
                        onBatchArchive = {
                            val targets = selectedNotesList
                            selectedNoteIds = emptySet()
                            viewModel.archiveNotesBatch(targets, archived = true)
                        },
                        onBatchDelete = {
                            val targets = selectedNotesList
                            selectedNoteIds = emptySet()
                            viewModel.deleteNotesBatch(targets)
                        }
                    )
                }
            }

            val notesFeedContent: @Composable (Modifier) -> Unit = { feedModifier ->
                // Notes Content: Staggered Grid, List, or Interactive Liquid Glass Empty States
                val activePreset = LocalAppThemePreset.current
                val hasActiveFilters = searchQuery.isNotBlank() ||
                    !selectedCategory.equals("ALL", ignoreCase = true) ||
                    selectedFolderId != null
                if (effectiveDisplayedNotes.isEmpty()) {
                    Box(
                        modifier = feedModifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasActiveFilters) {
                            LiquidGlassCard(
                                isDark = isDark,
                                tint = GlassTint.FROST,
                                shape = RoundedCornerShape(26.dp),
                                borderWidth = 1.2.dp,
                                testTag = "home_empty_filter_card",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 420.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 22.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(activePreset.primary.copy(alpha = if (isDark) 0.20f else 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (searchQuery.isNotBlank()) Icons.Default.SearchOff else Icons.Default.FilterAltOff,
                                            contentDescription = null,
                                            tint = activePreset.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Text(
                                        text = if (searchQuery.isNotBlank()) {
                                            tr(
                                                "لا توجد نتائج مطابقة",
                                                "Aucune note correspondante",
                                                "No matching notes found",
                                                "Ulac tira yemṣadan"
                                            )
                                        } else {
                                            tr(
                                                "لا توجد ملاحظات ضمن هذا التصفية",
                                                "Aucune note dans ce filtre",
                                                "No notes match this filter",
                                                "Ulac tira deg testayt-a"
                                            )
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = activePreset.onBackground,
                                            textAlign = TextAlign.Center
                                        )
                                    )
                                    Text(
                                        text = tr(
                                            "جرّب مسح البحث أو إعادة ضبط الفلاتر لعرض جميع ملاحظاتك.",
                                            "Effacez la recherche ou réinitialisez les filtres pour tout afficher.",
                                            "Clear your search or reset filters to view all your notes.",
                                            "Sfeḍ anadi neɣ wennez tistayin akken ad twaliḍ akk tira-k."
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = activePreset.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .background(activePreset.primary.copy(alpha = if (isDark) 0.24f else 0.15f))
                                            .border(1.dp, activePreset.primary.copy(alpha = 0.55f), CircleShape)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = true)
                                            ) {
                                                viewModel.setSearch("")
                                                viewModel.selectCategory("ALL")
                                                viewModel.selectFolder(null)
                                                viewModel.setNotesSortOrder(NotesSortOrder.CUSTOM)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("home_empty_reset_filter_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterAltOff,
                                            contentDescription = null,
                                            tint = activePreset.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = tr("إعادة ضبط الفلتر", "Réinitialiser les filtres", "Reset Filters", "Wennez tistayin"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = activePreset.primary
                                        )
                                    }
                                }
                            }
                        } else {
                            LiquidGlassCard(
                                isDark = isDark,
                                tint = GlassTint.FROST,
                                shape = RoundedCornerShape(28.dp),
                                borderWidth = 1.2.dp,
                                testTag = "home_empty_state_card",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 460.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 22.dp, vertical = 26.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(activePreset.primary.copy(alpha = if (isDark) 0.20f else 0.12f))
                                            .border(1.dp, activePreset.primary.copy(alpha = 0.35f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EditNote,
                                            contentDescription = null,
                                            tint = activePreset.primary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = tr(
                                            "ابدأ أولى أفكارك في Fluffy",
                                            "Commencez votre première note",
                                            "Capture your first thought",
                                            "Bdu tira-k tamezwarut deg Fluffy"
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            color = activePreset.onBackground,
                                            textAlign = TextAlign.Center
                                        )
                                    )
                                    Text(
                                        text = tr(
                                            "أنشئ ملاحظة ذكية، قائمة مهام يومية، أو امسح مستنداً بالماسح الضوئي.",
                                            "Créez une note, une liste de tâches ou numérisez un document.",
                                            "Create a rich note, a checklist, or scan a document in seconds.",
                                            "Rnu tazmilt, tabdart n tmahalin, neɣ seddes isemli."
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = activePreset.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HomeEmptyQuickActionPill(
                                            icon = Icons.Default.EditNote,
                                            label = tr("ملاحظة جديدة", "Nouvelle note", "New Note", "Tazmilt tamaynut"),
                                            accent = activePreset.primary,
                                            isDark = isDark,
                                            testTag = "home_empty_new_note_btn",
                                            onClick = { viewModel.openNewNote() }
                                        )
                                        HomeEmptyQuickActionPill(
                                            icon = Icons.Default.CheckBox,
                                            label = tr("قائمة مهام", "Liste", "Checklist", "Tabdart"),
                                            accent = activePreset.secondary,
                                            isDark = isDark,
                                            testTag = "home_empty_checklist_btn",
                                            onClick = { viewModel.openNewNote(startWithChecklist = true) }
                                        )
                                        HomeEmptyQuickActionPill(
                                            icon = Icons.Default.DocumentScanner,
                                            label = tr("مسح مستند", "Scanner", "Scan Doc", "Aseddas"),
                                            accent = activePreset.tertiary,
                                            isDark = isDark,
                                            testTag = "home_empty_scanner_btn",
                                            onClick = { viewModel.openScannerHub() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = feedModifier
                            .onGloballyPositioned { coords ->
                                containerCoords = coords
                            }
                            .pointerInput(Unit) {
                                val touchSlop = viewConfiguration.touchSlop

                                fun findHitNoteAndOrigin(pos: Offset): Pair<Long, Offset>? {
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
                                    val firstDown = initialEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() }
                                        ?: return@awaitEachGesture
                                    if (initialEvent.changes.count { it.pressed } != 1) return@awaitEachGesture

                                    val pointerId = firstDown.id
                                    val downPos = firstDown.position
                                    val initialHit = findHitNoteAndOrigin(downPos) ?: return@awaitEachGesture

                                    // Wait 500 ms (0.5 seconds) while stationary before triggering quick-actions or drag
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
                                    val hit = findHitNoteAndOrigin(latestPos) ?: initialHit
                                    val (hitNoteId, cardOrigin) = hit
                                    val listSnapshot = currentDisplayedNotes
                                    val hitNote = listSnapshot.firstOrNull { it.id == hitNoteId } ?: return@awaitEachGesture
                                    val canReorderInGroup = currentViewMode in setOf(
                                        NotesViewMode.GRID,
                                        NotesViewMode.LIST,
                                        NotesViewMode.GALLERY,
                                        NotesViewMode.MAGAZINE,
                                        NotesViewMode.COMPACT
                                    ) && listSnapshot.count { it.isPinned == hitNote.isPinned } > 1

                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedNoteIds = if (currentSelectedNoteIds.isNotEmpty()) {
                                        currentSelectedNoteIds + hitNote.id
                                    } else {
                                        setOf(hitNote.id)
                                    }

                                    val grabRootPos = containerCoords?.takeIf { it.isAttached }?.localToRoot(latestPos) ?: latestPos
                                    val dragStartSlop = maxOf(touchSlop * 1.35f, with(density) { 12.dp.toPx() })
                                    var startedDragging = false

                                    try {
                                        // Keep-holding loop (no timeout):
                                        // - Lifting without moving keeps the contextual action buttons open
                                        // - Moving finger at any point while still holding enters Drag & Reorder
                                        while (true) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val ch = ev.changes.firstOrNull { it.id == pointerId }
                                            ev.changes.forEach { it.consume() }
                                            if (ch == null || !ch.pressed || ev.changes.none { it.pressed }) {
                                                break
                                            }
                                            latestPos = ch.position
                                            val currentRootPos = containerCoords?.takeIf { it.isAttached }?.localToRoot(latestPos) ?: latestPos
                                            if (canReorderInGroup && (currentRootPos - grabRootPos).getDistance() > dragStartSlop) {
                                                startedDragging = true
                                                break
                                            }
                                        }

                                        if (!startedDragging) return@awaitEachGesture

                                        val freshOrigin = rectsForMode(currentViewMode)[hitNoteId]?.topLeft ?: cardOrigin
                                        val freshOriginRoot = containerCoords?.takeIf { it.isAttached }?.localToRoot(freshOrigin) ?: freshOrigin
                                        val computedGrabOffset = grabRootPos - freshOriginRoot

                                        selectedNoteIds = emptySet()
                                        draggedNoteId = hitNoteId
                                        grabOffsetInsideCard = computedGrabOffset
                                        currentPointerPos = latestPos
                                        lastSwappedKey = null
                                        lastSwapTimeMs = 0L
                                        lastSwapPointerPos = latestPos
                                        lastKnownTranslationXY[0] = (latestPos.x - freshOrigin.x - computedGrabOffset.x)
                                        lastKnownTranslationXY[1] = (latestPos.y - freshOrigin.y - computedGrabOffset.y)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        trySwapDraggedNote(latestPos, hitNoteId, currentViewMode)

                                        while (true) {
                                            val dragEvent = awaitPointerEvent(PointerEventPass.Initial)
                                            val change = dragEvent.changes.firstOrNull { it.id == pointerId }
                                            dragEvent.changes.forEach { it.consume() }
                                            if (change == null || !change.pressed || dragEvent.changes.none { it.pressed }) {
                                                break
                                            }
                                            latestPos = change.position
                                            currentPointerPos = latestPos
                                            trySwapDraggedNote(latestPos, hitNoteId, currentViewMode)
                                        }

                                        val committed = currentDisplayedNotes.toList()
                                        pendingCommitOrderIds = committed.map { it.id }
                                        draggedNoteId = null
                                        lastKnownTranslationXY[0] = 0f
                                        lastKnownTranslationXY[1] = 0f
                                        viewModel.reorderNotes(committed)
                                    } finally {
                                        if (draggedNoteId != null) {
                                            draggedNoteId = null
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
                                columns = StaggeredGridCells.Adaptive(minSize = 172.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("notes_grid"),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = listTopPadding,
                                    bottom = 100.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalItemSpacing = 12.dp
                            ) {
                                items(effectiveDisplayedNotes, key = { it.id }) { note ->
                                    val isDragging = draggedNoteId == note.id
                                    val dragScale by animateFloatAsState(
                                        targetValue = if (isDragging) 1.04f else 1f,
                                        label = "grid_drag_scale"
                                    )
                                    val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                    DisposableEffect(note.id) {
                                        onDispose {
                                            gridPhysicalRects.remove(note.id)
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
                                            if (gridPhysicalRects[note.id] != rect) {
                                                gridPhysicalRects[note.id] = rect
                                            }
                                            if (isDragging && slotRectState.value != rect) {
                                                slotRectState.value = rect
                                            }
                                        }
                                    }

                                    val cardDragModifier = if (isDragging) {
                                        Modifier.graphicsLayer {
                                            val origin = slotRectState.value?.topLeft
                                                ?: gridPhysicalRects[note.id]?.topLeft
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
                                        val isNoteSelected = note.id in selectedNoteIds
                                        NoteCard(
                                            note = note,
                                            isDark = isDark,
                                            isArabic = isArabic,
                                            isDragging = isDragging,
                                            isSelected = isNoteSelected,
                                            onClick = {
                                                if (selectedNoteIds.isNotEmpty()) {
                                                    toggleNoteSelection(note)
                                                } else {
                                                    viewModel.requestOpenNote(note)
                                                }
                                            },
                                            onTogglePin = { viewModel.togglePin(note) },
                                            onToggleFavorite = { viewModel.toggleFavorite(note) },
                                            onToggleChecklistItem = { idx ->
                                                viewModel.toggleChecklistItem(note, idx)
                                            },
                                            onArchive = { viewModel.toggleArchive(note) },
                                            onMoveToVault = { viewModel.moveNoteToVault(note) },
                                            onDelete = { viewModel.deleteNoteDirectly(note) },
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
                                        .testTag("notes_list"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = listTopPadding,
                                        bottom = 100.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(effectiveDisplayedNotes, key = { it.id }) { note ->
                                        val isDragging = draggedNoteId == note.id
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.03f else 1f,
                                            label = "list_drag_scale"
                                        )
                                        val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                        DisposableEffect(note.id) {
                                            onDispose {
                                                listPhysicalRects.remove(note.id)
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
                                                if (listPhysicalRects[note.id] != rect) {
                                                    listPhysicalRects[note.id] = rect
                                                }
                                                if (isDragging && slotRectState.value != rect) {
                                                    slotRectState.value = rect
                                                }
                                            }
                                        }

                                        val cardDragModifier = if (isDragging) {
                                            Modifier.graphicsLayer {
                                                val origin = slotRectState.value?.topLeft
                                                    ?: listPhysicalRects[note.id]?.topLeft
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
                                            val isNoteSelected = note.id in selectedNoteIds
                                            NoteCard(
                                                note = note,
                                                isDark = isDark,
                                                isArabic = isArabic,
                                                isDragging = isDragging,
                                                isSelected = isNoteSelected,
                                                onClick = {
                                                    if (selectedNoteIds.isNotEmpty()) {
                                                        toggleNoteSelection(note)
                                                    } else {
                                                        viewModel.requestOpenNote(note)
                                                    }
                                                },
                                                onTogglePin = { viewModel.togglePin(note) },
                                                onToggleFavorite = { viewModel.toggleFavorite(note) },
                                                onToggleChecklistItem = { idx ->
                                                    viewModel.toggleChecklistItem(note, idx)
                                                },
                                                onArchive = { viewModel.toggleArchive(note) },
                                                onMoveToVault = { viewModel.moveNoteToVault(note) },
                                                onDelete = { viewModel.deleteNoteDirectly(note) },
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
                                        .testTag("notes_gallery"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = listTopPadding,
                                        bottom = 100.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    gridItems(effectiveDisplayedNotes, key = { it.id }) { note ->
                                        val isDragging = draggedNoteId == note.id
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.04f else 1f,
                                            label = "gallery_drag_scale"
                                        )
                                        val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                        DisposableEffect(note.id) {
                                            onDispose {
                                                galleryPhysicalRects.remove(note.id)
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
                                                if (galleryPhysicalRects[note.id] != rect) {
                                                    galleryPhysicalRects[note.id] = rect
                                                }
                                                if (isDragging && slotRectState.value != rect) {
                                                    slotRectState.value = rect
                                                }
                                            }
                                        }

                                        val cardDragModifier = if (isDragging) {
                                            Modifier.graphicsLayer {
                                                val origin = slotRectState.value?.topLeft
                                                    ?: galleryPhysicalRects[note.id]?.topLeft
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
                                            val isNoteSelected = note.id in selectedNoteIds
                                            GalleryNoteCard(
                                                note = note,
                                                isDark = isDark,
                                                isArabic = isArabic,
                                                isDragging = isDragging,
                                                isSelected = isNoteSelected,
                                                onClick = {
                                                    if (selectedNoteIds.isNotEmpty()) {
                                                        toggleNoteSelection(note)
                                                    } else {
                                                        viewModel.requestOpenNote(note)
                                                    }
                                                },
                                                onTogglePin = { viewModel.togglePin(note) },
                                                onToggleFavorite = { viewModel.toggleFavorite(note) },
                                                onArchive = { viewModel.toggleArchive(note) },
                                                onMoveToVault = { viewModel.moveNoteToVault(note) },
                                                onDelete = { viewModel.deleteNoteDirectly(note) },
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
                                        .testTag("notes_magazine"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = listTopPadding,
                                        bottom = 100.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(effectiveDisplayedNotes, key = { _, n -> n.id }) { index, note ->
                                        val isDragging = draggedNoteId == note.id
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.03f else 1f,
                                            label = "magazine_drag_scale"
                                        )
                                        val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                        DisposableEffect(note.id) {
                                            onDispose {
                                                listPhysicalRects.remove(note.id)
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
                                                if (listPhysicalRects[note.id] != rect) {
                                                    listPhysicalRects[note.id] = rect
                                                }
                                                if (isDragging && slotRectState.value != rect) {
                                                    slotRectState.value = rect
                                                }
                                            }
                                        }

                                        val cardDragModifier = if (isDragging) {
                                            Modifier.graphicsLayer {
                                                val origin = slotRectState.value?.topLeft
                                                    ?: listPhysicalRects[note.id]?.topLeft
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
                                            val isNoteSelected = note.id in selectedNoteIds
                                            MagazineNoteCard(
                                                note = note,
                                                issueIndex = index,
                                                isLeadFeature = index == 0,
                                                isDark = isDark,
                                                isArabic = isArabic,
                                                isDragging = isDragging,
                                                isSelected = isNoteSelected,
                                                onClick = {
                                                    if (selectedNoteIds.isNotEmpty()) {
                                                        toggleNoteSelection(note)
                                                    } else {
                                                        viewModel.requestOpenNote(note)
                                                    }
                                                },
                                                onTogglePin = { viewModel.togglePin(note) },
                                                onToggleFavorite = { viewModel.toggleFavorite(note) },
                                                onArchive = { viewModel.toggleArchive(note) },
                                                onMoveToVault = { viewModel.moveNoteToVault(note) },
                                                onDelete = { viewModel.deleteNoteDirectly(note) },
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
                                        .testTag("notes_compact"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = listTopPadding,
                                        bottom = 100.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(effectiveDisplayedNotes, key = { it.id }) { note ->
                                        val isDragging = draggedNoteId == note.id
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.02f else 1f,
                                            label = "compact_drag_scale"
                                        )
                                        val slotRectState = remember { mutableStateOf<Rect?>(null) }
                                        DisposableEffect(note.id) {
                                            onDispose {
                                                listPhysicalRects.remove(note.id)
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
                                                if (listPhysicalRects[note.id] != rect) {
                                                    listPhysicalRects[note.id] = rect
                                                }
                                                if (isDragging && slotRectState.value != rect) {
                                                    slotRectState.value = rect
                                                }
                                            }
                                        }

                                        val cardDragModifier = if (isDragging) {
                                            Modifier.graphicsLayer {
                                                val origin = slotRectState.value?.topLeft
                                                    ?: listPhysicalRects[note.id]?.topLeft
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
                                            val isNoteSelected = note.id in selectedNoteIds
                                            CompactNoteCard(
                                                note = note,
                                                isDark = isDark,
                                                isArabic = isArabic,
                                                isDragging = isDragging,
                                                isSelected = isNoteSelected,
                                                onClick = {
                                                    if (selectedNoteIds.isNotEmpty()) {
                                                        toggleNoteSelection(note)
                                                    } else {
                                                        viewModel.requestOpenNote(note)
                                                    }
                                                },
                                                modifier = cardDragModifier
                                            )
                                        }
                                    }
                                }
                            }

                            NotesViewMode.TIMELINE -> {
                                val timelineAccent = LocalAppThemePreset.current.primary
                                val todayLabel = tr("اليوم", "Aujourd'hui", "Today", "Ass-a")
                                val yesterdayLabel = tr("أمس", "Hier", "Yesterday", "Iḍelli")
                                val thisWeekLabel = tr("هذا الأسبوع", "Cette semaine", "This Week", "Imalas-a")
                                val timelineBuckets = remember(effectiveDisplayedNotes, isArabic, todayLabel, yesterdayLabel, thisWeekLabel) {
                                    groupChronologically(
                                        items = effectiveDisplayedNotes,
                                        isArabic = isArabic,
                                        todayLabel = todayLabel,
                                        yesterdayLabel = yesterdayLabel,
                                        thisWeekLabel = thisWeekLabel,
                                        timestampOf = { it.updatedAt }
                                    )
                                }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("notes_timeline"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = listTopPadding,
                                        bottom = 100.dp
                                    )
                                ) {
                                    timelineBuckets.forEach { bucket ->
                                        item(key = "timeline_header_${bucket.key}") {
                                            TimelineSectionHeader(
                                                label = bucket.label,
                                                count = bucket.items.size,
                                                accentColor = timelineAccent,
                                                isDark = isDark,
                                                sectionKey = bucket.key
                                            )
                                        }
                                        itemsIndexed(bucket.items, key = { _, n -> n.id }) { idx, note ->
                                            DisposableEffect(note.id) {
                                                onDispose {
                                                    listPhysicalRects.remove(note.id)
                                                }
                                            }
                                            val slotModifier = Modifier
                                                .animateItem()
                                                .onGloballyPositioned { coords ->
                                                    val container = containerCoords
                                                    if (container != null && container.isAttached && coords.isAttached) {
                                                        val topLeft = container.localPositionOf(coords, Offset.Zero)
                                                        val rect = Rect(topLeft, coords.size.toSize())
                                                        if (listPhysicalRects[note.id] != rect) {
                                                            listPhysicalRects[note.id] = rect
                                                        }
                                                    }
                                                }
                                            Box(modifier = slotModifier) {
                                                val isNoteSelected = note.id in selectedNoteIds
                                                TimelineNoteRow(
                                                    note = note,
                                                    isDark = isDark,
                                                    isArabic = isArabic,
                                                    isRecentDayBucket = bucket.isRecentDayBucket,
                                                    showTopConnector = idx > 0,
                                                    showBottomConnector = idx < bucket.items.lastIndex,
                                                    isSelected = isNoteSelected,
                                                    onClick = {
                                                        if (selectedNoteIds.isNotEmpty()) {
                                                            toggleNoteSelection(note)
                                                        } else {
                                                            viewModel.requestOpenNote(note)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            NotesViewMode.KANBAN -> {
                                KanbanBoardView(
                                    notes = effectiveDisplayedNotes,
                                    selectedNoteIds = selectedNoteIds,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    topPadding = listTopPadding,
                                    onNoteClick = { note ->
                                        if (selectedNoteIds.isNotEmpty()) toggleNoteSelection(note)
                                        else viewModel.requestOpenNote(note)
                                    },
                                    onNoteLongPress = { note ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedNoteIds = selectedNoteIds + note.id
                                    },
                                    onChangeCategory = { note, cat ->
                                        viewModel.changeNoteCategory(note, cat)
                                    }
                                )
                            }

                            NotesViewMode.CALENDAR -> {
                                CalendarAgendaView(
                                    notes = effectiveDisplayedNotes,
                                    selectedNoteIds = selectedNoteIds,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    topPadding = listTopPadding,
                                    onNoteClick = { note ->
                                        if (selectedNoteIds.isNotEmpty()) toggleNoteSelection(note)
                                        else viewModel.requestOpenNote(note)
                                    },
                                    onNoteLongPress = { note ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedNoteIds = selectedNoteIds + note.id
                                    },
                                    onCreateNoteOnDate = { dateMillis ->
                                        viewModel.openNewNoteWithInitialContent(initialReminderAt = dateMillis)
                                    }
                                )
                            }

                            NotesViewMode.FOCUS_DECK -> {
                                FocusDeckView(
                                    notes = effectiveDisplayedNotes,
                                    selectedNoteIds = selectedNoteIds,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    topPadding = listTopPadding,
                                    onNoteClick = { note ->
                                        if (selectedNoteIds.isNotEmpty()) toggleNoteSelection(note)
                                        else viewModel.requestOpenNote(note)
                                    },
                                    onNoteLongPress = { note ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedNoteIds = selectedNoteIds + note.id
                                    }
                                )
                            }

                            NotesViewMode.STACKS -> {
                                SmartStacksView(
                                    notes = effectiveDisplayedNotes,
                                    selectedNoteIds = selectedNoteIds,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    topPadding = listTopPadding,
                                    onNoteClick = { note ->
                                        if (selectedNoteIds.isNotEmpty()) toggleNoteSelection(note)
                                        else viewModel.requestOpenNote(note)
                                    },
                                    onNoteLongPress = { note ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedNoteIds = selectedNoteIds + note.id
                                    }
                                )
                            }
                    }
                }
            }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                topHeaderContent(
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 920.dp)
                )
                Crossfade(
                    targetState = homeRenderPhase,
                    animationSpec = tween(durationMillis = 220),
                    label = "home_feed_crossfade",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 920.dp)
                ) { phase ->
                    when (phase) {
                        FeedRenderPhase.WAITING -> Box(modifier = Modifier.fillMaxSize())
                        FeedRenderPhase.LOADING -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_loading_skeleton")
                        ) {
                            HomeCardsSkeletonGrid(
                                isDark = isDark,
                                viewMode = viewMode,
                                itemCount = homeSkeletonItemCount,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        FeedRenderPhase.CONTENT,
                        FeedRenderPhase.EMPTY -> notesFeedContent(Modifier.fillMaxSize())
                    }
                }
            }

            // Floating Glass Bottom Bar or Optional Floating Glass Dock
            if (isFloatingGlassDockEnabled) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FloatingGlassDock(
                        isDark = isDark,
                        isArabic = isArabic,
                        onNotes = { viewModel.selectCategory("ALL") },
                        onScanner = { viewModel.openScannerHub() },
                        onSpotlight = { showSpotlightSheet = true },
                        onVault = { viewModel.openVault() },
                        onAddNote = { viewModel.openNewNote() },
                        onAddChecklist = { viewModel.openNewNote(startWithChecklist = true) },
                        onAddVoice = { viewModel.showVoiceRecorder.value = true },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            } else {
                FluffyBottomBar(
                    isDark = isDark,
                    isArabic = isArabic,
                    onNewNote = { viewModel.openNewNote() },
                    onNewChecklist = { viewModel.openNewNote(startWithChecklist = true) },
                    onNewVoiceNote = { viewModel.showVoiceRecorder.value = true },
                    onOpenScanner = { viewModel.openScannerHub() },
                    fabMenuStyle = fabMenuStyle,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Custom Frosted Glass Snackbar Host
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp, start = 20.dp, end = 20.dp)
            ) { data ->
                LiquidGlassCard(
                    isDark = isDark,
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
                            color = if (isDark) Color.White else Color(0xFF0F172A)
                        )
                    )
                }
            }

            val ownPremiumRequest by viewModel.ownPremiumRequest.collectAsState()
            val isSubmittingPremiumRequest by viewModel.isSubmittingPremiumRequest.collectAsState()
            val ownDriveAccessRequest by viewModel.ownDriveAccessRequest.collectAsState()
            val isSubmittingDriveAccessRequest by viewModel.isSubmittingDriveAccessRequest.collectAsState()
            val isAdminUser by viewModel.isAdminUser.collectAsState()
            val isPrimaryAdminUser by viewModel.isPrimaryAdminUser.collectAsState()
            val adminPremiumRequests by viewModel.adminPremiumRequests.collectAsState()
            val adminDriveAccessRequests by viewModel.adminDriveAccessRequests.collectAsState()
            val reviewingRequestUserId by viewModel.reviewingRequestUserId.collectAsState()
            val reviewingDriveRequestUserId by viewModel.reviewingDriveRequestUserId.collectAsState()
            val secondaryAdmins by viewModel.secondaryAdmins.collectAsState()
            val isManagingAdmins by viewModel.isManagingAdmins.collectAsState()
            val adminCrashReports by viewModel.adminCrashReports.collectAsState()
            val updatingCrashReportId by viewModel.updatingCrashReportId.collectAsState()

            // Settings Drawer (Opened via left/right half-screen swipe or menu icon)
            SettingsDrawer(
                isOpen = isSettingsDrawerOpen,
                onClose = { viewModel.closeSettingsDrawer() },
                isDark = isDark,
                isArabic = isArabic,
                isGridView = isGridView,
                viewMode = viewMode,
                isBiometricEnabled = isBiometricEnabled,
                onToggleBiometric = { onToggleBiometricAuth(it) },
                onLockAppNow = { viewModel.lockApp() },
                onToggleTheme = { viewModel.toggleDarkMode() },
                onSelectLanguage = { lang -> viewModel.setAppLanguage(lang) },
                onToggleViewMode = { viewModel.toggleViewMode() },
                onSelectViewMode = { mode -> viewModel.setViewMode(mode) },
                selectedThemeId = selectedThemeId,
                isColoredBordersEnabled = isColoredBordersEnabled,
                onToggleColoredBorders = { viewModel.setColoredBordersEnabled(it) },
                isFloatingGlassDockEnabled = isFloatingGlassDockEnabled,
                onToggleFloatingGlassDock = { viewModel.setFloatingGlassDockEnabled(it) },
                fabMenuStyle = fabMenuStyle,
                onSelectFabMenuStyle = { viewModel.setFabMenuStyle(it) },
                onToggleCustomFabMenu = { viewModel.setCustomFabMenuEnabled(it) },
                selectedFontId = selectedFontId,
                onSelectFont = { viewModel.selectFont(it) },
                onOpenThemes = { viewModel.openThemesScreen(fromSettings = true) },
                trashedCount = trashedNotes.size,
                archivedCount = archivedNotes.size,
                onOpenTrash = { viewModel.openTrashScreen(fromSettings = true) },
                onOpenArchive = { viewModel.openArchiveScreen(fromSettings = true) },
                onOpenStats = { viewModel.showStatsSheet.value = true },
                isScreenshotProtectionEnabled = isScreenshotProtectionEnabled,
                onToggleScreenshotProtection = { viewModel.setScreenshotProtectionEnabled(it) },
                isVaultLockEnabled = isVaultLockEnabled,
                hasVaultPasskey = hasVaultPasskey,
                onToggleVaultLock = { viewModel.setVaultLockEnabled(it) },
                onSetVaultPasskey = { passkey -> viewModel.setVaultPasskey(passkey) },
                isCheckingUpdates = updateState is UpdateUiState.Checking,
                hasPendingUpdate = updateState is UpdateUiState.Available ||
                    updateState is UpdateUiState.ReadyToInstall ||
                    updateState is UpdateUiState.NeedsInstallPermission,
                onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                isCloudSignedIn = currentUser != null,
                isGuestMode = isGuestMode,
                isPremium = isPremium,
                ownPremiumRequest = ownPremiumRequest,
                isSubmittingPremiumRequest = isSubmittingPremiumRequest,
                isAdminUser = isAdminUser,
                isPrimaryAdmin = isPrimaryAdminUser,
                pendingAdminRequestsCount = pendingAdminRequestsCount,
                adminPremiumRequests = adminPremiumRequests,
                reviewingRequestUserId = reviewingRequestUserId,
                secondaryAdmins = secondaryAdmins,
                isManagingAdmins = isManagingAdmins,
                cloudSyncStatus = cloudSyncStatus,
                profileDisplayName = currentUser?.displayName,
                profileEmail = currentUser?.email,
                profilePhotoUrl = currentUser?.photoUrl?.toString(),
                profileAvatarChoice = profileAvatarChoice,
                profileFirstName = profileFirstName,
                profileLastName = profileLastName,
                useGoogleAccountName = useGoogleAccountName,
                onOpenProfile = { viewModel.openAccountScreen() },
                onOpenPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                onSubmitPremiumRequest = { note -> viewModel.submitPremiumActivationRequest(note) },
                onSubmitPremiumRequestWithPlan = { note, plan ->
                    viewModel.submitPremiumActivationRequest(note, plan)
                },
                onReviewPremiumRequest = { uid, approve -> viewModel.reviewPremiumRequest(uid, approve) },
                onReviewPremiumRequestDetailed = { uid, approve, reason, plan ->
                    viewModel.reviewPremiumRequest(uid, approve, reason, plan)
                },
                onDeletePremiumRequest = { uid -> viewModel.deletePremiumRequest(uid) },
                onAddSecondaryAdmin = { email -> viewModel.addSecondaryAdmin(email) },
                onRemoveSecondaryAdmin = { email -> viewModel.removeSecondaryAdmin(email) },
                onUpdateProfileName = { first, last -> viewModel.updateProfileName(first, last) },
                onToggleUseGoogleAccountName = { enabled -> viewModel.setUseGoogleAccountName(enabled) },
                onSelectCustomPhoto = { uri -> viewModel.selectCustomProfilePhoto(uri) },
                onSelectPresetAvatar = { presetId -> viewModel.selectPresetAvatar(presetId) },
                onUseGooglePhoto = { viewModel.useGoogleProfilePhoto() },
                onUseInitialsAvatar = { viewModel.resetProfileAvatarToInitials() },
                onOpenCloudAuth = { viewModel.openAuthDialog() },
                onSyncCloudNow = { viewModel.syncCloudNow() },
                onSignOutFirebase = { viewModel.signOutFirebase() },
                driveBackupState = driveBackupState,
                onToggleDriveAutoBackup = { enabled -> viewModel.setDriveAutoBackupEnabled(enabled) },
                onBackupToDriveNow = { viewModel.backUpToGoogleDriveNow() },
                onRestoreFromDriveNow = { viewModel.restoreFromGoogleDriveNow() },
                onChangeDriveAccount = { viewModel.changeGoogleDriveAccount() },
                ownDriveAccessRequest = ownDriveAccessRequest,
                isSubmittingDriveAccessRequest = isSubmittingDriveAccessRequest,
                onRequestDriveAccess = { note -> viewModel.submitDriveAccessRequest(note) },
                adminDriveRequests = adminDriveAccessRequests,
                reviewingDriveRequestUserId = reviewingDriveRequestUserId,
                onReviewDriveRequest = { uid, approve, reason ->
                    viewModel.reviewDriveAccessRequest(uid, approve, reason)
                },
                onDeleteDriveRequest = { uid -> viewModel.deleteDriveAccessRequest(uid) },
                localBackupState = localBackupState,
                onExportManualBackup = { uri -> viewModel.exportManualBackupToUri(uri) },
                onImportManualBackup = { uri -> viewModel.importManualBackupFromUri(uri) },
                suggestedManualBackupFileName = { viewModel.suggestedManualBackupFileName() },
                initialSubPage = requestedSettingsPage,
                onConsumeInitialSubPage = { viewModel.clearRequestedSettingsPage() },
                appearanceConfig = appearanceConfig,
                appearanceCallbacks = AppearanceCallbacks(
                    onSelectThemeMode = { mode -> viewModel.setThemeMode(mode, systemIsDark) },
                    onAppFontScaleChange = { viewModel.setAppFontScale(it) },
                    onLineHeightChange = { viewModel.setLineHeightMultiplier(it) },
                    onSelectCardCornerStyle = { viewModel.setCardCornerStyle(it) },
                    onSelectBackdropOrbMode = { viewModel.setBackdropOrbMode(it) },
                    onPickWallpaperUri = { viewModel.setCustomWallpaperUri(it) },
                    onClearWallpaper = { viewModel.clearCustomWallpaper() },
                    onWallpaperDimChange = { viewModel.setWallpaperDimAlpha(it) },
                    onToggleWallpaperBlur = { viewModel.setWallpaperBlurEnabled(it) },
                    onSelectCardPreviewDensity = { viewModel.setCardPreviewDensity(it) },
                    onToggleCardShowImages = { viewModel.setCardShowImagePreview(it) },
                    onToggleCardShowChecklists = { viewModel.setCardShowChecklistPreview(it) },
                    onToggleCardShowDate = { viewModel.setCardShowDateFooter(it) },
                    onToggleDynamicColor = { viewModel.setUseDynamicColor(it) },
                    onSelectCustomAccent = { viewModel.setCustomAccentArgb(it) },
                    onToggleReduceMotion = { viewModel.setReduceMotionEnabled(it) },
                    onResetAppearance = { viewModel.resetAppearanceToDefaults() }
                ),
                isOnline = isOnline,
                isSynced = isSynced,
                isSyncing = isSyncing,
                syncState = syncState,
                onRetrySync = { viewModel.retrySync() },
                adminCrashReports = adminCrashReports,
                updatingCrashReportId = updatingCrashReportId,
                onToggleCrashReportResolved = { reportId, resolved ->
                    viewModel.toggleCrashReportResolved(reportId, resolved)
                },
                onDeleteCrashReport = { reportId ->
                    viewModel.deleteCrashReport(reportId)
                },
                onCrashReportCopied = { msg ->
                    viewModel.showSnackbar(msg)
                },
                notes = notes,
                archivedNotes = archivedNotes,
                trashedNotes = trashedNotes,
                vaultItemCount = vaultItems.size,
                hasLoadedInitialTrash = hasLoadedInitialTrash,
                hasLoadedInitialArchive = hasLoadedInitialArchive,
                lastKnownTrashCount = lastKnownTrashNotesCount,
                lastKnownArchiveCount = lastKnownArchiveNotesCount,
                onOpenNote = { note -> viewModel.requestOpenNote(note) },
                onRestoreNote = { note -> viewModel.restoreFromTrash(note) },
                onDeletePermanently = { note -> viewModel.deletePermanentlyFromTrash(note) },
                onRestoreTrashBatch = { batch -> viewModel.restoreNotesBatch(batch) },
                onDeleteForeverTrashBatch = { batch -> viewModel.deleteNotesForeverBatch(batch) },
                onEmptyTrash = { viewModel.emptyTrash() },
                onUnarchiveNote = { note -> viewModel.toggleArchive(note) },
                onMoveArchiveToVault = { note -> viewModel.moveNoteToVault(note) },
                onMoveArchiveToTrash = { note -> viewModel.deleteNoteDirectly(note) },
                onUnarchiveBatch = { batch -> viewModel.archiveNotesBatch(batch, archived = false) },
                onMoveArchiveToVaultBatch = { batch -> viewModel.moveNotesToVaultBatch(batch) },
                onMoveArchiveToTrashBatch = { batch -> viewModel.deleteNotesBatch(batch) },
                onSelectTheme = { preset -> viewModel.selectTheme(preset) },
                onSelectStatsCategoryFilter = { category -> viewModel.selectCategory(category) }
            )
        }

        // Stats Bottom Sheet
        if (showStats) {
            StatsBottomSheet(
                notes = notes,
                isDark = isDark,
                isArabic = isArabic,
                vaultItemCount = vaultItems.size,
                onSelectCategoryFilter = { category ->
                    viewModel.selectCategory(category)
                    viewModel.showStatsSheet.value = false
                },
                onDismiss = { viewModel.showStatsSheet.value = false }
            )
        }

        // Spotlight Quick Command & Cross-App Search Sheet
        if (showSpotlightSheet) {
            SpotlightCommandSheet(
                isDark = isDark,
                isArabic = isArabic,
                notes = notes,
                archivedNotes = archivedNotes,
                vaultItems = vaultItems,
                vaultUnlocked = isVaultUnlocked,
                scannedDocuments = scannedDocuments,
                onDismiss = { showSpotlightSheet = false },
                onOpenNote = { note -> viewModel.requestOpenNote(note) },
                onOpenVaultItem = { _ -> viewModel.openVault() },
                onOpenScannedDocument = { doc -> onOpenScannedDocument(doc) },
                onNewNote = { viewModel.openNewNote() },
                onNewChecklist = { viewModel.openNewNote(startWithChecklist = true) },
                onNewVoiceMemo = { viewModel.showVoiceRecorder.value = true },
                onOpenScanner = { viewModel.openScannerHub() },
                onOpenPdfStudio = onOpenPdfStudio,
                onOpenVault = { viewModel.openVault() },
                onOpenStats = { viewModel.showStatsSheet.value = true },
                onOpenThemes = { viewModel.openThemesScreen(fromSettings = false) },
                onOpenTemplates = { showTemplatesDialog = true },
                onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                onOpenFreeAi = onOpenFreeAi
            )
        }

        FolderManagerAndPickerDialog(
            visible = showFolderManagerDialog,
            folders = folders,
            currentFolderId = selectedFolderId,
            isPickerMode = false,
            isDark = isDark,
            isPremium = isPremium,
            onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
            onDismiss = { showFolderManagerDialog = false },
            onCreateFolder = { name, parentId, colorArgb -> viewModel.createFolder(name, parentId, colorArgb) },
            onRenameFolder = { folder, name, color -> viewModel.renameFolder(folder, name, color) },
            onDeleteFolder = { folder -> viewModel.deleteFolder(folder) },
            onSelectTargetFolder = { fid -> viewModel.selectFolder(fid) }
        )

        FolderManagerAndPickerDialog(
            visible = folderMoveTargets.isNotEmpty(),
            folders = folders,
            currentFolderId = folderMoveTargets.singleOrNull()?.folderId,
            isPickerMode = true,
            isDark = isDark,
            isPremium = isPremium,
            onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
            onDismiss = { folderMoveTargets = emptyList() },
            onCreateFolder = { name, parentId, colorArgb -> viewModel.createFolder(name, parentId, colorArgb) },
            onRenameFolder = { folder, name, color -> viewModel.renameFolder(folder, name, color) },
            onDeleteFolder = { folder -> viewModel.deleteFolder(folder) },
            onSelectTargetFolder = { fid ->
                viewModel.moveNotesToFolderBatch(folderMoveTargets, fid)
                folderMoveTargets = emptyList()
            }
        )

        if (showTemplatesDialog) {
            val activeAccent = LocalAppThemePreset.current.primary
            val tplTextColor = if (isDark) Color.White else Color(0xFF0F172A)
            val tplMetaColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
            NoteTemplatesDialog(
                isDark = isDark,
                accentColor = activeAccent,
                textColor = tplTextColor,
                metaColor = tplMetaColor,
                onSelectTemplate = { tpl ->
                    showTemplatesDialog = false
                    viewModel.openNewNoteFromTemplate(tpl)
                },
                onDismiss = { showTemplatesDialog = false }
            )
        }

        // Voice Recorder Dialog
        if (showVoiceRecorder) {
            VoiceRecorderDialog(
                isDark = isDark,
                isArabic = isArabic,
                onDismiss = { viewModel.showVoiceRecorder.value = false },
                onSaveVoiceNote = { duration, filePath, byteSize ->
                    viewModel.showVoiceRecorder.value = false
                    viewModel.openNewNote()
                    viewModel.editingNote.value = viewModel.editingNote.value?.copy(
                        audioDurationSec = duration,
                        audioFilePath = filePath,
                        audioByteSize = byteSize
                    )
                }
            )
        }

        // Draft Reminder Picker Dialog
        reminderTargetNote?.let { target ->
            val permDeniedMsg = tr(
                "تم حفظ التذكير — فعّل الإشعارات من إعدادات الهاتف لتصلك التنبيهات",
                "Rappel enregistré — activez les notifications pour recevoir l'alerte",
                "Reminder saved — enable notifications in settings to receive alerts",
                "Asmekti yettwasekles — rmed ilɣuten i wakken ad k-d-awḍen"
            )
            NoteReminderDialog(
                currentReminderAt = target.reminderAt,
                isDark = isDark,
                isArabic = isArabic,
                onConfirmReminder = { millis ->
                    viewModel.setNoteReminder(target, millis)
                    reminderTargetNote = null
                },
                onClearReminder = {
                    viewModel.setNoteReminder(target, 0L)
                    reminderTargetNote = null
                },
                onPermissionDenied = {
                    viewModel.showSnackbar(permDeniedMsg)
                },
                onDismiss = { reminderTargetNote = null }
            )
        }
        }
    }
}

@Composable
private fun HomeEmptyQuickActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
            .border(1.dp, accent.copy(alpha = 0.42f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
    }
}

