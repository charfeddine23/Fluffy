package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.GlassTint
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.ui.components.EditorQuickMetaStrip
import com.example.ui.components.FluffyTopBar
import com.example.ui.screens.AuthWelcomeScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiPolishAndImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun topBarShowsActiveFilterBarStatusDotAndResetAllClearsFilters() {
        var selectedCategory by mutableStateOf("Work")
        var selectedFolderId by mutableStateOf<Long?>(42L)
        var sortOrder by mutableStateOf(NotesSortOrder.UPDATED_DESC)
        val darkObsidian = AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides darkObsidian,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                FluffyTopBar(
                    isDark = true,
                    isArabic = false,
                    searchQuery = "",
                    isGridView = true,
                    viewMode = NotesViewMode.GRID,
                    onSearchChange = {},
                    onOpenProfile = {},
                    onToggleLanguage = {},
                    onToggleViewMode = {},
                    onOpenSettings = {},
                    isCloudSignedIn = true,
                    sortOrder = sortOrder,
                    onSelectSortOrder = { sortOrder = it },
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    folders = listOf(NoteFolderEntity(id = 42L, name = "Sprint")),
                    selectedFolderId = selectedFolderId,
                    onSelectFolder = { selectedFolderId = it }
                )
            }
        }

        composeRule.onNodeWithTag("topbar_profile_status_dot", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("active_filter_chips_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("active_filter_category_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("active_filter_folder_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("active_filter_sort_pill").assertIsDisplayed()

        composeRule.onNodeWithTag("active_filter_reset_all_pill").performClick()
        composeRule.waitForIdle()

        assertEquals("ALL", selectedCategory)
        assertNull(selectedFolderId)
        assertEquals(NotesSortOrder.CUSTOM, sortOrder)
        composeRule.onNodeWithTag("active_filter_chips_bar").assertDoesNotExist()
    }

    @Test
    fun editorQuickMetaStripGroupsSecondaryProToolsBehindMoreToggle() {
        val darkObsidian = AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides darkObsidian,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                EditorQuickMetaStrip(
                    category = "General",
                    selectedTint = GlassTint.FROST,
                    wordCount = 24,
                    audioDurationSec = 0,
                    isFindOpen = false,
                    isDark = true,
                    isArabic = false,
                    accentColor = darkObsidian.primary,
                    textColor = Color.White,
                    metaColor = Color(0xFF94A3B8),
                    pillFill = Color(0x331E293B),
                    onOpenStyleSheet = {},
                    onToggleFind = {},
                    onOpenOutline = {},
                    onAddImage = {},
                    onOpenSketch = {},
                    onOpenTemplates = {},
                    onTogglePomodoro = {}
                )
            }
        }

        composeRule.onNodeWithTag("editor_add_image_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_meta_category_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_meta_style_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_find_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_sketch_chip").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_templates_chip").assertDoesNotExist()

        composeRule.onNodeWithTag("editor_more_tools_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editor_sketch_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("editor_templates_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("editor_pomodoro_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("editor_outline_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun authWelcomeShowsHighlightsAndPasswordStrengthMeterOnRegister() {
        val darkObsidian = AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides darkObsidian,
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppearanceConfig provides AppearanceConfig()
            ) {
                AuthWelcomeScreen(
                    isDark = true,
                    isArabic = false,
                    onToggleTheme = {},
                    onToggleLanguage = {},
                    onGoogleIdToken = {}
                )
            }
        }

        composeRule.onNodeWithTag("welcome_feature_highlights").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_register_now_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_password_strength_meter").assertDoesNotExist()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("auth_password_input")) and hasSetTextAction(),
            useUnmergedTree = true
        ).performScrollTo().performTextInput("Fluffy#2026")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_password_strength_meter").performScrollTo().assertIsDisplayed()
    }
}
