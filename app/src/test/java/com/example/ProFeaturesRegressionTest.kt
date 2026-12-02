package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.charfeddine.fluffy.scanner.data.model.PdfScrollMode
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.charfeddine.fluffy.scanner.ui.components.PdfInkStroke
import com.charfeddine.fluffy.scanner.ui.components.PdfMarkupTool
import com.charfeddine.fluffy.scanner.ui.components.PdfMarkupToolbar
import com.charfeddine.fluffy.scanner.ui.components.PdfTextSearchBar
import com.charfeddine.fluffy.scanner.ui.components.clearStrokesForPage
import com.charfeddine.fluffy.scanner.ui.components.findMatchesInCachedPdfText
import com.charfeddine.fluffy.scanner.ui.components.undoLastStrokeForPage
import com.example.audio.AudioPlaybackController
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.model.RichFormatAction
import com.example.data.model.RichTextCodec
import com.example.data.model.VaultItemEntity
import com.example.data.model.sortNotesList
import com.example.data.model.sortVaultItemsList
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.ui.components.AudioPlayerCard
import com.example.ui.components.BatchSelectionTopBar
import com.example.ui.components.CalendarAgendaView
import com.example.ui.components.EditorFindReplaceBar
import com.example.ui.components.EditorPageSnapshot
import com.example.ui.components.EditorUndoRedoController
import com.example.ui.components.FloatingGlassDock
import com.example.ui.components.FocusDeckView
import com.example.ui.components.KanbanBoardView
import com.example.ui.components.SlashCommandId
import com.example.ui.components.SlashCommandPalette
import com.example.ui.components.SmartStacksView
import com.example.ui.components.SpotlightCommandSheet
import com.example.ui.components.StatsBottomSheet
import com.example.ui.components.VaultKanbanBoardView
import com.example.ui.components.extractActiveSlashQuery
import com.example.ui.components.extractDocumentOutline
import com.example.ui.components.filterSlashCommands
import com.example.ui.components.findEditorMatches
import com.example.ui.components.removeSlashQueryFromSegment
import com.example.ui.components.replaceAllMatches
import com.example.ui.components.replaceSingleMatch
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.viewmodel.FluffyViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ProFeaturesRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleNotes(): List<NoteEntity> {
        val now = 1_760_000_000_000L
        return listOf(
            NoteEntity(
                id = 1L,
                title = "Beta Project",
                content = "# Intro\nWork milestones",
                category = "Work",
                isPinned = false,
                isFavorite = true,
                checklistJson = ChecklistItem.listToJson(
                    listOf(
                        ChecklistItem("c1", "Ship APK", true),
                        ChecklistItem("c2", "Verify tests", false)
                    )
                ),
                createdAt = now - 300_000L,
                updatedAt = now - 50_000L
            ),
            NoteEntity(
                id = 2L,
                title = "Alpha Idea",
                content = "Short idea note",
                category = "Ideas",
                isPinned = true,
                createdAt = now - 100_000L,
                updatedAt = now - 200_000L
            ),
            NoteEntity(
                id = 3L,
                title = "Voice Journal",
                content = "Evening audio recap\nExtended reflection paragraph",
                category = "Personal",
                audioDurationSec = 18,
                audioFilePath = "rec_3.m4a",
                reminderAt = now + 7_200_000L,
                createdAt = now - 20_000L,
                updatedAt = now - 10_000L
            )
        )
    }

    @Test
    fun smartSortAndViewModelPreferencesPersistAcrossRestart() {
        val notes = sampleNotes()
        val byTitle = sortNotesList(notes, NotesSortOrder.TITLE_ASC, respectPinnedFirst = false)
        assertEquals(listOf(2L, 1L, 3L), byTitle.map { it.id })

        val byChecklists = sortNotesList(notes, NotesSortOrder.MOST_CHECKLISTS, respectPinnedFirst = false)
        assertEquals(1L, byChecklists.first().id)

        val byOldest = sortNotesList(notes, NotesSortOrder.OLDEST_FIRST, respectPinnedFirst = false)
        assertEquals(listOf(1L, 2L, 3L), byOldest.map { it.id })

        val vaultItems = listOf(
            VaultItemEntity(id = "v1", title = "Zulu", literalContent = "short", byteSize = 10L, createdAt = 100L),
            VaultItemEntity(id = "v2", title = "Alpha", literalContent = "longer content", byteSize = 200L, createdAt = 200L)
        )
        val sortedVault = sortVaultItemsList(vaultItems, emptyMap(), NotesSortOrder.TITLE_ASC)
        assertEquals(listOf("v2", "v1"), sortedVault.map { it.id })

        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        LocalDeviceStorageManager.saveSettingsSnapshot(
            app,
            FluffySettingsSnapshot(
                isDarkMode = true,
                isArabic = false,
                isGridView = true,
                isBiometricEnabled = false,
                selectedCategory = "ALL"
            )
        )

        val vm1 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm1.setViewMode(NotesViewMode.KANBAN)
        vm1.setVaultViewMode(NotesViewMode.FOCUS_DECK)
        vm1.setNotesSortOrder(NotesSortOrder.TITLE_ASC)
        vm1.setVaultSortOrder(NotesSortOrder.LARGEST_SIZE)
        vm1.setFloatingGlassDockEnabled(true)
        Thread.sleep(300L)

        val vm2 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(NotesViewMode.KANBAN, vm2.viewMode.value)
        assertEquals(NotesViewMode.FOCUS_DECK, vm2.vaultViewMode.value)
        assertEquals(NotesSortOrder.TITLE_ASC, vm2.notesSortOrder.value)
        assertEquals(NotesSortOrder.LARGEST_SIZE, vm2.vaultSortOrder.value)
        assertTrue(vm2.isFloatingGlassDockEnabled.value)
    }

    @Test
    fun newViewModesAndPureVaultKanbanRenderWithoutInlineButtons() {
        val notes = sampleNotes()
        val preset = AppThemeRegistry.defaultDark
        val activeMode = mutableStateOf(NotesViewMode.KANBAN)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides preset,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (activeMode.value) {
                        NotesViewMode.KANBAN -> KanbanBoardView(
                            notes = notes,
                            selectedNoteIds = emptySet(),
                            isDark = true,
                            isArabic = false,
                            topPadding = 8.dp,
                            onNoteClick = {},
                            onNoteLongPress = {},
                            onChangeCategory = { _, _ -> }
                        )
                        NotesViewMode.CALENDAR -> CalendarAgendaView(
                            notes = notes,
                            selectedNoteIds = emptySet(),
                            isDark = true,
                            isArabic = false,
                            topPadding = 8.dp,
                            onNoteClick = {},
                            onNoteLongPress = {}
                        )
                        NotesViewMode.FOCUS_DECK -> FocusDeckView(
                            notes = notes,
                            selectedNoteIds = emptySet(),
                            isDark = true,
                            isArabic = false,
                            topPadding = 8.dp,
                            onNoteClick = {},
                            onNoteLongPress = {}
                        )
                        NotesViewMode.STACKS -> SmartStacksView(
                            notes = notes,
                            selectedNoteIds = emptySet(),
                            isDark = true,
                            isArabic = false,
                            topPadding = 8.dp,
                            onNoteClick = {},
                            onNoteLongPress = {}
                        )
                        else -> VaultKanbanBoardView(
                            items = listOf(VaultItemEntity(id = "vk1", title = "Secret Kanban", literalContent = "Body")),
                            metaMap = mapOf("vk1" to notes.first()),
                            selectedIds = emptySet(),
                            isDark = true,
                            isArabic = false,
                            topPadding = 8.dp,
                            onItemClick = {},
                            onItemLongPress = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_kanban").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_column_Ideas").assertIsDisplayed()

        activeMode.value = NotesViewMode.CALENDAR
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_calendar").assertIsDisplayed()

        activeMode.value = NotesViewMode.FOCUS_DECK
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_focus_deck").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_deck_next").assertIsDisplayed()

        activeMode.value = NotesViewMode.STACKS
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_stacks").assertIsDisplayed()

        activeMode.value = NotesViewMode.GRID // triggers VaultKanbanView branch above
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_notes_kanban").assertIsDisplayed()
        composeRule.onAllNodesWithTag("vault_delete_item_vk1").assertCountEquals(0)
        composeRule.onAllNodesWithTag("vault_export_item_vk1").assertCountEquals(0)
    }

    @Test
    fun archiveAndTrashScreensRenderPureCardsAndSupportBatchSelection() {
        val archived = listOf(sampleNotes().first().copy(id = 10L, isArchived = true, title = "Archived Report"))
        val trashed = listOf(sampleNotes().last().copy(id = 20L, isDeleted = true, deletedAt = System.currentTimeMillis(), title = "Trashed Memo"))
        val preset = AppThemeRegistry.defaultDark
        val showTrash = mutableStateOf(false)
        var unarchivedBatchCount = 0
        var restoredBatchCount = 0

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides preset,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                if (!showTrash.value) {
                    ArchiveScreen(
                        archivedNotes = archived,
                        isDark = true,
                        isArabic = false,
                        onOpenNote = {},
                        onUnarchiveNote = {},
                        onMoveToTrash = {},
                        onUnarchiveBatch = { unarchivedBatchCount = it.size },
                        onBack = {}
                    )
                } else {
                    TrashScreen(
                        trashedNotes = trashed,
                        isDark = true,
                        isArabic = false,
                        onRestoreNote = {},
                        onDeletePermanently = {},
                        onRestoreBatch = { restoredBatchCount = it.size },
                        onEmptyTrash = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("archive_note_card_10").assertIsDisplayed()
        composeRule.onNodeWithTag("archive_note_card_10").performTouchInput { down(center) }
        ShadowSystemClock.advanceBy(Duration.ofMillis(560))
        composeRule.mainClock.advanceTimeBy(560L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("archive_note_card_10").performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("batch_selection_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_archive_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, unarchivedBatchCount)

        showTrash.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trash_note_card_20").assertIsDisplayed()
        composeRule.onNodeWithTag("trash_note_card_20").performTouchInput { down(center) }
        ShadowSystemClock.advanceBy(Duration.ofMillis(560))
        composeRule.mainClock.advanceTimeBy(560L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trash_note_card_20").performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("batch_selection_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_restore_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, restoredBatchCount)
    }

    @Test
    fun spotlightDockAndStatsSheetInteractCleanly() {
        val preset = AppThemeRegistry.defaultDark
        val notes = sampleNotes()
        var scannerOpened = false
        val activeOverlay = mutableStateOf("dock")

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides preset,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (activeOverlay.value) {
                        "dock" -> FloatingGlassDock(
                            isDark = true,
                            isArabic = false,
                            onNotes = {},
                            onScanner = { scannerOpened = true },
                            onSpotlight = {},
                            onVault = {},
                            onAddNote = {},
                            onAddChecklist = {},
                            onAddVoice = {}
                        )
                        "stats" -> StatsBottomSheet(
                            notes = notes,
                            isDark = true,
                            isArabic = false,
                            vaultItemCount = 3,
                            onSelectCategoryFilter = {},
                            onDismiss = {}
                        )
                        else -> SpotlightCommandSheet(
                            isDark = true,
                            isArabic = false,
                            notes = notes,
                            archivedNotes = emptyList(),
                            vaultItems = listOf(VaultItemEntity(id = "v_spot", title = "Secret Key")),
                            vaultUnlocked = true,
                            scannedDocuments = listOf(ScannedDocumentEntity(id = "doc1", title = "Invoice Scan", pdfPath = "", pageCount = 1)),
                            onDismiss = {},
                            onOpenNote = {},
                            onOpenVaultItem = {},
                            onOpenScannedDocument = {},
                            onNewNote = {},
                            onNewChecklist = {},
                            onNewVoiceMemo = {},
                            onOpenScanner = { scannerOpened = true },
                            onOpenPdfStudio = {},
                            onOpenVault = {},
                            onOpenStats = {},
                            onOpenThemes = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_scanner_btn").performClick()
        assertTrue(scannerOpened)

        activeOverlay.value = "stats"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fluffy Insights 📊").assertIsDisplayed()

        activeOverlay.value = "spotlight"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spotlight_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("spotlight_search_input").performTextInput("Alpha Idea")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spotlight_result_note_2").assertIsDisplayed()
    }

    @Test
    fun editorProToolsUndoRedoFindReplaceOutlineSlashAndToggleBlockWork() {
        // Undo/Redo controller
        val s0 = EditorPageSnapshot("Title", listOf("Hello world"), listOf(""), 0)
        val controller = EditorUndoRedoController(s0)
        assertFalse(controller.canUndo)
        controller.recordChange(s0.copy(pages = listOf("Hello fluffy")))
        controller.recordChange(s0.copy(pages = listOf("Hello fluffy studio")))
        assertTrue(controller.canUndo)

        val undone = controller.undo()
        assertNotNull(undone)
        assertEquals("Hello fluffy", undone?.pages?.first())
        assertTrue(controller.canRedo)
        val redone = controller.redo()
        assertEquals("Hello fluffy studio", redone?.pages?.first())

        // Cross-page Find & Replace
        val pages = listOf("Fluffy notes are fast. fluffy!", "Second page with FLUFFY")
        val matches = findEditorMatches(pages, "fluffy")
        assertEquals(3, matches.size)
        val afterSingle = replaceSingleMatch(pages, matches.first(), "Obsidian")
        assertTrue(afterSingle[0].startsWith("Obsidian notes"))
        val (afterAll, count) = replaceAllMatches(pages, "fluffy", "Glass")
        assertEquals(3, count)
        assertFalse(afterAll.joinToString("\n").contains("fluffy", ignoreCase = true))

        // Document Outline extraction
        val outline = extractDocumentOutline(
            pages = listOf("# Heading 1\n## Subhead\n>>> Collapsible\n```\n# Ignored Inside Code\n```", "## Page 2 Section"),
            pageTitles = listOf("Cover", "Appendix"),
            isArabic = false
        )
        assertTrue(outline.any { it.isPageEntry && it.title == "Cover" })
        assertTrue(outline.any { it.level == 1 && it.title == "Heading 1" })
        assertTrue(outline.any { it.isToggleBlock && it.title == "Collapsible" })
        assertFalse(outline.any { it.title == "Ignored Inside Code" })

        // Slash query extraction, filtering & cleanup
        val slash = extractActiveSlashQuery("Start\n/tog", 10)
        assertNotNull(slash)
        assertEquals("tog", slash?.query)
        val filtered = filterSlashCommands("tog", isArabic = false)
        assertTrue(filtered.any { it.id == SlashCommandId.TOGGLE_BLOCK })
        val stripped = removeSlashQueryFromSegment("Start\n/tog", 0, emptyMap(), slash!!)
        assertEquals("Start\n", stripped.updatedPageText)
        assertEquals(TextRange(6), stripped.updatedSelection)

        // Toggle Block RichFormatAction
        val toggledResult = RichTextCodec.applyRichAction(TextFieldValue("Details"), RichFormatAction.TOGGLE_BLOCK)
        assertTrue(toggledResult.text.contains(">>> "))

        // UI checks for Find bar & Slash Palette
        val preset = AppThemeRegistry.defaultDark
        var pickedSlash: SlashCommandId? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalAppThemePreset provides preset) {
                Column {
                    EditorFindReplaceBar(
                        query = "test",
                        replaceText = "done",
                        matchCount = 2,
                        activeMatchIndex = 0,
                        isEditMode = true,
                        isDark = true,
                        isArabic = false,
                        accentColor = preset.primary,
                        textColor = Color.White,
                        metaColor = Color.Gray,
                        onQueryChange = {},
                        onReplaceTextChange = {},
                        onFindPrev = {},
                        onFindNext = {},
                        onReplaceOne = {},
                        onReplaceAll = {},
                        onClose = {}
                    )
                    SlashCommandPalette(
                        commands = filtered,
                        isDark = true,
                        isArabic = false,
                        accentColor = preset.primary,
                        textColor = Color.White,
                        onSelectCommand = { pickedSlash = it.id }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_find_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("slash_command_palette").assertIsDisplayed()
        composeRule.onNodeWithTag("slash_cmd_toggle_block").performClick()
        assertEquals(SlashCommandId.TOGGLE_BLOCK, pickedSlash)
    }

    @Test
    fun audioPlayerWaveformAndBookmarksPersistAndPdfReaderProToolsWork() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val controller = AudioPlaybackController(app, kotlinx.coroutines.MainScope())
        val trackKey = "track_test_key"
        LocalDeviceStorageManager.saveAudioBookmarks(app, trackKey, emptyList())

        composeRule.setContent {
            Column {
                AudioPlayerCard(
                    trackId = trackKey,
                    title = "Studio Recording",
                    filePathOrUri = trackKey,
                    durationSec = 45,
                    byteSize = 4096L,
                    playbackController = controller,
                    isDark = true,
                    isArabic = false
                )
                PdfTextSearchBar(
                    query = "invoice",
                    isIndexing = false,
                    scannedCount = 2,
                    totalPages = 2,
                    hits = findMatchesInCachedPdfText(
                        mapOf(0 to "Header line", 1 to "Total Invoice #99"),
                        "invoice"
                    ),
                    activeHitIndex = 0,
                    isArabic = false,
                    onQueryChange = {},
                    onRunSearch = {},
                    onPrevHit = {},
                    onNextHit = {},
                    onClose = {}
                )
                PdfMarkupToolbar(
                    activeTool = PdfMarkupTool.HIGHLIGHTER,
                    activeColorArgb = 0xFFFACC15L,
                    canUndo = true,
                    isArabic = false,
                    onSelectTool = {},
                    onSelectColor = {},
                    onUndo = {},
                    onClearPage = {},
                    onDone = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audio_waveform_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("audio_add_bookmark_btn").performClick()
        composeRule.waitForIdle()

        val savedBookmarks = LocalDeviceStorageManager.loadAudioBookmarks(app, trackKey)
        assertEquals(1, savedBookmarks.size)

        composeRule.onNodeWithTag("pdf_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_markup_toolbar").assertIsDisplayed()

        // PDF ink undo / clear + scroll mode TWO_PAGE check
        assertEquals(PdfScrollMode.TWO_PAGE, PdfScrollMode.fromId("two_page"))
        val strokesMap = mutableMapOf(
            0 to listOf(
                PdfInkStroke(listOf(Offset(0.1f, 0.1f), Offset(0.4f, 0.4f)), 0xFF38BDF8L, isHighlighter = false),
                PdfInkStroke(listOf(Offset(0.2f, 0.2f), Offset(0.5f, 0.5f)), 0xFFFACC15L, isHighlighter = true)
            )
        )
        assertTrue(undoLastStrokeForPage(strokesMap, 0))
        assertEquals(1, strokesMap[0]?.size)
        clearStrokesForPage(strokesMap, 0)
        assertNull(strokesMap[0])
    }
}
