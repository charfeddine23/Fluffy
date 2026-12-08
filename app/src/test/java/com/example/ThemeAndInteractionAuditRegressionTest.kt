package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.charfeddine.fluffy.scanner.ui.components.SignatureStudioDialog
import com.example.ui.components.FluffyTopBar
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.viewmodel.FluffyViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeAndInteractionAuditRegressionTest {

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
    fun topBarProfileButton_invokesOnOpenProfileOnClick() {
        var profileClicked = false
        val lightPreset = AppThemeRegistry.defaultLight

        composeRule.setContent {
            FluffyTheme(darkTheme = lightPreset.isDark, themePreset = lightPreset) {
                FluffyTopBar(
                    isDark = lightPreset.isDark,
                    isArabic = false,
                    isGridView = true,
                    searchQuery = "",
                    onSearchChange = {},
                    onOpenProfile = { profileClicked = true },
                    onToggleViewMode = {},
                    onOpenStats = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_profile_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue("Expected topbar_profile_button click to trigger onOpenProfile", profileClicked)
    }

    @Test
    fun toggleLanguage_cyclesThroughAllFourSupportedLanguages() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        vm.setAppLanguage(AppLanguage.ARABIC)
        assertEquals(AppLanguage.ARABIC, vm.appLanguage.value)

        vm.toggleLanguage()
        assertEquals(AppLanguage.FRENCH, vm.appLanguage.value)

        vm.toggleLanguage()
        assertEquals(AppLanguage.ENGLISH, vm.appLanguage.value)

        vm.toggleLanguage()
        assertEquals(AppLanguage.TAMAZIGHT, vm.appLanguage.value)

        vm.toggleLanguage()
        assertEquals(AppLanguage.ARABIC, vm.appLanguage.value)
    }

    @Test
    fun themesScreen_displaysLocalizedHeaderPerAppLanguage() {
        val darkPreset = AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ARABIC,
                LocalAppThemePreset provides darkPreset
            ) {
                ThemesScreen(
                    selectedThemeId = darkPreset.id,
                    isDark = darkPreset.isDark,
                    isArabic = true,
                    onSelectTheme = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("الثيمات").assertIsDisplayed()
    }

    @Test
    fun signatureStudioDialog_rendersActionButtonsWithinBounds() {
        composeRule.setContent {
            SignatureStudioDialog(
                visible = true,
                isArabic = false,
                savedSignatures = emptyList(),
                loadSignatureBitmap = { null },
                onSelectSavedSignature = {},
                onDeleteSignature = {},
                onCreateSignature = { _, _, _ -> },
                onDismiss = {}
            )
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("E-Signature Studio").assertIsDisplayed()
        val clearBounds = composeRule.onNodeWithText("Clear").performScrollTo().assertIsDisplayed().getBoundsInRoot()
        val closeBounds = composeRule.onNodeWithText("Close").performScrollTo().assertIsDisplayed().getBoundsInRoot()
        val saveBounds = composeRule.onNodeWithText("Save & Stamp").performScrollTo().assertIsDisplayed().getBoundsInRoot()

        assertTrue(clearBounds.right <= closeBounds.left + 8.dp)
        assertTrue(closeBounds.right <= saveBounds.left + 8.dp)
    }

    @Test
    fun biometricLockScreen_rendersCleanlyInLightPreset() {
        val lightPreset = AppThemeRegistry.defaultLight
        var triggered = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides lightPreset
            ) {
                BiometricLockScreen(
                    isDark = lightPreset.isDark,
                    isArabic = false,
                    onTriggerAuth = { triggered = true },
                    hasPasskeyFallback = true,
                    onVerifyPasskey = { false }
                )
            }
        }

        composeRule.waitForIdle()
        assertTrue(triggered)
        composeRule.onNodeWithTag("unlock_biometric_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_passkey_toggle_button").performScrollTo().assertIsDisplayed()
    }
}
