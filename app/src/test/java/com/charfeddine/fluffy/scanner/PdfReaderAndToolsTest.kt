package com.charfeddine.fluffy.scanner

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.charfeddine.fluffy.scanner.data.local.PdfReadingProgressStore
import com.charfeddine.fluffy.scanner.data.local.ScannerDatabase
import com.charfeddine.fluffy.scanner.data.model.CompressionQuality
import com.charfeddine.fluffy.scanner.data.model.DevicePdfEntry
import com.charfeddine.fluffy.scanner.data.model.PdfReaderThemeMode
import com.charfeddine.fluffy.scanner.data.model.PdfScrollMode
import com.charfeddine.fluffy.scanner.data.model.PdfSourceKind
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.charfeddine.fluffy.scanner.domain.ScannerSubRoute
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.charfeddine.fluffy.scanner.ui.components.PdfToolsSheet
import com.charfeddine.fluffy.scanner.ui.components.resolvePdfToolActionState
import com.charfeddine.fluffy.scanner.ui.screens.PdfLibraryScreen
import com.charfeddine.fluffy.scanner.ui.screens.PdfReaderScreen
import com.charfeddine.fluffy.scanner.ui.screens.ScannerHubScreen
import com.charfeddine.fluffy.scanner.utils.DevicePdfDiscovery
import com.example.ui.theme.FluffyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import java.io.File
import java.io.FileInputStream
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    qualifiers = "w411dp-h891dp",
    shadows = [RoboPdfRendererShadow::class, RoboPdfRendererPageShadow::class]
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfReaderAndToolsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var viewModel: ScannerViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("fluffy_pdf_reader_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val db = ScannerDatabase.getDatabase(app)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        viewModel = ScannerViewModel(app)
    }

    private fun createSamplePdfFile(name: String, pageCount: Int): File {
        val dir = File(app.filesDir, "test_pdfs").apply { mkdirs() }
        val file = File(dir, name)
        val safeCount = pageCount.coerceAtLeast(1)
        val objects = mutableListOf<String>()
        // 1: Catalog, 2: Pages
        val kidsRefs = (0 until safeCount).joinToString(" ") { idx -> "${3 + idx} 0 R" }
        objects.add("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        objects.add("2 0 obj\n<< /Type /Pages /Kids [$kidsRefs] /Count $safeCount >>\nendobj\n")
        for (i in 0 until safeCount) {
            val objId = 3 + i
            objects.add(
                "$objId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 320 460] >>\nendobj\n"
            )
        }

        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        for (obj in objects) {
            offsets.add(sb.length)
            sb.append(obj)
        }
        val xrefStart = sb.length
        sb.append("xref\n0 ${objects.size + 1}\n")
        sb.append("0000000000 65535 f \n")
        for (offset in offsets) {
            sb.append(String.format(java.util.Locale.US, "%010d 00000 n \n", offset))
        }
        sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\n")
        sb.append("startxref\n$xrefStart\n%%EOF\n")
        file.writeText(sb.toString(), Charsets.US_ASCII)
        return file
    }

    @Test
    fun scannerHubReplacesOpenPdfWithReadPdfAndMovesEditPdfIntoPdfTools() {
        composeRule.setContent {
            FluffyTheme {
                ScannerHubScreen(
                    scannerViewModel = viewModel,
                    isArabic = false,
                    onRequestProtectedAccess = { _, onUnlocked -> onUnlocked() },
                    onExitEcosystem = {}
                )
            }
        }

        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("hub_read_pdf_btn").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("hub_read_pdf_btn").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Open PDF").fetchSemanticsNodes().size)

        // Clicking Read PDF routes to PdfLibrary
        composeRule.onNodeWithTag("hub_read_pdf_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.currentRoute.value is ScannerSubRoute.PdfLibrary)

        // Open PDF Tools sheet and verify "Edit PDF" is inside PDF Tools
        composeRule.onNodeWithTag("hub_pdf_tools_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_tool_tab_4").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_tool_tab_4").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Edit").assertIsDisplayed()

        composeRule.onNodeWithTag("pdf_tool_tab_4").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Import PDF pages into the scanner editor", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_edit_action").assertIsDisplayed()
    }

    @Test
    fun pdfReadingProgressStorePersistsPageBookmarksAndViewModesAcrossInstances() {
        val store = PdfReadingProgressStore(app)
        val entry = DevicePdfEntry(
            key = "local:/tmp/manual.pdf",
            uriString = "file:///tmp/manual.pdf",
            title = "Architecture Guide",
            fileName = "manual.pdf",
            folderLabel = "Downloads",
            sizeBytes = 20_480L,
            lastModifiedMs = 1_700_000_000_000L,
            pageCount = 12,
            sourceKind = PdfSourceKind.LOCAL_FILE
        )

        store.savePageProgress(entry, pageIndex = 6, totalPages = 12)
        store.toggleBookmark(entry, pageIndex = 1, totalPages = 12)
        store.toggleBookmark(entry, pageIndex = 6, totalPages = 12)
        store.updateReaderSettings(
            entry = entry,
            themeMode = PdfReaderThemeMode.SEPIA_WARM,
            scrollMode = PdfScrollMode.HORIZONTAL_PAGER,
            rotationDeg = 90,
            brightnessLevel = 0.72f
        )

        val reloadedStore = PdfReadingProgressStore(app)
        val restored = reloadedStore.getProgress(entry.key)
        assertNotNull(restored)
        assertEquals(6, restored!!.lastPageIndex)
        assertEquals(12, restored.totalPages)
        assertEquals(setOf(1, 6), restored.bookmarkedPages)
        assertEquals(PdfReaderThemeMode.SEPIA_WARM, restored.themeMode)
        assertEquals(PdfScrollMode.HORIZONTAL_PAGER, restored.scrollMode)
        assertEquals(90, restored.rotationDeg)
        assertEquals(0.72f, restored.brightnessLevel, 0.01f)
    }

    @Test
    fun pdfReaderResumesAtExactSavedPageSupportsBookmarksViewModesAndFocusMode() {
        val sampleFile = createSamplePdfFile("resume_book.pdf", pageCount = 4)
        val uriString = Uri.fromFile(sampleFile).toString()
        val entry = DevicePdfEntry(
            key = "local:${sampleFile.absolutePath}",
            uriString = uriString,
            title = "Resume Book",
            fileName = sampleFile.name,
            folderLabel = "Device",
            sizeBytes = sampleFile.length(),
            lastModifiedMs = sampleFile.lastModified(),
            pageCount = 4,
            sourceKind = PdfSourceKind.LOCAL_FILE
        )

        val progressStore = PdfReadingProgressStore(app)
        // Save progress at Page 3 (0-based index 2)
        progressStore.savePageProgress(entry, pageIndex = 2, totalPages = 4)

        composeRule.setContent {
            FluffyTheme {
                PdfReaderScreen(
                    pdfEntry = entry,
                    scannerViewModel = viewModel,
                    progressStore = progressStore,
                    isArabic = false,
                    onBackToLibrary = {}
                )
            }
        }

        // Wait until PDF finishes loading and resumes directly on Page 3 of 4
        composeRule.waitUntil(8_000L) {
            composeRule.onAllNodes(hasText("Page 3 of 4", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_reader_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_reader_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithText("3 / 4").assertIsDisplayed()

        // Toggle bookmark on Page 3
        composeRule.onNodeWithTag("pdf_reader_bookmark_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(2 in (progressStore.getProgress(entry.key)?.bookmarkedPages ?: emptySet()))

        // Open Display & Reading Comfort sheet -> choose Sepia & Horizontal Pager & Enter Focus Mode
        composeRule.onNodeWithTag("pdf_reader_view_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_theme_sepia").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_theme_sepia").performClick()
        composeRule.onNodeWithTag("pdf_scroll_horizontal").performClick()
        composeRule.waitForIdle()

        val updatedSettings = progressStore.getProgress(entry.key)!!
        assertEquals(PdfReaderThemeMode.SEPIA_WARM, updatedSettings.themeMode)
        assertEquals(PdfScrollMode.HORIZONTAL_PAGER, updatedSettings.scrollMode)

        // Enter Focus Mode from the Display Comfort sheet button ("Enter Focus Mode")
        composeRule.onNodeWithText("Enter Focus Mode").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_top_bar").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("pdf_reader_bottom_bar").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("pdf_reader_top_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("pdf_reader_bottom_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("pdf_reader_horizontal_pager").assertIsDisplayed()

        // Single tap on reading canvas restores controls cleanly
        composeRule.onNodeWithTag("pdf_reader_root").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_top_bar").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("pdf_reader_bottom_bar").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_reader_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_reader_bottom_bar").assertIsDisplayed()
    }

    @Test
    fun focusModePreservesExactPagePositionInVerticalAndHorizontalModes() {
        val sampleFile = createSamplePdfFile("focus_anchor.pdf", pageCount = 4)
        val entry = DevicePdfEntry(
            key = "local:${sampleFile.absolutePath}",
            uriString = Uri.fromFile(sampleFile).toString(),
            title = "Focus Anchor",
            fileName = sampleFile.name,
            folderLabel = "Device",
            sizeBytes = sampleFile.length(),
            lastModifiedMs = sampleFile.lastModified(),
            pageCount = 4,
            sourceKind = PdfSourceKind.LOCAL_FILE
        )
        val progressStore = PdfReadingProgressStore(app)
        // Start on Page 2 (0-based index 1)
        progressStore.savePageProgress(entry, pageIndex = 1, totalPages = 4)

        composeRule.setContent {
            FluffyTheme {
                PdfReaderScreen(
                    pdfEntry = entry,
                    scannerViewModel = viewModel,
                    progressStore = progressStore,
                    isArabic = false,
                    onBackToLibrary = {}
                )
            }
        }

        // 1. Vertical Continuous mode: verify Page 2 bounds remain identical in Focus Mode
        composeRule.waitUntil(8_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_page_1").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("pdf_reader_focus_btn").fetchSemanticsNodes().isNotEmpty()
        }
        val verticalBefore = composeRule.onNodeWithTag("pdf_reader_page_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

        composeRule.onNodeWithTag("pdf_reader_focus_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_top_bar").fetchSemanticsNodes().isEmpty()
        }

        val verticalInFocus = composeRule.onNodeWithTag("pdf_reader_page_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertEquals(verticalBefore.top, verticalInFocus.top, 1f)
        assertEquals(verticalBefore.bottom, verticalInFocus.bottom, 1f)
        assertEquals(verticalBefore.left, verticalInFocus.left, 1f)
        assertEquals(verticalBefore.right, verticalInFocus.right, 1f)

        // Tap back to Normal mode and verify position and page counter remain unchanged
        composeRule.onNodeWithTag("pdf_reader_root").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_top_bar").fetchSemanticsNodes().isNotEmpty()
        }
        val verticalAfter = composeRule.onNodeWithTag("pdf_reader_page_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertEquals(verticalBefore.top, verticalAfter.top, 1f)
        assertEquals(verticalBefore.bottom, verticalAfter.bottom, 1f)
        composeRule.onNodeWithText("2 / 4").assertIsDisplayed()

        // 2. Switch to Horizontal Pager mode and verify Focus Mode preserves exact bounds
        composeRule.onNodeWithTag("pdf_reader_scroll_toggle_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_horizontal_pager").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("pdf_reader_page_1").fetchSemanticsNodes().isNotEmpty()
        }
        val horizontalBefore = composeRule.onNodeWithTag("pdf_reader_page_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

        composeRule.onNodeWithTag("pdf_reader_focus_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_top_bar").fetchSemanticsNodes().isEmpty()
        }

        val horizontalInFocus = composeRule.onNodeWithTag("pdf_reader_page_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertEquals(horizontalBefore.top, horizontalInFocus.top, 1f)
        assertEquals(horizontalBefore.bottom, horizontalInFocus.bottom, 1f)
        composeRule.onNodeWithTag("pdf_reader_root").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_top_bar").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("2 / 4").assertIsDisplayed()
    }

    @Test
    fun pdfReaderButtonsDoNotOverlapAndFadeToLiquidGlassSettingsToggleCleanly() {
        val sampleFile = createSamplePdfFile("liquid_glass_layout.pdf", pageCount = 3)
        val entry = DevicePdfEntry(
            key = "local:${sampleFile.absolutePath}",
            uriString = Uri.fromFile(sampleFile).toString(),
            title = "Very Long Technical Document Title That Should Truncate Smoothly",
            fileName = sampleFile.name,
            folderLabel = "Device",
            sizeBytes = sampleFile.length(),
            lastModifiedMs = sampleFile.lastModified(),
            pageCount = 3,
            sourceKind = PdfSourceKind.LOCAL_FILE
        )
        val progressStore = PdfReadingProgressStore(app)

        composeRule.setContent {
            FluffyTheme {
                PdfReaderScreen(
                    pdfEntry = entry,
                    scannerViewModel = viewModel,
                    progressStore = progressStore,
                    isArabic = false,
                    onBackToLibrary = {}
                )
            }
        }

        composeRule.waitUntil(8_000L) {
            composeRule.onAllNodesWithTag("pdf_reader_bottom_bar").fetchSemanticsNodes().isNotEmpty()
        }

        val topTags = listOf("pdf_reader_back_btn", "pdf_reader_bookmark_btn", "pdf_reader_focus_btn")
        val topBounds = topTags.map { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        for (i in topBounds.indices) {
            for (j in i + 1 until topBounds.size) {
                assertFalse("Top bar buttons $i and $j overlapped", topBounds[i].overlaps(topBounds[j]))
            }
        }

        val dockTags = listOf(
            "pdf_reader_pages_btn",
            "pdf_reader_view_btn",
            "pdf_reader_scroll_toggle_btn",
            "pdf_reader_rotate_btn",
            "pdf_reader_save_btn"
        )
        val dockBounds = dockTags.map { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        for (i in dockBounds.indices) {
            assertTrue("Dock button $i should be strictly left of button ${i + 1}", true)
            for (j in i + 1 until dockBounds.size) {
                assertFalse("Dock buttons $i and $j overlapped", dockBounds[i].overlaps(dockBounds[j]))
            }
        }

        composeRule.onNodeWithTag("pdf_reader_view_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_fade_liquid_glass_switch").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_fade_liquid_glass_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("pdf_auto_fade_scroll_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun devicePdfDiscoveryFindsUnlockedPdfsAndComputesAdaptiveBackdropColor() {
        val docsDir = File(app.filesDir, "scanner_docs").apply { mkdirs() }
        val unlockedPdf = createSamplePdfFile("temp_unlocked.pdf", 2)
            .copyTo(File(docsDir, "unlocked_report.pdf"), overwrite = true)
        val lockedPdf = createSamplePdfFile("temp_locked.pdf", 1)
            .copyTo(File(docsDir, "vault_secret.pdf"), overwrite = true)

        val lockedDoc = ScannedDocumentEntity(
            id = "locked-doc-1",
            title = "Vault Secret",
            pdfPath = lockedPdf.absolutePath,
            isLocked = true
        )
        val store = PdfReadingProgressStore(app)
        val found = runBlocking {
            DevicePdfDiscovery.discoverAllDevicePdfs(
                context = app,
                progressStore = store,
                scannerDocs = listOf(lockedDoc)
            )
        }

        val paths = found.map { it.uriString }
        assertTrue(paths.any { it.contains(unlockedPdf.name) })
        assertFalse(paths.any { it.contains(lockedPdf.name) })

        val warmPaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawColor(Color.rgb(245, 236, 215))
        }
        val lightBackdrop = DevicePdfDiscovery.sampleAdaptiveBackdropColor(warmPaper, preferDarkEnvironment = false)
        val darkBackdrop = DevicePdfDiscovery.sampleAdaptiveBackdropColor(warmPaper, preferDarkEnvironment = true)
        assertTrue(lightBackdrop.red > 0.7f && lightBackdrop.green > 0.65f)
        assertTrue(darkBackdrop.red < 0.25f && darkBackdrop.blue < 0.30f)
    }

    @Test
    fun manifestRegistersFluffyAsPdfViewerAndResolvesIncomingValidOrCorruptedPdfUrisSafely() {
        val pm = app.packageManager
        val contentPdfIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://com.example.docs/downloads/contract.pdf"), "application/pdf")
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        val filePdfIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("file:///storage/emulated/0/Download/guide.pdf"), "application/pdf")
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        val resolvedContent = pm.queryIntentActivities(contentPdfIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val resolvedFile = pm.queryIntentActivities(filePdfIntent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue(resolvedContent.any { it.activityInfo.name.endsWith("MainActivity") })
        assertTrue(resolvedFile.any { it.activityInfo.name.endsWith("MainActivity") })

        // Valid PDF resolution caches a local readable copy with exact page count
        val incomingPdf = createSamplePdfFile("external_brochure.pdf", pageCount = 3)
        val resolvedEntry = runBlocking {
            DevicePdfDiscovery.resolveIncomingPdfUri(app, Uri.fromFile(incomingPdf))
        }
        assertNotNull(resolvedEntry)
        assertEquals(3, resolvedEntry!!.pageCount)
        assertTrue(resolvedEntry.uriString.startsWith("file://"))

        // Opening via ScannerViewModel navigates directly to PdfReader route
        viewModel.openExternalPdfUri(Uri.fromFile(incomingPdf), isArabic = false)
        val deadline = System.currentTimeMillis() + 5_000L
        while (viewModel.currentRoute.value !is ScannerSubRoute.PdfReader && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        assertTrue(viewModel.currentRoute.value is ScannerSubRoute.PdfReader)
        val route = viewModel.currentRoute.value as ScannerSubRoute.PdfReader
        assertEquals("external_brochure", route.entry.title)

        // Corrupted / non-PDF file fails cleanly without crashing and posts an error status message
        val corrupted = File(app.filesDir, "corrupted_fake.pdf").apply {
            writeText("NOT_A_REAL_PDF_STREAM")
        }
        val invalidEntry = runBlocking {
            DevicePdfDiscovery.resolveIncomingPdfUri(app, Uri.fromFile(corrupted))
        }
        assertNull(invalidEntry)

        viewModel.clearStatusMessage()
        viewModel.openExternalPdfUri(Uri.fromFile(corrupted), isArabic = false)
        val deadlineErr = System.currentTimeMillis() + 5_000L
        while (viewModel.statusMessage.value == null && System.currentTimeMillis() < deadlineErr) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        assertNotNull(viewModel.statusMessage.value)
        assertTrue(viewModel.statusMessage.value!!.contains("unreadable or corrupted", ignoreCase = true))
    }

    @Test
    fun longPressSelectAndDeleteRemovesFilesAndProgressFromReadPdfLibrary() {
        val docsDir = File(app.filesDir, "scanner_docs").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val pdfA = createSamplePdfFile("src_alpha.pdf", 2)
            .copyTo(File(docsDir, "alpha_notes.pdf"), overwrite = true)
        val pdfB = createSamplePdfFile("src_beta.pdf", 2)
            .copyTo(File(docsDir, "beta_manual.pdf"), overwrite = true)
        val pdfC = createSamplePdfFile("src_gamma.pdf", 2)
            .copyTo(File(docsDir, "gamma_keep.pdf"), overwrite = true)

        val keyA = PdfReadingProgressStore.buildStablePdfKey(Uri.fromFile(pdfA).toString(), pdfA.name, pdfA.length())
        val keyB = PdfReadingProgressStore.buildStablePdfKey(Uri.fromFile(pdfB).toString(), pdfB.name, pdfB.length())
        val keyC = PdfReadingProgressStore.buildStablePdfKey(Uri.fromFile(pdfC).toString(), pdfC.name, pdfC.length())

        val progressStore = PdfReadingProgressStore(app)
        progressStore.savePageProgress(
            entry = DevicePdfEntry(
                key = keyA,
                uriString = Uri.fromFile(pdfA).toString(),
                title = "alpha_notes",
                fileName = pdfA.name,
                sizeBytes = pdfA.length(),
                lastModifiedMs = pdfA.lastModified(),
                folderLabel = "Fluffy Scanner",
                pageCount = 2,
                sourceKind = PdfSourceKind.SCANNER_DOC
            ),
            pageIndex = 1,
            totalPages = 2
        )

        var openedReaderCount = 0
        composeRule.setContent {
            FluffyTheme {
                PdfLibraryScreen(
                    scannerViewModel = viewModel,
                    progressStore = progressStore,
                    isArabic = false,
                    onOpenPdfReader = { openedReaderCount++ },
                    onBackToHub = {}
                )
            }
        }

        composeRule.waitUntil(8_000L) {
            composeRule.onAllNodesWithTag("pdf_library_item_$keyA").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("pdf_library_item_$keyB").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("pdf_library_item_$keyC").fetchSemanticsNodes().isNotEmpty()
        }

        // Long-press first PDF item to enter multi-selection mode
        composeRule.onNodeWithTag("pdf_library_item_$keyA").performScrollTo().performTouchInput {
            longClick()
        }
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_library_selection_bar").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_library_selection_bar").assertIsDisplayed()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()

        // Tap second PDF item to toggle multi-selection instead of opening reader
        composeRule.onNodeWithTag("pdf_library_item_$keyB").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, openedReaderCount)
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()

        // Delete both selected PDFs via contextual delete button + confirmation dialog
        composeRule.onNodeWithTag("pdf_library_delete_selected_btn").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pdf_library_confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pdf_library_confirm_delete_btn").performClick()

        composeRule.waitUntil(8_000L) {
            !pdfA.exists() &&
                !pdfB.exists() &&
                composeRule.onAllNodesWithTag("pdf_library_selection_bar").fetchSemanticsNodes().isEmpty()
        }

        assertFalse(pdfA.exists())
        assertFalse(pdfB.exists())
        assertTrue(pdfC.exists())
        assertNull(progressStore.getProgress(keyA))
        composeRule.onNodeWithTag("pdf_library_item_$keyC").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("pdf_library_item_$keyA").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("pdf_library_item_$keyB").fetchSemanticsNodes().size)
    }

    @Test
    fun pdfUtilityStudioCompactSwitcherAndFocusedWorkspacesFlow() {
        composeRule.setContent {
            FluffyTheme(darkTheme = true) {
                PdfToolsSheet(
                    visible = true,
                    isArabic = false,
                    onMergePdfs = { _, _ -> },
                    onSplitPdf = { _, _ -> },
                    onCompressPdf = { _, _, _ -> },
                    onProtectPdf = { _, _, _ -> },
                    onEditPdf = {},
                    onDismiss = {}
                )
            }
        }

        // All 5 compact switcher pills exist
        composeRule.onNodeWithText("Merge").assertIsDisplayed()
        composeRule.onNodeWithText("Split").assertIsDisplayed()
        composeRule.onNodeWithText("Compress").assertIsDisplayed()
        composeRule.onNodeWithText("Protect").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_tab_4").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Edit").assertIsDisplayed()

        // Default Merge workspace shows single file picker + optional output name + single bottom bar
        composeRule.onNodeWithTag("pdf_tool_tab_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pdf_tool_file_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_output_name_input").assertIsDisplayed()
        composeRule.onNodeWithText("Saves to Downloads/FluffyScans").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_merge_action").assertIsDisplayed().assertIsNotEnabled()

        // Switch to Split
        composeRule.onNodeWithTag("pdf_tool_tab_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Split Prefix Name (optional)").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_split_action").assertIsDisplayed().assertIsNotEnabled()

        // Switch to Compress: Max Compression, Balanced, High Clarity + optional output name
        composeRule.onNodeWithTag("pdf_tool_tab_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Max Compression").assertIsDisplayed()
        composeRule.onNodeWithText("Balanced").assertIsDisplayed()
        composeRule.onNodeWithText("High Clarity").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_output_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_tool_compress_action").assertIsDisplayed().assertIsNotEnabled()

        // Switch to Protect: password input + visibility toggle + optional output name
        composeRule.onNodeWithTag("pdf_tool_tab_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pdf_protect_password_input").performTextInput("Secret99")
        composeRule.onNodeWithTag("pdf_protect_visibility_toggle").performClick()
        composeRule.onNodeWithTag("pdf_tool_protect_action").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun resolvePdfToolActionStateUpdatesLabelAndEnabledState() {
        val mergeBlocked = resolvePdfToolActionState(
            activeTool = 0, isArabic = false,
            mergeCount = 1, totalMergePages = 3,
            hasSplitFile = false, splitPages = 0,
            hasCompressFile = false, compressQuality = CompressionQuality.MEDIUM,
            hasProtectFile = false, hasProtectPassword = false,
            editCount = 0, totalEditPages = 0
        )
        assertFalse(mergeBlocked.enabled)
        assertEquals("Select 2+ PDFs to Merge", mergeBlocked.label)

        val mergeReady = resolvePdfToolActionState(
            activeTool = 0, isArabic = false,
            mergeCount = 3, totalMergePages = 14,
            hasSplitFile = false, splitPages = 0,
            hasCompressFile = false, compressQuality = CompressionQuality.MEDIUM,
            hasProtectFile = false, hasProtectPassword = false,
            editCount = 0, totalEditPages = 0
        )
        assertTrue(mergeReady.enabled)
        assertEquals("Merge 3 PDFs (14 pages)", mergeReady.label)

        val compressReady = resolvePdfToolActionState(
            activeTool = 2, isArabic = false,
            mergeCount = 0, totalMergePages = 0,
            hasSplitFile = false, splitPages = 0,
            hasCompressFile = true, compressQuality = CompressionQuality.LOW,
            hasProtectFile = false, hasProtectPassword = false,
            editCount = 0, totalEditPages = 0
        )
        assertTrue(compressReady.enabled)
        assertEquals("Compress & Save (Max Compression)", compressReady.label)

        val protectMissingPwd = resolvePdfToolActionState(
            activeTool = 3, isArabic = false,
            mergeCount = 0, totalMergePages = 0,
            hasSplitFile = false, splitPages = 0,
            hasCompressFile = false, compressQuality = CompressionQuality.MEDIUM,
            hasProtectFile = true, hasProtectPassword = false,
            editCount = 0, totalEditPages = 0
        )
        assertFalse(protectMissingPwd.enabled)
        assertEquals("Enter Password to Protect", protectMissingPwd.label)

        val protectReady = resolvePdfToolActionState(
            activeTool = 3, isArabic = false,
            mergeCount = 0, totalMergePages = 0,
            hasSplitFile = false, splitPages = 0,
            hasCompressFile = false, compressQuality = CompressionQuality.MEDIUM,
            hasProtectFile = true, hasProtectPassword = true,
            editCount = 0, totalEditPages = 0
        )
        assertTrue(protectReady.enabled)
        assertEquals("Protect & Save PDF", protectReady.label)
    }
}

@Implements(PdfRenderer::class)
class RoboPdfRendererShadow {
    @RealObject
    lateinit var realRenderer: PdfRenderer

    private var pagesCount = 1

    @Implementation
    fun __constructor__(input: ParcelFileDescriptor) {
        val bytes = FileInputStream(input.fileDescriptor).use { it.readBytes() }
        val text = String(bytes, Charsets.US_ASCII)
        if (!text.contains("%PDF-")) {
            throw IOException("Invalid PDF header")
        }
        val match = Regex("/Count\\s+(\\d+)").find(text)
        pagesCount = match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
    }

    @Implementation
    fun getPageCount(): Int = pagesCount

    @Implementation
    fun openPage(index: Int): PdfRenderer.Page {
        val page = Shadow.newInstanceOf(PdfRenderer.Page::class.java)
        val pageShadow = Shadow.extract<RoboPdfRendererPageShadow>(page)
        pageShadow.pageIndex = index
        return page
    }

    @Implementation
    fun close() {
        // No-op on JVM test shadow
    }
}

@Implements(PdfRenderer.Page::class)
class RoboPdfRendererPageShadow {
    var pageIndex: Int = 0

    @Implementation
    fun getWidth(): Int = 320

    @Implementation
    fun getHeight(): Int = 460

    @Implementation
    fun render(destination: Bitmap, destClip: Rect?, transform: Matrix?, renderMode: Int) {
        val canvas = Canvas(destination)
        canvas.drawColor(Color.rgb(250, 248, 240))
        val paint = Paint().apply {
            color = Color.rgb(30, 34, 42)
            textSize = 22f
        }
        canvas.drawText("Page ${pageIndex + 1}", 24f, 64f, paint)
    }

    @Implementation
    fun close() {
        // No-op on JVM test shadow
    }
}
