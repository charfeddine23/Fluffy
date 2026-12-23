package com.charfeddine.fluffy.scanner.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.theme.LocalAppearanceConfig
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.charfeddine.fluffy.scanner.data.local.PdfReadingProgressStore
import com.charfeddine.fluffy.scanner.data.model.DevicePdfEntry
import com.charfeddine.fluffy.scanner.data.model.PdfReaderThemeMode
import com.charfeddine.fluffy.scanner.data.model.PdfScrollMode
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.charfeddine.fluffy.scanner.ui.components.PdfInkStroke
import com.charfeddine.fluffy.scanner.ui.components.PdfMarkupOverlayCanvas
import com.charfeddine.fluffy.scanner.ui.components.PdfMarkupTool
import com.charfeddine.fluffy.scanner.ui.components.PdfMarkupToolbar
import com.charfeddine.fluffy.scanner.ui.components.PdfTextSearchBar
import com.charfeddine.fluffy.scanner.ui.components.PdfThumbnailScrubberBar
import com.charfeddine.fluffy.scanner.ui.components.clearStrokesForPage
import com.charfeddine.fluffy.scanner.ui.components.findMatchesInCachedPdfText
import com.charfeddine.fluffy.scanner.ui.components.undoLastStrokeForPage
import com.charfeddine.fluffy.scanner.ui.theme.ScannerGlassPalette
import com.charfeddine.fluffy.scanner.ui.theme.iosLiquidGlass
import com.charfeddine.fluffy.scanner.utils.DevicePdfDiscovery
import com.charfeddine.fluffy.scanner.utils.OfflineOcrAndBarcodeEngine
import com.example.data.model.PremiumPolicy
import com.example.ui.components.PomodoroFocusBar
import com.example.ui.glass.LocalColoredContainerBorders
import com.example.ui.theme.LocalAppThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    pdfEntry: DevicePdfEntry,
    scannerViewModel: ScannerViewModel,
    progressStore: PdfReadingProgressStore,
    isArabic: Boolean,
    isPremium: Boolean = false,
    remainingFreeAiQuota: Int = PremiumPolicy.FREE_DAILY_AI_LIMIT,
    onConsumeAiQuota: () -> Boolean = { true },
    onRequestPremiumUpgrade: () -> Unit = {},
    onBackToLibrary: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val pdfUri = remember(pdfEntry.uriString) { Uri.parse(pdfEntry.uriString) }

    val progressMap by progressStore.progressMap.collectAsState()
    val savedProgress = progressMap[pdfEntry.key]
    val initialSavedPage = remember(pdfEntry.key) {
        (progressStore.getProgress(pdfEntry.key)?.lastPageIndex ?: 0).coerceAtLeast(0)
    }

    var pageCount by remember(pdfEntry.key) {
        mutableIntStateOf(maxOf(pdfEntry.pageCount, savedProgress?.totalPages ?: 0))
    }
    var currentPage by remember(pdfEntry.key) { mutableIntStateOf(initialSavedPage) }
    var isLoadingDoc by remember(pdfEntry.key) { mutableStateOf(pageCount <= 0) }
    var loadError by remember(pdfEntry.key) { mutableStateOf(false) }

    var isFocusMode by remember(pdfEntry.key) { mutableStateOf(false) }
    var showPomodoroBar by remember(pdfEntry.key) { mutableStateOf(false) }
    var fadeToLiquidGlass by remember(pdfEntry.key) { mutableStateOf(true) }
    var autoFadeChromeOnScroll by remember(pdfEntry.key) { mutableStateOf(false) }
    var keepScreenOn by remember(pdfEntry.key) { mutableStateOf(true) }
    var showViewSettingsSheet by remember { mutableStateOf(false) }
    var showPagesSheet by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var showJumpPageDialog by remember { mutableStateOf(false) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var showAiFromOcr by remember { mutableStateOf(false) }
    var extractedOcrText by remember { mutableStateOf("") }
    var isWorkingAction by remember { mutableStateOf(false) }

    var showSearchBar by remember(pdfEntry.key) { mutableStateOf(false) }
    var pdfSearchQuery by remember(pdfEntry.key) { mutableStateOf("") }
    var isIndexingSearch by remember(pdfEntry.key) { mutableStateOf(false) }
    var indexedPagesCount by remember(pdfEntry.key) { mutableIntStateOf(0) }
    val cachedOcrPageTexts = remember(pdfEntry.key) { mutableStateMapOf<Int, String>() }
    var activeSearchHitIdx by remember(pdfEntry.key) { mutableIntStateOf(0) }

    var isMarkupMode by remember(pdfEntry.key) { mutableStateOf(false) }
    var markupTool by remember(pdfEntry.key) { mutableStateOf(PdfMarkupTool.HIGHLIGHTER) }
    var markupColorArgb by remember(pdfEntry.key) { mutableLongStateOf(0xFFFACC15L) }
    val markupStrokesByPage = remember(pdfEntry.key) { mutableStateMapOf<Int, List<PdfInkStroke>>() }

    var zoomScale by remember(pdfEntry.key) { mutableFloatStateOf(1f) }
    var panOffset by remember(pdfEntry.key) { mutableStateOf(Offset.Zero) }

    val themeMode = savedProgress?.themeMode ?: PdfReaderThemeMode.ADAPTIVE_AUTO
    val scrollMode = savedProgress?.scrollMode ?: PdfScrollMode.VERTICAL_CONTINUOUS
    val rotationDeg = savedProgress?.rotationDeg ?: 0
    val brightnessLevel = savedProgress?.brightnessLevel ?: 1f
    val bookmarkedPages = savedProgress?.bookmarkedPages ?: emptySet()
    val isCurrentBookmarked = currentPage in bookmarkedPages

    // Bounded LRU cache for rendered pages
    val pageBitmapCache = remember(pdfEntry.key) {
        val budgetKb = (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt().coerceIn(8 * 1024, 28 * 1024)
        object : LruCache<Int, Bitmap>(budgetKb) {
            override fun sizeOf(key: Int, value: Bitmap): Int =
                (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    suspend fun getOrRenderPage(index: Int, maxWidth: Int = 1480): Bitmap? {
        pageBitmapCache.get(index)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val (bmp, total) = DevicePdfDiscovery.renderPdfPageBitmap(
            context = context,
            uri = pdfUri,
            pageIndex = index,
            targetMaxWidth = maxWidth
        )
        if (total > 0 && pageCount != total) {
            pageCount = total
        }
        if (bmp != null && !bmp.isRecycled) {
            pageBitmapCache.put(index, bmp)
        }
        return bmp
    }

    // Resolve total page count on open & immediately validate saved page index
    LaunchedEffect(pdfEntry.key) {
        if (pageCount <= 0) {
            isLoadingDoc = true
        }
        val (bmp, count) = DevicePdfDiscovery.renderPdfPageBitmap(
            context = context,
            uri = pdfUri,
            pageIndex = initialSavedPage.coerceAtLeast(0),
            targetMaxWidth = 1480
        )
        if (count > 0) {
            pageCount = count
            val safeTarget = initialSavedPage.coerceIn(0, count - 1)
            if (safeTarget == initialSavedPage && bmp != null && !bmp.isRecycled) {
                pageBitmapCache.put(safeTarget, bmp)
            } else {
                bmp?.recycle()
            }
            currentPage = safeTarget
            loadError = false
        } else {
            val (metaCount, _) = DevicePdfDiscovery.loadPdfMetadataAndThumb(context, pdfUri, 200)
            if (metaCount > 0) {
                pageCount = metaCount
                currentPage = initialSavedPage.coerceIn(0, metaCount - 1)
                loadError = false
            } else {
                loadError = true
            }
        }
        isLoadingDoc = false
    }

    // Preload adjacent pages smoothly for lag-free scrolling/flipping
    LaunchedEffect(currentPage, pageCount) {
        if (pageCount <= 0) return@LaunchedEffect
        val neighbors = listOf(currentPage + 1, currentPage - 1, currentPage + 2)
            .filter { it in 0 until pageCount }
        for (idx in neighbors) {
            if (pageBitmapCache.get(idx) == null) {
                withContext(Dispatchers.IO) {
                    getOrRenderPage(idx, 1480)
                }
            }
        }
    }

    // Always keep screen awake while reading if enabled, and restore on exit
    DisposableEffect(keepScreenOn, view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = keepScreenOn
        onDispose {
            view.keepScreenOn = previous
        }
    }

    // Hide/show system bars cleanly in Focus Mode
    DisposableEffect(isFocusMode, view) {
        val activity = context.findActivity()
        val window = activity?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFocusMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Persist reading progress automatically on every page turn AND when leaving the reader
    val latestCurrentPage by rememberUpdatedState(currentPage)
    val latestPageCount by rememberUpdatedState(pageCount)
    LaunchedEffect(currentPage, pageCount) {
        if (pageCount > 0) {
            progressStore.savePageProgress(pdfEntry, currentPage, pageCount)
        }
    }
    DisposableEffect(pdfEntry.key) {
        onDispose {
            if (latestPageCount > 0) {
                progressStore.savePageProgress(pdfEntry, latestCurrentPage, latestPageCount)
            }
            pageBitmapCache.evictAll()
        }
    }

    BackHandler {
        if (isFocusMode) {
            isFocusMode = false
        } else {
            if (pageCount > 0) {
                progressStore.savePageProgress(pdfEntry, currentPage, pageCount)
            }
            onBackToLibrary()
        }
    }

    // Sample current page bitmap for adaptive backdrop lighting
    var currentPageSampledColor by remember(pdfEntry.key) {
        mutableStateOf(if (systemDark) Color(0xFF0A0D14) else Color(0xFFF3EFE6))
    }
    LaunchedEffect(currentPage, pageCount, themeMode, systemDark) {
        if (themeMode == PdfReaderThemeMode.ADAPTIVE_AUTO && pageCount > 0) {
            val bmp = withContext(Dispatchers.IO) { getOrRenderPage(currentPage, 1480) }
            currentPageSampledColor = if (systemDark) {
                Color(0xFF0B0F17)
            } else {
                DevicePdfDiscovery.sampleAdaptiveBackdropColor(bmp, preferDarkEnvironment = false)
            }
        }
    }

    val targetBackdropColor = when (themeMode) {
        PdfReaderThemeMode.ADAPTIVE_AUTO -> if (isFocusMode) {
            currentPageSampledColor
        } else {
            if (systemDark) Color(0xFF090D16) else Color(0xFF141824)
        }
        PdfReaderThemeMode.PAPER_LIGHT -> Color(0xFFF5F2EA)
        PdfReaderThemeMode.SEPIA_WARM -> Color(0xFFEAD9BA)
        PdfReaderThemeMode.DARK_SLATE -> Color(0xFF0E131D)
        PdfReaderThemeMode.AMOLED_BLACK -> Color(0xFF000000)
    }

    val animatedBackdrop by animateColorAsState(
        targetValue = targetBackdropColor,
        animationSpec = tween(360),
        label = "pdf_reader_adaptive_backdrop"
    )

    val pageColorFilter = remember(themeMode) {
        when (themeMode) {
            PdfReaderThemeMode.SEPIA_WARM -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.96f, 0.04f, 0.00f, 0f, 6f,
                        0.02f, 0.91f, 0.02f, 0f, 0f,
                        0.00f, 0.02f, 0.78f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            PdfReaderThemeMode.DARK_SLATE -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.88f, 0f, 0f, 0f, 238f,
                        0f, -0.87f, 0f, 0f, 236f,
                        0f, 0f, -0.84f, 0f, 234f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            PdfReaderThemeMode.AMOLED_BLACK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.96f, 0f, 0f, 0f, 245f,
                        0f, -0.96f, 0f, 0f, 245f,
                        0f, 0f, -0.95f, 0f, 245f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            else -> null
        }
    }

    // List/Pager states initialized cleanly to initialSavedPage
    val verticalListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialSavedPage.coerceAtLeast(0)
    )
    val horizontalPagerState = rememberPagerState(
        initialPage = initialSavedPage.coerceAtLeast(0),
        pageCount = { pageCount.coerceAtLeast(1) }
    )
    val spreadCount = ((pageCount + 1) / 2).coerceAtLeast(1)
    val twoPagePagerState = rememberPagerState(
        initialPage = (initialSavedPage / 2).coerceAtLeast(0),
        pageCount = { spreadCount }
    )
    var hasSyncedInitialScroll by remember(pdfEntry.key, scrollMode) { mutableStateOf(false) }

    fun jumpToPage(targetIndex: Int, animate: Boolean = false) {
        if (pageCount <= 0) return
        val clamped = targetIndex.coerceIn(0, pageCount - 1)
        zoomScale = 1f
        panOffset = Offset.Zero
        currentPage = clamped
        scope.launch {
            when (scrollMode) {
                PdfScrollMode.VERTICAL_CONTINUOUS -> {
                    if (animate) verticalListState.animateScrollToItem(clamped)
                    else verticalListState.scrollToItem(clamped)
                }
                PdfScrollMode.HORIZONTAL_PAGER -> {
                    if (animate) horizontalPagerState.animateScrollToPage(clamped)
                    else horizontalPagerState.scrollToPage(clamped)
                }
                PdfScrollMode.TWO_PAGE -> {
                    val spreadIdx = (clamped / 2).coerceIn(0, (spreadCount - 1).coerceAtLeast(0))
                    if (animate) twoPagePagerState.animateScrollToPage(spreadIdx)
                    else twoPagePagerState.scrollToPage(spreadIdx)
                }
            }
        }
    }

    // Sync initial page when document count arrives & when switching scroll modes
    LaunchedEffect(pageCount, scrollMode) {
        if (pageCount > 0 && !hasSyncedInitialScroll) {
            val target = currentPage.coerceIn(0, pageCount - 1)
            when (scrollMode) {
                PdfScrollMode.VERTICAL_CONTINUOUS -> verticalListState.scrollToItem(target)
                PdfScrollMode.HORIZONTAL_PAGER -> horizontalPagerState.scrollToPage(target)
                PdfScrollMode.TWO_PAGE -> twoPagePagerState.scrollToPage((target / 2).coerceIn(0, (spreadCount - 1).coerceAtLeast(0)))
            }
            hasSyncedInitialScroll = true
        }
    }

    // Track visible page in vertical scroll mode
    LaunchedEffect(verticalListState, scrollMode, pageCount) {
        if (scrollMode != PdfScrollMode.VERTICAL_CONTINUOUS || pageCount <= 0) return@LaunchedEffect
        snapshotFlow {
            val info = verticalListState.layoutInfo
            val viewportMid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { item ->
                kotlin.math.abs((item.offset + item.size / 2) - viewportMid)
            }?.index ?: verticalListState.firstVisibleItemIndex
        }
            .distinctUntilChanged()
            .collect { visibleIdx ->
                if (hasSyncedInitialScroll && visibleIdx in 0 until pageCount) {
                    currentPage = visibleIdx
                }
            }
    }

    // Track settled page in horizontal pager mode
    LaunchedEffect(horizontalPagerState, scrollMode, pageCount) {
        if (scrollMode != PdfScrollMode.HORIZONTAL_PAGER || pageCount <= 0) return@LaunchedEffect
        snapshotFlow { horizontalPagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (hasSyncedInitialScroll && settled in 0 until pageCount) {
                    currentPage = settled
                }
            }
    }

    // Track settled spread in 2-page spread mode
    LaunchedEffect(twoPagePagerState, scrollMode, pageCount) {
        if (scrollMode != PdfScrollMode.TWO_PAGE || pageCount <= 0) return@LaunchedEffect
        snapshotFlow { twoPagePagerState.settledPage }
            .distinctUntilChanged()
            .collect { settledSpread ->
                val targetPage = (settledSpread * 2).coerceIn(0, pageCount - 1)
                if (hasSyncedInitialScroll) {
                    currentPage = targetPage
                }
            }
    }

    // Optional Auto-Fade to iOS 27 Liquid Glass while actively scrolling
    LaunchedEffect(
        autoFadeChromeOnScroll,
        verticalListState.isScrollInProgress,
        horizontalPagerState.isScrollInProgress
    ) {
        if (autoFadeChromeOnScroll &&
            (verticalListState.isScrollInProgress || horizontalPagerState.isScrollInProgress) &&
            !showViewSettingsSheet && !showPagesSheet && !showSaveSheet && !showJumpPageDialog
        ) {
            isFocusMode = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(animatedBackdrop)
            .testTag("pdf_reader_root")
    ) {
        // 1. Main Read-Only PDF Viewport (Supports pinch-to-zoom, double-tap, tap to toggle Focus Mode)
        when {
            isLoadingDoc -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ScannerGlassPalette.CyanGlow)
                }
            }

            loadError || pageCount <= 0 -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(28.dp)
                        .iosLiquidGlass(RoundedCornerShape(24.dp), glowAccent = true, fillAlpha = 0.85f)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = ScannerGlassPalette.RoseGlow,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = if (isArabic) "تعذر فتح ملف PDF هذا" else "Unable to open this PDF",
                        color = ScannerGlassPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    FluffyButton(
                        onClick = onBackToLibrary,
                        colors = ButtonDefaults.buttonColors(containerColor = ScannerGlassPalette.CyanGlow),
                        accentTint = ScannerGlassPalette.CyanGlow
                    ) {
                        val fg = ScannerGlassPalette.OnAccent
                        Text(
                            text = if (isArabic) "العودة للمكتبة" else "Back to Library",
                            color = fg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            else -> {
                val latestZoom by rememberUpdatedState(zoomScale)
                val latestPan by rememberUpdatedState(panOffset)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(pdfEntry.key, isMarkupMode) {
                            if (!isMarkupMode) {
                                detectTapGestures(
                                    onTap = { isFocusMode = !isFocusMode },
                                    onDoubleTap = {
                                        if (latestZoom > 1.15f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        } else {
                                            zoomScale = 2.25f
                                        }
                                    }
                                )
                            }
                        }
                        .pointerInput(pdfEntry.key, isMarkupMode) {
                            if (!isMarkupMode) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pressedCount = event.changes.count { it.pressed }
                                        if (pressedCount >= 2 || latestZoom > 1.03f) {
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            val newScale = (latestZoom * zoom).coerceIn(1f, 3.2f)
                                            zoomScale = newScale
                                            if (newScale <= 1.02f) {
                                                panOffset = Offset.Zero
                                            } else {
                                                val maxX = size.width * (newScale - 1f) * 0.52f
                                                val maxY = size.height * (newScale - 1f) * 0.52f
                                                panOffset = Offset(
                                                    x = (latestPan.x + pan.x).coerceIn(-maxX, maxX),
                                                    y = (latestPan.y + pan.y).coerceIn(-maxY, maxY)
                                                )
                                            }
                                            if (pressedCount >= 2) {
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                        }
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                ) {
                    val contentTopPad = if (showSearchBar) 144.dp else 90.dp
                    val contentBottomPad = if (pageCount > 1 || isMarkupMode) 196.dp else 138.dp
                    val allowScrollOrFlip = !isMarkupMode && zoomScale <= 1.04f

                    when (scrollMode) {
                        PdfScrollMode.VERTICAL_CONTINUOUS -> {
                            LazyColumn(
                                state = verticalListState,
                                userScrollEnabled = allowScrollOrFlip,
                                contentPadding = PaddingValues(
                                    top = contentTopPad,
                                    bottom = contentBottomPad,
                                    start = 10.dp,
                                    end = 10.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("pdf_reader_vertical_list")
                            ) {
                                items(pageCount, key = { idx -> "${pdfEntry.key}_v_$idx" }) { pageIdx ->
                                    PdfRenderedPageCard(
                                        pdfKey = pdfEntry.key,
                                        pageIndex = pageIdx,
                                        rotationDeg = rotationDeg,
                                        colorFilter = pageColorFilter,
                                        isFocusMode = isFocusMode,
                                        strokes = markupStrokesByPage[pageIdx] ?: emptyList(),
                                        isMarkupMode = isMarkupMode,
                                        markupTool = markupTool,
                                        markupColorArgb = markupColorArgb,
                                        onCommitStroke = { stroke ->
                                            val cur = markupStrokesByPage[pageIdx] ?: emptyList()
                                            markupStrokesByPage[pageIdx] = cur + stroke
                                        },
                                        renderPage = { getOrRenderPage(pageIdx, 1480) }
                                    )
                                }
                            }
                        }
                        PdfScrollMode.HORIZONTAL_PAGER -> {
                            HorizontalPager(
                                state = horizontalPagerState,
                                userScrollEnabled = allowScrollOrFlip,
                                key = { idx -> "${pdfEntry.key}_h_$idx" },
                                pageSpacing = 12.dp,
                                contentPadding = PaddingValues(
                                    top = contentTopPad,
                                    bottom = contentBottomPad,
                                    start = 10.dp,
                                    end = 10.dp
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("pdf_reader_horizontal_pager")
                            ) { pageIdx ->
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PdfRenderedPageCard(
                                        pdfKey = pdfEntry.key,
                                        pageIndex = pageIdx,
                                        rotationDeg = rotationDeg,
                                        colorFilter = pageColorFilter,
                                        isFocusMode = isFocusMode,
                                        strokes = markupStrokesByPage[pageIdx] ?: emptyList(),
                                        isMarkupMode = isMarkupMode,
                                        markupTool = markupTool,
                                        markupColorArgb = markupColorArgb,
                                        onCommitStroke = { stroke ->
                                            val cur = markupStrokesByPage[pageIdx] ?: emptyList()
                                            markupStrokesByPage[pageIdx] = cur + stroke
                                        },
                                        renderPage = { getOrRenderPage(pageIdx, 1480) }
                                    )
                                }
                            }
                        }
                        PdfScrollMode.TWO_PAGE -> {
                            HorizontalPager(
                                state = twoPagePagerState,
                                userScrollEnabled = allowScrollOrFlip,
                                key = { spreadIdx -> "${pdfEntry.key}_two_$spreadIdx" },
                                pageSpacing = 12.dp,
                                contentPadding = PaddingValues(
                                    top = contentTopPad,
                                    bottom = contentBottomPad,
                                    start = 8.dp,
                                    end = 8.dp
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("pdf_reader_two_page_pager")
                            ) { spreadIdx ->
                                val leftIdx = spreadIdx * 2
                                val rightIdx = leftIdx + 1
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (leftIdx < pageCount) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            PdfRenderedPageCard(
                                                pdfKey = pdfEntry.key,
                                                pageIndex = leftIdx,
                                                rotationDeg = rotationDeg,
                                                colorFilter = pageColorFilter,
                                                isFocusMode = isFocusMode,
                                                strokes = markupStrokesByPage[leftIdx] ?: emptyList(),
                                                isMarkupMode = isMarkupMode,
                                                markupTool = markupTool,
                                                markupColorArgb = markupColorArgb,
                                                onCommitStroke = { stroke ->
                                                    val cur = markupStrokesByPage[leftIdx] ?: emptyList()
                                                    markupStrokesByPage[leftIdx] = cur + stroke
                                                },
                                                renderPage = { getOrRenderPage(leftIdx, 1100) }
                                            )
                                        }
                                    }
                                    if (rightIdx < pageCount) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            PdfRenderedPageCard(
                                                pdfKey = pdfEntry.key,
                                                pageIndex = rightIdx,
                                                rotationDeg = rotationDeg,
                                                colorFilter = pageColorFilter,
                                                isFocusMode = isFocusMode,
                                                strokes = markupStrokesByPage[rightIdx] ?: emptyList(),
                                                isMarkupMode = isMarkupMode,
                                                markupTool = markupTool,
                                                markupColorArgb = markupColorArgb,
                                                onCommitStroke = { stroke ->
                                                    val cur = markupStrokesByPage[rightIdx] ?: emptyList()
                                                    markupStrokesByPage[rightIdx] = cur + stroke
                                                },
                                                renderPage = { getOrRenderPage(rightIdx, 1100) }
                                            )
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

        // Optional Eye-Comfort Brightness Dimmer Veil (stays non-blocking to touches)
        if (brightnessLevel < 0.99f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - brightnessLevel).coerceIn(0f, 0.65f)))
            )
        }

        // Optional focus-mode toolbar backdrop fade (controlled by user switch)
        AnimatedVisibility(
            visible = isFocusMode && fadeToLiquidGlass,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (fadeToLiquidGlass) {
                    FrostedNavigationBackdropScrim(
                        isTop = true,
                        pageAmbientColor = currentPageSampledColor,
                        intensity = 0.42f,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(42.dp)
                    )
                    FrostedNavigationBackdropScrim(
                        isTop = false,
                        pageAmbientColor = currentPageSampledColor,
                        intensity = 0.42f,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(46.dp)
                    )
                }
            }
        }

        // 2. Top Floating iOS 27 Liquid Glass Toolbar (5% transparency / 95% opacity)
        AnimatedVisibility(
            visible = !isFocusMode,
            enter = if (fadeToLiquidGlass) {
                fadeIn(tween(260)) +
                    scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ) +
                    slideInVertically(tween(260)) { -it / 2 }
            } else {
                fadeIn(tween(140))
            },
            exit = if (fadeToLiquidGlass) {
                fadeOut(tween(220)) +
                    scaleOut(targetScale = 0.96f, animationSpec = tween(220)) +
                    slideOutVertically(tween(220)) { -it / 2 }
            } else {
                fadeOut(tween(120))
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (fadeToLiquidGlass) {
                    FrostedNavigationBackdropScrim(
                        isTop = true,
                        pageAmbientColor = currentPageSampledColor,
                        intensity = 1f,
                        modifier = Modifier.matchParentSize()
                    )
                }
            val searchHits = remember(cachedOcrPageTexts.toMap(), pdfSearchQuery) {
                findMatchesInCachedPdfText(cachedOcrPageTexts, pdfSearchQuery)
            }
            val safeHitIdx = if (searchHits.isEmpty()) 0 else activeSearchHitIdx.coerceIn(0, searchHits.lastIndex)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .testTag("pdf_reader_top_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (pageCount > 0) {
                                progressStore.savePageProgress(pdfEntry, currentPage, pageCount)
                            }
                            onBackToLibrary()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .frostedReaderGlass(shape = CircleShape, elevation = 16.dp)
                            .testTag("pdf_reader_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isArabic) "رجوع" else "Back",
                            tint = ScannerGlassPalette.TextPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .frostedReaderGlass(
                                shape = CircleShape,
                                accentTint = ScannerGlassPalette.CyanGlow.copy(alpha = 0.24f),
                                elevation = 16.dp
                            )
                            .clickable { showJumpPageDialog = true }
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = pdfEntry.title,
                            color = ScannerGlassPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (pageCount > 0) {
                            val pct = (((currentPage + 1).toFloat() / pageCount.toFloat()) * 100f).roundToInt()
                            Text(
                                text = if (isArabic) {
                                    "صفحة ${currentPage + 1}/$pageCount • $pct%"
                                } else {
                                    "Page ${currentPage + 1}/$pageCount • $pct%"
                                },
                                color = ScannerGlassPalette.CyanGlow,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // In-PDF OCR Search toggle
                        IconButton(
                            onClick = { showSearchBar = !showSearchBar },
                            modifier = Modifier
                                .size(42.dp)
                                .frostedReaderGlass(
                                    shape = CircleShape,
                                    glowAccent = showSearchBar,
                                    accentTint = if (showSearchBar) ScannerGlassPalette.CyanGlow else null,
                                    elevation = 16.dp
                                )
                                .testTag("pdf_reader_search_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = if (isArabic) "بحث في النص" else "Search PDF Text",
                                tint = if (showSearchBar) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Per-page Pen / Highlighter Markup toggle
                        IconButton(
                            onClick = { isMarkupMode = !isMarkupMode },
                            modifier = Modifier
                                .size(42.dp)
                                .frostedReaderGlass(
                                    shape = CircleShape,
                                    glowAccent = isMarkupMode,
                                    accentTint = if (isMarkupMode) ScannerGlassPalette.VioletGlow else null,
                                    elevation = 16.dp
                                )
                                .testTag("pdf_reader_markup_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Draw,
                                contentDescription = if (isArabic) "تحديد ورسم" else "Annotate Page",
                                tint = if (isMarkupMode) ScannerGlassPalette.VioletGlow else ScannerGlassPalette.TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Bookmark / Save Page toggle
                        IconButton(
                            onClick = {
                                if (pageCount > 0) {
                                    val updated = progressStore.toggleBookmark(pdfEntry, currentPage, pageCount)
                                    val added = currentPage in updated
                                    scannerViewModel.postMessage(
                                        if (added) {
                                            if (isArabic) "تم حفظ الصفحة ${currentPage + 1} في الإشارات ✓"
                                            else "Saved page ${currentPage + 1} to bookmarks ✓"
                                        } else {
                                            if (isArabic) "تمت إزالة الصفحة من الإشارات"
                                            else "Removed page bookmark"
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .frostedReaderGlass(
                                    shape = CircleShape,
                                    glowAccent = isCurrentBookmarked,
                                    accentTint = if (isCurrentBookmarked) ScannerGlassPalette.AmberGlow else null,
                                    elevation = 16.dp
                                )
                                .testTag("pdf_reader_bookmark_btn")
                        ) {
                            Icon(
                                imageVector = if (isCurrentBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (isArabic) "حفظ الصفحة" else "Bookmark page",
                                tint = if (isCurrentBookmarked) ScannerGlassPalette.AmberGlow else ScannerGlassPalette.TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Pomodoro Focus Timer Toggle
                        IconButton(
                            onClick = { showPomodoroBar = !showPomodoroBar },
                            modifier = Modifier
                                .size(42.dp)
                                .frostedReaderGlass(
                                    shape = CircleShape,
                                    glowAccent = showPomodoroBar,
                                    accentTint = if (showPomodoroBar) ScannerGlassPalette.AmberGlow else null,
                                    elevation = 16.dp
                                )
                                .testTag("pdf_reader_pomodoro_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = if (isArabic) "مؤقت التركيز" else "Pomodoro Timer",
                                tint = if (showPomodoroBar) ScannerGlassPalette.AmberGlow else ScannerGlassPalette.TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Focus Mode Toggle
                        IconButton(
                            onClick = { isFocusMode = true },
                            modifier = Modifier
                                .size(42.dp)
                                .frostedReaderGlass(
                                    shape = CircleShape,
                                    glowAccent = true,
                                    accentTint = ScannerGlassPalette.VioletGlow,
                                    elevation = 16.dp
                                )
                                .testTag("pdf_reader_focus_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = if (isArabic) "وضع التركيز" else "Focus Mode",
                                tint = ScannerGlassPalette.VioletGlow,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showPomodoroBar) {
                    PomodoroFocusBar(
                        isDark = true,
                        accentColor = ScannerGlassPalette.AmberGlow,
                        textColor = ScannerGlassPalette.TextPrimary,
                        metaColor = ScannerGlassPalette.TextSecondary,
                        onClose = { showPomodoroBar = false },
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }

                if (showSearchBar) {
                    PdfTextSearchBar(
                        query = pdfSearchQuery,
                        isIndexing = isIndexingSearch,
                        scannedCount = indexedPagesCount,
                        totalPages = pageCount.coerceAtLeast(1),
                        hits = searchHits,
                        activeHitIndex = safeHitIdx,
                        isArabic = isArabic,
                        onQueryChange = {
                            pdfSearchQuery = it
                            activeSearchHitIdx = 0
                        },
                        onRunSearch = {
                            if (pdfSearchQuery.isNotBlank() && !isIndexingSearch && pageCount > 0) {
                                isIndexingSearch = true
                                indexedPagesCount = cachedOcrPageTexts.size
                                scope.launch {
                                    try {
                                        for (idx in 0 until pageCount) {
                                            if (!cachedOcrPageTexts.containsKey(idx)) {
                                                val bmp = withContext(Dispatchers.IO) {
                                                    DevicePdfDiscovery.renderPdfPageBitmap(context, pdfUri, idx, 1080).first
                                                }
                                                val text = if (bmp != null) {
                                                    try {
                                                        withContext(Dispatchers.Default) {
                                                            OfflineOcrAndBarcodeEngine.extractTextOffline(bmp).fullText
                                                        }
                                                    } finally {
                                                        bmp.recycle()
                                                    }
                                                } else ""
                                                cachedOcrPageTexts[idx] = text
                                                indexedPagesCount = cachedOcrPageTexts.size
                                            }
                                        }
                                        val hitsNow = findMatchesInCachedPdfText(cachedOcrPageTexts, pdfSearchQuery)
                                        if (hitsNow.isNotEmpty()) {
                                            activeSearchHitIdx = 0
                                            jumpToPage(hitsNow.first().pageIndex, animate = true)
                                        } else {
                                            scannerViewModel.postMessage(
                                                if (isArabic) "لا توجد نتائج مطابقة" else "No matching text found"
                                            )
                                        }
                                    } finally {
                                        isIndexingSearch = false
                                    }
                                }
                            }
                        },
                        onPrevHit = {
                            if (searchHits.isNotEmpty()) {
                                val nextIdx = if (safeHitIdx <= 0) searchHits.lastIndex else safeHitIdx - 1
                                activeSearchHitIdx = nextIdx
                                jumpToPage(searchHits[nextIdx].pageIndex, animate = true)
                            }
                        },
                        onNextHit = {
                            if (searchHits.isNotEmpty()) {
                                val nextIdx = (safeHitIdx + 1) % searchHits.size
                                activeSearchHitIdx = nextIdx
                                jumpToPage(searchHits[nextIdx].pageIndex, animate = true)
                            }
                        },
                        onClose = { showSearchBar = false },
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            }
        }
        }

        // 3. Bottom Floating iOS 27 Liquid Glass Scrubber + Rearranged Navigation Dock (5% transparency / 95% opacity)
        AnimatedVisibility(
            visible = !isFocusMode && pageCount > 0,
            enter = if (fadeToLiquidGlass) {
                fadeIn(tween(260)) +
                    scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ) +
                    slideInVertically(tween(260)) { it / 2 }
            } else {
                fadeIn(tween(140))
            },
            exit = if (fadeToLiquidGlass) {
                fadeOut(tween(220)) +
                    scaleOut(targetScale = 0.96f, animationSpec = tween(220)) +
                    slideOutVertically(tween(220)) { it / 2 }
            } else {
                fadeOut(tween(120))
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (fadeToLiquidGlass) {
                    FrostedNavigationBackdropScrim(
                        isTop = false,
                        pageAmbientColor = currentPageSampledColor,
                        intensity = 1f,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("pdf_reader_bottom_bar"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isMarkupMode) {
                        PdfMarkupToolbar(
                            activeTool = markupTool,
                            activeColorArgb = markupColorArgb,
                            canUndo = (markupStrokesByPage[currentPage]?.isNotEmpty() == true),
                            isArabic = isArabic,
                            onSelectTool = { markupTool = it },
                            onSelectColor = { markupColorArgb = it },
                            onUndo = { undoLastStrokeForPage(markupStrokesByPage, currentPage) },
                            onClearPage = { clearStrokesForPage(markupStrokesByPage, currentPage) },
                            onDone = { isMarkupMode = false }
                        )
                    } else if (pageCount > 1) {
                        PdfThumbnailScrubberBar(
                            pdfKey = pdfEntry.key,
                            pageCount = pageCount,
                            currentPage = currentPage,
                            bookmarkedPages = bookmarkedPages,
                            renderThumbnail = { idx ->
                                withContext(Dispatchers.IO) {
                                    DevicePdfDiscovery.renderPdfPageBitmap(context, pdfUri, idx, 160).first
                                }
                            },
                            onSelectPage = { targetIdx ->
                                jumpToPage(targetIdx, animate = false)
                            }
                        )
                    }

                    if (pageCount > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .frostedReaderGlass(
                                    shape = CircleShape,
                                    accentTint = ScannerGlassPalette.VioletGlow.copy(alpha = 0.20f),
                                    elevation = 14.dp
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ScannerGlassPalette.CyanGlow.copy(alpha = 0.14f))
                                    .clickable { showJumpPageDialog = true }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${currentPage + 1} / $pageCount",
                                    color = ScannerGlassPalette.CyanGlow,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("pdf_reader_page_pill")
                                )
                            }
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = { valFloat ->
                                    val idx = valFloat.roundToInt().coerceIn(0, pageCount - 1)
                                    if (idx != currentPage) {
                                        jumpToPage(idx, animate = false)
                                    }
                                },
                                valueRange = 0f..(pageCount - 1).toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = ScannerGlassPalette.VioletGlow,
                                    activeTrackColor = ScannerGlassPalette.VioletGlow,
                                    inactiveTrackColor = ScannerGlassPalette.SubtleStroke
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pdf_reader_scrubber")
                            )
                        }
                    }

                    // Bottom iOS 27 Liquid Glass Action Dock (equal weight slots prevent overlap)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .frostedReaderGlass(
                                shape = RoundedCornerShape(28.dp),
                                glowAccent = true,
                                accentTint = ScannerGlassPalette.CyanGlow.copy(alpha = 0.22f),
                                elevation = 20.dp
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReaderDockActionItem(
                            icon = Icons.Default.GridView,
                            label = if (isArabic) "الصفحات" else "Pages",
                            tint = ScannerGlassPalette.AmberGlow,
                            tag = "pdf_reader_pages_btn",
                            modifier = Modifier.weight(1f),
                            onClick = { showPagesSheet = true }
                        )
                        ReaderDockActionItem(
                            icon = Icons.Default.Tune,
                            label = if (isArabic) "العرض" else "View",
                            tint = ScannerGlassPalette.CyanGlow,
                            tag = "pdf_reader_view_btn",
                            modifier = Modifier.weight(1f),
                            onClick = { showViewSettingsSheet = true }
                        )
                        ReaderDockActionItem(
                            icon = if (scrollMode == PdfScrollMode.VERTICAL_CONTINUOUS) Icons.Default.SwapHoriz else Icons.Default.SwapVert,
                            label = when (scrollMode) {
                                PdfScrollMode.VERTICAL_CONTINUOUS -> if (isArabic) "تقليب" else "Flip"
                                PdfScrollMode.HORIZONTAL_PAGER -> if (isArabic) "صفحتان" else "Spread"
                                PdfScrollMode.TWO_PAGE -> if (isArabic) "عمودي" else "Scroll"
                            },
                            tint = ScannerGlassPalette.VioletGlow,
                            tag = "pdf_reader_scroll_toggle_btn",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val nextScroll = when (scrollMode) {
                                    PdfScrollMode.VERTICAL_CONTINUOUS -> PdfScrollMode.HORIZONTAL_PAGER
                                    PdfScrollMode.HORIZONTAL_PAGER -> PdfScrollMode.TWO_PAGE
                                    PdfScrollMode.TWO_PAGE -> PdfScrollMode.VERTICAL_CONTINUOUS
                                }
                                progressStore.updateReaderSettings(pdfEntry, scrollMode = nextScroll)
                            }
                        )
                        ReaderDockActionItem(
                            icon = Icons.AutoMirrored.Filled.RotateRight,
                            label = if (isArabic) "تدوير" else "Rotate",
                            tint = ScannerGlassPalette.TextPrimary,
                            tag = "pdf_reader_rotate_btn",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                progressStore.updateReaderSettings(
                                    pdfEntry,
                                    rotationDeg = (rotationDeg + 90) % 360
                                )
                            }
                        )
                        ReaderDockActionItem(
                            icon = Icons.Default.FileDownload,
                            label = if (isArabic) "حفظ" else "Save",
                            tint = ScannerGlassPalette.EmeraldGlow,
                            tag = "pdf_reader_save_btn",
                            modifier = Modifier.weight(1f),
                            onClick = { showSaveSheet = true }
                        )
                    }
                }
            }
        }

        if (isWorkingAction) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ScannerGlassPalette.CyanGlow)
            }
        }
    }

    // View Modes & Reading Comfort Bottom Sheet
    if (showViewSettingsSheet) {
        val sheetCorner = 28.dp
        ModalBottomSheet(
            onDismissRequest = { showViewSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(ScannerGlassPalette.FrostedElevated, fallbackAlpha = 0.97f),
            shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (isArabic) "أوضاع العرض والراحة البصرية" else "Display & Reading Comfort",
                    color = ScannerGlassPalette.TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )

                // Reading Theme Pills
                Text(
                    text = if (isArabic) "خلفية وإضاءة القراءة" else "Reading Theme",
                    color = ScannerGlassPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PdfReaderThemeMode.entries.forEach { mode ->
                        val selected = themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("pdf_theme_${mode.id}")
                                .iosLiquidGlass(
                                    shape = RoundedCornerShape(14.dp),
                                    glowAccent = selected,
                                    fillAlpha = if (selected) 0.95f else 0.90f
                                )
                                .clickable {
                                    progressStore.updateReaderSettings(pdfEntry, themeMode = mode)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) mode.labelAr else mode.labelEn,
                                color = if (selected) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Scroll Orientation Toggle
                Text(
                    text = if (isArabic) "طريقة التمرير" else "Reading Layout",
                    color = ScannerGlassPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PdfScrollMode.entries.forEach { mode ->
                        val selected = scrollMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pdf_scroll_${mode.id}")
                                .iosLiquidGlass(
                                    shape = RoundedCornerShape(16.dp),
                                    glowAccent = selected,
                                    fillAlpha = if (selected) 0.95f else 0.90f
                                )
                                .clickable {
                                    progressStore.updateReaderSettings(pdfEntry, scrollMode = mode)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) mode.labelAr else mode.labelEn,
                                color = if (selected) ScannerGlassPalette.VioletGlow else ScannerGlassPalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Dimmer / Brightness Control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Brightness6,
                        contentDescription = null,
                        tint = ScannerGlassPalette.AmberGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isArabic) "سطوع القراءة" else "Dimmer",
                        color = ScannerGlassPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = brightnessLevel,
                        onValueChange = {
                            progressStore.updateReaderSettings(pdfEntry, brightnessLevel = it)
                        },
                        valueRange = 0.35f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = ScannerGlassPalette.AmberGlow,
                            activeTrackColor = ScannerGlassPalette.AmberGlow
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Fade to iOS 27 Liquid Glass Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = ScannerGlassPalette.CyanGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isArabic) "تلاشي ناعم للأشرطة والحواف" else "Soft Toolbar Edge Fade",
                            color = ScannerGlassPalette.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Switch(
                        checked = fadeToLiquidGlass,
                        onCheckedChange = { fadeToLiquidGlass = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = ScannerGlassPalette.CyanGlow),
                        modifier = Modifier.testTag("pdf_fade_liquid_glass_switch")
                    )
                }

                // Auto-Fade Chrome on Scroll Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = null,
                            tint = ScannerGlassPalette.VioletGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isArabic) "إخفاء الأشرطة تلقائياً عند التمرير" else "Auto-fade bars while scrolling",
                            color = ScannerGlassPalette.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Switch(
                        checked = autoFadeChromeOnScroll,
                        onCheckedChange = { autoFadeChromeOnScroll = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = ScannerGlassPalette.VioletGlow),
                        modifier = Modifier.testTag("pdf_auto_fade_scroll_switch")
                    )
                }

                // Keep Screen On Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = null,
                            tint = ScannerGlassPalette.EmeraldGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isArabic) "إبقاء الشاشة مضاءة أثناء القراءة" else "Keep screen awake while reading",
                            color = ScannerGlassPalette.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Switch(
                        checked = keepScreenOn,
                        onCheckedChange = { keepScreenOn = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = ScannerGlassPalette.EmeraldGlow)
                    )
                }

                FluffyButton(
                    onClick = {
                        showViewSettingsSheet = false
                        isFocusMode = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScannerGlassPalette.VioletGlow),
                    shape = RoundedCornerShape(16.dp),
                    accentTint = ScannerGlassPalette.VioletGlow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    val fg = ScannerGlassPalette.OnAccent
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = fg)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "تفعيل وضع التركيز التام" else "Enter Focus Mode",
                        color = fg,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Pages Overview & Saved/Bookmarked Pages Sheet
    if (showPagesSheet) {
        var sheetTab by remember { mutableIntStateOf(0) } // 0=All Pages, 1=Bookmarked
        val sheetCorner = 28.dp
        ModalBottomSheet(
            onDismissRequest = { showPagesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(ScannerGlassPalette.FrostedElevated, fallbackAlpha = 0.97f),
            shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .iosLiquidGlass(CircleShape, glowAccent = sheetTab == 0, fillAlpha = if (sheetTab == 0) 0.86f else 0.56f)
                            .clickable { sheetTab = 0 },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "كل الصفحات ($pageCount)" else "All Pages ($pageCount)",
                            color = if (sheetTab == 0) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .iosLiquidGlass(CircleShape, glowAccent = sheetTab == 1, fillAlpha = if (sheetTab == 1) 0.86f else 0.56f)
                            .clickable { sheetTab = 1 },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "المحفوظة (${bookmarkedPages.size})" else "Saved (${bookmarkedPages.size})",
                            color = if (sheetTab == 1) ScannerGlassPalette.AmberGlow else ScannerGlassPalette.TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                }

                val targetIndices = if (sheetTab == 0) {
                    (0 until pageCount).toList()
                } else {
                    bookmarkedPages.sorted().filter { it in 0 until pageCount }
                }

                if (targetIndices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "لم تحفظ أي صفحة في الإشارات بعد" else "No bookmarked pages yet — tap Bookmark while reading",
                            color = ScannerGlassPalette.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(targetIndices, key = { it }) { idx ->
                            val isSelected = idx == currentPage
                            val isSaved = idx in bookmarkedPages
                            val thumbBmp by produceState<Bitmap?>(initialValue = null, key1 = pdfEntry.key, key2 = idx) {
                                val (bmp, _) = DevicePdfDiscovery.renderPdfPageBitmap(context, pdfUri, idx, 220)
                                value = bmp
                            }
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ScannerGlassPalette.FrostedCardDark)
                                    .border(
                                        width = if (isSelected) 1.6.dp else 0.8.dp,
                                        color = if (isSelected) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.SubtleStroke,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        showPagesSheet = false
                                        jumpToPage(idx, animate = false)
                                    }
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.72f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    thumbBmp?.let {
                                        Image(
                                            bitmap = it.asImageBitmap(),
                                            contentDescription = "Page ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (isSaved) {
                                        Icon(
                                            imageVector = Icons.Default.Bookmark,
                                            contentDescription = null,
                                            tint = ScannerGlassPalette.AmberGlow,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${idx + 1}",
                                    color = if (isSelected) ScannerGlassPalette.CyanGlow else ScannerGlassPalette.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (sheetTab == 1 && targetIndices.isNotEmpty()) {
                        FluffyButton(
                            onClick = {
                                showPagesSheet = false
                                isWorkingAction = true
                                scope.launch {
                                    try {
                                        val savedPath = DevicePdfDiscovery.savePdfPagesAsStandalonePdf(
                                            context = context,
                                            uri = pdfUri,
                                            pageIndices = targetIndices,
                                            titleBase = pdfEntry.title
                                        )
                                        scannerViewModel.postMessage(
                                            if (savedPath != null) {
                                                if (isArabic) "تم حفظ الصفحات المحفوظة كملف PDF ✓" else "Saved bookmarked pages to PDF ✓"
                                            } else {
                                                if (isArabic) "تعذر حفظ الملف" else "Unable to save PDF"
                                            }
                                        )
                                    } catch (ce: CancellationException) {
                                        throw ce
                                    } catch (_: Exception) {
                                        scannerViewModel.postMessage(
                                            if (isArabic) "تعذر حفظ الملف" else "Unable to save PDF"
                                        )
                                    } finally {
                                        isWorkingAction = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ScannerGlassPalette.AmberGlow),
                            shape = RoundedCornerShape(16.dp),
                            accentTint = ScannerGlassPalette.AmberGlow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            val fg = ScannerGlassPalette.OnAccent
                            Text(
                                text = if (isArabic) "تصدير كل الصفحات المحفوظة كـ PDF" else "Export Saved Pages as PDF",
                                color = fg,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Save / Export Page Tools Sheet
    if (showSaveSheet) {
        val sheetCorner = 28.dp
        ModalBottomSheet(
            onDismissRequest = { showSaveSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(ScannerGlassPalette.FrostedElevated, fallbackAlpha = 0.97f),
            shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isArabic) {
                            "حفظ ومشاركة الملف"
                        } else {
                            "Save & Export PDF"
                        },
                        color = ScannerGlassPalette.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = if (isArabic) {
                            if (pageCount > 0) {
                                "احفظ الملف كاملاً ($pageCount صفحة) أو الصفحة الحالية (${currentPage + 1})"
                            } else {
                                "احفظ الملف كاملاً أو الصفحة الحالية (${currentPage + 1})"
                            }
                        } else {
                            if (pageCount > 0) {
                                "Save full PDF ($pageCount pages) or current page (${currentPage + 1})"
                            } else {
                                "Save full PDF or current page (${currentPage + 1})"
                            }
                        },
                        color = ScannerGlassPalette.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }

                SavePageActionRow(
                    icon = Icons.Default.PictureAsPdf,
                    title = if (isArabic) {
                        if (pageCount > 0) "حفظ ملف PDF كامل ($pageCount صفحة)" else "حفظ ملف PDF كامل"
                    } else {
                        if (pageCount > 0) "Save Full PDF File ($pageCount pages)" else "Save Full PDF File"
                    },
                    accent = ScannerGlassPalette.EmeraldGlow,
                    tag = "pdf_save_full_pdf",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val res = DevicePdfDiscovery.saveFullPdfToDownloads(
                                    context, pdfUri, pdfEntry.title
                                )
                                scannerViewModel.postMessage(
                                    if (res != null) {
                                        if (isArabic) "تم حفظ ملف PDF كامل في Downloads/FluffyScans ✓" else "Saved full PDF to Downloads/FluffyScans ✓"
                                    } else {
                                        if (isArabic) "تعذر حفظ ملف PDF الكامل" else "Unable to save full PDF"
                                    }
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر حفظ ملف PDF الكامل" else "Unable to save full PDF"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                SavePageActionRow(
                    icon = Icons.Default.Share,
                    title = if (isArabic) "مشاركة ملف PDF كامل" else "Share Full PDF File",
                    accent = ScannerGlassPalette.CyanGlow,
                    tag = "pdf_share_full_pdf",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val ok = DevicePdfDiscovery.shareFullPdf(
                                    context = context,
                                    uri = pdfUri,
                                    titleBase = pdfEntry.title,
                                    chooserTitle = if (isArabic) "مشاركة ملف PDF" else "Share PDF"
                                )
                                if (!ok) {
                                    scannerViewModel.postMessage(
                                        if (isArabic) "تعذر مشاركة ملف PDF" else "Unable to share PDF"
                                    )
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر مشاركة ملف PDF" else "Unable to share PDF"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .height(1.dp)
                        .background(ScannerGlassPalette.TextSecondary.copy(alpha = 0.16f))
                )

                Text(
                    text = if (isArabic) {
                        "الصفحة الحالية (${currentPage + 1})"
                    } else {
                        "Current Page (${currentPage + 1})"
                    },
                    color = ScannerGlassPalette.TextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                SavePageActionRow(
                    icon = Icons.Default.Image,
                    title = if (isArabic) "حفظ الصفحة الحالية كصورة (JPG)" else "Save Current Page as JPG (Gallery)",
                    accent = ScannerGlassPalette.CyanGlow,
                    tag = "pdf_save_page_jpg",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val res = DevicePdfDiscovery.savePdfPageAsImageToGallery(
                                    context, pdfUri, currentPage, pdfEntry.title, asPng = false
                                )
                                scannerViewModel.postMessage(
                                    if (res != null) {
                                        if (isArabic) "تم حفظ الصفحة في المعرض ✓" else "Saved page to Gallery ✓"
                                    } else {
                                        if (isArabic) "تعذر حفظ الصورة" else "Unable to save image"
                                    }
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر حفظ الصورة" else "Unable to save image"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                SavePageActionRow(
                    icon = Icons.Default.Image,
                    title = if (isArabic) "حفظ الصفحة بدقة عالية (PNG)" else "Save Current Page as Lossless PNG",
                    accent = ScannerGlassPalette.VioletGlow,
                    tag = "pdf_save_page_png",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val res = DevicePdfDiscovery.savePdfPageAsImageToGallery(
                                    context, pdfUri, currentPage, pdfEntry.title, asPng = true
                                )
                                scannerViewModel.postMessage(
                                    if (res != null) {
                                        if (isArabic) "تم حفظ PNG في المعرض ✓" else "Saved PNG to Gallery ✓"
                                    } else {
                                        if (isArabic) "تعذر حفظ الصورة" else "Unable to save image"
                                    }
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر حفظ الصورة" else "Unable to save image"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                SavePageActionRow(
                    icon = Icons.Default.PictureAsPdf,
                    title = if (isArabic) "استخراج الصفحة الحالية كملف PDF" else "Save Current Page as Standalone PDF",
                    accent = ScannerGlassPalette.EmeraldGlow,
                    tag = "pdf_save_page_pdf",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val res = DevicePdfDiscovery.savePdfPagesAsStandalonePdf(
                                    context, pdfUri, listOf(currentPage), pdfEntry.title
                                )
                                scannerViewModel.postMessage(
                                    if (res != null) {
                                        if (isArabic) "تم حفظ الصفحة في Downloads/FluffyScans ✓" else "Saved PDF to Downloads/FluffyScans ✓"
                                    } else {
                                        if (isArabic) "تعذر حفظ الصفحة" else "Unable to save PDF"
                                    }
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر حفظ الصفحة" else "Unable to save PDF"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                if (bookmarkedPages.isNotEmpty()) {
                    SavePageActionRow(
                        icon = Icons.Default.Bookmark,
                        title = if (isArabic) {
                            "حفظ كل الصفحات المرجعية (${bookmarkedPages.size}) كـ PDF"
                        } else {
                            "Save All ${bookmarkedPages.size} Bookmarked Pages as PDF"
                        },
                        accent = ScannerGlassPalette.AmberGlow,
                        tag = "pdf_save_bookmarks_pdf",
                        onClick = {
                            showSaveSheet = false
                            isWorkingAction = true
                            scope.launch {
                                try {
                                    val res = DevicePdfDiscovery.savePdfPagesAsStandalonePdf(
                                        context, pdfUri, bookmarkedPages.toList(), pdfEntry.title
                                    )
                                    scannerViewModel.postMessage(
                                        if (res != null) {
                                            if (isArabic) "تم تصدير الصفحات المحفوظة ✓" else "Exported bookmarked pages ✓"
                                        } else {
                                            if (isArabic) "تعذر التصدير" else "Unable to export PDF"
                                        }
                                    )
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Exception) {
                                    scannerViewModel.postMessage(
                                        if (isArabic) "تعذر التصدير" else "Unable to export PDF"
                                    )
                                } finally {
                                    isWorkingAction = false
                                }
                            }
                        }
                    )
                }

                SavePageActionRow(
                    icon = Icons.Default.TextSnippet,
                    title = if (isArabic) "استخراج ونسخ نص الصفحة (OCR)" else "Extract & Copy Page Text (OCR)",
                    accent = ScannerGlassPalette.CyanGlow,
                    tag = "pdf_extract_page_ocr",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val bmp = getOrRenderPage(currentPage, 1600)
                                val ocr = if (bmp != null) {
                                    withContext(Dispatchers.Default) {
                                        runCatching { OfflineOcrAndBarcodeEngine.extractTextOffline(bmp).fullText }
                                            .getOrDefault("")
                                    }
                                } else ""
                                if (ocr.isBlank()) {
                                    scannerViewModel.postMessage(
                                        if (isArabic) "لم يتم العثور على نص واضح" else "No readable text detected on this page"
                                    )
                                } else {
                                    extractedOcrText = ocr
                                    showOcrSheet = true
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر استخراج النص" else "Unable to extract text"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                SavePageActionRow(
                    icon = Icons.Default.Share,
                    title = if (isArabic) "مشاركة هذه الصفحة" else "Share Current Page",
                    accent = ScannerGlassPalette.TextPrimary,
                    tag = "pdf_share_page",
                    onClick = {
                        showSaveSheet = false
                        isWorkingAction = true
                        scope.launch {
                            try {
                                val ok = DevicePdfDiscovery.shareSinglePdfPageImage(
                                    context = context,
                                    uri = pdfUri,
                                    pageIndex = currentPage,
                                    titleBase = pdfEntry.title,
                                    chooserTitle = if (isArabic) "مشاركة الصفحة" else "Share Page"
                                )
                                if (!ok) {
                                    scannerViewModel.postMessage(
                                        if (isArabic) "تعذر مشاركة الصفحة" else "Unable to share page"
                                    )
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                scannerViewModel.postMessage(
                                    if (isArabic) "تعذر مشاركة الصفحة" else "Unable to share page"
                                )
                            } finally {
                                isWorkingAction = false
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Go To Page Dialog
    if (showJumpPageDialog) {
        var pageInput by remember(currentPage) { mutableStateOf("${currentPage + 1}") }
        Dialog(
            onDismissRequest = { showJumpPageDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .imePadding()
                    .iosLiquidGlass(RoundedCornerShape(24.dp), glowAccent = true, fillAlpha = 0.94f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isArabic) "الانتقال إلى صفحة" else "Go to Page",
                    color = ScannerGlassPalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() }) pageInput = next
                    },
                    label = { Text("1 .. ${pageCount.coerceAtLeast(1)}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ScannerGlassPalette.VioletGlow,
                        unfocusedBorderColor = ScannerGlassPalette.SubtleStroke,
                        focusedTextColor = ScannerGlassPalette.TextPrimary,
                        unfocusedTextColor = ScannerGlassPalette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showJumpPageDialog = false }) {
                        Text(if (isArabic) "إلغاء" else "Cancel", color = ScannerGlassPalette.TextSecondary)
                    }
                    FluffyButton(
                        colors = ButtonDefaults.buttonColors(containerColor = ScannerGlassPalette.VioletGlow),
                        accentTint = ScannerGlassPalette.VioletGlow,
                        onClick = {
                            val parsed = pageInput.toIntOrNull()
                            if (parsed != null && pageCount > 0) {
                                jumpToPage((parsed - 1).coerceIn(0, pageCount - 1), animate = false)
                            }
                            showJumpPageDialog = false
                        }
                    ) {
                        val fg = ScannerGlassPalette.OnAccent
                        Text(if (isArabic) "انتقال" else "Jump", color = fg, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // OCR Copy Dialog
    if (showOcrSheet) {
        Dialog(
            onDismissRequest = { showOcrSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .imePadding()
                    .iosLiquidGlass(RoundedCornerShape(24.dp), glowAccent = true, fillAlpha = 0.94f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isArabic) "نص الصفحة ${currentPage + 1}" else "Page ${currentPage + 1} Text",
                    color = ScannerGlassPalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(14.dp))
                        .background(ScannerGlassPalette.FrostedCardDark)
                        .padding(12.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = extractedOcrText,
                            color = ScannerGlassPalette.TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluffyOutlinedButton(
                        onClick = { showOcrSheet = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isArabic) "إغلاق" else "Close", color = ScannerGlassPalette.TextSecondary)
                    }
                    FluffyOutlinedButton(
                        onClick = {
                            showOcrSheet = false
                            showAiFromOcr = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pdf_ocr_ai_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = ScannerGlassPalette.CyanGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "تلخيص AI" else "Free AI", color = ScannerGlassPalette.CyanGlow, fontWeight = FontWeight.Bold)
                    }
                    FluffyButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("PDF Page Text", extractedOcrText))
                            scannerViewModel.postMessage(if (isArabic) "تم نسخ النص ✓" else "Text copied ✓")
                            showOcrSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ScannerGlassPalette.CyanGlow),
                        accentTint = ScannerGlassPalette.CyanGlow,
                        modifier = Modifier.weight(1f)
                    ) {
                        val fg = ScannerGlassPalette.OnAccent
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isArabic) "نسخ" else "Copy", color = fg, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    com.example.ui.components.AiAssistantSheet(
        visible = showAiFromOcr,
        isDark = true,
        isArabic = isArabic,
        contextTitle = "${pdfEntry.title} (${if (isArabic) "ص ${currentPage + 1}" else "p.${currentPage + 1}"})",
        noteContextText = extractedOcrText,
        isPremium = isPremium,
        remainingFreeAiQuota = remainingFreeAiQuota,
        onConsumeAiQuota = onConsumeAiQuota,
        onRequestPremiumUpgrade = onRequestPremiumUpgrade,
        onDismiss = { showAiFromOcr = false }
    )
}

@Composable
private fun PdfRenderedPageCard(
    pdfKey: String,
    pageIndex: Int,
    rotationDeg: Int,
    colorFilter: ColorFilter?,
    isFocusMode: Boolean,
    strokes: List<PdfInkStroke> = emptyList(),
    isMarkupMode: Boolean = false,
    markupTool: PdfMarkupTool = PdfMarkupTool.HIGHLIGHTER,
    markupColorArgb: Long = 0xFFFACC15L,
    onCommitStroke: (PdfInkStroke) -> Unit = {},
    renderPage: suspend () -> Bitmap?
) {
    val rendered by produceState<Bitmap?>(initialValue = null, key1 = pdfKey, key2 = pageIndex) {
        value = renderPage()
    }
    val img = remember(rendered) {
        rendered?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    val cardRadius = if (isFocusMode) 8.dp else 14.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (img != null) {
                    val isQuarterTurn = (rotationDeg % 180) != 0
                    val ratio = if (isQuarterTurn) {
                        img.height.toFloat() / img.width.coerceAtLeast(1).toFloat()
                    } else {
                        img.width.toFloat() / img.height.coerceAtLeast(1).toFloat()
                    }.coerceIn(0.45f, 2.2f)
                    Modifier.aspectRatio(ratio)
                } else {
                    Modifier.height(420.dp)
                }
            )
            .shadow(if (isFocusMode) 2.dp else 10.dp, RoundedCornerShape(cardRadius))
            .clip(RoundedCornerShape(cardRadius))
            .background(Color.White.copy(alpha = 0.06f))
            .testTag("pdf_reader_page_$pageIndex"),
        contentAlignment = Alignment.Center
    ) {
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = "PDF Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = rotationDeg.toFloat()
                    }
            )
            if (isMarkupMode || strokes.isNotEmpty()) {
                PdfMarkupOverlayCanvas(
                    pageIndex = pageIndex,
                    strokes = strokes,
                    isMarkupActive = isMarkupMode,
                    activeTool = markupTool,
                    activeColorArgb = markupColorArgb,
                    onCommitStroke = onCommitStroke,
                    modifier = Modifier.matchParentSize()
                )
            }
        } else {
            CircularProgressIndicator(
                color = ScannerGlassPalette.CyanGlow,
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp
            )
        }
    }
}

@Composable
private fun ReaderDockActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag(tag)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            color = ScannerGlassPalette.TextPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SavePageActionRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(tag)
            .iosLiquidGlass(RoundedCornerShape(16.dp), glowAccent = false, fillAlpha = 0.95f)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            color = ScannerGlassPalette.TextPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Fade-to-iOS-27-Liquid-Glass optical backdrop sitting beneath floating navigation zones.
 * Smoothly blurs and dissolves scrolling PDF pages through a multi-stop atmospheric glass veil.
 */
@Composable
private fun FrostedNavigationBackdropScrim(
    isTop: Boolean,
    pageAmbientColor: Color,
    intensity: Float = 1f,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val effectiveDark = preset.isDark
    val animatedIntensity by animateFloatAsState(
        targetValue = intensity.coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "liquid_glass_fade_intensity"
    )
    val mistBase = if (effectiveDark) {
        lerp(preset.background, Color(0xFF060910), 0.35f)
    } else {
        lerp(preset.surface, Color.White, 0.35f)
    }
    val mistMid = lerp(preset.surface, pageAmbientColor, 0.18f)
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(30.dp, BlurredEdgeTreatment.Unbounded)
    } else {
        Modifier
    }

    Box(modifier = modifier.clipToBounds()) {
        // 1. GPU-blurred diffused iOS 27 Liquid Glass ambient orb refraction layer
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val yAnchor = if (isTop) h * 0.25f else h * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        preset.orb1.copy(alpha = (if (effectiveDark) 0.36f else 0.28f) * animatedIntensity),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, yAnchor),
                    radius = w * 0.45f
                ),
                center = Offset(w * 0.18f, yAnchor),
                radius = w * 0.45f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        preset.orb2.copy(alpha = (if (effectiveDark) 0.34f else 0.26f) * animatedIntensity),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, yAnchor),
                    radius = w * 0.48f
                ),
                center = Offset(w * 0.82f, yAnchor),
                radius = w * 0.48f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        pageAmbientColor.copy(alpha = 0.24f * animatedIntensity),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, yAnchor),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.50f, yAnchor),
                radius = w * 0.42f
            )
        }

        // 2. Smooth 5-stop optical fade into iOS 27 Liquid Glass
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = if (isTop) {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to mistBase.copy(alpha = (if (effectiveDark) 0.90f else 0.92f) * animatedIntensity),
                                0.36f to mistMid.copy(alpha = (if (effectiveDark) 0.64f else 0.68f) * animatedIntensity),
                                0.70f to mistMid.copy(alpha = 0.26f * animatedIntensity),
                                0.90f to mistMid.copy(alpha = 0.06f * animatedIntensity),
                                1.00f to Color.Transparent
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.10f to mistMid.copy(alpha = 0.06f * animatedIntensity),
                                0.32f to mistMid.copy(alpha = 0.28f * animatedIntensity),
                                0.64f to mistMid.copy(alpha = (if (effectiveDark) 0.68f else 0.72f) * animatedIntensity),
                                1.00f to mistBase.copy(alpha = (if (effectiveDark) 0.92f else 0.95f) * animatedIntensity)
                            )
                        )
                    }
                )
        )
    }
}

/**
 * Prominent Fluffy iOS 27 Liquid Glass surface for the PDF reader controls:
 * uses exact 95% opacity (5% transparency) for crisp readability over bright or dark PDF pages,
 * layered with convex dome highlight, chromatic prismatic edge refraction, and caustic bounce.
 */
@Composable
private fun Modifier.frostedReaderGlass(
    shape: Shape = CircleShape,
    glowAccent: Boolean = false,
    accentTint: Color? = null,
    elevation: Dp = 16.dp
): Modifier {
    val preset = LocalAppThemePreset.current
    val coloredBorders = LocalColoredContainerBorders.current
    val isDark = preset.isDark

    // Exact 5% transparency (95% opacity) for maximum button & text clarity
    val frostTopAlpha = 0.96f
    val frostMidAlpha = 0.95f
    val frostBotAlpha = 0.96f

    val topFill = lerp(preset.surfaceVariant, Color.White, if (isDark) 0.11f else 0.42f)
        .copy(alpha = frostTopAlpha)
    val midFill = lerp(preset.surface, preset.surfaceVariant, 0.38f)
        .copy(alpha = frostMidAlpha)
    val botFill = lerp(preset.surface, preset.background, 0.30f)
        .copy(alpha = frostBotAlpha)

    val milkyHazeAlpha = if (isDark) 0.08f else 0.22f

    val borderColors = when {
        glowAccent && coloredBorders -> listOf(
            Color.White.copy(alpha = if (isDark) 0.88f else 0.96f),
            preset.primary.copy(alpha = 0.78f),
            preset.secondary.copy(alpha = 0.62f),
            Color.White.copy(alpha = if (isDark) 0.44f else 0.62f)
        )
        coloredBorders -> listOf(
            Color.White.copy(alpha = if (isDark) 0.78f else 0.94f),
            preset.primary.copy(alpha = 0.40f),
            Color.White.copy(alpha = 0.20f),
            preset.tertiary.copy(alpha = 0.34f)
        )
        else -> listOf(
            Color.White.copy(alpha = if (isDark) 0.76f else 0.92f),
            Color.White.copy(alpha = 0.26f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.44f)
        )
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.38f),
            spotColor = Color.Black.copy(alpha = 0.52f)
        )
        .clip(shape)
        .drawBehind {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val maxDim = maxOf(w, h)

            // 1. 95%-opaque iOS 27 Liquid Glass body fill (5% transparency)
            drawRect(
                brush = Brush.verticalGradient(colors = listOf(topFill, midFill, botFill))
            )

            // 2. Diagonal satin glass diffusion sheen
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = milkyHazeAlpha),
                        Color.White.copy(alpha = milkyHazeAlpha * 0.25f),
                        Color.White.copy(alpha = milkyHazeAlpha * 0.55f)
                    ),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )

            // 3. Subtle chromatic accent tint inside the liquid glass lens
            if (accentTint != null) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentTint.copy(alpha = if (glowAccent) 0.22f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = maxDim * 0.72f
                    )
                )
            }

            // 4. Top-left 3D convex Liquid Glass specular dome reflection
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.22f else 0.40f),
                        Color.White.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.12f),
                    radius = maxDim * 0.65f
                )
            )

            // 5. Bottom-right internal caustic light bounce
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.12f else 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.80f, h * 0.88f),
                    radius = maxDim * 0.48f
                )
            )
        }
        .drawWithContent {
            drawContent()
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val outline = shape.createOutline(size, layoutDirection, this)
            val strokePx = if (glowAccent) 1.35.dp.toPx() else 1.1.dp.toPx()

            // Crisp outer occlusion rim so controls separate cleanly from bright PDF pages
            drawOutline(
                outline = outline,
                color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.16f),
                style = Stroke(width = strokePx * 1.45f)
            )

            // Specular & prismatic iOS 27 Liquid Glass rim
            drawOutline(
                outline = outline,
                brush = Brush.linearGradient(
                    colors = borderColors,
                    start = Offset.Zero,
                    end = Offset(w, h)
                ),
                style = Stroke(width = strokePx)
            )
        }
}
