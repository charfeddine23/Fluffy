package com.example

import android.content.Context
import android.widget.ImageButton
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.GlassTint
import com.example.ui.components.SettingsDrawer
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassPill
import com.example.ui.glass.SecondLiquidGlassActivity
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SecondLiquidGlassTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun xmlGlassDrawablesLoadCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.glass_pill))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.glass_circle))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.tab_indicator))
    }

    @Test
    fun secondLiquidGlassActivityBindsThreeBlurViewsAndHandlesTabClicks() {
        val controller = Robolectric.buildActivity(SecondLiquidGlassActivity::class.java).setup()
        val activity = controller.get()

        val blurTarget = activity.findViewById<BlurTarget>(R.id.blurTarget)
        val miniPlayer = activity.findViewById<BlurView>(R.id.miniPlayerGlass)
        val tabBar = activity.findViewById<BlurView>(R.id.tabBarGlass)
        val searchCircle = activity.findViewById<BlurView>(R.id.searchCircleGlass)

        assertNotNull(blurTarget)
        assertNotNull(miniPlayer)
        assertNotNull(tabBar)
        assertNotNull(searchCircle)
        assertTrue(miniPlayer.clipToOutline)
        assertTrue(tabBar.clipToOutline)
        assertTrue(searchCircle.clipToOutline)

        val tabHome = activity.findViewById<TextView>(R.id.tabHome)
        val tabBrowse = activity.findViewById<TextView>(R.id.tabBrowse)
        assertNotNull(tabHome.background)
        assertNull(tabBrowse.background)

        tabBrowse.performClick()
        assertNull(tabHome.background)
        assertNotNull(tabBrowse.background)

        val playBtn = activity.findViewById<ImageButton>(R.id.miniPlayerPlayBtn)
        playBtn.performClick()
        controller.pause().stop().destroy()
    }

    @Test
    fun appearanceSettingsTogglesSecondLiquidGlassSwitch() {
        var secondGlassEnabled by mutableStateOf(false)

        composeRule.setContent {
            FluffyTheme(
                darkTheme = true,
                themePreset = AppThemeRegistry.defaultDark,
                secondLiquidGlassEnabled = secondGlassEnabled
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
                    isSecondLiquidGlassEnabled = secondGlassEnabled,
                    onToggleSecondLiquidGlass = { secondGlassEnabled = it },
                    initialSubPage = "APPEARANCE"
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("second_liquid_glass_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(secondGlassEnabled)
    }

    @Test
    fun composeSecondLiquidGlassBackdropPillsAndButtonsWorkAcrossModes() {
        var clicks = 0
        var darkMode by mutableStateOf(true)
        var selectedChip by mutableStateOf(true)

        composeRule.setContent {
            FluffyTheme(
                darkTheme = darkMode,
                themePreset = if (darkMode) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight,
                secondLiquidGlassEnabled = true
            ) {
                FrostedBackdrop(isDark = darkMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassPill(
                            isDark = darkMode,
                            isSelected = selectedChip,
                            tint = GlassTint.FROST,
                            onClick = {
                                selectedChip = !selectedChip
                                clicks++
                            },
                            testTag = "second_glass_pill"
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text("Home")
                            }
                        }
                        FluffyButton(
                            onClick = { clicks++ },
                            modifier = Modifier.testTag("second_glass_primary_btn")
                        ) {
                            Text("Save")
                        }
                        FluffyOutlinedButton(
                            onClick = { clicks++ },
                            modifier = Modifier.testTag("second_glass_outlined_btn")
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("second_glass_pill").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("second_glass_primary_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("second_glass_outlined_btn").assertIsDisplayed().performClick()

        darkMode = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("second_glass_primary_btn").assertIsDisplayed().performClick()
        assertEquals(4, clicks)
    }
}
