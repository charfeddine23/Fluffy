package com.example

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.SettingsDrawer
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.glass.LiquidGlassButton
import com.example.ui.glass.LiquidGlassDemoScreen
import com.example.ui.glass.LiquidGlassPillButton
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class LiquidGlassButtonsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun drawableXmlBorderResourceLoadsCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawable = ContextCompat.getDrawable(context, R.drawable.bg_liquid_glass_border)
        assertNotNull("Expected bg_liquid_glass_border XML layer-list drawable to resolve", drawable)
    }

    @Test
    fun liquidGlassButtonAndPillVariantsRenderAndInvokeClicks() {
        var primaryClicks = 0
        var pillClicks = 0

        composeRule.setContent {
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                liquidGlassButtonsEnabled = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassButton(
                        text = "Primary Liquid Glass",
                        onClick = { primaryClicks++ },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        testTag = "test_liquid_btn"
                    )

                    LiquidGlassPillButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share Glass",
                        label = "Share",
                        onClick = { pillClicks++ },
                        testTag = "test_liquid_pill"
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_liquid_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("test_liquid_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, primaryClicks)
        assertEquals(1, pillClicks)
    }

    @Test
    fun fluffyButtonAdaptsBetweenMaterialAndLiquidGlassModes() {
        var glassMode by mutableStateOf(false)
        var darkMode by mutableStateOf(false)
        var primaryClicks = 0
        var secondaryClicks = 0

        composeRule.setContent {
            FluffyTheme(
                darkTheme = darkMode,
                themePreset = if (darkMode) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight,
                liquidGlassButtonsEnabled = glassMode
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FluffyButton(
                        onClick = { primaryClicks++ },
                        modifier = Modifier.testTag("adaptive_primary_btn")
                    ) {
                        Text("Save Note")
                    }
                    FluffyOutlinedButton(
                        onClick = { secondaryClicks++ },
                        modifier = Modifier.testTag("adaptive_secondary_btn")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_primary_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("adaptive_secondary_btn").assertIsDisplayed().performClick()

        glassMode = true
        darkMode = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_primary_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("adaptive_secondary_btn").assertIsDisplayed().performClick()

        darkMode = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_primary_btn").assertIsDisplayed().performClick()

        assertEquals(3, primaryClicks)
        assertEquals(2, secondaryClicks)
    }

    @Test
    fun appearanceSettingsExposesOnlyLiquidGlassLabAndOmitsLegacyGlassControls() {
        var labConfig by mutableStateOf(com.example.ui.theme.LiquidGlassLabConfig())

        composeRule.setContent {
            val appearance = com.example.ui.theme.AppearanceConfig(liquidGlassLab = labConfig)
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                appearanceConfig = appearance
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
                    appearanceConfig = appearance,
                    appearanceCallbacks = com.example.ui.components.AppearanceCallbacks(
                        onUpdateLiquidGlassLab = { transform -> labConfig = transform(labConfig) }
                    )
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("liquid_glass_buttons_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("glass_intensity_clear").assertDoesNotExist()
        composeRule.onNodeWithTag("glass_intensity_balanced").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_liquid_glass_demo_button").assertDoesNotExist()

        composeRule.onNodeWithTag("settings_liquid_glass_lab_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("liquid_glass_lab_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_lab_master_switch").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(labConfig.enabled)
    }

    @Test
    fun liquidGlassDemoScreenSupportsThemeToggleAndButtons() {
        var isEnabled by mutableStateOf(true)
        var backClicks = 0

        composeRule.setContent {
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                liquidGlassButtonsEnabled = isEnabled
            ) {
                LiquidGlassDemoScreen(
                    isArabic = false,
                    isGloballyEnabled = isEnabled,
                    onToggleGlobal = { isEnabled = it },
                    onBack = { backClicks++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("liquid_glass_demo_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_demo_theme_toggle").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("liquid_glass_demo_primary_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(!isEnabled)

        composeRule.onNodeWithTag("liquid_glass_demo_icon_pill").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("liquid_glass_demo_label_pill").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("liquid_glass_demo_back_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, backClicks)
    }

    @Test
    fun liquidGlassButtonsHarmonizeAcrossAllThemePresetsAndModes() {
        var presetIndex by mutableStateOf(0)
        var coloredBorders by mutableStateOf(true)
        var clicks = 0

        val representativeThemes = listOf(
            AppThemeRegistry.defaultDark,
            AppThemeRegistry.defaultLight,
            AppThemeRegistry.allThemes.first { it.id == "solarized_light" },
            AppThemeRegistry.allThemes.first { it.id == "gruvbox_light" },
            AppThemeRegistry.allThemes.first { it.id == "monokai_pro" },
            AppThemeRegistry.allThemes.first { it.id == "cyber_neon_liquid" },
            AppThemeRegistry.allThemes.first { it.id == "amber_mercury_glass" }
        )

        composeRule.setContent {
            val activePreset = representativeThemes[presetIndex]
            FluffyTheme(
                darkTheme = activePreset.isDark,
                themePreset = activePreset,
                coloredContainerBorders = coloredBorders,
                liquidGlassButtonsEnabled = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        text = activePreset.name,
                        onClick = { clicks++ },
                        accentTint = activePreset.primary,
                        testTag = "multi_theme_glass_btn"
                    )
                    LiquidGlassPillButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = activePreset.name,
                        label = "Pill",
                        onClick = { clicks++ },
                        accentTint = activePreset.tertiary,
                        testTag = "multi_theme_pill_btn"
                    )
                    FluffyButton(
                        onClick = { clicks++ },
                        modifier = Modifier.testTag("multi_theme_fluffy_btn")
                    ) {
                        Text("Primary")
                    }
                    FluffyOutlinedButton(
                        onClick = { clicks++ },
                        modifier = Modifier.testTag("multi_theme_outlined_btn")
                    ) {
                        Text("Secondary")
                    }
                }
            }
        }

        for (i in representativeThemes.indices) {
            for (bordersOn in listOf(true, false)) {
                presetIndex = i
                coloredBorders = bordersOn
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("multi_theme_glass_btn").assertIsDisplayed().performClick()
                composeRule.onNodeWithTag("multi_theme_pill_btn").assertIsDisplayed().performClick()
                composeRule.onNodeWithTag("multi_theme_fluffy_btn").assertIsDisplayed().performClick()
                composeRule.onNodeWithTag("multi_theme_outlined_btn").assertIsDisplayed().performClick()
            }
        }

        assertEquals(representativeThemes.size * 2 * 4, clicks)
    }
}
