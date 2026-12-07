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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.example.ui.glass.LIQUID_GLASS_LAB_AGSL_SRC
import com.example.ui.glass.LiquidGlassButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.LiquidGlassPillButton
import com.example.ui.glass.LocalLiquidGlassButtonsEnabled
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LiquidGlassLabConfig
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
    fun liquidGlassLab_agslShaderUniformsPersistAndResetCleanly() {
        // Verify all 4 new AGSL uniforms, safe SkSL literals, and shader math exist in shader source
        assertFalse(LIQUID_GLASS_LAB_AGSL_SRC.contains("1.0h"))
        assertTrue(LIQUID_GLASS_LAB_AGSL_SRC.contains("edgeProximity > 0.0001"))
        assertTrue(LIQUID_GLASS_LAB_AGSL_SRC.contains("uniform float uEdgeFalloff;"))
        assertTrue(LIQUID_GLASS_LAB_AGSL_SRC.contains("uniform float uLensZoom;"))
        assertTrue(LIQUID_GLASS_LAB_AGSL_SRC.contains("uniform float uRefractionCurve;"))
        assertTrue(LIQUID_GLASS_LAB_AGSL_SRC.contains("uniform float uDispersion;"))
        assertTrue(LIQUID_GLASS_LAB_AGSL_SRC.contains("pow(edgeProximity"))

        val defaults = LiquidGlassLabConfig()
        assertEquals(0.28f, defaults.edgeFalloff, 0.001f)
        assertEquals(1.04f, defaults.lensZoom, 0.001f)
        assertEquals(2.2f, defaults.refractionCurve, 0.001f)
        assertEquals(0.08f, defaults.chromaticDispersion, 0.001f)

        LocalDeviceStorageManager.saveSettingsSnapshot(
            app,
            FluffySettingsSnapshot(
                isDarkMode = true,
                isArabic = true,
                isGridView = true,
                isBiometricEnabled = false,
                selectedCategory = "ALL"
            )
        )

        val vm1 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        vm1.updateLiquidGlassLab {
            it.copy(
                enabled = true,
                cornerRadiusDp = 32f,
                blurIntensity = 28f,
                refractionStrength = 0.44f,
                specularRim = 0.72f,
                tintScrim = 0.24f,
                accentGlow = 0.50f,
                edgeFalloff = 0.45f,
                lensZoom = 1.12f,
                refractionCurve = 3.4f,
                chromaticDispersion = 0.21f
            )
        }
        assertTrue(vm1.appearanceConfig.value.liquidGlassLab.enabled)
        Thread.sleep(300L)

        val vm2 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        val restoredLab = vm2.appearanceConfig.value.liquidGlassLab
        assertTrue(restoredLab.enabled)
        assertEquals(32f, restoredLab.cornerRadiusDp, 0.01f)
        assertEquals(0.45f, restoredLab.edgeFalloff, 0.005f)
        assertEquals(1.12f, restoredLab.lensZoom, 0.005f)
        assertEquals(3.4f, restoredLab.refractionCurve, 0.01f)
        assertEquals(0.21f, restoredLab.chromaticDispersion, 0.005f)

        vm2.resetLiquidGlassLabDefaults()
        val afterReset = vm2.appearanceConfig.value.liquidGlassLab
        assertEquals(0.28f, afterReset.edgeFalloff, 0.001f)
        assertEquals(1.04f, afterReset.lensZoom, 0.001f)
        assertEquals(2.2f, afterReset.refractionCurve, 0.001f)
        assertEquals(0.08f, afterReset.chromaticDispersion, 0.001f)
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
    fun settingsDrawer_navigatesToLiquidGlassLab_showsNewOpticalSlidersAndNoSecondLiquidGlass() {
        var resetTriggered = false
        var latestLab = LiquidGlassLabConfig()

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
                    appearanceCallbacks = AppearanceCallbacks(
                        onUpdateLiquidGlassLab = { transform -> latestLab = transform(latestLab) },
                        onResetLiquidGlassLab = { resetTriggered = true }
                    )
                )
            }
        }

        composeRule.waitForIdle()
        // Old "Second Liquid Glass" and legacy glass toggles must never reappear
        composeRule.onNodeWithText("Second Liquid Glass").assertDoesNotExist()
        composeRule.onNodeWithTag("liquid_glass_buttons_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("glass_intensity_balanced").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_liquid_glass_lab_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("liquid_glass_lab_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_lab_preview_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_lab_master_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("lab_slider_edge_falloff").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_slider_lens_zoom").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_slider_refraction_curve").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_slider_chromatic_dispersion").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_lab_preview_stage").assertIsDisplayed()

        composeRule.onNodeWithTag("liquid_glass_lab_reset_btn").performScrollTo().performClick()
        assertTrue(resetTriggered)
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
    fun liquidGlassLab_whenEnabled_rendersAllGlassSurfacesButtonsDocksCardsAndEditorCleanly() {
        val activeLab = LiquidGlassLabConfig(
            enabled = true,
            cornerRadiusDp = 14f,
            blurIntensity = 22f,
            refractionStrength = 0.42f,
            specularRim = 0.72f,
            tintScrim = 0.24f,
            accentGlow = 0.48f,
            edgeFalloff = 0.48f,
            lensZoom = 1.12f,
            refractionCurve = 3.4f,
            chromaticDispersion = 0.24f
        )
        val appearance = AppearanceConfig(liquidGlassLab = activeLab)
        val sampleNote = NoteEntity(
            id = 99L,
            title = "Optical Lab Note",
            content = "Refraction test body",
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
                    LiquidGlassButton(
                        text = "Primary Glass",
                        onClick = {},
                        testTag = "lab_global_button"
                    )
                    LiquidGlassPillButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "Sparkle",
                        label = "Pill",
                        onClick = {},
                        testTag = "lab_global_pill"
                    )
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
        composeRule.onNodeWithTag("spotlight_search_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_global_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_global_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lab_global_pill").performScrollTo().assertIsDisplayed()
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
    fun overlaySurfacesAndGlobalButtons_remainUnaffectedWhenLiquidGlassLabEnabled() {
        var resolvedLabOverlayAlpha = 0f
        var resolvedSolidFallbackAlpha = 0f
        var globalButtonsEnabledUnderLab = true

        composeRule.setContent {
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                appearanceConfig = AppearanceConfig(
                    liquidGlassLab = LiquidGlassLabConfig(enabled = true, tintScrim = 0.08f)
                )
            ) {
                globalButtonsEnabledUnderLab = LocalLiquidGlassButtonsEnabled.current
                resolvedLabOverlayAlpha = com.example.ui.glass.liquidGlassOverlayContainerColor(
                    baseColor = Color(0xFF0F172A),
                    fallbackAlpha = 1f
                ).alpha
                LiquidGlassCard(
                    isDark = true,
                    isOverlaySurface = true,
                    testTag = "overlay_surface_card"
                ) {
                    Text("Overlay Dialog")
                }
            }

            val solidPreset = AppThemeRegistry.defaultDark.copy(group = com.example.ui.theme.AppThemeGroup.CLASSIC)
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides solidPreset,
                LocalAppearanceConfig provides AppearanceConfig(
                    liquidGlassLab = LiquidGlassLabConfig(enabled = false)
                )
            ) {
                resolvedSolidFallbackAlpha = com.example.ui.glass.liquidGlassOverlayContainerColor(
                    baseColor = Color.White,
                    fallbackAlpha = 0.98f
                ).alpha
            }
        }

        composeRule.waitForIdle()
        assertFalse(globalButtonsEnabledUnderLab)
        assertEquals(1f, resolvedLabOverlayAlpha, 0.001f)
        assertEquals(0.98f, resolvedSolidFallbackAlpha, 0.001f)
        composeRule.onNodeWithTag("overlay_surface_card").assertIsDisplayed()
    }

    @Test
    fun plusButtonAndBottomBanner_renderWithLabOpticalGlassAcrossAllFabStyles() {
        val activeLab = LiquidGlassLabConfig(
            enabled = true,
            cornerRadiusDp = 18f,
            blurIntensity = 20f,
            refractionStrength = 0.40f,
            specularRim = 0.78f,
            tintScrim = 0.20f,
            accentGlow = 0.45f,
            edgeFalloff = 0.45f,
            lensZoom = 1.08f,
            refractionCurve = 3.0f,
            chromaticDispersion = 0.22f
        )

        composeRule.setContent {
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                appearanceConfig = AppearanceConfig(liquidGlassLab = activeLab)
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
                                .height(260.dp)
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
        composeRule.onNodeWithTag("dock_add_checklist").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_voice").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_add_scan").assertIsDisplayed()

        // Verify each FAB style expands and renders its popped-out buttons cleanly under Lab Glass
        FabMenuStyle.entries.forEach { style ->
            val container = composeRule.onNodeWithTag("fab_style_box_${style.id}")
            container.performScrollTo()
            composeRule.waitForIdle()
            val plusButtons = composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("floating_new_note_button") and
                    androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fab_style_box_${style.id}"))
            )
            plusButtons[0].performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("action_new_note_btn") and
                    androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fab_style_box_${style.id}"))
            )[0].assertIsDisplayed()
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("action_collapse_dock_btn") and
                    androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fab_style_box_${style.id}"))
            )[0].assertIsDisplayed()
        }
    }
}
