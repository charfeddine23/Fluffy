package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.components.AppearanceCallbacks
import com.example.ui.components.NoteCard
import com.example.ui.components.SettingsDrawer
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppWallpaperStorageManager
import com.example.ui.theme.AppearanceCatalog
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.BackdropOrbMode
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.CardPreviewDensity
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.ThemeModeOption
import com.example.ui.theme.buildAppTypography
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
class AppearanceCustomizationTest {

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
    fun themeMode_resolvesSystemAmoledLightDarkAndCustomAccent() {
        val systemDarkResolved = AppearanceCatalog.resolveEffectiveTheme(
            context = app,
            selectedThemeId = AppThemeRegistry.defaultLight.id,
            themeMode = ThemeModeOption.SYSTEM,
            systemDark = true,
            useDynamicColor = false,
            customAccentArgb = 0L
        )
        assertTrue(systemDarkResolved.isDark)

        val systemLightResolved = AppearanceCatalog.resolveEffectiveTheme(
            context = app,
            selectedThemeId = AppThemeRegistry.defaultDark.id,
            themeMode = ThemeModeOption.SYSTEM,
            systemDark = false,
            useDynamicColor = false,
            customAccentArgb = 0L
        )
        assertFalse(systemLightResolved.isDark)

        val amoledResolved = AppearanceCatalog.resolveEffectiveTheme(
            context = app,
            selectedThemeId = AppThemeRegistry.defaultDark.id,
            themeMode = ThemeModeOption.AMOLED,
            systemDark = false,
            useDynamicColor = false,
            customAccentArgb = 0xFF10B981L
        )
        assertTrue(amoledResolved.isDark)
        assertEquals(Color(0xFF000000), amoledResolved.background)
        assertEquals(Color(0xFF10B981), amoledResolved.primary)
    }

    @Test
    fun typographyScale_scalesFontSizeAndLineHeightProportionally() {
        val base = buildAppTypography(
            fontFamily = AppFontCatalog.defaultFont.fontFamily,
            fontScale = 1.0f,
            lineHeightMultiplier = 1.0f
        )
        val scaled = buildAppTypography(
            fontFamily = AppFontCatalog.defaultFont.fontFamily,
            fontScale = 1.25f,
            lineHeightMultiplier = 1.3f
        )

        assertTrue(scaled.bodyLarge.fontSize.value > base.bodyLarge.fontSize.value)
        assertTrue(scaled.bodyLarge.lineHeight.value > base.bodyLarge.lineHeight.value * 1.5f)
        assertEquals(base.headlineLarge.fontSize.value * 1.25f, scaled.headlineLarge.fontSize.value, 0.05f)
    }

    @Test
    fun wallpaperStorage_copiesInternalFileAndClearsCleanly() = runBlocking {
        val sourceFile = File(app.cacheDir, "temp_wallpaper_source.jpg").apply {
            writeBytes(ByteArray(2048) { 0x42 })
        }
        try {
            val savedPath = AppWallpaperStorageManager.saveWallpaperFromUri(app, Uri.fromFile(sourceFile))
            assertNotNull(savedPath)
            val savedFile = File(savedPath!!)
            assertTrue(savedFile.exists())
            assertEquals(2048L, savedFile.length())

            AppWallpaperStorageManager.clearWallpaper(app)
            assertFalse(savedFile.exists())
        } finally {
            sourceFile.delete()
            AppWallpaperStorageManager.clearWallpaper(app)
        }
    }

    @Test
    fun appearanceSettings_persistAcrossViewModelRestartAndReset() {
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

        vm1.setThemeMode(ThemeModeOption.AMOLED, systemIsDark = false)
        vm1.setAppFontScale(1.25f)
        vm1.setLineHeightMultiplier(1.30f)
        vm1.setCardCornerStyle(CardCornerStyle.SOFT)
        vm1.setBackdropOrbMode(BackdropOrbMode.BREATHING)
        vm1.setWallpaperDimAlpha(0.70f)
        vm1.setWallpaperBlurEnabled(false)
        vm1.setCardPreviewDensity(CardPreviewDensity.COMPACT)
        vm1.setCardShowImagePreview(false)
        vm1.setCardShowChecklistPreview(false)
        vm1.setCardShowDateFooter(false)
        vm1.setCustomAccentArgb(0xFF10B981L)
        vm1.setReduceMotionEnabled(true)

        Thread.sleep(300L)

        val vm2 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val restored = vm2.appearanceConfig.value
        assertEquals(ThemeModeOption.AMOLED, restored.themeMode)
        assertEquals(1.25f, restored.appFontScale, 0.01f)
        assertEquals(1.30f, restored.lineHeightMultiplier, 0.01f)
        assertEquals(CardCornerStyle.SOFT, restored.cardCornerStyle)
        assertEquals(BackdropOrbMode.BREATHING, restored.backdropOrbMode)
        assertEquals(0.70f, restored.wallpaperDimAlpha, 0.01f)
        assertFalse(restored.wallpaperBlurEnabled)
        assertEquals(CardPreviewDensity.COMPACT, restored.cardPreviewDensity)
        assertFalse(restored.cardShowImagePreview)
        assertFalse(restored.cardShowChecklistPreview)
        assertFalse(restored.cardShowDateFooter)
        assertEquals(0xFF10B981L, restored.customAccentArgb)
        assertTrue(restored.reduceMotionEnabled)

        vm2.resetAppearanceToDefaults()
        val reset = vm2.appearanceConfig.value
        assertEquals(ThemeModeOption.DARK, reset.themeMode)
        assertEquals(1.0f, reset.appFontScale, 0.01f)
        assertEquals(CardCornerStyle.BALANCED, reset.cardCornerStyle)
        assertEquals(CardPreviewDensity.STANDARD, reset.cardPreviewDensity)
        assertTrue(reset.cardShowImagePreview)
        assertTrue(reset.cardShowChecklistPreview)
        assertTrue(reset.cardShowDateFooter)
        assertEquals(0L, reset.customAccentArgb)
        assertFalse(reset.reduceMotionEnabled)
    }

