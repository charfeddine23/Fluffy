package com.charfeddine.fluffy.scanner

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.charfeddine.fluffy.scanner.data.model.ScanMode
import com.charfeddine.fluffy.scanner.ui.components.ScannerCutoutDimOverlay
import com.charfeddine.fluffy.scanner.ui.components.computeScanFrameBounds
import com.example.ui.theme.FluffyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScannerCutoutOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun computeScanFrameBounds_idCard_matchesIsoAspectRatioAndCenterOffset() {
        val bounds = computeScanFrameBounds(
            mode = ScanMode.ID_CARD,
            viewportWidth = 1000f,
            viewportHeight = 2000f,
            idGuideTopOffsetPx = 50f,
            idCornerRadiusPx = 36f,
            bookCornerRadiusPx = 44f,
            qrCornerRadiusPx = 44f
        )

        val expectedWidth = 860f
        val expectedHeight = expectedWidth / 1.586f
        assertEquals(expectedWidth, bounds.width, 0.01f)
        assertEquals(expectedHeight, bounds.height, 0.01f)
        assertEquals(70f, bounds.left, 0.01f)
        assertEquals((2000f - expectedHeight) * 0.5f - 50f, bounds.top, 0.01f)
        assertEquals(36f, bounds.cornerRadiusPx, 0.01f)
        assertTrue(bounds.left >= 0f && bounds.right <= 1000f)
        assertTrue(bounds.top >= 0f && bounds.bottom <= 2000f)
    }

    @Test
    fun computeScanFrameBounds_bookAndQr_matchExpectedViewfinderWindows() {
        val bookBounds = computeScanFrameBounds(
            mode = ScanMode.BOOK,
            viewportWidth = 1000f,
            viewportHeight = 2000f,
            idGuideTopOffsetPx = 50f,
            idCornerRadiusPx = 36f,
            bookCornerRadiusPx = 44f,
            qrCornerRadiusPx = 48f
        )
        assertEquals(60f, bookBounds.left, 0.01f)
        assertEquals(880f, bookBounds.width, 0.01f)
        assertEquals(320f, bookBounds.top, 0.01f)
        assertEquals(1160f, bookBounds.height, 0.01f)
        assertEquals(44f, bookBounds.cornerRadiusPx, 0.01f)

        val qrBounds = computeScanFrameBounds(
            mode = ScanMode.QR_BARCODE,
            viewportWidth = 1000f,
            viewportHeight = 2000f,
            idGuideTopOffsetPx = 50f,
            idCornerRadiusPx = 36f,
            bookCornerRadiusPx = 44f,
            qrCornerRadiusPx = 48f
        )
        assertEquals(640f, qrBounds.width, 0.01f)
        assertEquals(640f, qrBounds.height, 0.01f)
        assertEquals(180f, qrBounds.left, 0.01f)
        assertEquals(680f, qrBounds.top, 0.01f)
        assertEquals(48f, qrBounds.cornerRadiusPx, 0.01f)
    }

    @Test
    fun scannerCutoutDimOverlay_rendersAcrossAllModesAndPreservesHudClicks() {
        var capturedClicks = 0
        composeRule.setContent {
            FluffyTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ScannerCutoutDimOverlay(
                        activeMode = ScanMode.ID_CARD,
                        isEdgesLocked = true,
                        idGuideTopOffsetPx = 40f
                    )
                    Button(
                        onClick = { capturedClicks++ },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag("hud_shutter_proxy")
                    ) {
                        Text("Recto Verso")
                    }
                }
            }
        }

        composeRule.onNodeWithTag("scanner_cutout_dim_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Recto Verso").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_shutter_proxy").performClick()
        assertEquals(1, capturedClicks)
    }

    @Test
    fun scannerCutoutDimOverlay_rendersForBookAndQrModes() {
        composeRule.setContent {
            FluffyTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize().testTag("book_overlay")) {
                        ScannerCutoutDimOverlay(
                            activeMode = ScanMode.BOOK,
                            isEdgesLocked = false,
                            idGuideTopOffsetPx = 0f
                        )
                    }
                    Box(modifier = Modifier.fillMaxSize().testTag("qr_overlay")) {
                        ScannerCutoutDimOverlay(
                            activeMode = ScanMode.QR_BARCODE,
                            isEdgesLocked = false,
                            idGuideTopOffsetPx = 0f
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("book_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_overlay").assertIsDisplayed()
    }
}
