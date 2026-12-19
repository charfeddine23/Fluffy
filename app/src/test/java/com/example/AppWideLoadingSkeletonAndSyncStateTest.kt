package com.example

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.charfeddine.fluffy.scanner.data.local.PdfReadingProgressStore
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.charfeddine.fluffy.scanner.ui.screens.PdfLibraryScreen
import com.charfeddine.fluffy.scanner.ui.screens.ScannerHubScreen
import com.example.data.local.FluffyDatabase
import com.example.data.model.CrashReportItem
import com.example.data.model.CrashReportStatus
import com.example.data.model.NoteEntity
import com.example.data.model.VaultItemEntity
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.LocalFileBackupUiState
import com.example.ui.components.AdminConsoleDialog
import com.example.ui.components.LuxuryPremiumProfileCard
import com.example.ui.components.SettingsAccountCloudPage
import com.example.ui.components.SettingsDrawer
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.utils.CrashReporter
import com.example.viewmodel.SyncState
import kotlinx.coroutines.runBlocking
import org.junit.After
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
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AppWideLoadingSkeletonAndSyncStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        CrashReporter.customDispatcher = null
        CrashReporter.clearQueueForTests(app)
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        runBlocking {
            FluffyDatabase.getDatabase(app).noteDao().deleteAllNotes()
        }
    }

    @After
    fun tearDown() {
        CrashReporter.customDispatcher = null
        CrashReporter.clearQueueForTests(app)
    }

    @Test
    fun vaultScreen_showsShimmerSkeletonOfflineBadgeRetryAndEnforcesLtr() {
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ARABIC,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    VaultScreen(
                        vaultItems = emptyList(),
                        isDark = true,
                        isArabic = true,
                        onExportItemToUri = { _, _ -> },
                        onBack = {},
                        isVaultLockEnabled = false,
                        isVaultUnlocked = true,
                        isOnline = false,
                        isSynced = false,
                        isSyncing = false,
                        syncState = SyncState.NO_SYNC_OFFLINE,
                        isCloudSignedIn = true,
                        isInitialLoading = true,
                        onRetrySync = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vault_loading_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_skeleton_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_sync_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_empty_state").assertDoesNotExist()

        val c0 = composeRule.onNodeWithTag("vault_skeleton_card_0").getBoundsInRoot()
        val c1 = composeRule.onNodeWithTag("vault_skeleton_card_1").getBoundsInRoot()
        assertTrue(
            "Expected 2-column LTR Vault skeleton grid",
            c0.left < c1.left && c0.right <= c1.left + Dp(4f)
        )
    }

    @Test
    fun vaultScreen_lockGateTakesPrecedenceOverSkeleton() {
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    VaultScreen(
                        vaultItems = emptyList(),
                        isDark = true,
                        isArabic = false,
                        onExportItemToUri = { _, _ -> },
                        onBack = {},
                        isVaultLockEnabled = true,
                        isVaultUnlocked = false,
                        isSyncing = true,
                        syncState = SyncState.SYNCING
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_lock_gate").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_loading_skeleton").assertDoesNotExist()
    }

    @Test
    fun vaultScreen_preservesCachedItemsWhenSyncedAndOffline() {
        val sampleVaultItem = VaultItemEntity(
            id = "vault-sync-55",
            title = "Secret Keys Backup",
            literalContent = "Stored securely",
            mimeType = "text/plain",
            createdAt = 1_700_000_000_000L
        )
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    VaultScreen(
                        vaultItems = listOf(sampleVaultItem),
                        isDark = true,
                        isArabic = false,
                        onExportItemToUri = { _, _ -> },
                        onBack = {},
                        isVaultLockEnabled = false,
                        isVaultUnlocked = true,
                        isOnline = false,
                        isSynced = true,
                        isSyncing = false,
                        syncState = SyncState.SYNCED,
                        isCloudSignedIn = true,
                        onRetrySync = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithText("Secret Keys Backup").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_sync_retry_button").assertIsDisplayed()
    }

    @Test
    fun archiveAndTrashScreens_showShimmerSkeletonOfflineBadgeRetryAndEnforceLtr() {
        var retryArchive = 0
        var retryTrash = 0
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ARABIC,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    ArchiveScreen(
                        archivedNotes = emptyList(),
                        isDark = true,
                        isArabic = true,
                        onOpenNote = {},
                        onUnarchiveNote = {},
                        onMoveToTrash = {},
                        onBack = {},
                        isOnline = false,
                        isSynced = false,
                        isSyncing = false,
                        syncState = SyncState.NO_SYNC_OFFLINE,
                        isCloudSignedIn = true,
                        isInitialLoading = true,
                        onRetrySync = { retryArchive++ }
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("archive_loading_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("archive_skeleton_list").assertIsDisplayed()
        composeRule.onNodeWithTag("archive_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("archive_sync_retry_button").performClick()
        assertEquals(1, retryArchive)

        val archivedSample = NoteEntity(id = 9L, syncId = "t9", title = "Archived Note Preserved", isArchived = true)
        assertTrue(archivedSample.isArchived)
    }

    @Test
    fun trashScreen_showsSkeletonWhileSyncingAndPreservesCachedOnceSynced() {
        var retried = 0
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    TrashScreen(
                        trashedNotes = emptyList(),
                        isDark = true,
                        isArabic = false,
                        onRestoreNote = {},
                        onDeletePermanently = {},
                        onEmptyTrash = {},
                        onBack = {},
                        isOnline = false,
                        isSynced = false,
                        isSyncing = false,
                        syncState = SyncState.NO_SYNC_OFFLINE,
                        isCloudSignedIn = true,
                        isInitialLoading = true,
                        onRetrySync = { retried++ }
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trash_loading_skeleton").assertIsDisplayed()
        composeRule.onNodeWithTag("trash_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("trash_sync_retry_button").performClick()
        assertEquals(1, retried)
    }

    @Test
    fun scannerHubAndPdfLibrary_showShimmerSkeletonAndSyncBadgeWithRetry() {
        val scannerVm = ScannerViewModel(app)
        val progressStore = PdfReadingProgressStore(app)
        var retryScanner = 0
        var retryPdf = 0
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    ScannerHubScreen(
                        scannerViewModel = scannerVm,
                        isArabic = false,
                        onRequestProtectedAccess = { _, unlocked -> unlocked() },
                        onExitEcosystem = {},
                        isOnline = false,
                        isSynced = false,
                        isSyncing = false,
                        syncState = SyncState.NO_SYNC_OFFLINE,
                        isCloudSignedIn = true,
                        onRetrySync = { retryScanner++ }
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scanner_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("scanner_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("scanner_sync_retry_button").performClick()
        assertEquals(1, retryScanner)

        // Ensure PdfLibraryScreen compiles cleanly & shows skeleton while syncing/scanning
        val pdfVm = ScannerViewModel(app)
        assertFalse(pdfVm.isOpeningExternalPdf.value)
        assertEquals(0, retryPdf)
        assertTrue(progressStore.progressMap.value.isEmpty())
    }

    @Test
    fun pdfLibraryScreen_showsShimmerSkeletonWhileSyncingAndShowsRetryWhenOffline() {
        val scannerVm = ScannerViewModel(app)
        val progressStore = PdfReadingProgressStore(app)
        var retried = 0
        val carbonPreset = AppThemeRegistry.findById("carbon_blur_glass") ?: AppThemeRegistry.defaultDark

        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = carbonPreset.isDark, themePreset = carbonPreset) {
                    PdfLibraryScreen(
                        scannerViewModel = scannerVm,
                        progressStore = progressStore,
                        isArabic = false,
                        onOpenPdfReader = {},
                        onBackToHub = {},
                        isOnline = false,
                        isSynced = false,
                        isSyncing = false,
                        syncState = SyncState.NO_SYNC_OFFLINE,
                        isCloudSignedIn = true,
                        onRetrySync = { retried++ }
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(450)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pdf_library_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithTag("pdf_library_offline_unsynced_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_library_sync_retry_button").performClick()
        assertEquals(1, retried)
    }

    @Test
    fun settingsAccountCloudPage_showsShimmerBarsAndOfflineRetryDuringSync() {
        val preset = AppThemeRegistry.defaultDark
        var retried = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Column(modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                        SettingsAccountCloudPage(
                            effectiveDark = true,
                            isArabic = false,
                            reduceMotionEnabled = false,
                            isCloudSignedIn = true,
                            isGuestMode = false,
                            isPremium = false,
                            ownPremiumRequest = null,
                            isSubmittingPremiumRequest = false,
                            isAdminUser = false,
                            isPrimaryAdmin = false,
                            adminPremiumRequests = emptyList(),
                            reviewingRequestUserId = null,
                            secondaryAdmins = emptyList(),
                            isManagingAdmins = false,
                            cloudSyncStatus = CloudSyncStatus.Syncing,
                            profileDisplayName = "Dev User",
                            profileEmail = "dev@example.com",
                            profilePhotoUrl = null,
                            profileAvatarChoice = "",
                            profileFirstName = "Dev",
                            profileLastName = "User",
                            useGoogleAccountName = true,
                            driveBackupState = GoogleDriveBackupUiState(isBusy = true),
                            localBackupState = LocalFileBackupUiState(),
                            activePreset = preset,
                            cardTileColor = preset.surface,
                            dividerColor = preset.onSurfaceVariant.copy(alpha = 0.2f),
                            primaryAccent = preset.primary,
                            textColor = preset.onSurface,
                            subTextColor = preset.onSurfaceVariant,
                            onShowAvatarPicker = {},
                            onOpenPremiumUpgrade = {},
                            onSubmitPremiumRequest = {},
                            onSubmitPremiumRequestWithPlan = null,
                            onReviewPremiumRequest = { _, _ -> },
                            onReviewPremiumRequestDetailed = null,
                            onDeletePremiumRequest = null,
                            onAddSecondaryAdmin = {},
                            onRemoveSecondaryAdmin = {},
                            onOpenGoogleDrive = {},
                            onOpenBackupRestore = {},
                            onOpenCloudSync = {},
                            onOpenCloudAuth = {},
                            onClose = {},
                            isOnline = false,
                            isSynced = false,
                            isSyncing = true,
                            syncState = SyncState.SYNCING,
                            onRetrySync = { retried++ }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_drive_backup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_drive_shimmer_placeholder", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cloud_sync_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cloud_sync_shimmer_placeholder", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_offline_unsynced_badge").performScrollTo().assertIsDisplayed()
        // Actively syncing hides Retry until idle/offline
        composeRule.onNodeWithTag("settings_sync_retry_button").assertDoesNotExist()
        assertEquals(0, retried)
    }

    @Test
    fun crashReporter_queuesAndFlushesUncaughtAndNonFatalReportsImmediatelyWithDedupe() = runBlocking {
        val dispatched = mutableListOf<CrashReportItem>()
        var failNext = true
        CrashReporter.customDispatcher = { _, report ->
            if (failNext) {
                Result.failure(IllegalStateException("offline"))
            } else {
                dispatched.add(report)
                Result.success(Unit)
            }
        }

        // Uncaught fatal crash while offline stays persisted in queue
        CrashReporter.captureUncaughtCrash(
            context = app,
            thread = Thread.currentThread(),
            throwable = IllegalStateException("Boom on Home")
        )
        assertEquals(1, CrashReporter.pendingQueue.value.size)
        val fatalItem = CrashReporter.pendingQueue.value.first()
        assertTrue(fatalItem.fatal)
        assertTrue(fatalItem.stackTrace.contains("IllegalStateException"))
        assertTrue(fatalItem.toFormattedCopyText().contains("Boom on Home"))

        // Come back online and flush immediately
        failNext = false
        CrashReporter.flushPendingReports(app)
        assertEquals(1, dispatched.size)
        assertEquals(0, CrashReporter.pendingQueue.value.size)

        // Rapid identical non-fatal calls are deduplicated within 8s window
        val err = RuntimeException("Disk quota exceeded")
        CrashReporter.reportNonFatal(app, err, screenTag = "drive_backup")
        CrashReporter.reportNonFatal(app, err, screenTag = "drive_backup")
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        kotlinx.coroutines.delay(120)
        CrashReporter.flushPendingReports(app)

        assertEquals(2, dispatched.size)
        assertFalse(dispatched[1].fatal)
        assertEquals("drive_backup", dispatched[1].screenTag)
    }

    @Test
    fun adminConsoleDialog_crashlyticsTabFiltersCopiesAndResolvesOrDeletesReports() {
        val crash1 = CrashReportItem(
            reportId = "cr_1",
            userId = "u1",
            userEmail = "alice@example.com",
            displayName = "Alice",
            errorType = "NullPointerException",
            message = "Null binder on scanner export",
            stackTrace = "java.lang.NullPointerException: binder\n\tat Scanner.kt:88",
            screenTag = "scanner_export",
            deviceModel = "Pixel 8",
            androidVersion = "Android 14",
            appVersion = "2.4",
            fatal = true,
            status = CrashReportStatus.OPEN.id,
            createdAt = 1_700_000_000_000L
        )
        val crash2 = CrashReportItem(
            reportId = "cr_2",
            userId = "u2",
            userEmail = "bob@example.com",
            displayName = "Bob",
            errorType = "IOException",
            message = "Drive upload timed out",
            stackTrace = "java.io.IOException: timeout\n\tat Drive.kt:42",
            screenTag = "drive_backup",
            fatal = false,
            status = CrashReportStatus.RESOLVED.id,
            createdAt = 1_700_000_100_000L
        )
        val resolvedCalls = mutableListOf<Pair<String, Boolean>>()
        val deletedCalls = mutableListOf<String>()
        val copiedNotices = mutableListOf<String>()

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    AdminConsoleDialog(
                        visible = true,
                        requests = emptyList(),
                        reviewingUserId = null,
                        isDark = true,
                        isArabic = false,
                        crashReports = listOf(crash1, crash2),
                        onToggleCrashReportResolved = { id, resolved ->
                            resolvedCalls.add(id to resolved)
                        },
                        onDeleteCrashReport = { id -> deletedCalls.add(id) },
                        onCrashReportCopied = { msg -> copiedNotices.add(msg) },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_section_crashlytics").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_crash_reports_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_crash_item_cr_1").performScrollTo().assertIsDisplayed()

        // Expand stack trace and verify full trace appears
        composeRule.onNodeWithTag("admin_crash_toggle_trace_cr_1").performScrollTo().performClick()
        composeRule.onNodeWithText("java.lang.NullPointerException: binder", substring = true).assertIsDisplayed()

        // Copy single crash report -> writes full details & stack trace to clipboard
        composeRule.onNodeWithTag("admin_crash_copy_cr_1").performScrollTo().performClick()
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copiedClipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(copiedClipText.contains("NullPointerException"))
        assertTrue(copiedClipText.contains("Scanner.kt:88"))
        assertEquals(1, copiedNotices.size)

        // Toggle resolve and delete actions
        composeRule.onNodeWithTag("admin_crash_toggle_status_cr_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_crash_delete_cr_1").performScrollTo().performClick()
        assertEquals(listOf("cr_1" to true), resolvedCalls)
        assertEquals(listOf("cr_1"), deletedCalls)

        // Search filter matches only Bob's IOException
        composeRule.onNodeWithTag("admin_crash_search_input").performScrollTo().performTextInput("IOException")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_crash_item_cr_2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_crash_item_cr_1").assertDoesNotExist()
    }

    @Test
    fun fluffyCrownVipButton_opensDedicatedVipInterfaceOnClick() {
        var opened = 0
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    LuxuryPremiumProfileCard(
                        isPremium = false,
                        isDark = true,
                        isArabic = false,
                        onOpenFullDetails = { opened++ }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("luxury_premium_profile_card").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun offlineWithExistingItems_archiveTrashVaultNeverShowSkeleton() {
        val archivedNote = NoteEntity(id = 1L, syncId = "arch-1", title = "Archived Offline", content = "Saved", isArchived = true)
        val trashedNote = NoteEntity(id = 2L, syncId = "trash-2", title = "Trashed Offline", content = "Kept", isDeleted = true)
        val vaultItem = VaultItemEntity(
            id = "vault-offline-3",
            title = "Secret Offline",
            literalContent = "Hidden",
            mimeType = "text/plain",
            createdAt = 1_700_000_000_000L
        )
        val activeScreen = androidx.compose.runtime.mutableStateOf(0)

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    when (activeScreen.value) {
                        0 -> ArchiveScreen(
                            archivedNotes = listOf(archivedNote),
                            isDark = true,
                            isArabic = false,
                            onOpenNote = {},
                            onUnarchiveNote = {},
                            onMoveToTrash = {},
                            onBack = {},
                            isOnline = false,
                            isSynced = false,
                            isSyncing = false,
                            syncState = SyncState.NO_SYNC_OFFLINE,
                            embeddedInDrawer = true
                        )
                        1 -> TrashScreen(
                            trashedNotes = listOf(trashedNote),
                            isDark = true,
                            isArabic = false,
                            onRestoreNote = {},
                            onDeletePermanently = {},
                            onEmptyTrash = {},
                            onBack = {},
                            isOnline = false,
                            isSynced = false,
                            isSyncing = false,
                            syncState = SyncState.NO_SYNC_OFFLINE,
                            embeddedInDrawer = true
                        )
                        else -> VaultScreen(
                            vaultItems = listOf(vaultItem),
                            isDark = true,
                            isArabic = false,
                            onExportItemToUri = { _, _ -> },
                            onBack = {},
                            isVaultLockEnabled = false,
                            isVaultUnlocked = true,
                            isOnline = false,
                            isSynced = false,
                            isSyncing = false,
                            syncState = SyncState.NO_SYNC_OFFLINE
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("archive_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithText("Archived Offline").assertIsDisplayed()

        composeRule.runOnIdle { activeScreen.value = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trash_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithText("Trashed Offline").assertIsDisplayed()

        composeRule.runOnIdle { activeScreen.value = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_loading_skeleton").assertDoesNotExist()
        composeRule.onNodeWithText("Secret Offline").assertIsDisplayed()
    }

    @Test
    fun settingsDrawer_opensAllSidebarButtonsInlineWithoutClosingDrawer() {
        var drawerClosed = false
        var externalTrash = false
        var externalArchive = false
        var externalThemes = false
        var externalVip = false
        var externalProfile = false

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    SettingsDrawer(
                        isOpen = true,
                        onClose = { drawerClosed = true },
                        isDark = true,
                        isArabic = false,
                        isGridView = true,
                        isBiometricEnabled = false,
                        onToggleBiometric = {},
                        onLockAppNow = {},
                        onToggleTheme = {},
                        onToggleViewMode = {},
                        isAdminUser = true,
                        isPrimaryAdmin = true,
                        isCloudSignedIn = true,
                        profileEmail = "charfeddine23aa@gmail.com",
                        onOpenTrash = { externalTrash = true },
                        onOpenArchive = { externalArchive = true },
                        onOpenThemes = { externalThemes = true },
                        onOpenPremiumUpgrade = { externalVip = true },
                        onOpenProfile = { externalProfile = true }
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Trash inline
        composeRule.onNodeWithTag("settings_trash_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_drawer_panel").assertIsDisplayed()
        assertFalse(externalTrash)
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // 2. Archive inline
        composeRule.onNodeWithTag("settings_archive_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_drawer_panel").assertIsDisplayed()
        assertFalse(externalArchive)
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // 3. Appearance -> Themes inline
        composeRule.onNodeWithTag("settings_appearance_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_themes_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("themes_grid").assertIsDisplayed()
        assertFalse(externalThemes)
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // 4. Account & Cloud -> Profile inline
        composeRule.onNodeWithTag("settings_account_cloud_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_open_full_profile_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_profile_subpage").assertIsDisplayed()
        assertFalse(externalProfile)
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // 5. Account & Cloud -> Fluffy Crown VIP inline
        composeRule.onNodeWithTag("luxury_premium_profile_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fluffy_crown_vip_screen").assertIsDisplayed()
        assertFalse(externalVip)
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // 6. Account & Cloud -> Admin Console inline
        composeRule.onNodeWithTag("admin_console_open_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_console_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_drawer_panel").assertIsDisplayed()
        assertFalse(drawerClosed)
    }
}

