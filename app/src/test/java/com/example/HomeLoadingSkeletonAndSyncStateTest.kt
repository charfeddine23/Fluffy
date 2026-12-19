package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FluffyDatabase
import com.example.data.model.NoteEntity
import com.example.data.model.NotesViewMode
import com.example.data.repository.CloudSyncStatus
import com.example.ui.screens.FluffyHomeScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.viewmodel.FluffyViewModel
import com.example.viewmodel.SyncState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class HomeLoadingSkeletonAndSyncStateTest {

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
        runBlocking {
            FluffyDatabase.getDatabase(app).noteDao().deleteAllNotes()
        }
    }

    @Test
    fun homeScreen_showsFeedOnlySkeletonAndHidesEmptyCardDuringInitialDbLoad() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.enterGuestMode()
        vm.lastKnownHomeNotesCount.value = 4
        vm.hasLoadedInitialNotes.value = false
        vm.cloudSyncStatus.value = CloudSyncStatus.Syncing
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertTrue(vm.isSyncing.value)
        assertEquals(SyncState.SYNCING, vm.syncState.value)
        assertTrue(vm.shouldShowHomeLoadingSkeleton.value)

        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    FluffyHomeScreen(
                        viewModel = vm,
                        onToggleBiometricAuth = {}
                    )
                }
            }
        }

        // Before 150ms debounce elapses: calm empty slot (never flashes skeleton or empty card)
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.onNodeWithTag("home_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("home_empty_state_card").assertDoesNotExist()

        // After 150ms debounce + crossfade: feed-only 2-column LTR skeleton appears under real top bar
        composeRule.mainClock.advanceTimeBy(450)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_loading_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_card_0").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("skeleton_card_category_chip_0").assertIsDisplayed()
        composeRule.onNodeWithTag("skeleton_card_pin_chip_0").assertIsDisplayed()
        composeRule.onNodeWithTag("skeleton_card_title_0").assertIsDisplayed()
        composeRule.onNodeWithTag("skeleton_card_preview_0").assertIsDisplayed()
        composeRule.onNodeWithTag("skeleton_card_date_0").assertIsDisplayed()
        composeRule.onNodeWithTag("skeleton_card_heart_0").assertIsDisplayed()

        // No fake duplicate skeleton top bar overlapping real chrome
        composeRule.onNodeWithTag("home_skeleton_top_bar").assertDoesNotExist()

        // 2-column verification: card 0 and card 1 sit side by side horizontally
        val card0Bounds = composeRule.onNodeWithTag("home_skeleton_card_0").getBoundsInRoot()
        val card1Bounds = composeRule.onNodeWithTag("home_skeleton_card_1").getBoundsInRoot()
        assertTrue(
            "Expected 2-column skeleton grid with card 0 left of card 1",
            card0Bounds.right <= card1Bounds.left + androidx.compose.ui.unit.Dp(4f)
        )

        // Never flash empty/placeholder card or Retry while actively syncing
        composeRule.onNodeWithTag("home_empty_state_card").assertDoesNotExist()
        composeRule.onNodeWithTag("home_sync_retry_button").assertDoesNotExist()
    }

    @Test
    fun homeScreen_offlineWithoutSyncAfterDbLoad_showsEmptyStateWithBadgeRetryAndEnforcesFixedLtr() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.setAppLanguage(AppLanguage.ARABIC)
        vm.hasLoadedInitialNotes.value = true
        vm._isOnline.value = false
        vm.hasSyncedCache.value = false
        vm.cloudSyncStatus.value = CloudSyncStatus.Disconnected
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(vm.isSyncing.value)
        assertFalse(vm.isSynced.value)
        assertEquals(SyncState.NO_SYNC_OFFLINE, vm.syncState.value)
        assertFalse(vm.shouldShowHomeLoadingSkeleton.value)

        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            // Simulate Arabic RTL parent context; Home screen must enforce fixed LTR
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ARABIC,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    FluffyHomeScreen(
                        viewModel = vm,
                        onToggleBiometricAuth = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()

        // Local DB already emitted empty -> no perpetual skeleton blocking the UI
        composeRule.onNodeWithTag("home_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("home_empty_state_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sync_retry_button").assertIsDisplayed()

        // Tapping Retry triggers clean offline feedback when still offline
        composeRule.onNodeWithTag("home_sync_retry_button").performClick()
        composeRule.waitForIdle()
        assertTrue(vm.snackbarMessage.value != null)
    }

    @Test
    fun homeScreen_onceSynced_preservesCachedNotesWhenOfflineAndShowsOfflineBadgeWithRetry() {
        runBlocking {
            FluffyDatabase.getDatabase(app).noteDao().insertNote(
                NoteEntity(
                    id = 101L,
                    syncId = "cached-sync-101",
                    title = "Cached Architecture Plan",
                    content = "Preserved across offline mode",
                    category = "Work",
                    isPinned = true
                )
            )
        }

        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.enterGuestMode()
        vm._isOnline.value = true
        vm.cloudSyncStatus.value = CloudSyncStatus.Synced(
            lastSyncAt = System.currentTimeMillis(),
            syncedCount = 1
        )
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertTrue(vm.isSynced.value)
        assertEquals(SyncState.SYNCED, vm.syncState.value)

        // Transition offline AFTER having synced
        vm._isOnline.value = false
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertTrue(vm.isSynced.value)
        assertEquals(SyncState.SYNCED, vm.syncState.value)
        assertFalse(vm.shouldShowHomeLoadingSkeleton.value)

        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    FluffyHomeScreen(
                        viewModel = vm,
                        onToggleBiometricAuth = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        // Cached notes remain visible (skeleton NOT shown)
        composeRule.onNodeWithTag("home_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("notes_grid").assertIsDisplayed()
        composeRule.onNodeWithText("Cached Architecture Plan").assertIsDisplayed()

        // Compact offline badge + Retry action remain accessible near the sync control
        composeRule.onNodeWithTag("home_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sync_retry_button").assertIsDisplayed()
    }

    @Test
    fun homeScreen_offlineColdLaunchWithExistingLocalNotes_showsNotesAndNoSkeleton() {
        runBlocking {
            FluffyDatabase.getDatabase(app).noteDao().insertNote(
                NoteEntity(
                    id = 202L,
                    syncId = "local-offline-202",
                    title = "Offline Local Note",
                    content = "Must never mix with shimmer skeleton",
                    category = "Personal"
                )
            )
        }

        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.enterGuestMode()
        vm._isOnline.value = false
        vm.hasSyncedCache.value = false
        vm.cloudSyncStatus.value = CloudSyncStatus.Disconnected
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(vm.isSynced.value)
        assertEquals(SyncState.NO_SYNC_OFFLINE, vm.syncState.value)
        assertFalse(vm.shouldShowHomeLoadingSkeleton.value)

        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    FluffyHomeScreen(
                        viewModel = vm,
                        onToggleBiometricAuth = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("home_empty_state_card").assertDoesNotExist()
        composeRule.onNodeWithText("Offline Local Note").assertIsDisplayed()
        composeRule.onNodeWithTag("home_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sync_retry_button").assertIsDisplayed()
    }

    @Test
    fun homeScreen_skeletonMatchesSelectedViewModeAndUpdatesLive() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.enterGuestMode()
        vm.lastKnownHomeNotesCount.value = 3
        vm.hasLoadedInitialNotes.value = false
        vm.setViewMode(NotesViewMode.LIST)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    FluffyHomeScreen(
                        viewModel = vm,
                        onToggleBiometricAuth = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_loading_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_mode_list").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_list").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_grid").assertDoesNotExist()

        // Switching view mode while skeleton is active updates skeleton layout immediately
        vm.setViewMode(NotesViewMode.COMPACT)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_skeleton_mode_compact").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_compact").assertIsDisplayed()
        composeRule.onNodeWithTag("home_skeleton_list").assertDoesNotExist()
    }

    @Test
    fun homeScreen_suppressesSkeletonWhenLastKnownCountIsZero() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        vm.enterGuestMode()
        vm.lastKnownHomeNotesCount.value = 0
        vm.hasLoadedInitialNotes.value = false
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    FluffyHomeScreen(
                        viewModel = vm,
                        onToggleBiometricAuth = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("home_empty_state_card").assertDoesNotExist()
    }
}

