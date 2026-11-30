package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.NoteEntity
import com.example.data.model.NotesViewMode
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.ui.components.CompactNoteCard
import com.example.ui.components.FluffyTopBar
import com.example.ui.components.TimelineNoteRow
import com.example.ui.components.TimelineSectionHeader
import com.example.ui.components.groupChronologically
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.viewmodel.FluffyViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompactAndTimelineViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compactAndTimelineModesPersistAcrossViewModelRestart() {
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
        vm1.setViewMode(NotesViewMode.COMPACT)
        vm1.setVaultViewMode(NotesViewMode.TIMELINE)
        Thread.sleep(300L)

        val vm2 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(NotesViewMode.COMPACT, vm2.viewMode.value)
        assertEquals(NotesViewMode.TIMELINE, vm2.vaultViewMode.value)
        assertFalse(vm2.isGridView.value)

        vm2.setViewMode(NotesViewMode.TIMELINE)
        Thread.sleep(300L)

        val vm3 = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(NotesViewMode.TIMELINE, vm3.viewMode.value)
    }

    @Test
    fun topBarDropdownListsAllSixViewModesAndSelectsCompactAndTimeline() {
        val selectedModeState = androidx.compose.runtime.mutableStateOf(NotesViewMode.GRID)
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
                    isGridView = selectedModeState.value.isGridLike,
                    viewMode = selectedModeState.value,
                    onSearchChange = {},
                    onOpenProfile = {},
                    onToggleLanguage = {},
                    onToggleViewMode = {},
                    onSelectViewMode = { selectedModeState.value = it },
                    onOpenStats = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("view_mode_toggle").performClick()
        composeRule.waitForIdle()

        NotesViewMode.entries.forEach { mode ->
            composeRule.onNodeWithTag("view_mode_option_${mode.id}").assertIsDisplayed()
        }
        composeRule.onNodeWithText("Compact View").assertIsDisplayed()
        composeRule.onNodeWithText("Timeline View").assertIsDisplayed()

        composeRule.onNodeWithTag("view_mode_option_compact").performClick()
        composeRule.waitForIdle()
        assertEquals(NotesViewMode.COMPACT, selectedModeState.value)

        composeRule.onNodeWithTag("view_mode_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("view_mode_option_timeline").performClick()
        composeRule.waitForIdle()
        assertEquals(NotesViewMode.TIMELINE, selectedModeState.value)
    }

    @Test
    fun groupChronologicallyBucketsTodayYesterdayThisWeekAndOlderNewestFirst() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 30)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val twoHoursAgo = now - 2 * 3_600_000L
        val fiveHoursAgo = now - 5 * 3_600_000L
        val yesterdayMs = now - 24 * 3_600_000L
        val fourDaysAgoMs = now - 4 * 24 * 3_600_000L
        val twentyDaysAgoMs = now - 20 * 24 * 3_600_000L

        val notes = listOf(
            NoteEntity(id = 1, title = "Old Draft", updatedAt = twentyDaysAgoMs),
            NoteEntity(id = 2, title = "Week Draft", updatedAt = fourDaysAgoMs),
            NoteEntity(id = 3, title = "Earlier Today", updatedAt = fiveHoursAgo),
            NoteEntity(id = 4, title = "Yesterday Draft", updatedAt = yesterdayMs),
            NoteEntity(id = 5, title = "Latest Today", updatedAt = twoHoursAgo)
        )

        val buckets = groupChronologically(
            items = notes,
            isArabic = false,
            nowMillis = now,
            timestampOf = { it.updatedAt }
        )

        assertEquals(4, buckets.size)
        assertEquals("today", buckets[0].key)
        assertEquals(listOf(5L, 3L), buckets[0].items.map { it.id })
        assertEquals("yesterday", buckets[1].key)
        assertEquals(listOf(4L), buckets[1].items.map { it.id })
        assertEquals("this_week", buckets[2].key)
        assertEquals(listOf(2L), buckets[2].items.map { it.id })
        assertEquals(listOf(1L), buckets[3].items.map { it.id })
    }

    @Test
    fun compactAndTimelineCardsRenderTitleCategoryWithoutLongPreviewInCompact() {
        val sample = NoteEntity(
            id = 42L,
            title = "Roadmap Q4",
            content = "Very long multi-line body preview that must stay hidden in compact rows",
            category = "Work",
            isPinned = true,
            updatedAt = System.currentTimeMillis() - 120_000L
        )
        val darkObsidian = AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides darkObsidian,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                Column {
                    CompactNoteCard(
                        note = sample,
                        isDark = true,
                        isArabic = false,
                        onClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compact_note_card_42").assertIsDisplayed()
        composeRule.onNodeWithText("Roadmap Q4").assertIsDisplayed()
        composeRule.onNodeWithText("Work").assertIsDisplayed()
        composeRule.onNodeWithText("Very long multi-line body preview that must stay hidden in compact rows")
            .assertDoesNotExist()
    }

    @Test
    fun timelineSectionAndRowRenderWithHeaderAndCard() {
        val sample = NoteEntity(
            id = 43L,
            title = "Chronological Entry",
            content = "Timeline excerpt snippet",
            category = "Personal",
            isPinned = false,
            updatedAt = System.currentTimeMillis() - 120_000L
        )
        val darkObsidian = AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppThemePreset provides darkObsidian,
                LocalAppLanguage provides AppLanguage.ENGLISH
            ) {
                Column {
                    TimelineSectionHeader(
                        label = "Today",
                        count = 1,
                        accentColor = darkObsidian.primary,
                        isDark = true,
                        sectionKey = "today"
                    )
                    TimelineNoteRow(
                        note = sample,
                        isDark = true,
                        isArabic = false,
                        isRecentDayBucket = true,
                        showTopConnector = false,
                        showBottomConnector = false,
                        onClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timeline_section_today").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_note_card_43").assertIsDisplayed()
        composeRule.onNodeWithText("Chronological Entry").assertIsDisplayed()
        composeRule.onNodeWithText("Timeline excerpt snippet").assertIsDisplayed()
    }
}
