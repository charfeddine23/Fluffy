package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.charfeddine.fluffy.scanner.utils.MlKitDocumentScannerHelper
import com.charfeddine.fluffy.scanner.utils.OfflineOcrAndBarcodeEngine
import com.example.audio.rememberAudioPlaybackController
import com.example.data.model.ChecklistItem
import com.example.data.model.EditorPageSegment
import com.example.data.model.GlassTint
import com.example.data.model.InsertFeatureType
import com.example.data.model.MarkdownTableData
import com.example.data.model.NoteBackgroundCatalog
import com.example.data.model.NoteBacklinkCodec
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteTagExtractor
import com.example.data.model.NoteTemplateOption
import com.example.data.model.RichFormatAction
import com.example.data.model.RichTextCodec
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.components.DocumentStyleBottomSheet
import com.example.ui.components.EditorFindReplaceBar
import com.example.ui.components.EditorNoteHeader
import com.example.ui.components.EditorOutlineBottomSheet
import com.example.ui.components.EditorPageSnapshot
import com.example.ui.components.EditorQuickMetaStrip
import com.example.ui.components.EditorTopAppBar
import com.example.ui.components.EditorUndoRedoController
import com.example.ui.components.InsertFeaturesBottomSheet
import com.example.ui.components.NoteExportSheet
import com.example.ui.components.NoteReminderDialog
import com.example.ui.components.NoteTemplatesDialog
import com.example.ui.components.PomodoroFocusBar
import com.example.ui.components.ProgressBarPickerDialog
import com.example.ui.components.SketchCanvasDialog
import com.example.ui.components.SlashCommandId
import com.example.ui.components.SlashCommandPalette
import com.example.ui.components.StarRatingPickerDialog
import com.example.ui.components.StatusBadgePickerDialog
import com.example.ui.components.TableEditorDialog
import com.example.ui.components.UnifiedWritingBottomBar
import com.example.ui.components.VoiceRecorderDialog
import com.example.ui.components.applyActionToSegmentedPage
import com.example.ui.components.extractActiveSlashQuery
import com.example.ui.components.filterSlashCommands
import com.example.ui.components.findEditorMatches
import com.example.ui.components.insertImageInSegmentedPage
import com.example.ui.components.insertSnippetInSegmentedPage
import com.example.ui.components.insertTableInSegmentedPage
import com.example.ui.components.removeSlashQueryFromSegment
import com.example.ui.components.replaceAllMatches
import com.example.ui.components.replaceSingleMatch
import com.example.ui.components.resolveActiveTextSegment
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.translateText
import com.example.utils.AppLockSuppression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NoteEditorScreen(
    note: NoteEntity,
    isCreatingNew: Boolean = note.id == 0L,
    initialEditMode: Boolean = isCreatingNew || note.id == 0L,
    isVaultNote: Boolean = false,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean = false,
    onRequestPremiumUpgrade: () -> Unit = {},
    onBack: () -> Unit,
    onSave: (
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
        reminderAt: Long
    ) -> Unit,
    onDelete: () -> Unit,
    onToggleArchive: () -> Unit = {},
    onMoveToVault: (NoteEntity) -> Unit = {},
    onAutoSave: ((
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
        reminderAt: Long
    ) -> Unit)? = null,
    onOpenScanner: () -> Unit = {},
    onReminderPermissionDenied: () -> Unit = {},
    initialFontSizeSp: Float = 16f,
    initialTextAlign: TextAlign = TextAlign.Start,
    onFontSizeChanged: (Float) -> Unit = {},
    onTextAlignChanged: (TextAlign) -> Unit = {},
    allNotes: List<NoteEntity> = emptyList(),
    onOpenLinkedNote: (NoteEntity) -> Unit = {},
    onFilterByTag: (String) -> Unit = {},
    externalContentNonce: Long = 0L,
    onOpenAiAssistant: ((NoteEntity) -> Unit)? = null,
    onOpenFlashcards: ((NoteEntity) -> Unit)? = null,
    onOpenVersionHistory: ((NoteEntity) -> Unit)? = null,
    onOpenFolderPicker: (() -> Unit)? = null,
    onToggleNoteLock: ((NoteEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val playbackController = rememberAudioPlaybackController()
    val coroutineScope = rememberCoroutineScope()

    val noteIdentityKey = note.syncId.ifBlank { note.id.toString() }

    var isEditMode by remember(noteIdentityKey) { mutableStateOf(initialEditMode) }

    var title by remember(noteIdentityKey) { mutableStateOf(note.title) }
    val initialDraftPages = remember(noteIdentityKey) {
        NotePagesCodec.decodeDraftPages(note.content, note.pagesJson)
    }
    val pages = remember(noteIdentityKey) {
        mutableStateListOf<String>().apply {
            addAll(initialDraftPages.map { it.body }.ifEmpty { listOf("") })
        }
    }
    val pageTitles = remember(noteIdentityKey) {
        mutableStateListOf<String>().apply {
            addAll(initialDraftPages.map { it.title }.ifEmpty { listOf("") })
        }
    }
    val activeSegmentByPage = remember(noteIdentityKey) { mutableStateMapOf<Int, Int>() }
    val segmentSelections = remember(noteIdentityKey) { mutableStateMapOf<String, TextRange>() }
    val segmentCompositions = remember(noteIdentityKey) { mutableStateMapOf<String, TextRange?>() }
    val pendingStylesByPage = remember(noteIdentityKey) { mutableStateMapOf<Int, Set<RichFormatAction>>() }

    var category by remember(noteIdentityKey) { mutableStateOf(note.category) }
    var selectedTint by remember(noteIdentityKey) { mutableStateOf(GlassTint.fromId(note.colorPreset)) }
    var backgroundId by remember(noteIdentityKey) { mutableStateOf(note.backgroundId) }
    var customColorArgb by remember(noteIdentityKey) { mutableLongStateOf(note.customColorArgb) }
    var isPinned by remember(noteIdentityKey) { mutableStateOf(note.isPinned) }
    var isFavorite by remember(noteIdentityKey) { mutableStateOf(note.isFavorite) }
    var audioDurationSec by remember(noteIdentityKey) { mutableIntStateOf(note.audioDurationSec) }
    var audioFilePath by remember(noteIdentityKey) { mutableStateOf(note.audioFilePath) }
    var audioByteSize by remember(noteIdentityKey) { mutableLongStateOf(note.audioByteSize) }
    var reminderAt by remember(noteIdentityKey) { mutableLongStateOf(note.reminderAt) }

    LaunchedEffect(note.id, note.audioFilePath, note.audioByteSize) {
        if (note.audioByteSize <= 0L && note.audioFilePath.isNotBlank()) {
            val resolved = withContext(Dispatchers.IO) {
                AudioCloudPolicy.effectiveAudioByteSize(note.audioByteSize, note.audioFilePath)
            }
            if (resolved > 0L) {
                audioByteSize = resolved
            }
        }
    }

    var showReminderDialog by remember { mutableStateOf(false) }
    var showVoiceRecorderDialog by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var styleSheetInitialTab by remember { mutableIntStateOf(0) }
    var showPagePickerDialog by remember { mutableStateOf(false) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showStarRatingDialog by remember { mutableStateOf(false) }
    var showProgressBarDialog by remember { mutableStateOf(false) }
    var showStatusBadgeDialog by remember { mutableStateOf(false) }
    var showImageScanDialog by remember { mutableStateOf(false) }
    var showSketchDialog by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showPomodoroBar by remember(noteIdentityKey) { mutableStateOf(false) }
    var ocrPreviewText by remember { mutableStateOf<String?>(null) }
    var isExtractingOcr by remember { mutableStateOf(false) }
    var isAttachingImage by remember { mutableStateOf(false) }
    var showLocalSize900KbWarningDialog by remember(noteIdentityKey) { mutableStateOf(false) }
    var warned900KbForCurrentNote by remember(noteIdentityKey) { mutableStateOf(false) }
    var isFocusMode by remember { mutableStateOf(false) }
    var editorTextAlign by remember(noteIdentityKey) { mutableStateOf(initialTextAlign) }
    var editingTableTarget by remember { mutableStateOf<MarkdownTableData?>(null) }
    var isRemovingPage by remember { mutableStateOf(false) }
    var limitWarningMessage by remember { mutableStateOf<String?>(null) }
    var copyFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var justCopiedPage by remember { mutableStateOf(false) }
    var readZoomScale by remember { mutableFloatStateOf(1f) }
    var readPanOffset by remember { mutableStateOf(Offset.Zero) }
    var readViewportSize by remember { mutableStateOf(IntSize.Zero) }
    var writingFontSizeSp by remember(noteIdentityKey) {
        mutableFloatStateOf(initialFontSizeSp.coerceIn(12f, 32f))
    }
    var skipAutoSaveOnExit by remember(noteIdentityKey) { mutableStateOf(false) }

    val undoRedoController = remember(noteIdentityKey) {
        EditorUndoRedoController(
            initial = EditorPageSnapshot(
                title = note.title,
                pages = initialDraftPages.map { it.body }.ifEmpty { listOf("") },
                pageTitles = initialDraftPages.map { it.title }.ifEmpty { listOf("") },
                activePageIndex = 0
            )
        )
    }
    var isApplyingUndoRedo by remember(noteIdentityKey) { mutableStateOf(false) }
    var showFindBar by remember(noteIdentityKey) { mutableStateOf(false) }
    var findQuery by remember(noteIdentityKey) { mutableStateOf("") }
    var replaceText by remember(noteIdentityKey) { mutableStateOf("") }
    var activeFindMatchIdx by remember(noteIdentityKey) { mutableIntStateOf(0) }
    var showOutlineSheet by remember(noteIdentityKey) { mutableStateOf(false) }

    val checklistItems = remember(noteIdentityKey) {
        mutableStateListOf<ChecklistItem>().apply {
            addAll(ChecklistItem.jsonToList(note.checklistJson))
        }
    }

    LaunchedEffect(externalContentNonce) {
        if (externalContentNonce > 0L) {
            val refreshed = NotePagesCodec.decodeDraftPages(note.content, note.pagesJson)
            isApplyingUndoRedo = true
            title = note.title
            pages.clear()
            pages.addAll(refreshed.map { it.body }.ifEmpty { listOf("") })
            pageTitles.clear()
            pageTitles.addAll(refreshed.map { it.title }.ifEmpty { listOf("") })
            checklistItems.clear()
            checklistItems.addAll(ChecklistItem.jsonToList(note.checklistJson))
            category = note.category
            segmentSelections.clear()
            segmentCompositions.clear()
            activeSegmentByPage.clear()
            pendingStylesByPage.clear()
            isApplyingUndoRedo = false
        }
    }

    val maxAllowedPages = NotePagesCodec.maxPagesForTier(isPremium)
    val pagesSnapshot = pages.toList()
    val pageTitlesSnapshot = pageTitles.toList()
    val encodedPageEntries = remember(pagesSnapshot, pageTitlesSnapshot) {
        pagesSnapshot.indices.map { idx ->
            NotePagesCodec.encodePageEntry(pageTitlesSnapshot.getOrElse(idx) { "" }, pagesSnapshot[idx])
        }
    }
    val page1Content = encodedPageEntries.firstOrNull().orEmpty()
    val encodedExtraPages = remember(encodedPageEntries) { NotePagesCodec.encodeExtraPages(encodedPageEntries) }
    val textPayloadBytes = remember(title, encodedPageEntries, checklistItems.toList()) {
        NotePagesCodec.estimateNoteBytes(title, encodedPageEntries, checklistItems.toList())
    }
    val attachedImagesCount = remember(encodedPageEntries) {
        NoteImageStorageManager.countImages(encodedPageEntries)
    }
    val attachedImagesBytes = remember(encodedPageEntries) {
        NoteImageStorageManager.calculateAttachedImagesBytes(encodedPageEntries)
    }
    val totalNoteSizeWithMediaBytes = textPayloadBytes + attachedImagesBytes
    val isLocalOnlyOver900Kb = NoteImageStorageManager.isOverLocalThreshold(totalNoteSizeWithMediaBytes)
    var previousIsOver900Kb by remember(noteIdentityKey) {
        mutableStateOf(NoteImageStorageManager.isNoteOverLocalLimit(note))
    }
    LaunchedEffect(noteIdentityKey, isLocalOnlyOver900Kb, isEditMode) {
        if (!isLocalOnlyOver900Kb) {
            warned900KbForCurrentNote = false
        } else if (isEditMode && !previousIsOver900Kb && !warned900KbForCurrentNote) {
            warned900KbForCurrentNote = true
            showLocalSize900KbWarningDialog = true
        }
        previousIsOver900Kb = isLocalOnlyOver900Kb
    }

    val canAppendAnotherPage = pages.size < maxAllowedPages &&
        textPayloadBytes + 8L <= NotePagesCodec.MAX_NOTE_BYTES

    val pagerPageCount = if (isEditMode && canAppendAnotherPage) {
        pages.size + 1
    } else {
        pages.size.coerceAtLeast(1)
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pagerPageCount })
    val pageChipListState = rememberLazyListState()

    LaunchedEffect(isEditMode, pagerState.currentPage) {
        readZoomScale = 1f
        readPanOffset = Offset.Zero
        if (!isEditMode) {
            pendingStylesByPage.clear()
        }
    }

    LaunchedEffect(
        pagerState.settledPage,
        pagerState.currentPage,
        pagerState.isScrollInProgress,
        isEditMode,
        pages.size,
        canAppendAnotherPage,
        isPremium,
        isRemovingPage
    ) {
        if (isEditMode &&
            !isRemovingPage &&
            !pagerState.isScrollInProgress &&
            pagerState.currentPage == pages.size &&
            pagerState.settledPage == pages.size
        ) {
            if (canAppendAnotherPage) {
                pages.add("")
                pageTitles.add("")
            } else {
                limitWarningMessage = if (pages.size >= maxAllowedPages) {
                    if (isPremium) {
                        if (isArabic) "تم الوصول إلى الحد الأقصى: 100 صفحة في المسودة" else "Maximum limit reached: 100 pages per note"
                    } else {
                        if (isArabic) "الحد الأقصى في الوضع المجاني 5 صفحات — قم بالترقية لإضافة حتى 100 صفحة" else "Free limit: 5 pages max — Upgrade to Premium for up to 100 pages"
                    }
                } else {
                    if (isArabic) "تم الوصول إلى الحد الأقصى للحجم: 900 كيلوبايت للمسودة" else "Note size limit reached: 900 KB max"
                }
                pagerState.animateScrollToPage((pages.size - 1).coerceAtLeast(0))
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, pages.size) {
        val target = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        if (pages.isNotEmpty()) {
            pageChipListState.animateScrollToItem(target)
        }
    }

    LaunchedEffect(limitWarningMessage) {
        if (limitWarningMessage != null) {
            kotlinx.coroutines.delay(3400)
            limitWarningMessage = null
        }
    }

    LaunchedEffect(justCopiedPage, copyFeedbackMessage) {
        if (justCopiedPage || copyFeedbackMessage != null) {
            kotlinx.coroutines.delay(2200)
            justCopiedPage = false
            copyFeedbackMessage = null
        }
    }

    fun triggerLimitWarning(isCountLimit: Boolean = false) {
        limitWarningMessage = if (isCountLimit) {
            if (isPremium) {
                if (isArabic) "الحد الأقصى 100 صفحة لكل مسودة" else "Maximum 100 pages per note"
            } else {
                if (isArabic) "الحد الأقصى في الوضع المجاني 5 صفحات — قم بالترقية لـ 100 صفحة" else "Free mode limit: 5 pages max — Upgrade for 100 pages"
            }
        } else {
            if (isArabic) "تم الوصول للحد الأقصى لحجم المسودة (900 كيلوبايت)" else "Note size limit reached (900 KB)"
        }
    }

    fun addPageAndNavigate() {
        if (pages.size >= maxAllowedPages) {
            triggerLimitWarning(isCountLimit = true)
            return
        }
        if (textPayloadBytes + 8L > NotePagesCodec.MAX_NOTE_BYTES) {
            triggerLimitWarning(isCountLimit = false)
            return
        }
        pages.add("")
        pageTitles.add("")
        val newIndex = pages.lastIndex
        coroutineScope.launch {
            pagerState.animateScrollToPage(newIndex)
        }
    }

    fun removePageAt(index: Int) {
        if (pages.size <= 1 || index !in pages.indices || isRemovingPage) return
        val curPage = pagerState.currentPage
        val nextTarget = when {
            curPage == index -> (index - 1).coerceAtLeast(0)
            curPage > index -> curPage - 1
            else -> curPage
        }
        coroutineScope.launch {
            isRemovingPage = true
            try {
                if (pagerState.currentPage >= index) {
                    val safePreScroll = nextTarget.coerceIn(0, (pages.size - 2).coerceAtLeast(0))
                    pagerState.scrollToPage(safePreScroll)
                }
                pages.removeAt(index)
                if (index in pageTitles.indices) {
                    pageTitles.removeAt(index)
                }
                val activeSnap = activeSegmentByPage.toMap()
                val pendingSnap = pendingStylesByPage.toMap()
                val selSnap = segmentSelections.toMap()
                val compSnap = segmentCompositions.toMap()
                activeSegmentByPage.clear()
                pendingStylesByPage.clear()
                segmentSelections.clear()
                segmentCompositions.clear()
                activeSnap.forEach { (k, v) ->
                    if (k < index) activeSegmentByPage[k] = v else if (k > index) activeSegmentByPage[k - 1] = v
                }
                pendingSnap.forEach { (k, v) ->
                    if (k < index) pendingStylesByPage[k] = v else if (k > index) pendingStylesByPage[k - 1] = v
                }
                fun remapSegmentKey(key: String): String? {
                    val parts = key.split(':')
                    if (parts.size != 2) return null
                    val p = parts[0].toIntOrNull() ?: return null
                    val s = parts[1].toIntOrNull() ?: return null
                    return when {
                        p < index -> key
                        p > index -> "${p - 1}:$s"
                        else -> null
                    }
                }
                selSnap.forEach { (k, v) -> remapSegmentKey(k)?.let { segmentSelections[it] = v } }
                compSnap.forEach { (k, v) -> remapSegmentKey(k)?.let { segmentCompositions[it] = v } }
                val clamped = nextTarget.coerceIn(0, pages.lastIndex)
                if (pagerState.currentPage != clamped) {
                    pagerState.scrollToPage(clamped)
                }
            } finally {
                isRemovingPage = false
            }
        }
    }

    fun updateTitleBounded(newTitle: String) {
        val currentBytesWithoutTitle = textPayloadBytes - NotePagesCodec.utf8ByteLength(title)
        val budget = (NotePagesCodec.MAX_NOTE_BYTES - currentBytesWithoutTitle).coerceAtLeast(0L)
        val (fitted, truncated) = NotePagesCodec.fitWithinByteBudget(newTitle, budget)
        title = fitted
        if (truncated) triggerLimitWarning(isCountLimit = false)
    }

    fun updatePageTitleBounded(pageIndex: Int, newPageTitle: String) {
        if (pageIndex !in pages.indices) return
        while (pageTitles.size < pages.size) pageTitles.add("")
        val cleanNew = newPageTitle.replace("\n", " ").replace("\r", "")
        val currentRaw = NotePagesCodec.encodePageEntry(pageTitles[pageIndex], pages[pageIndex])
        val otherBytes = textPayloadBytes - NotePagesCodec.utf8ByteLength(currentRaw)
        val safetyMargin = if (pageIndex > 0) 8L else 0L
        val candidateRaw = NotePagesCodec.encodePageEntry(cleanNew, pages[pageIndex])
        val budget = (NotePagesCodec.MAX_NOTE_BYTES - otherBytes - safetyMargin).coerceAtLeast(0L)
        if (NotePagesCodec.utf8ByteLength(candidateRaw) <= budget) {
            pageTitles[pageIndex] = cleanNew
        } else {
            val existingBodyBytes = NotePagesCodec.utf8ByteLength(pages[pageIndex]) + 36L
            val titleBudget = (budget - existingBodyBytes).coerceAtLeast(0L)
            val (fitted, _) = NotePagesCodec.fitWithinByteBudget(cleanNew, titleBudget)
            pageTitles[pageIndex] = fitted
            triggerLimitWarning(isCountLimit = false)
        }
    }

    fun updatePageTextBounded(pageIndex: Int, newText: String): Boolean {
        if (pageIndex !in pages.indices) return false
        val pTitle = pageTitles.getOrElse(pageIndex) { "" }
        val currentRaw = NotePagesCodec.encodePageEntry(pTitle, pages[pageIndex])
        val otherBytes = textPayloadBytes - NotePagesCodec.utf8ByteLength(currentRaw)
        val headerOverhead = if (pTitle.isBlank()) 0L else {
            NotePagesCodec.utf8ByteLength(NotePagesCodec.encodePageEntry(pTitle, ""))
        }
        val safetyMargin = if (pageIndex > 0) 6L else 0L
        val budget = (NotePagesCodec.MAX_NOTE_BYTES - otherBytes - headerOverhead - safetyMargin).coerceAtLeast(0L)
        val (fitted, truncated) = NotePagesCodec.fitWithinByteBudget(newText, budget)
        pages[pageIndex] = fitted
        if (truncated) triggerLimitWarning(isCountLimit = false)
        return truncated
    }

    fun pageSegmentSelections(pageIndex: Int): Map<Int, TextRange> {
        val prefix = "$pageIndex:"
        val out = mutableMapOf<Int, TextRange>()
        segmentSelections.forEach { (k, v) ->
            if (k.startsWith(prefix)) {
                k.removePrefix(prefix).toIntOrNull()?.let { out[it] = v }
            }
        }
        return out
    }

    fun pageSegmentCompositions(pageIndex: Int): Map<Int, TextRange?> {
        val prefix = "$pageIndex:"
        val out = mutableMapOf<Int, TextRange?>()
        segmentCompositions.forEach { (k, v) ->
            if (k.startsWith(prefix)) {
                k.removePrefix(prefix).toIntOrNull()?.let { out[it] = v }
            }
        }
        return out
    }

    fun clearPageSegments(pageIndex: Int) {
        val prefix = "$pageIndex:"
        segmentSelections.keys.filter { it.startsWith(prefix) }.forEach { segmentSelections.remove(it) }
        segmentCompositions.keys.filter { it.startsWith(prefix) }.forEach { segmentCompositions.remove(it) }
    }

    fun applyFormatActionToPage(pageIndex: Int, action: RichFormatAction) {
        if (pageIndex !in pages.indices) return
        val result = applyActionToSegmentedPage(
            pageText = pages[pageIndex],
            preferredSegmentIndex = activeSegmentByPage[pageIndex] ?: 0,
            segmentSelections = pageSegmentSelections(pageIndex),
            segmentCompositions = pageSegmentCompositions(pageIndex),
            pendingStyles = pendingStylesByPage[pageIndex] ?: emptySet(),
            action = action
        )
        val truncated = updatePageTextBounded(pageIndex, result.updatedPageText)
        val latestSegments = RichTextCodec.splitPageIntoEditorSegments(pages[pageIndex])
        val (_, newSeg) = resolveActiveTextSegment(latestSegments, result.targetSegmentIndex)
        activeSegmentByPage[pageIndex] = result.targetSegmentIndex
        segmentSelections["$pageIndex:${result.targetSegmentIndex}"] = if (truncated) {
            TextRange(newSeg.text.length)
        } else {
            TextRange(
                result.updatedSelection.start.coerceIn(0, newSeg.text.length),
                result.updatedSelection.end.coerceIn(0, newSeg.text.length)
            )
        }
        segmentCompositions["$pageIndex:${result.targetSegmentIndex}"] = null
        pendingStylesByPage[pageIndex] = result.updatedPendingStyles
    }

    fun applySnippetToPage(pageIndex: Int, snippet: String, ensureNewLinePrefix: Boolean) {
        if (pageIndex !in pages.indices) return
        val result = insertSnippetInSegmentedPage(
            pageText = pages[pageIndex],
            preferredSegmentIndex = activeSegmentByPage[pageIndex] ?: 0,
            segmentSelections = pageSegmentSelections(pageIndex),
            snippet = snippet,
            ensureNewLinePrefix = ensureNewLinePrefix
        )
        val truncated = updatePageTextBounded(pageIndex, result.updatedPageText)
        val latestSegments = RichTextCodec.splitPageIntoEditorSegments(pages[pageIndex])
        val (_, newSeg) = resolveActiveTextSegment(latestSegments, result.targetSegmentIndex)
        activeSegmentByPage[pageIndex] = result.targetSegmentIndex
        segmentSelections["$pageIndex:${result.targetSegmentIndex}"] = if (truncated) {
            TextRange(newSeg.text.length)
        } else {
            TextRange(
                result.updatedSelection.start.coerceIn(0, newSeg.text.length),
                result.updatedSelection.end.coerceIn(0, newSeg.text.length)
            )
        }
        segmentCompositions["$pageIndex:${result.targetSegmentIndex}"] = null
        pendingStylesByPage.remove(pageIndex)
    }

    fun applyInsertFeatureToPage(pageIndex: Int, feature: InsertFeatureType) {
        if (pageIndex !in pages.indices) return
        val snippet = RichTextCodec.buildInsertSnippet(feature, isArabic)
        val needNewLine = feature == InsertFeatureType.DAILY_HEADER ||
            feature == InsertFeatureType.PROGRESS_BAR ||
            feature == InsertFeatureType.MEETING_TEMPLATE
        applySnippetToPage(pageIndex, snippet, needNewLine)
    }

    fun applyEditorSnapshot(snapshot: EditorPageSnapshot) {
        isApplyingUndoRedo = true
        title = snapshot.title
        pages.clear()
        pages.addAll(snapshot.pages.ifEmpty { listOf("") })
        pageTitles.clear()
        pageTitles.addAll(snapshot.pageTitles.ifEmpty { List(pages.size) { "" } })
        while (pageTitles.size < pages.size) pageTitles.add("")
        segmentSelections.clear()
        segmentCompositions.clear()
        activeSegmentByPage.clear()
        pendingStylesByPage.clear()
        coroutineScope.launch {
            val target = snapshot.activePageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            if (pagerState.currentPage != target) {
                pagerState.animateScrollToPage(target)
            }
            kotlinx.coroutines.delay(80)
            isApplyingUndoRedo = false
        }
    }

    fun performUndo() {
        val current = EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), pagerState.currentPage)
        undoRedoController.recordChange(current)
        undoRedoController.undo()?.let { applyEditorSnapshot(it) }
    }

    fun performRedo() {
        undoRedoController.redo()?.let { applyEditorSnapshot(it) }
    }

    fun triggerImmediateSaveIfViewMode() {
        if (!isEditMode) {
            onAutoSave?.invoke(
                title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
                isPinned, isFavorite, checklistItems.toList(),
                audioDurationSec, audioFilePath, audioByteSize, reminderAt
            )
        }
    }

    fun triggerImmediateReminderSave(overrideReminderAt: Long) {
        onAutoSave?.invoke(
            title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
            isPinned, isFavorite, checklistItems.toList(),
            audioDurationSec, audioFilePath, audioByteSize, overrideReminderAt
        )
    }

    fun extractOcrFromUrisAndInsert(uris: List<Uri>) {
        if (uris.isEmpty() || isExtractingOcr) return
        val targetPageIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        coroutineScope.launch {
            isExtractingOcr = true
            try {
                val extractedChunks = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val bitmap = decodeScaledBitmapFromUri(context, uri) ?: return@mapNotNull null
                        try {
                            OfflineOcrAndBarcodeEngine.extractTextOffline(bitmap, context).fullText.trim()
                        } finally {
                            bitmap.recycle()
                        }
                    }.filter { it.isNotBlank() }
                }
                val combined = extractedChunks.joinToString("\n\n")
                if (combined.isNotBlank()) {
                    val segResult = insertSnippetInSegmentedPage(
                        pageText = pages[targetPageIdx],
                        preferredSegmentIndex = activeSegmentByPage[targetPageIdx] ?: 0,
                        segmentSelections = pageSegmentSelections(targetPageIdx),
                        snippet = combined,
                        ensureNewLinePrefix = true
                    )
                    updatePageTextBounded(targetPageIdx, segResult.updatedPageText)
                    val latestSegments = RichTextCodec.splitPageIntoEditorSegments(pages[targetPageIdx])
                    val (_, newSeg) = resolveActiveTextSegment(latestSegments, segResult.targetSegmentIndex)
                    activeSegmentByPage[targetPageIdx] = segResult.targetSegmentIndex
                    segmentSelections["$targetPageIdx:${segResult.targetSegmentIndex}"] = TextRange(
                        segResult.updatedSelection.start.coerceIn(0, newSeg.text.length),
                        segResult.updatedSelection.end.coerceIn(0, newSeg.text.length)
                    )
                    segmentCompositions["$targetPageIdx:${segResult.targetSegmentIndex}"] = null
                    pendingStylesByPage.remove(targetPageIdx)
                    justCopiedPage = true
                    copyFeedbackMessage = if (isArabic) "تم استخراج النص وإدراجه في الصفحة ✓" else "Text extracted & inserted ✓"
                } else {
                    justCopiedPage = false
                    copyFeedbackMessage = if (isArabic) "لم يتم العثور على نص واضح في الصورة" else "No readable text found in image"
                }
            } finally {
                isExtractingOcr = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            extractOcrFromUrisAndInsert(listOf(uri))
        }
    }

    val currentLang = LocalAppLanguage.current

    fun extractOcrFromLocalImagePath(rawPath: String) {
        if (isExtractingOcr) return
        val normalized = NoteImageStorageManager.normalizeLocalPath(rawPath)
        val targetPageIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        coroutineScope.launch {
            isExtractingOcr = true
            try {
                val extracted = withContext(Dispatchers.IO) {
                    val bmp = BitmapFactory.decodeFile(normalized) ?: return@withContext ""
                    try {
                        OfflineOcrAndBarcodeEngine.extractTextOffline(bmp, context).fullText.trim()
                    } finally {
                        bmp.recycle()
                    }
                }
                if (extracted.isNotBlank()) {
                    if (isEditMode) {
                        undoRedoController.recordChange(
                            EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), targetPageIdx)
                        )
                        val segResult = insertSnippetInSegmentedPage(
                            pageText = pages[targetPageIdx],
                            preferredSegmentIndex = activeSegmentByPage[targetPageIdx] ?: 0,
                            segmentSelections = pageSegmentSelections(targetPageIdx),
                            snippet = extracted,
                            ensureNewLinePrefix = true
                        )
                        updatePageTextBounded(targetPageIdx, segResult.updatedPageText)
                        val latestSegments = RichTextCodec.splitPageIntoEditorSegments(pages[targetPageIdx])
                        val (_, newSeg) = resolveActiveTextSegment(latestSegments, segResult.targetSegmentIndex)
                        activeSegmentByPage[targetPageIdx] = segResult.targetSegmentIndex
                        segmentSelections["$targetPageIdx:${segResult.targetSegmentIndex}"] = TextRange(
                            segResult.updatedSelection.start.coerceIn(0, newSeg.text.length),
                            segResult.updatedSelection.end.coerceIn(0, newSeg.text.length)
                        )
                        segmentCompositions["$targetPageIdx:${segResult.targetSegmentIndex}"] = null
                        pendingStylesByPage.remove(targetPageIdx)
                        justCopiedPage = true
                        copyFeedbackMessage = translateText(
                            currentLang,
                            ar = "تم استخراج النص من الصورة وإدراجه ✓",
                            fr = "Texte extrait et inséré ✓",
                            en = "Text extracted from photo & inserted ✓",
                            tzm = "Aḍris yettwakkes-d seg tugna ✓"
                        )
                    } else {
                        ocrPreviewText = extracted
                    }
                } else {
                    justCopiedPage = false
                    copyFeedbackMessage = translateText(
                        currentLang,
                        ar = "لم يتم العثور على نص واضح في الصورة",
                        fr = "Aucun texte détecté dans l'image",
                        en = "No readable text found in image",
                        tzm = "Ulac aḍris ibanen deg tugna"
                    )
                }
            } finally {
                isExtractingOcr = false
            }
        }
    }

    fun applyTemplateToDraft(tpl: NoteTemplateOption) {
        val targetPageIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        undoRedoController.recordChange(
            EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), targetPageIdx)
        )
        if (title.isBlank()) {
            updateTitleBounded(tpl.localizedTitle(currentLang))
        }
        val bodySnippet = tpl.localizedBody(currentLang)
        if (pages[targetPageIdx].isBlank()) {
            updatePageTextBounded(targetPageIdx, bodySnippet)
            clearPageSegments(targetPageIdx)
            activeSegmentByPage[targetPageIdx] = 0
        } else {
            applySnippetToPage(targetPageIdx, bodySnippet, ensureNewLinePrefix = true)
        }
        if (category.isBlank()) {
            category = tpl.category
        }
        if (selectedTint == GlassTint.FROST) {
            selectedTint = tpl.tint
        }
        val tplChecklist = tpl.localizedChecklist(currentLang)
        if (checklistItems.isEmpty() && tplChecklist.isNotEmpty()) {
            checklistItems.addAll(tplChecklist)
        }
        justCopiedPage = true
        copyFeedbackMessage = translateText(
            currentLang,
            ar = "تم تطبيق القالب ✓",
            fr = "Modèle appliqué ✓",
            en = "Template applied ✓",
            tzm = "Amud yettwasnas ✓"
        )
    }

    fun attachImageUrisToActivePage(uris: List<Uri>) {
        if (uris.isEmpty() || isAttachingImage) return
        val targetPageIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        coroutineScope.launch {
            isAttachingImage = true
            try {
                val storedImages = uris.mapNotNull { uri ->
                    NoteImageStorageManager.copyImageUriToInternalStorage(context, uri)
                }
                if (storedImages.isEmpty()) {
                    justCopiedPage = false
                    copyFeedbackMessage = translateText(
                        currentLang,
                        ar = "تعذّر إضافة الصورة المختارة",
                        fr = "Impossible d'ajouter l'image",
                        en = "Could not attach selected image",
                        tzm = "Ur yezmir ad yernu tugna"
                    )
                    return@launch
                }

                undoRedoController.recordChange(
                    EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), targetPageIdx)
                )

                var updatedPage = pages[targetPageIdx]
                storedImages.forEach { stored ->
                    updatedPage = insertImageInSegmentedPage(
                        pageText = updatedPage,
                        preferredSegmentIndex = activeSegmentByPage[targetPageIdx] ?: 0,
                        segmentSelections = pageSegmentSelections(targetPageIdx),
                        imagePath = stored.filePath,
                        alt = stored.displayName
                    )
                }
                pages[targetPageIdx] = updatedPage
                clearPageSegments(targetPageIdx)
                val latestSegments = RichTextCodec.splitPageIntoEditorSegments(updatedPage)
                val tailIdx = latestSegments.indexOfLast { it is EditorPageSegment.TextSegment }.coerceAtLeast(0)
                activeSegmentByPage[targetPageIdx] = tailIdx
                segmentSelections["$targetPageIdx:$tailIdx"] = TextRange(0)
                pendingStylesByPage.remove(targetPageIdx)

                val updatedEncodedPages = pages.indices.map { idx ->
                    NotePagesCodec.encodePageEntry(pageTitles.getOrElse(idx) { "" }, pages[idx])
                }
                val newTotalBytes = NoteImageStorageManager.calculateTotalNoteBytes(
                    title = title,
                    encodedPages = updatedEncodedPages,
                    checklist = checklistItems.toList()
                )
                if (NoteImageStorageManager.isOverLocalThreshold(newTotalBytes)) {
                    warned900KbForCurrentNote = true
                    previousIsOver900Kb = true
                    showLocalSize900KbWarningDialog = true
                }
                justCopiedPage = true
                copyFeedbackMessage = translateText(
                    currentLang,
                    ar = "تمت إضافة الصورة إلى الصفحة ✓",
                    fr = "Image ajoutée à la page ✓",
                    en = "Image added to page ✓",
                    tzm = "Tugna terna ɣer usebter ✓"
                )
            } finally {
                isAttachingImage = false
            }
        }
    }

    val addImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachImageUrisToActivePage(listOf(uri))
        }
    }

    fun launchAddImagePicker() {
        AppLockSuppression.markExternalSystemFlow()
        addImagePickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val mlKitScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val payload = MlKitDocumentScannerHelper.parseResult(result.data)
            if (payload != null && payload.pageImageUris.isNotEmpty()) {
                extractOcrFromUrisAndInsert(payload.pageImageUris)
            }
        }
    }

    fun buildCurrentEditorNote(): NoteEntity {
        return note.copy(
            title = title,
            content = page1Content,
            pagesJson = encodedExtraPages,
            category = category,
            colorPreset = selectedTint.id,
            backgroundId = backgroundId,
            customColorArgb = customColorArgb,
            isPinned = isPinned,
            isFavorite = isFavorite,
            checklistJson = ChecklistItem.listToJson(checklistItems.filter { it.text.isNotBlank() }),
            audioDurationSec = audioDurationSec,
            audioFilePath = audioFilePath,
            audioByteSize = audioByteSize,
            reminderAt = reminderAt
        )
    }

    LaunchedEffect(noteIdentityKey) {
        snapshotFlow { writingFontSizeSp }
            .distinctUntilChanged()
            .drop(1)
            .collectLatest { sizeSp ->
                kotlinx.coroutines.delay(150)
                onFontSizeChanged(sizeSp)
            }
    }

    LaunchedEffect(isEditMode, title, pagesSnapshot, pageTitlesSnapshot, isApplyingUndoRedo) {
        if (!isEditMode || isApplyingUndoRedo) return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        if (!isApplyingUndoRedo) {
            undoRedoController.recordChange(
                EditorPageSnapshot(
                    title = title,
                    pages = pagesSnapshot,
                    pageTitles = pageTitlesSnapshot,
                    activePageIndex = pagerState.currentPage.coerceIn(0, (pagesSnapshot.size - 1).coerceAtLeast(0))
                )
            )
        }
    }

    LaunchedEffect(
        isEditMode, title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
        isPinned, isFavorite, checklistItems.toList(),
        audioDurationSec, audioFilePath, audioByteSize, reminderAt
    ) {
        if (!isEditMode || skipAutoSaveOnExit) return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        if (!skipAutoSaveOnExit) {
            onAutoSave?.invoke(
                title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
                isPinned, isFavorite, checklistItems.toList(),
                audioDurationSec, audioFilePath, audioByteSize, reminderAt
            )
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val latestFlushAutoSave by rememberUpdatedState(newValue = {
        if (isEditMode && !skipAutoSaveOnExit) {
            onAutoSave?.invoke(
                title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
                isPinned, isFavorite, checklistItems.toList(),
                audioDurationSec, audioFilePath, audioByteSize, reminderAt
            )
        }
    })
    val latestFlushFontSize by rememberUpdatedState(newValue = {
        onFontSizeChanged(writingFontSizeSp)
    })
    DisposableEffect(lifecycleOwner, noteIdentityKey) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                latestFlushFontSize()
                latestFlushAutoSave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            latestFlushFontSize()
            latestFlushAutoSave()
        }
    }

    fun handleBackAction() {
        playbackController.stop()
        if (isEditMode) {
            skipAutoSaveOnExit = true
            onSave(
                title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
                isPinned, isFavorite, checklistItems.toList(),
                audioDurationSec, audioFilePath, audioByteSize, reminderAt
            )
        } else {
            if (isPinned != note.isPinned ||
                isFavorite != note.isFavorite ||
                selectedTint.id != note.colorPreset ||
                backgroundId != note.backgroundId ||
                customColorArgb != note.customColorArgb ||
                category != note.category ||
                reminderAt != note.reminderAt
            ) {
                onAutoSave?.invoke(
                    title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
                    isPinned, isFavorite, checklistItems.toList(),
                    audioDurationSec, audioFilePath, audioByteSize, reminderAt
                )
            }
            onBack()
        }
    }

    BackHandler { handleBackAction() }

    val activeBgPreset = remember(backgroundId) { NoteBackgroundCatalog.findById(backgroundId) }
    val surfaceColors = remember(isDark, selectedTint, customColorArgb, backgroundId) {
        NoteBackgroundCatalog.resolveSurfaceColors(
            themeIsDark = isDark,
            tint = selectedTint,
            customColorArgb = customColorArgb,
            backgroundId = backgroundId
        )
    }
    val effectiveDark = surfaceColors.effectiveDark
    val textColor = surfaceColors.titleColor
    val bodyColor = surfaceColors.bodyColor
    val metaColor = surfaceColors.metaColor
    val accentColor = surfaceColors.accentColor
    val pillFill = surfaceColors.pillFill
    val hasCustomVisualStyle = activeBgPreset != null || customColorArgb != 0L || selectedTint != GlassTint.FROST

    FrostedBackdrop(isDark = isDark) {
        EditorCanvasBackgroundLayer(
            activeBgPreset = activeBgPreset,
            customColorArgb = customColorArgb,
            selectedTint = selectedTint,
            isDark = isDark,
            surfaceColors = surfaceColors
        )

        val density = LocalDensity.current
        val isImeVisible = WindowInsets.ime.getBottom(density) > WindowInsets.navigationBars.getBottom(density)

        val findMatches = remember(pagesSnapshot, findQuery) {
            findEditorMatches(pagesSnapshot, findQuery)
        }
        val clampedMatchIdx = if (findMatches.isEmpty()) 0 else activeFindMatchIdx.coerceIn(0, findMatches.lastIndex)
        val hasPendingSnapshotChange = isEditMode && (
            title != undoRedoController.present.title ||
                pagesSnapshot != undoRedoController.present.pages ||
                pageTitlesSnapshot != undoRedoController.present.pageTitles
            )
        val canUndoNow = undoRedoController.canUndo || hasPendingSnapshotChange

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
        ) {
            EditorTopAppBar(
                isEditMode = isEditMode,
                isPinned = isPinned,
                isFavorite = isFavorite,
                isArchived = note.isArchived,
                reminderAt = reminderAt,
                canArchiveOrDelete = note.id != 0L,
                isFocusMode = isFocusMode,
                isVaultNote = isVaultNote,
                isDark = effectiveDark,
                isArabic = isArabic,
                selectedTint = selectedTint,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                pillFill = pillFill,
                canUndo = canUndoNow,
                canRedo = undoRedoController.canRedo,
                onUndo = { performUndo() },
                onRedo = { performRedo() },
                isFindOpen = showFindBar,
                onToggleFind = { showFindBar = !showFindBar },
                onOpenOutline = { showOutlineSheet = true },
                isNoteLocked = note.isLocked,
                onOpenAiAssistant = onOpenAiAssistant?.let { handler -> { handler(buildCurrentEditorNote()) } },
                onOpenFlashcards = onOpenFlashcards?.let { handler -> { handler(buildCurrentEditorNote()) } },
                onOpenVersionHistory = onOpenVersionHistory?.let { handler -> { handler(buildCurrentEditorNote()) } },
                onOpenFolderPicker = onOpenFolderPicker,
                onToggleNoteLock = onToggleNoteLock?.let { handler -> { handler(buildCurrentEditorNote()) } },
                onBack = { handleBackAction() },
                onTogglePin = {
                    isPinned = !isPinned
                    triggerImmediateSaveIfViewMode()
                },
                onOpenReminder = { showReminderDialog = true },
                onSaveOrEdit = {
                    if (isEditMode) {
                        skipAutoSaveOnExit = true
                        onSave(
                            title, page1Content, encodedExtraPages, category, selectedTint.id, backgroundId, customColorArgb,
                            isPinned, isFavorite, checklistItems.toList(),
                            audioDurationSec, audioFilePath, audioByteSize, reminderAt
                        )
                    } else {
                        isEditMode = true
                    }
                },
                onAddPage = { addPageAndNavigate() },
                onMoveToVault = {
                    playbackController.stop()
                    skipAutoSaveOnExit = true
                    onMoveToVault(buildCurrentEditorNote())
                },
                onExportNote = { showExportSheet = true },
                onCopyPage = {
                    val currentReadPageIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                    val rawPageEntry = encodedPageEntries.getOrNull(currentReadPageIdx).orEmpty()
                    val cleanPageText = NotePagesCodec.plainTextSnippet(rawPageEntry)
                    val fallbackChecklistText = if (currentReadPageIdx == 0 && checklistItems.isNotEmpty()) {
                        checklistItems
                            .filter { it.text.isNotBlank() }
                            .joinToString("\n") { item ->
                                "${if (item.isDone) "[✓]" else "[ ]"} ${item.text}"
                            }
                    } else {
                        ""
                    }
                    val textToCopy = cleanPageText.ifBlank { fallbackChecklistText }
                    if (textToCopy.isNotEmpty()) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Fluffy Page Content", textToCopy))
                        justCopiedPage = true
                        copyFeedbackMessage = if (isArabic) {
                            "تم نسخ محتوى الصفحة ${currentReadPageIdx + 1} ✓"
                        } else {
                            "Page ${currentReadPageIdx + 1} copied ✓"
                        }
                    } else {
                        justCopiedPage = false
                        copyFeedbackMessage = if (isArabic) "الصفحة فارغة للنسخ" else "Current page is empty"
                    }
                },
                onToggleFocusMode = { isFocusMode = !isFocusMode },
                onToggleFavorite = {
                    isFavorite = !isFavorite
                    triggerImmediateSaveIfViewMode()
                },
                onToggleArchive = {
                    playbackController.stop()
                    skipAutoSaveOnExit = true
                    onToggleArchive()
                },
                onDelete = {
                    playbackController.stop()
                    skipAutoSaveOnExit = true
                    onDelete()
                }
            )

            EditorNoteHeader(
                title = title,
                reminderAt = reminderAt,
                isEditMode = isEditMode,
                isFocusMode = isFocusMode,
                pages = pagesSnapshot,
                currentPage = pagerState.currentPage,
                canAppendAnotherPage = canAppendAnotherPage,
                totalNoteBytes = totalNoteSizeWithMediaBytes,
                isLocalOnlyOverLimit = isLocalOnlyOver900Kb,
                attachedImagesCount = attachedImagesCount,
                isPremium = isPremium,
                maxAllowedPages = maxAllowedPages,
                pageChipListState = pageChipListState,
                copyFeedbackMessage = copyFeedbackMessage,
                justCopiedPage = justCopiedPage,
                limitWarningMessage = limitWarningMessage,
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                pillFill = pillFill,
                onTitleChange = { updateTitleBounded(it) },
                onOpenReminder = { showReminderDialog = true },
                onClearReminder = {
                    reminderAt = 0L
                    triggerImmediateReminderSave(0L)
                },
                onOpenPagePicker = { showPagePickerDialog = true },
                onJumpToPage = { idx ->
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                },
                onRemoveCurrentPage = { removePageAt(pagerState.currentPage) },
                onAddPage = { addPageAndNavigate() },
                onRequestPremiumUpgrade = onRequestPremiumUpgrade
            )

            var showHeaderToolsWhileTyping by remember(noteIdentityKey) { mutableStateOf(false) }
            LaunchedEffect(isImeVisible) {
                if (!isImeVisible) showHeaderToolsWhileTyping = false
            }
            val collapseMetadataForTyping =
                isEditMode && isImeVisible && !showHeaderToolsWhileTyping && !showFindBar && !showPomodoroBar

            AnimatedVisibility(visible = !isFocusMode && collapseMetadataForTyping) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.Start
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 32.dp)
                            .clip(CircleShape)
                            .background(pillFill.copy(alpha = if (effectiveDark) 0.72f else 0.85f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.35f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) { showHeaderToolsWhileTyping = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("editor_expand_typing_tools_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isArabic) "إظهار الأدوات والوسوم" else "Show Tools & Tags",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !isFocusMode && !collapseMetadataForTyping) {
                val wordCount = remember(encodedPageEntries) {
                    NotePagesCodec.countWords(encodedPageEntries)
                }
                val detectedTags = remember(title, pagesSnapshot, pageTitlesSnapshot, checklistItems.toList()) {
                    val set = LinkedHashSet<String>()
                    set.addAll(NoteTagExtractor.extractTagsFromText(title))
                    pageTitlesSnapshot.forEach { set.addAll(NoteTagExtractor.extractTagsFromText(it)) }
                    pagesSnapshot.forEach { set.addAll(NoteTagExtractor.extractTagsFromText(it)) }
                    checklistItems.forEach { set.addAll(NoteTagExtractor.extractTagsFromText(it.text)) }
                    set.toList()
                }
                val outgoingLinkTitles = remember(title, pagesSnapshot, checklistItems.toList()) {
                    val set = LinkedHashSet<String>()
                    set.addAll(NoteBacklinkCodec.extractOutgoingLinks(title))
                    pagesSnapshot.forEach { set.addAll(NoteBacklinkCodec.extractOutgoingLinks(it)) }
                    checklistItems.forEach { set.addAll(NoteBacklinkCodec.extractOutgoingLinks(it.text)) }
                    set.toList()
                }
                val resolvedOutgoing = remember(outgoingLinkTitles, note.id, allNotes) {
                    NoteBacklinkCodec.resolveLinkedNotes(outgoingLinkTitles, note.id, allNotes)
                }
                val incomingBacklinks = remember(note.id, title, allNotes) {
                    NoteBacklinkCodec.findIncomingBacklinks(note.id, title, allNotes)
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    EditorQuickMetaStrip(
                        category = category,
                        selectedTint = selectedTint,
                        wordCount = wordCount,
                        audioDurationSec = audioDurationSec,
                        isFindOpen = showFindBar,
                        isDark = effectiveDark,
                        isArabic = isArabic,
                        accentColor = accentColor,
                        textColor = textColor,
                        metaColor = metaColor,
                        pillFill = pillFill,
                        onOpenStyleSheet = {
                            styleSheetInitialTab = if (activeBgPreset != null) 1 else 0
                            showStyleSheet = true
                        },
                        onToggleFind = { showFindBar = !showFindBar },
                        onOpenOutline = { showOutlineSheet = true },
                        onAddImage = if (isEditMode) ::launchAddImagePicker else null,
                        imageCount = attachedImagesCount,
                        onOpenSketch = if (isEditMode) { { showSketchDialog = true } } else null,
                        onOpenTemplates = if (isEditMode) { { showTemplatesDialog = true } } else null,
                        isPomodoroOpen = showPomodoroBar,
                        onTogglePomodoro = { showPomodoroBar = !showPomodoroBar },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    EditorTagsAndBacklinksStrip(
                        detectedTags = detectedTags,
                        resolvedOutgoing = resolvedOutgoing,
                        incomingBacklinks = incomingBacklinks,
                        effectiveDark = effectiveDark,
                        accentColor = accentColor,
                        metaColor = metaColor,
                        pillFill = pillFill,
                        onFilterByTag = onFilterByTag,
                        onOpenLinkedNote = onOpenLinkedNote
                    )
                }
            }

            AnimatedVisibility(visible = showPomodoroBar) {
                PomodoroFocusBar(
                    isDark = effectiveDark,
                    accentColor = accentColor,
                    textColor = textColor,
                    metaColor = metaColor,
                    onClose = { showPomodoroBar = false },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            AnimatedVisibility(visible = showFindBar) {
                EditorFindReplaceBar(
                    query = findQuery,
                    replaceText = replaceText,
                    matchCount = findMatches.size,
                    activeMatchIndex = clampedMatchIdx,
                    isEditMode = isEditMode,
                    isDark = effectiveDark,
                    isArabic = isArabic,
                    accentColor = accentColor,
                    textColor = textColor,
                    metaColor = metaColor,
                    onQueryChange = { q ->
                        findQuery = q
                        activeFindMatchIdx = 0
                        val nextMatches = findEditorMatches(pagesSnapshot, q)
                        if (nextMatches.isNotEmpty()) {
                            val targetPage = nextMatches.first().pageIndex
                            if (pagerState.currentPage != targetPage) {
                                coroutineScope.launch { pagerState.animateScrollToPage(targetPage) }
                            }
                        }
                    },
                    onReplaceTextChange = { replaceText = it },
                    onFindPrev = {
                        if (findMatches.isNotEmpty()) {
                            val prevIdx = if (clampedMatchIdx <= 0) findMatches.lastIndex else clampedMatchIdx - 1
                            activeFindMatchIdx = prevIdx
                            val targetPage = findMatches[prevIdx].pageIndex
                            coroutineScope.launch { pagerState.animateScrollToPage(targetPage) }
                        }
                    },
                    onFindNext = {
                        if (findMatches.isNotEmpty()) {
                            val nextIdx = (clampedMatchIdx + 1) % findMatches.size
                            activeFindMatchIdx = nextIdx
                            val targetPage = findMatches[nextIdx].pageIndex
                            coroutineScope.launch { pagerState.animateScrollToPage(targetPage) }
                        }
                    },
                    onReplaceOne = {
                        val hit = findMatches.getOrNull(clampedMatchIdx)
                        if (hit != null && isEditMode) {
                            undoRedoController.recordChange(
                                EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), pagerState.currentPage)
                            )
                            val updatedList = replaceSingleMatch(pages.toList(), hit, replaceText)
                            updatedList.getOrNull(hit.pageIndex)?.let { newText ->
                                updatePageTextBounded(hit.pageIndex, newText)
                                clearPageSegments(hit.pageIndex)
                            }
                        }
                    },
                    onReplaceAll = {
                        if (findQuery.isNotEmpty() && isEditMode) {
                            undoRedoController.recordChange(
                                EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), pagerState.currentPage)
                            )
                            val (updatedList, count) = replaceAllMatches(pages.toList(), findQuery, replaceText)
                            updatedList.forEachIndexed { idx, newText ->
                                if (pages.getOrNull(idx) != newText) {
                                    updatePageTextBounded(idx, newText)
                                    clearPageSegments(idx)
                                }
                            }
                            if (count > 0) {
                                justCopiedPage = true
                                copyFeedbackMessage = if (isArabic) {
                                    "تم استبدال $count موضع ✓"
                                } else {
                                    "Replaced $count occurrences ✓"
                                }
                            }
                        }
                    },
                    onClose = { showFindBar = false }
                )
            }

            EditorPagesPagerViewport(
                pagerState = pagerState,
                pages = pagesSnapshot,
                pageTitles = pageTitlesSnapshot,
                checklistItems = checklistItems,
                noteId = note.id,
                noteSyncId = note.syncId,
                title = title,
                audioDurationSec = audioDurationSec,
                audioFilePath = audioFilePath,
                audioByteSize = audioByteSize,
                playbackController = playbackController,
                isEditMode = isEditMode,
                isFocusMode = isFocusMode,
                effectiveDark = effectiveDark,
                isArabic = isArabic,
                selectedTint = selectedTint,
                accentColor = accentColor,
                textColor = textColor,
                bodyColor = bodyColor,
                metaColor = metaColor,
                readZoomScale = readZoomScale,
                readPanOffset = readPanOffset,
                writingFontSizeSp = writingFontSizeSp,
                editorTextAlign = editorTextAlign,
                textPayloadBytes = textPayloadBytes,
                activeSegmentByPage = activeSegmentByPage,
                pendingStylesByPage = pendingStylesByPage,
                pageSegmentSelections = ::pageSegmentSelections,
                pageSegmentCompositions = ::pageSegmentCompositions,
                onReadViewportSizeChanged = { readViewportSize = it },
                onReadZoomPanChanged = { zoom, pan ->
                    readZoomScale = zoom
                    readPanOffset = pan
                },
                onWritingFontSizeChanged = { writingFontSizeSp = it },
                onResetWritingFontSize = {
                    writingFontSizeSp = 16f
                    onFontSizeChanged(16f)
                },
                onDeleteAudio = {
                    audioDurationSec = 0
                    audioFilePath = ""
                    audioByteSize = 0L
                },
                onTriggerLimitWarning = ::triggerLimitWarning,
                onPageTitleChange = ::updatePageTitleBounded,
                onSegmentTextChanged = { pageIndex, updatedPageText, segIdx, newSegSel, newSegComp, nextPending ->
                    val truncated = updatePageTextBounded(pageIndex, updatedPageText)
                    val latestSegments = RichTextCodec.splitPageIntoEditorSegments(pages[pageIndex])
                    val activeSeg = latestSegments.getOrNull(segIdx) as? EditorPageSegment.TextSegment
                    val maxSegLen = activeSeg?.text?.length ?: 0
                    activeSegmentByPage[pageIndex] = segIdx
                    segmentSelections["$pageIndex:$segIdx"] = if (truncated) {
                        TextRange(maxSegLen)
                    } else {
                        TextRange(
                            newSegSel.start.coerceIn(0, maxSegLen),
                            newSegSel.end.coerceIn(0, maxSegLen)
                        )
                    }
                    segmentCompositions["$pageIndex:$segIdx"] = if (truncated) {
                        null
                    } else {
                        newSegComp?.takeIf { !it.collapsed && it.min >= 0 && it.max <= maxSegLen }
                    }
                    pendingStylesByPage[pageIndex] = nextPending
                },
                onSegmentFocused = { pageIndex, segIdx ->
                    if (activeSegmentByPage[pageIndex] != segIdx) {
                        activeSegmentByPage[pageIndex] = segIdx
                        pendingStylesByPage.remove(pageIndex)
                    }
                },
                onEditTable = { tbl ->
                    editingTableTarget = tbl
                    showTableDialog = true
                },
                onDeleteTable = { pageIndex, tbl ->
                    val updated = RichTextCodec.deleteTableAtRange(
                        pages[pageIndex],
                        tbl.startOffset,
                        tbl.endOffset
                    )
                    updatePageTextBounded(pageIndex, updated)
                    clearPageSegments(pageIndex)
                    activeSegmentByPage[pageIndex] = 0
                    pendingStylesByPage.remove(pageIndex)
                },
                onDeleteImage = { pageIndex, imgSeg ->
                    undoRedoController.recordChange(
                        EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), pageIndex)
                    )
                    val updated = RichTextCodec.deleteImageAtRange(
                        pages[pageIndex],
                        imgSeg.startOffset,
                        imgSeg.endOffset
                    )
                    pages[pageIndex] = updated
                    clearPageSegments(pageIndex)
                    activeSegmentByPage[pageIndex] = 0
                    pendingStylesByPage.remove(pageIndex)
                },
                onToggleChecklistLine = { pageIndex, lineOffset ->
                    val currentText = pages[pageIndex]
                    val toggled = RichTextCodec.toggleChecklistLineAtOffset(currentText, lineOffset)
                    if (toggled != currentText) {
                        updatePageTextBounded(pageIndex, toggled)
                        triggerImmediateSaveIfViewMode()
                    }
                },
                onExtractImageOcr = { imgPath -> extractOcrFromLocalImagePath(imgPath) },
                modifier = Modifier.weight(1f)
            )

            AnimatedVisibility(
                visible = isEditMode,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                val activePageIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                val activePageText = pages.getOrElse(activePageIdx) { "" }
                val activePageSegments = remember(activePageText) {
                    RichTextCodec.splitPageIntoEditorSegments(activePageText)
                }
                val preferredSeg = activeSegmentByPage[activePageIdx] ?: 0
                val (resolvedSegIdx, resolvedSeg) = resolveActiveTextSegment(activePageSegments, preferredSeg)
                val activeSegSel = (segmentSelections["$activePageIdx:$resolvedSegIdx"] ?: TextRange(resolvedSeg.text.length)).let {
                    TextRange(it.start.coerceIn(0, resolvedSeg.text.length), it.end.coerceIn(0, resolvedSeg.text.length))
                }
                val pendingStyles = pendingStylesByPage[activePageIdx] ?: emptySet()
                val activeStyles = remember(resolvedSeg.text, activeSegSel, pendingStyles) {
                    RichTextCodec.inspectActiveStyles(resolvedSeg.text, activeSegSel) + pendingStyles
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isImeVisible) {
                                if (effectiveDark) Color(0xFF070D19).copy(alpha = 0.96f)
                                else Color(0xFFF8FAFC).copy(alpha = 0.96f)
                            } else {
                                Color.Transparent
                            }
                        )
                ) {
                    if (isImeVisible) {
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = accentColor.copy(alpha = if (effectiveDark) 0.22f else 0.14f)
                        )
                    }
                    val activeBacklinkQuery = NoteBacklinkCodec.extractActiveBacklinkQuery(resolvedSeg.text, activeSegSel.max)
                    val matchingBacklinkNotes = remember(activeBacklinkQuery?.query, allNotes, note.id) {
                        if (activeBacklinkQuery == null) emptyList()
                        else NoteBacklinkCodec.filterCandidateNotes(activeBacklinkQuery.query, note.id, allNotes)
                    }
                    if (activeBacklinkQuery != null && matchingBacklinkNotes.isNotEmpty()) {
                        EditorBacklinkAutocompleteBar(
                            matchingBacklinkNotes = matchingBacklinkNotes,
                            effectiveDark = effectiveDark,
                            textColor = textColor,
                            onSelectCandidate = { candidate ->
                                val bStart = activeBacklinkQuery.bracketStartInSegment.coerceIn(0, resolvedSeg.text.length)
                                val bEnd = activeBacklinkQuery.cursorInSegment.coerceIn(bStart, resolvedSeg.text.length)
                                val replacement = "[[${candidate.title.trim()}]] "
                                val newSegText = resolvedSeg.text.substring(0, bStart) + replacement + resolvedSeg.text.substring(bEnd)
                                val segments = RichTextCodec.splitPageIntoEditorSegments(pages[activePageIdx])
                                val hasTableBefore = resolvedSegIdx > 0 && segments.getOrNull(resolvedSegIdx - 1) !is EditorPageSegment.TextSegment
                                val hasTableAfter = resolvedSegIdx < segments.lastIndex && segments.getOrNull(resolvedSegIdx + 1) !is EditorPageSegment.TextSegment
                                val updatedPage = RichTextCodec.replaceSegmentInPage(
                                    rawText = pages[activePageIdx],
                                    segStart = resolvedSeg.startOffset,
                                    segEnd = resolvedSeg.endOffset,
                                    newSegmentText = newSegText,
                                    hasTableBefore = hasTableBefore,
                                    hasTableAfter = hasTableAfter
                                )
                                updatePageTextBounded(activePageIdx, updatedPage)
                                val newCursor = (bStart + replacement.length).coerceIn(0, newSegText.length)
                                activeSegmentByPage[activePageIdx] = resolvedSegIdx
                                segmentSelections["$activePageIdx:$resolvedSegIdx"] = TextRange(newCursor)
                                segmentCompositions["$activePageIdx:$resolvedSegIdx"] = null
                            }
                        )
                    }

                    val activeSlashQuery = extractActiveSlashQuery(resolvedSeg.text, activeSegSel.max)
                    val matchingSlashCmds = remember(activeSlashQuery?.query, isArabic) {
                        if (activeSlashQuery == null) emptyList()
                        else filterSlashCommands(activeSlashQuery.query, isArabic)
                    }
                    if (activeSlashQuery != null && matchingSlashCmds.isNotEmpty()) {
                        SlashCommandPalette(
                            commands = matchingSlashCmds,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            accentColor = accentColor,
                            textColor = textColor,
                            onSelectCommand = { cmd ->
                                val stripped = removeSlashQueryFromSegment(
                                    pageText = pages[activePageIdx],
                                    preferredSegmentIndex = resolvedSegIdx,
                                    segmentSelections = pageSegmentSelections(activePageIdx),
                                    slashQuery = activeSlashQuery
                                )
                                updatePageTextBounded(activePageIdx, stripped.updatedPageText)
                                val latestSegs = RichTextCodec.splitPageIntoEditorSegments(pages[activePageIdx])
                                val (_, updatedSeg) = resolveActiveTextSegment(latestSegs, stripped.targetSegmentIndex)
                                activeSegmentByPage[activePageIdx] = stripped.targetSegmentIndex
                                segmentSelections["$activePageIdx:${stripped.targetSegmentIndex}"] = TextRange(
                                    stripped.updatedSelection.start.coerceIn(0, updatedSeg.text.length),
                                    stripped.updatedSelection.end.coerceIn(0, updatedSeg.text.length)
                                )
                                segmentCompositions["$activePageIdx:${stripped.targetSegmentIndex}"] = null
                                when (cmd.id) {
                                    SlashCommandId.H1 -> applyFormatActionToPage(activePageIdx, RichFormatAction.H1)
                                    SlashCommandId.H2 -> applyFormatActionToPage(activePageIdx, RichFormatAction.H2)
                                    SlashCommandId.H3 -> applyFormatActionToPage(activePageIdx, RichFormatAction.H3)
                                    SlashCommandId.CHECKBOX -> applyFormatActionToPage(activePageIdx, RichFormatAction.CHECKBOX)
                                    SlashCommandId.TOGGLE_BLOCK -> applyFormatActionToPage(activePageIdx, RichFormatAction.TOGGLE_BLOCK)
                                    SlashCommandId.BULLET_LIST -> applyFormatActionToPage(activePageIdx, RichFormatAction.BULLET_LIST)
                                    SlashCommandId.NUMBERED_LIST -> applyFormatActionToPage(activePageIdx, RichFormatAction.NUMBERED_LIST)
                                    SlashCommandId.QUOTE -> applyFormatActionToPage(activePageIdx, RichFormatAction.QUOTE)
                                    SlashCommandId.CALLOUT -> applyFormatActionToPage(activePageIdx, RichFormatAction.CALLOUT)
                                    SlashCommandId.CODE_BLOCK -> applyFormatActionToPage(activePageIdx, RichFormatAction.CODE_BLOCK)
                                    SlashCommandId.DIVIDER -> applyFormatActionToPage(activePageIdx, RichFormatAction.DIVIDER)
                                    SlashCommandId.TABLE -> {
                                        editingTableTarget = null
                                        showTableDialog = true
                                    }
                                    SlashCommandId.DATE_STAMP -> applyInsertFeatureToPage(activePageIdx, InsertFeatureType.DATE_STAMP)
                                    SlashCommandId.TIME_STAMP -> applyInsertFeatureToPage(activePageIdx, InsertFeatureType.TIME_STAMP)
                                    SlashCommandId.STATUS_BADGE -> showStatusBadgeDialog = true
                                    SlashCommandId.VOICE_MEMO -> showVoiceRecorderDialog = true
                                    SlashCommandId.ADD_IMAGE -> launchAddImagePicker()
                                    SlashCommandId.SKETCH -> showSketchDialog = true
                                    SlashCommandId.TEMPLATE -> showTemplatesDialog = true
                                    SlashCommandId.POMODORO -> showPomodoroBar = true
                                    SlashCommandId.IMAGE_OCR -> showImageScanDialog = true
                                }
                            }
                        )
                    }

                    UnifiedWritingBottomBar(
                        activeStyles = activeStyles,
                        currentAlignment = editorTextAlign,
                        hasCustomStyle = hasCustomVisualStyle,
                        isDark = effectiveDark,
                        isArabic = isArabic,
                        accentColor = accentColor,
                        textColor = textColor,
                        metaColor = metaColor,
                        pillFill = pillFill,
                        onFormatAction = { action -> applyFormatActionToPage(activePageIdx, action) },
                        onOpenAddMenu = { showInsertSheet = true },
                        onCycleAlignment = {
                            val nextAlign = when (editorTextAlign) {
                                TextAlign.Start -> TextAlign.Center
                                TextAlign.Center -> TextAlign.End
                                else -> TextAlign.Start
                            }
                            editorTextAlign = nextAlign
                            onTextAlignChanged(nextAlign)
                        },
                        onOpenStyleSheet = {
                            styleSheetInitialTab = if (activeBgPreset != null) 1 else 0
                            showStyleSheet = true
                        }
                    )
                }
            }
        }

        if (showPagePickerDialog) {
            EditorPagePickerDialog(
                pages = pagesSnapshot,
                pageTitles = pageTitlesSnapshot,
                currentPage = pagerState.currentPage,
                maxAllowedPages = maxAllowedPages,
                totalNoteSizeWithMediaBytes = totalNoteSizeWithMediaBytes,
                isLocalOnlyOver900Kb = isLocalOnlyOver900Kb,
                isEditMode = isEditMode,
                isPremium = isPremium,
                isArabic = isArabic,
                effectiveDark = effectiveDark,
                selectedTint = selectedTint,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                pillFill = pillFill,
                onDismiss = { showPagePickerDialog = false },
                onRequestPremiumUpgrade = onRequestPremiumUpgrade,
                onAddPageAndNavigate = { addPageAndNavigate() },
                onSelectPage = { idx ->
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                },
                onRemovePageAt = { idx -> removePageAt(idx) }
            )
        }

        if (showInsertSheet) {
            val activeIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

            InsertFeaturesBottomSheet(
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onDismiss = { showInsertSheet = false },
                onQuickImageScan = {
                    showInsertSheet = false
                    showImageScanDialog = true
                },
                onSelectFeature = { feature ->
                    showInsertSheet = false
                    when (feature) {
                        InsertFeatureType.IMAGE -> launchAddImagePicker()
                        InsertFeatureType.TABLE -> {
                            editingTableTarget = null
                            showTableDialog = true
                        }
                        InsertFeatureType.STAR_RATING -> showStarRatingDialog = true
                        InsertFeatureType.PROGRESS_BAR -> showProgressBarDialog = true
                        InsertFeatureType.STATUS_BADGE -> showStatusBadgeDialog = true
                        InsertFeatureType.VOICE_MEMO -> showVoiceRecorderDialog = true
                        InsertFeatureType.NEW_PAGE -> addPageAndNavigate()
                        InsertFeatureType.CHECKLIST_CARD -> {
                            if (textPayloadBytes + 32L <= NotePagesCodec.MAX_NOTE_BYTES) {
                                checklistItems.add(ChecklistItem(text = "", isDone = false))
                                if (pagerState.currentPage != 0) {
                                    coroutineScope.launch { pagerState.animateScrollToPage(0) }
                                }
                            } else {
                                triggerLimitWarning(isCountLimit = false)
                            }
                        }
                        InsertFeatureType.TODO_CHECKBOX -> applyFormatActionToPage(activeIdx, RichFormatAction.CHECKBOX)
                        InsertFeatureType.BULLET_LIST -> applyFormatActionToPage(activeIdx, RichFormatAction.BULLET_LIST)
                        InsertFeatureType.NUMBERED_LIST -> applyFormatActionToPage(activeIdx, RichFormatAction.NUMBERED_LIST)
                        InsertFeatureType.QUOTE -> applyFormatActionToPage(activeIdx, RichFormatAction.QUOTE)
                        InsertFeatureType.CALLOUT -> applyFormatActionToPage(activeIdx, RichFormatAction.CALLOUT)
                        InsertFeatureType.CODE_BLOCK -> applyFormatActionToPage(activeIdx, RichFormatAction.CODE_BLOCK)
                        InsertFeatureType.INLINE_CODE -> applyFormatActionToPage(activeIdx, RichFormatAction.CODE)
                        InsertFeatureType.DIVIDER -> applyFormatActionToPage(activeIdx, RichFormatAction.DIVIDER)
                        else -> applyInsertFeatureToPage(activeIdx, feature)
                    }
                }
            )
        }

        if (showImageScanDialog) {
            EditorImageScanChooserDialog(
                effectiveDark = effectiveDark,
                isArabic = isArabic,
                selectedTint = selectedTint,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                pillFill = pillFill,
                onDismiss = { showImageScanDialog = false },
                onAddImage = { launchAddImagePicker() },
                onScanDocument = {
                    MlKitDocumentScannerHelper.launch(
                        context = context,
                        launcher = mlKitScanLauncher,
                        onFallbackToCameraX = {
                            AppLockSuppression.markExternalSystemFlow()
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                },
                onPickGalleryOcr = {
                    AppLockSuppression.markExternalSystemFlow()
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onOpenScannerHub = onOpenScanner
            )
        }

        if (isExtractingOcr || isAttachingImage) {
            EditorProcessingOverlay(
                isAttachingImage = isAttachingImage,
                isArabic = isArabic,
                effectiveDark = effectiveDark,
                selectedTint = selectedTint,
                accentColor = accentColor,
                textColor = textColor
            )
        }

        if (showLocalSize900KbWarningDialog) {
            EditorSize900KbWarningDialog(
                totalNoteSizeWithMediaBytes = totalNoteSizeWithMediaBytes,
                isArabic = isArabic,
                effectiveDark = effectiveDark,
                selectedTint = selectedTint,
                textColor = textColor,
                metaColor = metaColor,
                onDismiss = { showLocalSize900KbWarningDialog = false }
            )
        }

        if (showTableDialog) {
            val activeIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            val curBody = pages.getOrElse(activeIdx) { "" }
            val editTarget = editingTableTarget
            TableEditorDialog(
                initialTable = editTarget,
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onDismiss = {
                    showTableDialog = false
                    editingTableTarget = null
                },
                onConfirmTable = { rows ->
                    val md = RichTextCodec.serializeTable(rows)
                    if (editTarget != null && editTarget.startOffset >= 0) {
                        val updated = RichTextCodec.replaceTableAtRange(
                            text = curBody,
                            startOffset = editTarget.startOffset,
                            endOffset = editTarget.endOffset,
                            tableMarkdown = md
                        ).text
                        updatePageTextBounded(activeIdx, updated)
                        clearPageSegments(activeIdx)
                    } else {
                        val updated = insertTableInSegmentedPage(
                            pageText = curBody,
                            preferredSegmentIndex = activeSegmentByPage[activeIdx] ?: 0,
                            segmentSelections = pageSegmentSelections(activeIdx),
                            tableMarkdown = md
                        )
                        updatePageTextBounded(activeIdx, updated)
                        clearPageSegments(activeIdx)
                        val latestSegments = RichTextCodec.splitPageIntoEditorSegments(pages[activeIdx])
                        val tailIdx = latestSegments.indexOfLast { it is EditorPageSegment.TextSegment }.coerceAtLeast(0)
                        activeSegmentByPage[activeIdx] = tailIdx
                        segmentSelections["$activeIdx:$tailIdx"] = TextRange(0)
                    }
                    pendingStylesByPage.remove(activeIdx)
                    showTableDialog = false
                    editingTableTarget = null
                },
                onDeleteTable = if (editTarget != null && editTarget.startOffset >= 0) {
                    {
                        val updated = RichTextCodec.deleteTableAtRange(
                            curBody,
                            editTarget.startOffset,
                            editTarget.endOffset
                        )
                        updatePageTextBounded(activeIdx, updated)
                        clearPageSegments(activeIdx)
                        activeSegmentByPage[activeIdx] = 0
                        pendingStylesByPage.remove(activeIdx)
                        showTableDialog = false
                        editingTableTarget = null
                    }
                } else null
            )
        }

        if (showStarRatingDialog) {
            val activeIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            StarRatingPickerDialog(
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onDismiss = { showStarRatingDialog = false },
                onConfirmStars = { stars ->
                    applySnippetToPage(
                        pageIndex = activeIdx,
                        snippet = RichTextCodec.buildStarRatingSnippet(stars),
                        ensureNewLinePrefix = false
                    )
                    showStarRatingDialog = false
                }
            )
        }

        if (showProgressBarDialog) {
            val activeIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            ProgressBarPickerDialog(
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onDismiss = { showProgressBarDialog = false },
                onConfirmProgress = { percent, label ->
                    applySnippetToPage(
                        pageIndex = activeIdx,
                        snippet = RichTextCodec.buildProgressBarSnippet(percent, isArabic, label),
                        ensureNewLinePrefix = true
                    )
                    showProgressBarDialog = false
                }
            )
        }

        if (showStatusBadgeDialog) {
            val activeIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            StatusBadgePickerDialog(
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onDismiss = { showStatusBadgeDialog = false },
                onConfirmBadge = { emoji, label ->
                    applySnippetToPage(
                        pageIndex = activeIdx,
                        snippet = RichTextCodec.buildStatusBadgeSnippet(emoji, label),
                        ensureNewLinePrefix = false
                    )
                    showStatusBadgeDialog = false
                }
            )
        }

        if (showStyleSheet) {
            DocumentStyleBottomSheet(
                isDark = isDark,
                isArabic = isArabic,
                isPremium = isPremium,
                selectedTint = selectedTint,
                customColorArgb = customColorArgb,
                backgroundId = backgroundId,
                category = category,
                initialTab = styleSheetInitialTab,
                onSelectTint = { newTint ->
                    selectedTint = newTint
                    triggerImmediateSaveIfViewMode()
                },
                onSelectCustomColor = { argb ->
                    customColorArgb = argb
                    if (argb != 0L) {
                        backgroundId = NoteBackgroundCatalog.NONE_ID
                    }
                    triggerImmediateSaveIfViewMode()
                },
                onSelectBackground = { bgId ->
                    backgroundId = bgId
                    if (bgId != NoteBackgroundCatalog.NONE_ID) {
                        customColorArgb = 0L
                    }
                    triggerImmediateSaveIfViewMode()
                },
                onSelectCategory = { newCat ->
                    category = newCat
                    triggerImmediateSaveIfViewMode()
                },
                onResetStyle = {
                    selectedTint = GlassTint.FROST
                    customColorArgb = 0L
                    backgroundId = NoteBackgroundCatalog.NONE_ID
                    triggerImmediateSaveIfViewMode()
                },
                onRequestPremiumUpgrade = {
                    showStyleSheet = false
                    onRequestPremiumUpgrade()
                },
                onDismiss = { showStyleSheet = false }
            )
        }

        if (showVoiceRecorderDialog) {
            VoiceRecorderDialog(
                isDark = effectiveDark,
                isArabic = isArabic,
                onDismiss = { showVoiceRecorderDialog = false },
                onSaveVoiceNote = { duration, filePath, byteSize ->
                    audioDurationSec = duration
                    audioFilePath = filePath
                    audioByteSize = byteSize
                    showVoiceRecorderDialog = false
                    if (pagerState.currentPage != 0) {
                        coroutineScope.launch { pagerState.animateScrollToPage(0) }
                    }
                }
            )
        }

        if (showReminderDialog) {
            NoteReminderDialog(
                currentReminderAt = reminderAt,
                isDark = effectiveDark,
                isArabic = isArabic,
                onConfirmReminder = { pickedMillis ->
                    reminderAt = pickedMillis
                    showReminderDialog = false
                    triggerImmediateReminderSave(pickedMillis)
                },
                onClearReminder = {
                    reminderAt = 0L
                    showReminderDialog = false
                    triggerImmediateReminderSave(0L)
                },
                onPermissionDenied = onReminderPermissionDenied,
                onDismiss = { showReminderDialog = false }
            )
        }

        if (showOutlineSheet) {
            EditorOutlineBottomSheet(
                pages = pagesSnapshot,
                pageTitles = pageTitlesSnapshot,
                currentPage = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onJumpToPage = { idx ->
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                },
                onDismiss = { showOutlineSheet = false }
            )
        }

        if (showSketchDialog) {
            val activeIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            SketchCanvasDialog(
                isDark = effectiveDark,
                accentColor = accentColor,
                onDismiss = { showSketchDialog = false },
                onSaveSketch = { filePath, _ ->
                    showSketchDialog = false
                    undoRedoController.recordChange(
                        EditorPageSnapshot(title, pages.toList(), pageTitles.toList(), activeIdx)
                    )
                    val updatedPage = insertImageInSegmentedPage(
                        pageText = pages[activeIdx],
                        preferredSegmentIndex = activeSegmentByPage[activeIdx] ?: 0,
                        segmentSelections = pageSegmentSelections(activeIdx),
                        imagePath = filePath,
                        alt = "Sketch"
                    )
                    pages[activeIdx] = updatedPage
                    clearPageSegments(activeIdx)
                    val latestSegments = RichTextCodec.splitPageIntoEditorSegments(updatedPage)
                    val tailIdx = latestSegments.indexOfLast { it is EditorPageSegment.TextSegment }.coerceAtLeast(0)
                    activeSegmentByPage[activeIdx] = tailIdx
                    segmentSelections["$activeIdx:$tailIdx"] = TextRange(0)
                    pendingStylesByPage.remove(activeIdx)

                    val updatedEncodedPages = pages.indices.map { idx ->
                        NotePagesCodec.encodePageEntry(pageTitles.getOrElse(idx) { "" }, pages[idx])
                    }
                    val newTotalBytes = NoteImageStorageManager.calculateTotalNoteBytes(
                        title = title,
                        encodedPages = updatedEncodedPages,
                        checklist = checklistItems.toList()
                    )
                    if (NoteImageStorageManager.isOverLocalThreshold(newTotalBytes)) {
                        warned900KbForCurrentNote = true
                        previousIsOver900Kb = true
                        showLocalSize900KbWarningDialog = true
                    }
                    justCopiedPage = true
                    copyFeedbackMessage = translateText(
                        currentLang,
                        ar = "تم إدراج الرسم في الصفحة ✓",
                        fr = "Croquis inséré ✓",
                        en = "Sketch inserted ✓",
                        tzm = "Asuneɣ yerna ✓"
                    )
                }
            )
        }

        if (showTemplatesDialog) {
            NoteTemplatesDialog(
                isDark = effectiveDark,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onSelectTemplate = { tpl -> applyTemplateToDraft(tpl) },
                onDismiss = { showTemplatesDialog = false }
            )
        }

        if (showExportSheet) {
            NoteExportSheet(
                title = title,
                pages = encodedPageEntries,
                checklist = checklistItems.toList(),
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = accentColor,
                textColor = textColor,
                metaColor = metaColor,
                onSharePlainText = {
                    shareNoteText(context, title, encodedPageEntries, checklistItems, isArabic)
                },
                onDismiss = { showExportSheet = false }
            )
        }

        ocrPreviewText?.let { recognizedText ->
            EditorOcrPreviewDialog(
                recognizedText = recognizedText,
                effectiveDark = effectiveDark,
                selectedTint = selectedTint,
                accentColor = accentColor,
                textColor = textColor,
                bodyColor = bodyColor,
                onDismiss = { ocrPreviewText = null },
                onCopy = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("OCR Text", recognizedText))
                    ocrPreviewText = null
                    justCopiedPage = true
                    copyFeedbackMessage = translateText(
                        currentLang,
                        ar = "تم نسخ النص المستخرج ✓",
                        fr = "Texte copié ✓",
                        en = "Extracted text copied ✓",
                        tzm = "Aḍris yenɣel ✓"
                    )
                },
                onInsert = {
                    val targetIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                    ocrPreviewText = null
                    isEditMode = true
                    applySnippetToPage(targetIdx, recognizedText, ensureNewLinePrefix = true)
                }
            )
        }
    }
}