    @Test
    fun noteCard_respectsTitleOnlyDensityAndPreviewToggles() {
        val img = File(NoteImageStorageManager.imagesDir(app), "appearance_test_img.jpg").apply {
            writeBytes(ByteArray(1024) { 1 })
        }
        val checklistJson = ChecklistItem.listToJson(
            listOf(ChecklistItem(text = "Pack charger", isDone = false))
        )
        val note = NoteEntity(
            id = 99L,
            title = "Trip Packing Plan",
            content = "Remember passport and boarding pass\n![Photo](${img.absolutePath})",
            checklistJson = checklistJson,
            syncId = "appearance-99"
        )

        val minimalConfig = AppearanceConfig(
            cardCornerStyle = CardCornerStyle.SHARP,
            cardPreviewDensity = CardPreviewDensity.TITLE_ONLY,
            cardShowImagePreview = false,
            cardShowChecklistPreview = false,
            cardShowDateFooter = false
        )

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.ENGLISH,
                    LocalAppThemePreset provides AppThemeRegistry.defaultDark,
                    LocalAppearanceConfig provides minimalConfig
                ) {
                    NoteCard(
                        note = note,
                        isDark = true,
                        isArabic = false,
                        onClick = {},
                        onTogglePin = {},
                        onToggleFavorite = {},
                        onToggleChecklistItem = {},
                        onDelete = {}
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithText("Trip Packing Plan").assertIsDisplayed()
            composeRule.onNodeWithText("Remember passport and boarding pass").assertDoesNotExist()
            composeRule.onNodeWithText("Pack charger").assertDoesNotExist()
            composeRule.onNodeWithTag("note_card_image_preview_99", useUnmergedTree = true).assertDoesNotExist()
        } finally {
            img.delete()
        }
    }

    @Test
    fun settingsDrawer_appearancePage_displaysInteractiveControlsAndTriggersCallbacks() {
        var selectedThemeMode: ThemeModeOption? = null
        var selectedCorner: CardCornerStyle? = null
        var selectedOrb: BackdropOrbMode? = null
        var reduceMotionToggled = false
        var resetClicked = false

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
                        onSelectThemeMode = { selectedThemeMode = it },
                        onSelectCardCornerStyle = { selectedCorner = it },
                        onSelectBackdropOrbMode = { selectedOrb = it },
                        onToggleReduceMotion = { reduceMotionToggled = it },
                        onResetAppearance = { resetClicked = true }
                    )
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("appearance_live_preview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_tab_colors").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_tab_cards").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_tab_typography").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_tab_backdrop").assertIsDisplayed()

        composeRule.onNodeWithTag("theme_mode_amoled").performScrollTo().performClick()
        assertEquals(ThemeModeOption.AMOLED, selectedThemeMode)

        composeRule.onNodeWithTag("glass_intensity_clear").assertDoesNotExist()
        composeRule.onNodeWithTag("liquid_glass_buttons_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_liquid_glass_lab_button").assertDoesNotExist()

        // Switch to Cards & Layout tab
        composeRule.onNodeWithTag("appearance_tab_cards").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_layout_kanban").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_corner_soft").performScrollTo().performClick()
        assertEquals(CardCornerStyle.SOFT, selectedCorner)

        // Switch to Typography tab
        composeRule.onNodeWithTag("appearance_tab_typography").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_font_style_button").performScrollTo().assertIsDisplayed()

        // Switch to Backdrop & Navigation tab
        composeRule.onNodeWithTag("appearance_tab_backdrop").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_glass_dock_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("orb_mode_breathing").performScrollTo().performClick()
        assertEquals(BackdropOrbMode.BREATHING, selectedOrb)

        composeRule.onNodeWithTag("appearance_reduce_motion_switch").performScrollTo().performClick()
        assertTrue(reduceMotionToggled)

        composeRule.onNodeWithTag("appearance_reset_defaults_btn").performScrollTo().performClick()
        assertTrue(resetClicked)

        // Live preview remains pinned and can be collapsed
        composeRule.onNodeWithTag("appearance_preview_toggle").performClick()
        composeRule.waitForIdle()
    }
}
