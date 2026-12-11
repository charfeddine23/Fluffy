package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.style.TextAlign
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioPlaybackController
import com.example.data.model.ChecklistItem
import com.example.data.model.FabMenuStyle
import com.example.data.model.NoteBacklinkCodec
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteTagExtractor
import com.example.data.model.NoteTemplatesCatalog
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.ui.components.AppearanceCallbacks
import com.example.ui.components.AudioPlayerCard
import com.example.ui.components.CompactNoteCard
import com.example.ui.components.FloatingGlassDock
import com.example.ui.components.FluffyBottomBar
import com.example.ui.components.FluffyTopBar
import com.example.ui.components.NoteExportSheet
import com.example.ui.components.NoteTemplatesDialog
import com.example.ui.components.PomodoroFocusBar
import com.example.ui.components.SettingsDrawer
import com.example.ui.components.SketchCanvasDialog
import com.example.ui.components.UnifiedWritingBottomBar
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.utils.NoteExportManager
import com.example.viewmodel.FluffyViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PowerFeaturesAndLiquidGlassLabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun noteTagExtractor_extractsArabicAndLatinTagsIgnoringHeadingsCodeAndHex() {
        val text = """
            # Weekly Plan Title
            Focus on #design and #مشروع_مهم today #0F172A #AABBCC
            ```kotlin
            val ignored = "#insideCode"
            ```
            Second line with #Design again and #android_ui
        """.trimIndent()

        val extracted = NoteTagExtractor.extractTagsFromText(text)
        assertEquals(listOf("design", "مشروع_مهم", "android_ui"), extracted)

        val n1 = NoteEntity(id = 1L, title = "Roadmap #work", content = "Details #design", syncId = "t1")
        val n2 = NoteEntity(id = 2L, title = "Sprint", content = "Launch #work #mobile", syncId = "t2")
        val n3 = NoteEntity(id = 3L, title = "Deleted", content = "#work", isDeleted = true, syncId = "t3")

        val allTags = NoteTagExtractor.collectAllTags(listOf(n1, n2, n3))
        assertEquals("work" to 2, allTags.first())
        assertTrue(NoteTagExtractor.hasTag(n1, "#Design"))
        assertFalse(NoteTagExtractor.hasTag(n2, "0F172A"))
    }

    @Test
    fun noteBacklinkCodec_resolvesOutgoingIncomingAndActiveAutocompleteQuery() {
        val target = NoteEntity(
            id = 10L,
            title = "Architecture Spec",
            content = "Core architecture details",
            syncId = "b10"
        )
        val source = NoteEntity(
            id = 11L,
            title = "Sprint Kickoff",
            content = "[[FLUFFY_PAGE_TITLE:Intro]]\nReview [[Architecture Spec]] and [[Missing Doc]]",
            syncId = "b11"
        )

        val outgoing = NoteBacklinkCodec.extractOutgoingLinks(source)
        assertEquals(listOf("Architecture Spec", "Missing Doc"), outgoing)

        val resolved = NoteBacklinkCodec.resolveLinkedNotes(outgoing, source.id, listOf(target, source))
        assertEquals(target, resolved.first { it.first == "Architecture Spec" }.second)
        assertEquals(null, resolved.first { it.first == "Missing Doc" }.second)

        val incoming = NoteBacklinkCodec.findIncomingBacklinks(target.id, target.title, listOf(target, source))
        assertEquals(listOf(source), incoming)

        val typed = "Need to check [[Arch"
        val queryMatch = NoteBacklinkCodec.extractActiveBacklinkQuery(typed, typed.length)
        assertNotNull(queryMatch)
        assertEquals("Arch", queryMatch!!.query)

        val candidates = NoteBacklinkCodec.filterCandidateNotes(queryMatch.query, source.id, listOf(target, source))
        assertEquals(listOf(target), candidates)
    }

    @Test
    fun noteExportManager_createsMarkdownAndLongImageCardFiles_andHandlesPdfSafely() = runBlocking {
        val pages = listOf("First paragraph with **bold** and #focus\n\n- Task A\n- Task B")
        val checklist = listOf(
            ChecklistItem(text = "Review specs", isDone = true),
            ChecklistItem(text = "Ship release", isDone = false)
        )

        val md = NoteExportManager.exportAsMarkdown(
            context = app,
            title = "Release Notes",
            pages = pages,
            checklist = checklist,
            isArabic = false
        )
        val pdf = NoteExportManager.exportAsPdf(
            context = app,
            title = "Release Notes",
            pages = pages,
            checklist = checklist,
            isArabic = false,
            tags = listOf("focus"),
            accentColorInt = 0xFF38BDF8.toInt()
        )
        val img = NoteExportManager.exportAsLongImageCard(
            context = app,
            title = "Release Notes",
            pages = pages,
            checklist = checklist,
            accentColorInt = 0xFF38BDF8.toInt(),
            isDark = true,
            isArabic = false,
            tags = listOf("focus")
        )

        try {
            assertNotNull(md)
            val mdContent = File(md!!.file.absolutePath).readText()
            assertTrue(mdContent.contains("# Release Notes"))
            assertTrue(mdContent.contains("- [x] Review specs"))
            assertTrue(mdContent.contains("- [ ] Ship release"))

            assertNotNull(img)
            assertTrue(img!!.file.length() > 100L)
            val decoded = android.graphics.BitmapFactory.decodeFile(img.file.absolutePath)
            assertNotNull(decoded)
            assertEquals(1080, decoded!!.width)
            decoded.recycle()

            // Robolectric JVM lacks native PDFium (PdfDocument throws "document is closed");
            // NoteExportManager.exportAsPdf must safely return null on Robolectric or a valid PDF on device.
            if (android.os.Build.FINGERPRINT != "robolectric") {
                assertNotNull(pdf)
                assertTrue(pdf!!.file.length() > 100L)
            } else if (pdf != null) {
                assertTrue(pdf.file.length() > 100L)
            }
        } finally {
            md?.file?.delete()
            pdf?.file?.delete()
            img?.file?.delete()
        }
    }

    @Test
    fun smartFiltersAndTemplates_workCorrectlyInViewModel() {
        LocalDeviceStorageManager.saveSettingsSnapshot(
            app,
            FluffySettingsSnapshot(
                isDarkMode = true,
                isArabic = false,
                appLanguageCode = AppLanguage.ENGLISH.code,
                isGridView = true,
                isBiometricEnabled = false,
                selectedCategory = "ALL"
            )
        )
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.setAppLanguage(AppLanguage.ENGLISH)

        vm.selectCategory("TAG:focus")
        assertEquals("TAG:focus", vm.selectedCategory.value)

        vm.selectCategory("SMART_OPEN_TASKS")
        assertEquals("SMART_OPEN_TASKS", vm.selectedCategory.value)

        val tpl = NoteTemplatesCatalog.allTemplates.first()
        vm.openNewNoteFromTemplate(tpl)
        val draft = vm.editingNote.value
        assertNotNull(draft)
        assertEquals(tpl.localizedTitle(AppLanguage.ENGLISH), draft!!.title)
        assertTrue(NotePagesCodec.decodeDraftPages(draft.content, draft.pagesJson).first().body.isNotBlank())
    }

    @Test
    fun settingsDrawer_appearancePage_omitsLiquidGlassControls() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides AppThemeRegistry.defaultDark,
                LocalAppearanceConfig provides AppearanceConfig()
            ) {
                SettingsDrawer(
                    isOpen = true,
                    onClose = {},
                    isDark = true,
                    isArabic = false,
                    isGridView = true,
                    isBiometricEnabled = false,
                    onToggleBiometric = {},
                    onLockAppNow = {},
                    onToggleTheme = {},
                    onToggleViewMode = {},
                    initialSubPage = "APPEARANCE",
                    appearanceConfig = AppearanceConfig(),
                    appearanceCallbacks = AppearanceCallbacks()
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Second Liquid Glass").assertDoesNotExist()
        composeRule.onNodeWithText("Liquid Glass").assertDoesNotExist()
        composeRule.onNodeWithTag("liquid_glass_buttons_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("glass_intensity_balanced").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_liquid_glass_lab_button").assertDoesNotExist()
    }

    @Test
    fun settingsDrawer_languageRow_navigatesToInDrawerLanguagePage() {
        var selectedLanguage = AppLanguage.ENGLISH
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides selectedLanguage,
                LocalAppThemePreset provides AppThemeRegistry.defaultDark,
                LocalAppearanceConfig provides AppearanceConfig()
            ) {
                SettingsDrawer(
                    isOpen = true,
                    onClose = {},
                    isDark = true,
                    isArabic = false,
                    isGridView = true,
                    isBiometricEnabled = false,
                    onToggleBiometric = {},
                    onLockAppNow = {},
                    onToggleTheme = {},
                    onToggleViewMode = {},
                    onSelectLanguage = { selectedLanguage = it },
                    appearanceConfig = AppearanceConfig(),
                    appearanceCallbacks = AppearanceCallbacks()
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_language_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_language_page").assertIsDisplayed()
        composeRule.onNodeWithTag("language_picker_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("language_option_ar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_en").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("language_option_ar").performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.ARABIC, selectedLanguage)

        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_language_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun powerFeatureDialogs_pomodoroSketchTemplatesExport_renderCleanly() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides AppThemeRegistry.defaultDark
            ) {
                PomodoroFocusBar(
                    isDark = true,
                    accentColor = Color(0xFFF59E0B),
                    textColor = Color.White,
                    metaColor = Color.Gray,
                    onClose = {}
                )
                NoteTemplatesDialog(
                    isDark = true,
                    accentColor = Color(0xFF38BDF8),
                    textColor = Color.White,
                    metaColor = Color.Gray,
                    onSelectTemplate = {},
                    onDismiss = {}
                )
                NoteExportSheet(
                    title = "Sample Note",
                    pages = listOf("Hello #tag"),
                    checklist = emptyList(),
                    isDark = true,
                    isArabic = false,
                    accentColor = Color(0xFF38BDF8),
                    textColor = Color.White,
                    metaColor = Color.Gray,
                    onSharePlainText = {},
                    onDismiss = {}
                )
                SketchCanvasDialog(
                    isDark = true,
                    accentColor = Color(0xFFA855F7),
                    onDismiss = {},
                    onSaveSketch = { _, _ -> }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pomodoro_focus_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("note_templates_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("note_export_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_canvas_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_close_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_undo_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_redo_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_clear_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_drawing_surface").assertIsDisplayed()
        val saveBtnNode = composeRule.onNodeWithTag("sketch_save_btn").assertIsDisplayed()
        val saveBounds = saveBtnNode.getBoundsInRoot()
        assertTrue(
            "Expected horizontal Insert pill without text wrapping, got ${saveBounds.width} x ${saveBounds.height}",
            saveBounds.width > saveBounds.height
        )
    }

    @Test
    fun coreSurfacesButtonsDocksCardsAndEditor_renderCleanly() {
        val appearance = AppearanceConfig()
        val sampleNote = NoteEntity(
            id = 99L,
            title = "Optical Lab Note",
            content = "Note card test body",
            syncId = "lab99"
        )
        val audioScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        val audioController = AudioPlaybackController(app, audioScope)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides AppThemeRegistry.defaultDark,
                LocalAppearanceConfig provides appearance
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FluffyTopBar(
                        isDark = true,
                        isArabic = false,
                        isGridView = true,
                        searchQuery = "",
                        onSearchChange = {},
                        onOpenProfile = {},
                        onToggleViewMode = {},
                        onOpenStats = {},
                        onOpenSettings = {},
                        onOpenSpotlight = {}
                    )
                    LiquidGlassCard(isDark = true, testTag = "lab_global_card") {
                        Text("Card")
                    }
                    FluffyButton(onClick = {}, modifier = Modifier.testTag("lab_fluffy_btn")) {
                        Text("Fluffy")
                    }
                    FluffyOutlinedButton(onClick = {}, modifier = Modifier.testTag("lab_fluffy_outlined")) {
                        Text("Outlined")
                    }
                    CompactNoteCard(
                        note = sampleNote,
                        isDark = true,
                        isArabic = false,
                        onClick = {}
                    )
                    PomodoroFocusBar(
                        isDark = true,
                        accentColor = Color(0xFF38BDF8),
                        textColor = Color.White,
                        metaColor = Color.Gray,
                        onClose = {}
                    )
                    AudioPlayerCard(
                        trackId = "track_1",
                        title = "Voice Memo",
                        filePathOrUri = "",
                        durationSec = 18,
                        byteSize = 4096L,
                        playbackController = audioController,
                        isDark = true,
                        isArabic = false,
                        modifier = Modifier.testTag("lab_audio_card")
                    )
                    UnifiedWritingBottomBar(
                        activeStyles = emptySet(),
                        currentAlignment = TextAlign.Start,
                        hasCustomStyle = false,
                        isDark = true,
                        isArabic = false,
                        accentColor = Color(0xFF38BDF8),
                        textColor = Color.White,
                        metaColor = Color.Gray,
                        pillFill = Color(0xFF1E293B),
                        onFormatAction = {},
                        onOpenAddMenu = {},
                        onCycleAlignment = {},
                        onOpenStyleSheet = {}
                    )
                    FloatingGlassDock(
                        isDark = true,
                        isArabic = false,
                        onNotes = {},
                        onScanner = {},
                        onSpotlight = {},
                        onVault = {},
                        onAddNote = {},
                        onAddChecklist = {},
                        onAddVoice = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_drawer_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("notes_sort_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("spotlight_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("stats_button").assertDoesNotExist()
        composeRule.onNodeWithTag("lab_global_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_fluffy_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_fluffy_outlined").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("compact_note_card_99").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pomodoro_focus_bar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_audio_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("editor_insert_add_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_btn").performScrollTo().assertIsDisplayed()
        audioController.release()
    }

    @Test
    fun plusButtonAndBottomBanner_renderAndExpandAcrossAllFabStyles() {
        composeRule.setContent {
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                appearanceConfig = AppearanceConfig()
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FloatingGlassDock(
                        isDark = true,
                        isArabic = false,
                        onNotes = {},
                        onScanner = {},
                        onSpotlight = {},
                        onVault = {},
                        onAddNote = {},
                        onAddChecklist = {},
                        onAddVoice = {}
                    )
                    FabMenuStyle.entries.forEach { style ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .testTag("fab_style_box_${style.id}")
                        ) {
                            FluffyBottomBar(
                                isDark = true,
                                isArabic = false,
                                onNewNote = {},
                                onNewChecklist = {},
                                onNewVoiceNote = {},
                                onOpenScanner = {},
                                fabMenuStyle = style
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_glass_dock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_add_note").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_checklist").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_voice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_scan").performScrollTo().assertIsDisplayed()

        FabMenuStyle.entries.forEach { style ->
            val plusButtons = composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("floating_new_note_button") and
                    androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fab_style_box_${style.id}"))
            )
            plusButtons[0].performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("action_new_note_btn") and
                    androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fab_style_box_${style.id}"))
            )[0].performScrollTo().assertIsDisplayed()
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("action_collapse_dock_btn") and
                    androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fab_style_box_${style.id}"))
            )[0].performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun sketchCanvasDialog_keepStyleDockAndPopoversWorkSmoothly() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides AppThemeRegistry.defaultDark,
                LocalAppearanceConfig provides AppearanceConfig()
            ) {
                SketchCanvasDialog(
                    isDark = true,
                    accentColor = Color(0xFF38BDF8),
                    onDismiss = {},
                    onSaveSketch = { _, _ -> }
                )
            }
        }

        composeRule.waitForIdle()
        val dialogBounds = composeRule.onNodeWithTag("sketch_canvas_dialog").assertIsDisplayed().getBoundsInRoot()
        val closeBounds = composeRule.onNodeWithTag("sketch_close_btn").assertIsDisplayed().getBoundsInRoot()
        val saveBounds = composeRule.onNodeWithTag("sketch_save_btn").assertIsDisplayed().getBoundsInRoot()
        val surfaceBounds = composeRule.onNodeWithTag("sketch_drawing_surface").assertIsDisplayed().getBoundsInRoot()
        composeRule.onNodeWithTag("sketch_paper_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_tool_eraser").assertIsDisplayed()
        val toolPenBounds = composeRule.onNodeWithTag("sketch_tool_pen").assertIsDisplayed().getBoundsInRoot()
        assertTrue(
            "Expected top bar close (${closeBounds.top}) and insert (${saveBounds.right}) inside dialog (${dialogBounds})",
            closeBounds.top >= dialogBounds.top && saveBounds.right <= dialogBounds.right
        )
        assertTrue(
            "Expected drawing canvas (${surfaceBounds.height}) to fit between top bar and bottom dock",
            surfaceBounds.top >= closeBounds.bottom && surfaceBounds.bottom <= toolPenBounds.top
        )
        assertTrue(
            "Expected bottom dock pen button (${toolPenBounds.bottom}) to fit inside dialog bounds (${dialogBounds.bottom})",
            toolPenBounds.bottom <= dialogBounds.bottom && toolPenBounds.top >= dialogBounds.top
        )
        composeRule.onNodeWithTag("sketch_tool_marker").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_tool_highlighter").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_color_size_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sketch_undo_btn").assertIsNotEnabled()

        // Toggle paper background popover
        composeRule.onNodeWithTag("sketch_paper_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sketch_paper_popover").assertIsDisplayed()

        // Toggle tool color & stroke size popover
        composeRule.onNodeWithTag("sketch_color_size_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sketch_tool_options_popover").assertIsDisplayed()

        // Switch to marker and draw a stroke on the canvas
        composeRule.onNodeWithTag("sketch_tool_marker").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sketch_drawing_surface").performTouchInput {
            swipe(
                start = androidx.compose.ui.geometry.Offset(centerX - 80f, centerY),
                end = androidx.compose.ui.geometry.Offset(centerX + 80f, centerY)
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sketch_undo_btn").assertIsEnabled()
        composeRule.onNodeWithTag("sketch_clear_btn").assertIsEnabled()

        composeRule.onNodeWithTag("sketch_undo_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sketch_undo_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("sketch_redo_btn").assertIsEnabled()

        composeRule.onNodeWithTag("sketch_redo_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sketch_undo_btn").assertIsEnabled()
    }
}
