package com.example

import android.Manifest
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows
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
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NotesViewMode
import com.example.data.model.VaultItemEntity
import com.example.ui.screens.VaultScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class VaultScreenParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItems(): Pair<List<VaultItemEntity>, Map<String, NoteEntity>> {
        val now = System.currentTimeMillis()
        val item1 = VaultItemEntity(
            id = "v_pinned",
            title = "Pinned Secret",
            literalContent = "Alpha secret content",
            fileName = "",
            mimeType = "text/plain; charset=utf-8",
            localFilePath = "",
            byteSize = 32L,
            sha256 = "sha1",
            createdAt = now - 60_000L,
            isImmutable = true
        )
        val item2 = VaultItemEntity(
            id = "v_checklist",
            title = "Secret Checklist",
            literalContent = "Task one",
            fileName = "",
            mimeType = "text/plain; charset=utf-8",
            localFilePath = "",
            byteSize = 32L,
            sha256 = "sha2",
            createdAt = now - 120_000L,
            isImmutable = true
        )
        val meta1 = NoteEntity(
            id = 0L,
            title = "Pinned Secret",
            content = "Alpha secret content",
            category = "Personal",
            isPinned = true,
            isFavorite = false,
            reminderAt = now + 3_600_000L,
            syncId = item1.id,
            createdAt = item1.createdAt,
            updatedAt = item1.createdAt
        )
        val meta2 = NoteEntity(
            id = 0L,
            title = "Secret Checklist",
            content = "Task one",
            category = "Work",
            isPinned = false,
            isFavorite = true,
            checklistJson = ChecklistItem.listToJson(
                listOf(ChecklistItem(id = "c1", text = "Verify backup", isDone = false))
            ),
            syncId = item2.id,
            createdAt = item2.createdAt,
            updatedAt = item2.createdAt
        )
        return listOf(item1, item2) to mapOf(item1.id to meta1, item2.id to meta2)
    }

    @Test
    fun vaultScreenHasNoAddFabAndSupportsSearchAndCategoryFiltering() {
        val (items, metaMap) = sampleItems()
        composeRule.setContent {
            VaultScreen(
                vaultItems = items,
                isDark = true,
                isArabic = false,
                vaultNoteMetaMap = metaMap,
                onExportItemToUri = { _, _ -> },
                onBack = {}
            )
        }

        composeRule.waitForIdle()
        // Explicitly verify there is NO + FAB / bottom creation dock in Vault
        composeRule.onAllNodesWithTag("morphing_action_dock").assertCountEquals(0)
        composeRule.onAllNodesWithTag("action_new_note_btn").assertCountEquals(0)

        // Filter by Favorites chip
        composeRule.onNodeWithTag("category_chip_FAVORITES").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("vault_card_v_pinned").assertCountEquals(0)
        composeRule.onNodeWithTag("vault_card_v_checklist").assertIsDisplayed()

        // Filter by Reminders chip
        composeRule.onNodeWithTag("category_chip_REMINDERS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_card_v_pinned").assertIsDisplayed()
        composeRule.onAllNodesWithTag("vault_card_v_checklist").assertCountEquals(0)

        // Back to ALL and test search + empty filter message
        composeRule.onNodeWithTag("category_chip_ALL").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_search_text_field").performTextInput("zzzz_nomatch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_empty_filter_message").assertIsDisplayed()

        // Clear search restores both items
        composeRule.onNodeWithTag("vault_search_clear").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_card_v_pinned").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_card_v_checklist").assertIsDisplayed()
    }

    @Test
    fun longPressOpensContextualTopBarAndSupportsPinFavoriteReminderAndDismiss() {
        Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val (items, initialMeta) = sampleItems()
        var metaMapState by mutableStateOf(initialMeta)
        var toggledPinId = ""
        var toggledFavoriteId = ""
        var reminderSetMillis = -1L

        composeRule.setContent {
            VaultScreen(
                vaultItems = items,
                isDark = true,
                isArabic = false,
                vaultNoteMetaMap = metaMapState,
                onTogglePinItem = { item ->
                    toggledPinId = item.id
                    val prev = metaMapState[item.id]!!
                    metaMapState = metaMapState + (item.id to prev.copy(isPinned = !prev.isPinned))
                },
                onToggleFavoriteItem = { item ->
                    toggledFavoriteId = item.id
                    val prev = metaMapState[item.id]!!
                    metaMapState = metaMapState + (item.id to prev.copy(isFavorite = !prev.isFavorite))
                },
                onSetItemReminder = { _, millis ->
                    reminderSetMillis = millis
                },
                onExportItemToUri = { _, _ -> },
                onBack = {}
            )
        }

        composeRule.waitForIdle()

        // Stationary 500ms+ long-press on v_checklist triggers contextual top bar
        composeRule.onNodeWithTag("vault_card_v_checklist").performTouchInput {
            down(center)
        }
        ShadowSystemClock.advanceBy(Duration.ofMillis(560))
        composeRule.mainClock.advanceTimeBy(560L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_card_v_checklist").performTouchInput {
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vault_contextual_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_pin").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_favorite").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_reminder").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_move_to_notes").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_edit").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_export").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vault_popup_delete").performScrollTo().assertIsDisplayed()

        // Explicitly verify Vault cards are clean and contain ZERO inline action buttons
        composeRule.onAllNodesWithTag("vault_favorite_item_v_pinned").assertCountEquals(0)
        composeRule.onAllNodesWithTag("vault_edit_item_v_pinned").assertCountEquals(0)
        composeRule.onAllNodesWithTag("vault_move_to_notes_v_pinned").assertCountEquals(0)
        composeRule.onAllNodesWithTag("vault_export_item_v_pinned").assertCountEquals(0)
        composeRule.onAllNodesWithTag("vault_delete_item_v_pinned").assertCountEquals(0)

        // Tap Pin in contextual bar
        composeRule.onNodeWithTag("vault_popup_pin").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("v_checklist", toggledPinId)
        composeRule.onAllNodesWithTag("vault_contextual_top_bar").assertCountEquals(0)

        // Open contextual bar via long-press on v_pinned -> tap Favorite and verify
        composeRule.onNodeWithTag("vault_card_v_pinned").performTouchInput {
            down(center)
        }
        ShadowSystemClock.advanceBy(Duration.ofMillis(560))
        composeRule.mainClock.advanceTimeBy(560L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_card_v_pinned").performTouchInput {
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vault_popup_favorite").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("v_pinned", toggledFavoriteId)

        // Open contextual bar again -> open Reminder dialog -> pick 1h & confirm
        composeRule.onNodeWithTag("vault_card_v_pinned").performTouchInput {
            down(center)
        }
        ShadowSystemClock.advanceBy(Duration.ofMillis(560))
        composeRule.mainClock.advanceTimeBy(560L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_card_v_pinned").performTouchInput {
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vault_popup_reminder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("note_reminder_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_quick_1h").performClick()
        composeRule.onNodeWithTag("reminder_confirm_button").performClick()
        composeRule.waitForIdle()
        assertTrue(reminderSetMillis > 0L)
    }

    @Test
    fun checklistToggleStatsSheetAndViewModesWorkInVault() {
        val (items, metaMap) = sampleItems()
        var currentMode by mutableStateOf(NotesViewMode.GRID)
        var toggledChecklistIdx = -1

        composeRule.setContent {
            VaultScreen(
                vaultItems = items,
                isDark = true,
                isArabic = false,
                viewMode = currentMode,
                onSelectViewMode = { currentMode = it },
                vaultNoteMetaMap = metaMap,
                onToggleChecklistItem = { _, idx -> toggledChecklistIdx = idx },
                onExportItemToUri = { _, _ -> },
                onBack = {}
            )
        }

        composeRule.waitForIdle()

        // Checklist checkbox click on card
        composeRule.onNodeWithTag("vault_checklist_v_checklist_0").performClick()
        composeRule.waitForIdle()
        assertEquals(0, toggledChecklistIdx)

        // Stats button opens StatsBottomSheet
        composeRule.onNodeWithTag("vault_stats_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fluffy Insights 📊").assertIsDisplayed()

        // Switch view mode to Compact & Timeline
        currentMode = NotesViewMode.COMPACT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_notes_compact").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_compact_card_v_pinned").assertIsDisplayed()

        currentMode = NotesViewMode.TIMELINE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_notes_timeline").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_timeline_card_v_pinned").assertIsDisplayed()
        assertFalse(items.isEmpty())
    }
}
