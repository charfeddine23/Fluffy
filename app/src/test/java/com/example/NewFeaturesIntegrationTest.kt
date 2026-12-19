package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FluffyDatabase
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.AiDailyQuotaTracker
import com.example.data.model.ChecklistItem
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.FolderTreeHelper
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NoteVersionEntity
import com.example.data.model.NotesSortOrder
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumPolicy
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.data.model.VaultItemEntity
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.FirebaseUserInfo
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.LocalFileBackupUiState
import com.example.data.repository.OperationType
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.widget.FluffyWidgetCache
import com.example.ui.components.AdminConsoleDialog
import com.example.ui.components.AdminPremiumRequestsCard
import com.example.ui.components.FlashcardDeckParser
import com.example.ui.components.FluffyTopBar
import com.example.ui.components.GoogleDriveBackupCard
import com.example.ui.components.GoogleDriveSettingsContent
import com.example.ui.components.GraphNodeKind
import com.example.ui.components.KnowledgeGraphBuilder
import com.example.ui.components.KnowledgeGraphSheet
import com.example.ui.components.LuxuryPremiumProfileCard
import com.example.ui.components.ManualBackupRestoreCard
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.SettingsDrawer
import com.example.ui.screens.AccountProfileScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.utils.IncomingSharePayload
import com.example.utils.ShareIntentParser
import com.example.viewmodel.FluffyViewModel
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class NewFeaturesIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: FluffyDatabase

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        db = Room.inMemoryDatabaseBuilder(app, FluffyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `nested folders dao and tree helper maintain hierarchy and reparenting`() = runBlocking {
        val folderDao = db.noteFolderDao()
        val rootId = folderDao.insertFolder(NoteFolderEntity(name = "Study"))
        val childId = folderDao.insertFolder(NoteFolderEntity(name = "Math", parentFolderId = rootId))
        val grandChildId = folderDao.insertFolder(NoteFolderEntity(name = "Algebra", parentFolderId = childId))

        val all = folderDao.getAllFoldersOnce()
        val descendants = FolderTreeHelper.collectDescendantIds(rootId, all)
        assertEquals(setOf(rootId, childId, grandChildId), descendants)

        val breadcrumbs = FolderTreeHelper.buildBreadcrumbs(grandChildId, all)
        assertEquals(listOf("Study", "Math", "Algebra"), breadcrumbs.map { it.name })

        // Reparent grandchildren up to root when deleting middle folder
        folderDao.reparentChildren(oldParentId = childId, newParentId = rootId)
        folderDao.deleteFolderById(childId)

        val afterDelete = folderDao.getAllFoldersOnce()
        val relocated = afterDelete.first { it.id == grandChildId }
        assertEquals(rootId, relocated.parentFolderId)
        assertNull(folderDao.getFolderById(childId))
    }

    @Test
    fun `version dao trims history to latest 20 snapshots per note`() = runBlocking {
        val versionDao = db.noteVersionDao()
        val syncId = "sync-version-test"

        for (i in 1..25) {
            versionDao.insertVersion(
                NoteVersionEntity(
                    noteSyncId = syncId,
                    noteId = 42L,
                    title = "Title v$i",
                    content = "Body v$i",
                    isManualCheckpoint = i == 25,
                    createdAt = 1000L + i
                )
            )
        }
        versionDao.trimOldVersions(syncId, keepCount = 20)

        val remaining = versionDao.getVersionsForSyncIdOnce(syncId)
        assertEquals(20, remaining.size)
        assertEquals("Title v25", remaining.first().title)
        assertTrue(remaining.first().isManualCheckpoint)
        assertEquals("Title v6", remaining.last().title)
    }

    @Test
    fun `single note lock gates opening and verifies passkey`() {
        val viewModel = FluffyViewModel(app)
        viewModel.setVaultPasskey("2468")
        assertTrue(viewModel.verifyPasskeyForNoteAccess("2468"))
        assertFalse(viewModel.verifyPasskeyForNoteAccess("9999"))

        val lockedNote = NoteEntity(
            id = 77L,
            title = "Secret Plan",
            content = "Top secret #private",
            isLocked = true
        )

        viewModel.requestOpenNote(lockedNote)
        assertNull(viewModel.editingNote.value)
        assertEquals(lockedNote, viewModel.pendingLockedNoteUnlock.value)

        viewModel.completeLockedNoteUnlock(lockedNote)
        assertNull(viewModel.pendingLockedNoteUnlock.value)
        assertEquals(lockedNote, viewModel.editingNote.value)

        assertTrue(LockedNoteMask.lockedBodyNotice(AppLanguage.ARABIC).contains("مقفلة"))
        assertTrue(LockedNoteMask.maskedCardSnippet(false).contains("privacy lock"))
    }

    @Test
    fun `flashcard parser extracts Q A Arabic pairs double colon headings and checklist fallback`() {
        val body = """
            Q: What is Kotlin?
            A: A modern multiplatform language
            running on JVM.
            
            س: ما عاصمة الجزائر؟
            ج: الجزائر العاصمة
            
            Photosynthesis :: Process converting light energy to chemical energy
        """.trimIndent()

        val cards = FlashcardDeckParser.parseFromText("Biology", body)
        assertEquals(3, cards.size)
        assertEquals("What is Kotlin?", cards[0].front)
        assertTrue(cards[0].back.contains("running on JVM."))
        assertEquals("ما عاصمة الجزائر؟", cards[1].front)
        assertEquals("الجزائر العاصمة", cards[1].back)
        assertEquals("Photosynthesis", cards[2].front)

        val headingBody = """
            ## Newton First Law
            An object remains at rest unless acted upon.
        """.trimIndent()
        val headingCards = FlashcardDeckParser.parseFromText("Physics", headingBody)
        assertEquals(1, headingCards.size)
        assertEquals("Newton First Law", headingCards[0].front)

        val checklistCards = FlashcardDeckParser.parseFromText(
            noteTitle = "Groceries",
            bodyText = "",
            checklist = listOf(ChecklistItem(id = "1", text = "Milk"), ChecklistItem(id = "2", text = "Bread"))
        )
        assertEquals(1, checklistCards.size)
        assertEquals("Groceries", checklistCards[0].front)
        assertTrue(checklistCards[0].back.contains("• Milk"))
    }

    @Test
    fun `knowledge graph links notes and tags while isolating locked notes`() {
        val alpha = NoteEntity(
            id = 1L,
            syncId = "n1",
            title = "Alpha",
            content = "Working on #architecture with [[Beta]]"
        )
        val beta = NoteEntity(
            id = 2L,
            syncId = "n2",
            title = "Beta",
            content = "Also #architecture notes"
        )
        val locked = NoteEntity(
            id = 3L,
            syncId = "n3",
            title = "Locked Diary",
            content = "Hidden #secret linking [[Alpha]]",
            isLocked = true
        )
        val trashed = NoteEntity(
            id = 4L,
            syncId = "n4",
            title = "Trashed",
            content = "#ghost",
            isDeleted = true
        )

        val graph = KnowledgeGraphBuilder.build(listOf(alpha, beta, locked, trashed))

        // Alpha, Beta, Locked Diary + #architecture tag (trashed excluded, #secret excluded)
        val tagLabels = graph.nodes.filter { it.kind is GraphNodeKind.Tag }.map { it.label }
        assertEquals(listOf("#architecture"), tagLabels)
        assertTrue(graph.nodes.none { it.label == "Trashed" })

        val lockedNodeId = "note_n3"
        assertTrue(graph.edges.none { it.fromId == lockedNodeId || it.toId == lockedNodeId })
        assertTrue(graph.edges.any { it.isBacklink && it.fromId == "note_n1" && it.toId == "note_n2" })
    }

    @Test
    fun `share intent parser handles text pdf single image multi images and rejects untrusted stream schemes`() {
        val textIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Meeting Summary")
            putExtra(Intent.EXTRA_TEXT, "Action items from today")
        }
        val textPayload = ShareIntentParser.parse(textIntent) as? IncomingSharePayload.TextShare
        assertNotNull(textPayload)
        assertEquals("Meeting Summary", textPayload!!.title)
        assertEquals("Action items from today", textPayload.body)

        val pdfUri = Uri.parse("content://com.example.provider/docs/report.pdf")
        val pdfIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
        }
        val pdfPayload = ShareIntentParser.parse(pdfIntent) as? IncomingSharePayload.PdfShare
        assertEquals(pdfUri, pdfPayload?.uri)

        val img1 = Uri.parse("content://media/external/images/1")
        val img2 = Uri.parse("content://media/external/images/2")
        val multiImgIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(img1, img2))
        }
        val multiPayload = ShareIntentParser.parse(multiImgIntent) as? IncomingSharePayload.ImagesShare
        assertEquals(listOf(img1, img2), multiPayload?.uris)

        val untrustedIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, Uri.parse("https://evil.example.com/a.png"))
        }
        assertNull(ShareIntentParser.parse(untrustedIntent))
    }

    @Test
    fun `premium policy enforces free limits for folders subfolders versions checkpoints and daily ai quota`() {
        // Free folder limits: 2 top-level allowed, 3rd blocked, subfolders blocked
        assertTrue(PremiumPolicy.canCreateFolder(isPremium = false, currentFolderCount = 0, parentFolderId = null))
        assertTrue(PremiumPolicy.canCreateFolder(isPremium = false, currentFolderCount = 1, parentFolderId = null))
        assertFalse(PremiumPolicy.canCreateFolder(isPremium = false, currentFolderCount = 2, parentFolderId = null))
        assertFalse(PremiumPolicy.canCreateFolder(isPremium = false, currentFolderCount = 0, parentFolderId = 5L))
        assertTrue(PremiumPolicy.canCreateFolder(isPremium = true, currentFolderCount = 25, parentFolderId = 5L))

        // Manual checkpoints & subfolders are Premium-only
        assertFalse(PremiumPolicy.canCreateSubfolder(isPremium = false))
        assertTrue(PremiumPolicy.canCreateSubfolder(isPremium = true))
        assertFalse(PremiumPolicy.canSaveManualCheckpoint(isPremium = false))
        assertTrue(PremiumPolicy.canSaveManualCheckpoint(isPremium = true))

        // Version history shows latest 3 snapshots for Free, all 20 for Premium
        val versions = (1..10).map { i ->
            NoteVersionEntity(noteSyncId = "s1", noteId = 1L, title = "V$i", content = "B$i", createdAt = i.toLong())
        }
        assertEquals(3, PremiumPolicy.visibleVersions(versions, isPremium = false).size)
        assertEquals(7, PremiumPolicy.lockedOlderVersionsCount(versions.size, isPremium = false))
        assertEquals(10, PremiumPolicy.visibleVersions(versions, isPremium = true).size)
        assertEquals(0, PremiumPolicy.lockedOlderVersionsCount(versions.size, isPremium = true))

        // 50 free themes + 10 signature luxury themes = 60 total
        val premiumThemesCount = AppThemeRegistry.allThemes.count { it.isPremium }
        val freeThemesCount = AppThemeRegistry.allThemes.count { !it.isPremium }
        assertEquals(10, premiumThemesCount)
        assertEquals(50, freeThemesCount)
        assertFalse(AppThemeRegistry.defaultDark.isPremium)
        assertFalse(AppThemeRegistry.defaultLight.isPremium)

        // Daily AI quota allows 8 Free requests per day, blocks 9th, and stays unlimited in Premium
        val prefs = app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        val dayOneMs = 1_700_000_000_000L
        assertEquals(8, AiDailyQuotaTracker.getRemainingToday(prefs, isPremium = false, nowMs = dayOneMs))
        repeat(8) {
            assertTrue(AiDailyQuotaTracker.tryConsumeAiRequest(prefs, isPremium = false, nowMs = dayOneMs))
        }
        assertEquals(0, AiDailyQuotaTracker.getRemainingToday(prefs, isPremium = false, nowMs = dayOneMs))
        assertFalse(AiDailyQuotaTracker.tryConsumeAiRequest(prefs, isPremium = false, nowMs = dayOneMs))
        assertEquals(Int.MAX_VALUE, AiDailyQuotaTracker.getRemainingToday(prefs, isPremium = true, nowMs = dayOneMs))
        assertTrue(AiDailyQuotaTracker.tryConsumeAiRequest(prefs, isPremium = true, nowMs = dayOneMs))
    }

    @Test
    fun `viewModel gates premium themes checkpoints and ai quota and validates plan expiry and dynamic admins`() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(vm.isPremium.value)
        assertEquals(PremiumPolicy.FREE_DAILY_AI_LIMIT, vm.remainingFreeAiQuota.value)

        // Selecting a Premium theme when Free opens the upgrade dialog instead of applying it
        val luxuryTheme = AppThemeRegistry.allThemes.first { it.isPremium }
        val previousThemeId = vm.selectedThemeId.value
        vm.selectTheme(luxuryTheme)
        assertEquals(previousThemeId, vm.selectedThemeId.value)
        assertTrue(vm.showPremiumUpgradeDialog.value)
        vm.closePremiumUpgradeDialog()

        // Saving a manual version checkpoint when Free opens the upgrade dialog
        vm.saveManualVersionCheckpoint(
            note = NoteEntity(id = 1L, syncId = "n1", title = "Note", content = "Body"),
            currentTitle = "Note",
            currentContent = "Body",
            currentPagesJson = "",
            currentChecklist = emptyList(),
            currentCategory = "General"
        )
        assertTrue(vm.showPremiumUpgradeDialog.value)
        vm.closePremiumUpgradeDialog()

        // Consume all 8 daily Free AI requests; 9th triggers upgrade dialog
        repeat(PremiumPolicy.FREE_DAILY_AI_LIMIT) {
            assertTrue(vm.consumeAiQuotaIfAllowed())
        }
        assertEquals(0, vm.remainingFreeAiQuota.value)
        assertFalse(vm.consumeAiQuotaIfAllowed())
        assertTrue(vm.showPremiumUpgradeDialog.value)
        vm.closePremiumUpgradeDialog()

        // Legacy offline redeem code has been completely removed
        val redeemMethods = FluffyViewModel::class.java.methods.filter { it.name == "redeemPremiumCode" }
        assertTrue(redeemMethods.isEmpty())

        // Plan expiration & revocation checks
        val now = 1_700_000_000_000L
        val monthlyExpires = PremiumPlanDuration.MONTHLY.computeExpiresAt(now)
        assertTrue(monthlyExpires > now)
        assertEquals(0L, PremiumPlanDuration.LIFETIME.computeExpiresAt(now))

        val activeMonthly = PremiumRequestItem(
            userId = "u1",
            status = PremiumRequestStatus.APPROVED.id,
            planDuration = PremiumPlanDuration.MONTHLY.id,
            expiresAt = now + 60_000L
        )
        assertTrue(activeMonthly.isCurrentlyActive(now))
        assertFalse(activeMonthly.isExpired(now))

        val expiredMonthly = activeMonthly.copy(expiresAt = now - 1L)
        assertTrue(expiredMonthly.isExpired(now))
        assertFalse(expiredMonthly.isCurrentlyActive(now))

        val rejectedReq = activeMonthly.copy(status = PremiumRequestStatus.REJECTED.id, rejectionReason = "Incomplete details")
        assertFalse(rejectedReq.isCurrentlyActive(now))

        // Primary & Dynamic Secondary Admin authorization
        assertTrue(AdminAccountPolicy.isPrimaryAdminEmail("Charfeddine23aa@gmail.com"))
        assertFalse(AdminAccountPolicy.isPrimaryAdminEmail("helper@example.com"))
        assertFalse(AdminAccountPolicy.isAdminEmail("helper@example.com", emptySet()))
        assertTrue(AdminAccountPolicy.isAdminEmail("Helper@Example.com", setOf("helper@example.com")))
    }

    @Test
    fun `luxury premium profile card button opens Fluffy Crown VIP screen and transitions to pending then vip`() {
        var premiumState by mutableStateOf(false)
        var linkedState by mutableStateOf(false)
        var ownRequestState by mutableStateOf<PremiumRequestItem?>(null)
        var showVipScreen by mutableStateOf(false)
        var authTriggered = false

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Box {
                        LuxuryPremiumProfileCard(
                            isPremium = premiumState,
                            isDark = true,
                            isArabic = false,
                            isCloudLinked = linkedState,
                            ownRequest = ownRequestState,
                            onOpenFullDetails = { showVipScreen = true }
                        )
                        PremiumUpgradeDialog(
                            visible = showVipScreen,
                            isPremium = premiumState,
                            isDark = true,
                            isArabic = false,
                            isCloudLinked = linkedState,
                            ownRequest = ownRequestState,
                            onRequestAuth = {
                                authTriggered = true
                                linkedState = true
                            },
                            onSubmitActivationRequest = { note ->
                                ownRequestState = PremiumRequestItem(
                                    userId = "user_1",
                                    userEmail = "user@example.com",
                                    displayName = "Test User",
                                    note = note,
                                    status = PremiumRequestStatus.PENDING.id
                                )
                            },
                            onDismiss = { showVipScreen = false }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("luxury_premium_profile_card").assertIsDisplayed()
        composeRule.onNodeWithText("Fluffy Crown VIP").assertIsDisplayed()

        // Pressing Fluffy Crown VIP button opens full Fluffy Crown VIP screen
        composeRule.onNodeWithTag("luxury_premium_profile_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fluffy_crown_vip_screen").assertIsDisplayed()

        // Unlinked account prompts Google Sign-In
        composeRule.onNodeWithTag("premium_dialog_link_google_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(authTriggered)

        // Re-open Fluffy Crown VIP screen now linked and submit activation request
        composeRule.onNodeWithTag("luxury_premium_profile_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("premium_request_note_input").performScrollTo().performTextInput("Please activate my account")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("premium_request_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(PremiumRequestStatus.PENDING, ownRequestState?.parsedStatus)
        composeRule.onNodeWithTag("premium_dialog_pending_badge").performScrollTo().assertIsDisplayed()

        // Dismiss screen and simulate admin approval arriving from Firestore
        composeRule.onNodeWithTag("premium_dialog_close").performClick()
        composeRule.waitForIdle()
        ownRequestState = ownRequestState?.copy(status = PremiumRequestStatus.APPROVED.id)
        premiumState = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("VIP ✓").assertIsDisplayed()
        composeRule.onNodeWithTag("luxury_premium_profile_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Premium Mode Active").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun `redesigned knowledge graph fits compact 320dp phone screen without horizontal overflow`() {
        val sampleNotes = listOf(
            NoteEntity(id = 1L, syncId = "g1", title = "Project Alpha", content = "#design [[Roadmap]]"),
            NoteEntity(id = 2L, syncId = "g2", title = "Roadmap", content = "#planning #design")
        )

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                    KnowledgeGraphSheet(
                        visible = true,
                        notes = sampleNotes,
                        isDark = true,
                        isArabic = false,
                        isPremium = false,
                        onRequestPremiumUpgrade = {},
                        onOpenNote = {},
                        onFilterByTag = {},
                        onDismiss = {}
                    )
                }
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("knowledge_graph_dialog")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val closeBounds = composeRule.onNodeWithTag("knowledge_graph_close_btn")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val searchBounds = composeRule.onNodeWithTag("knowledge_graph_search")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val canvasBounds = composeRule.onNodeWithTag("knowledge_graph_canvas")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val bannerBounds = composeRule.onNodeWithTag("knowledge_graph_premium_banner")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("knowledge_graph_upgrade_btn").assertIsDisplayed()

        assertTrue("Dialog left >= 0dp", dialogBounds.left >= 0.dp)
        assertTrue("Dialog right <= 320dp (${dialogBounds.right})", dialogBounds.right <= 320.dp)
        assertTrue("Close button inside 320dp (${closeBounds.right})", closeBounds.right <= 320.dp)
        assertTrue("Search bar inside 320dp (${searchBounds.right})", searchBounds.right <= 320.dp)
        assertTrue("Canvas inside 320dp (${canvasBounds.right})", canvasBounds.right <= 320.dp)
        assertTrue("Banner inside 320dp (${bannerBounds.right})", bannerBounds.right <= 320.dp)
        assertTrue("Banner bottom inside 640dp (${bannerBounds.bottom})", bannerBounds.bottom <= 640.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun `knowledge graph keeps bottom action buttons visible inside viewport in premium mode`() {
        val sampleNotes = listOf(
            NoteEntity(id = 1L, syncId = "g1", title = "Project Alpha", content = "#design [[Roadmap]]"),
            NoteEntity(id = 2L, syncId = "g2", title = "Roadmap", content = "#planning #design")
        )

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                        KnowledgeGraphSheet(
                            visible = true,
                            notes = sampleNotes,
                            isDark = true,
                            isArabic = false,
                            isPremium = true,
                            onRequestPremiumUpgrade = {},
                            onOpenNote = {},
                            onFilterByTag = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        val canvasBounds = composeRule.onNodeWithTag("knowledge_graph_canvas")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val summaryBounds = composeRule.onNodeWithTag("knowledge_graph_summary_card")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val inspectBtnBounds = composeRule.onNodeWithTag("knowledge_graph_inspect_top_btn")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("Inspect Top").assertIsDisplayed()

        assertTrue("Canvas fills available height (${canvasBounds.bottom - canvasBounds.top})", (canvasBounds.bottom - canvasBounds.top) >= 220.dp)
        assertTrue("Summary card fits inside 640dp (${summaryBounds.bottom})", summaryBounds.bottom <= 640.dp)
        assertTrue("Inspect button fits inside 640dp (${inspectBtnBounds.bottom})", inspectBtnBounds.bottom <= 640.dp)

        composeRule.onNodeWithTag("knowledge_graph_inspect_top_btn").performClick()
        val selectedCardBounds = composeRule.onNodeWithTag("knowledge_graph_selected_card")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue("Selected card fits inside 640dp (${selectedCardBounds.bottom})", selectedCardBounds.bottom <= 640.dp)
    }

    @Test
    @Config(qualifiers = "w412dp-h880dp-mdpi")
    fun `knowledge graph expands canvas to fill standard phone screen within safe bounds`() {
        val sampleNotes = listOf(
            NoteEntity(id = 1L, syncId = "g1", title = "Project Alpha", content = "#design [[Roadmap]]"),
            NoteEntity(id = 2L, syncId = "g2", title = "Roadmap", content = "#planning #design")
        )

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Box(modifier = Modifier.width(412.dp).height(880.dp)) {
                        KnowledgeGraphSheet(
                            visible = true,
                            notes = sampleNotes,
                            isDark = true,
                            isArabic = false,
                            isPremium = true,
                            onRequestPremiumUpgrade = {},
                            onOpenNote = {},
                            onFilterByTag = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("knowledge_graph_dialog")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val canvasBounds = composeRule.onNodeWithTag("knowledge_graph_canvas")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val summaryBounds = composeRule.onNodeWithTag("knowledge_graph_summary_card")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        assertTrue("Dialog fills width (${dialogBounds.right})", dialogBounds.right <= 412.dp && dialogBounds.left >= 0.dp)
        assertTrue("Canvas expands >= 450dp on 880dp phone (${canvasBounds.bottom - canvasBounds.top})", (canvasBounds.bottom - canvasBounds.top) >= 450.dp)
        assertTrue("Summary card fits cleanly inside 880dp (${summaryBounds.bottom})", summaryBounds.bottom <= 880.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h540dp-mdpi")
    fun `knowledge graph keeps reset and inspect buttons unclipped in tight safe area and handles touch gestures cleanly`() {
        val sampleNotes = listOf(
            NoteEntity(id = 1L, syncId = "g1", title = "OBSIDIAN", content = "#Accounts #Developer"),
            NoteEntity(id = 2L, syncId = "g2", title = "Vaultix", content = "#Developer [[OBSIDIAN]]")
        )
        var backgroundClicked = false
        var dismissed = false

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Box(modifier = Modifier.width(360.dp).height(540.dp)) {
                        androidx.compose.material3.Button(
                            onClick = { backgroundClicked = true },
                            modifier = Modifier
                        ) {
                            androidx.compose.material3.Text("Behind Overlay")
                        }
                        KnowledgeGraphSheet(
                            visible = true,
                            notes = sampleNotes,
                            isDark = true,
                            isArabic = false,
                            isPremium = true,
                            onRequestPremiumUpgrade = {},
                            onOpenNote = {},
                            onFilterByTag = {},
                            onDismiss = { dismissed = true }
                        )
                    }
                }
            }
        }

        val closeBounds = composeRule.onNodeWithTag("knowledge_graph_close_btn")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val resetBounds = composeRule.onNodeWithTag("knowledge_graph_reset_btn")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val inspectBounds = composeRule.onNodeWithTag("knowledge_graph_inspect_top_btn")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        assertTrue("Close button inside top bound (${closeBounds.top})", closeBounds.top >= 0.dp)
        assertTrue("Reset button bottom unclipped inside 540dp (${resetBounds.bottom})", resetBounds.bottom <= 540.dp)
        assertTrue("Inspect button bottom unclipped inside 540dp (${inspectBounds.bottom})", inspectBounds.bottom <= 540.dp)

        // Tap the top-left overlay area (where the underlying button sits) via real pointer input
        composeRule.onRoot().performTouchInput {
            click(Offset(40f, 30f))
        }
        assertFalse("Background behind full-screen Knowledge Graph must not be triggered", backgroundClicked)

        // Real finger touch on buttons includes tiny micro-movement between DOWN and UP:
        // verify Reset View, Inspect Top, and Close respond reliably without canceling or freezing.
        composeRule.onNodeWithTag("knowledge_graph_reset_btn").performTouchInput {
            down(center)
            moveBy(Offset(2f, 2f))
            up()
        }
        composeRule.onNodeWithTag("knowledge_graph_inspect_top_btn").performTouchInput {
            down(center)
            moveBy(Offset(2f, 2f))
            up()
        }
        composeRule.onNodeWithTag("knowledge_graph_selected_card").assertIsDisplayed()

        composeRule.onNodeWithTag("knowledge_graph_close_btn").performTouchInput {
            down(center)
            moveBy(Offset(1.5f, 1.5f))
            up()
        }
        assertTrue("Close button must dismiss Knowledge Graph cleanly", dismissed)
    }

    @Test
    fun `firestore error logger builds structured OperationType json safely`() {
        val fsError = FirebaseFirestoreException(
            "Missing or insufficient permissions.",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        val rawJson = FirebaseSyncRepository.handleFirestoreError(
            exception = fsError,
            operationType = OperationType.LIST,
            path = "users/test_uid/notes"
        )
        val obj = JSONObject(rawJson)
        assertEquals("list", obj.getString("operationType"))
        assertEquals("users/test_uid/notes", obj.getString("path"))
        assertTrue(obj.getString("error").contains("Missing or insufficient permissions"))
        assertTrue(obj.has("authInfo"))
        assertTrue(obj.getJSONObject("authInfo").has("providerInfo"))
    }

    @Test
    fun `topbar merges category and folder filters into sort button and removes spotlight and stats icons`() {
        val sampleFolders = listOf(
            NoteFolderEntity(id = 10L, name = "WorkSpace", parentFolderId = null, colorArgb = 0xFF38BDF8L)
        )
        val sampleNotes = listOf(
            NoteEntity(id = 1L, syncId = "n1", title = "Task 1", folderId = 10L)
        )
        var pickedCategory = "ALL"
        var pickedFolder: Long? = null
        var pickedSort = NotesSortOrder.CUSTOM
        var managerOpened = false

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    FluffyTopBar(
                        isDark = true,
                        isArabic = false,
                        isGridView = true,
                        searchQuery = "",
                        onSearchChange = {},
                        onOpenProfile = {},
                        onToggleViewMode = {},
                        onOpenSettings = {},
                        sortOrder = pickedSort,
                        onSelectSortOrder = { pickedSort = it },
                        selectedCategory = pickedCategory,
                        onSelectCategory = { pickedCategory = it },
                        folders = sampleFolders,
                        folderNotes = sampleNotes,
                        selectedFolderId = pickedFolder,
                        onSelectFolder = { pickedFolder = it },
                        onOpenFolderManager = { managerOpened = true }
                    )
                }
            }
        }

        // Insights & Spotlight next to cloud are permanently removed from FluffyTopBar
        composeRule.onNodeWithTag("stats_button").assertDoesNotExist()
        composeRule.onNodeWithTag("spotlight_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("topbar_cloud_auth_button").assertIsDisplayed()

        // Open merged Sort & Filter dropdown inside search container
        composeRule.onNodeWithTag("notes_sort_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("category_chip_FAVORITES").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.waitForIdle()
        assertEquals("FAVORITES", pickedCategory)

        composeRule.onNodeWithTag("notes_sort_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_chip_10").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.waitForIdle()
        assertEquals(10L, pickedFolder)

        composeRule.onNodeWithTag("notes_sort_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_sort_option_updated_desc").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.waitForIdle()
        assertEquals(NotesSortOrder.UPDATED_DESC, pickedSort)

        composeRule.onNodeWithTag("notes_sort_toggle").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_manage_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(managerOpened)
    }

    @Test
    fun `settings drawer exposes Insights button and opens inline inside drawer`() {
        var statsOpened = false
        var drawerClosed = false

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
                        onOpenStats = { statsOpened = true }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_insights_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Insights").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_insights_button").performClick()
        composeRule.waitForIdle()
        assertFalse(drawerClosed)
        assertFalse(statsOpened)
        composeRule.onNodeWithTag("settings_drawer_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("stats_insights_content").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_insights_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `admin account policy recognizes charfeddine23aa gmail exclusively`() {
        assertTrue(AdminAccountPolicy.isAdminEmail("charfeddine23aa@gmail.com"))
        assertTrue(AdminAccountPolicy.isAdminEmail("  Charfeddine23AA@Gmail.com "))
        assertFalse(AdminAccountPolicy.isAdminEmail("other.user@gmail.com"))
        assertFalse(AdminAccountPolicy.isAdminEmail(""))
        assertFalse(AdminAccountPolicy.isAdminEmail(null))
    }

    @Test
    fun `account profile screen shows admin requests console only for admin and handles approve and reject`() {
        var activeUser by mutableStateOf(
            FirebaseUserInfo(
                uid = "regular_uid",
                email = "regular.user@gmail.com",
                displayName = "Regular User",
                photoUrl = null
            )
        )
        val reviewedDecisions = mutableListOf<Pair<String, Boolean>>()
        val pendingRequests = listOf(
            PremiumRequestItem(
                userId = "u1",
                userEmail = "alice@example.com",
                displayName = "Alice",
                note = "Requesting PRO access",
                status = PremiumRequestStatus.PENDING.id,
                updatedAt = 1_700_000_000_000L
            ),
            PremiumRequestItem(
                userId = "u2",
                userEmail = "bob@example.com",
                displayName = "Bob",
                note = "Second request",
                status = PremiumRequestStatus.PENDING.id,
                updatedAt = 1_700_000_001_000L
            )
        )

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            val isAdmin = AdminAccountPolicy.isAdminEmail(activeUser.email)
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    AccountProfileScreen(
                        currentUser = activeUser,
                        isGuestMode = false,
                        firstName = "",
                        lastName = "",
                        avatarChoice = "",
                        useGoogleAccountName = true,
                        cloudSyncStatus = CloudSyncStatus.Disconnected,
                        isDark = true,
                        isArabic = false,
                        isPremium = isAdmin,
                        isAdminUser = isAdmin,
                        adminPremiumRequests = if (isAdmin) pendingRequests else emptyList(),
                        onReviewPremiumRequest = { uid, approve ->
                            reviewedDecisions.add(uid to approve)
                        },
                        onUpdateProfileName = { _, _ -> },
                        onToggleUseGoogleAccountName = {},
                        onSelectCustomPhoto = {},
                        onSelectPresetAvatar = {},
                        onUseGooglePhoto = {},
                        onUseInitialsAvatar = {},
                        onOpenAuthDialog = {},
                        onSyncCloudNow = {},
                        onSignOutFirebase = {},
                        driveBackupState = GoogleDriveBackupUiState(
                            autoBackupEnabled = true,
                            isAuthorized = true,
                            lastBackupAt = 1_700_000_000_000L,
                            lastBackupSizeBytes = 4096L
                        ),
                        onToggleDriveAutoBackup = {},
                        onBackupToDriveNow = {},
                        onRestoreFromDriveNow = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Regular (non-premium) user sees Fluffy Crown VIP and MUST NOT see Admin console button
        composeRule.onNodeWithTag("luxury_premium_profile_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Fluffy Crown VIP").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_console_open_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_premium_requests_card").assertDoesNotExist()

        // Google Drive, Backup & Restore, and Cloud Sync sit inside ONE unified frame in order
        composeRule.onNodeWithTag("account_cloud_services_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_drive_backup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_manual_backup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_cloud_sync_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drive_backup_now_button").assertDoesNotExist()
        val driveTop = composeRule.onNodeWithTag("account_drive_backup_card").fetchSemanticsNode().boundsInRoot.top
        val manualTop = composeRule.onNodeWithTag("account_manual_backup_card").fetchSemanticsNode().boundsInRoot.top
        val cloudTop = composeRule.onNodeWithTag("account_cloud_sync_card").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Backup & Restore (top=$manualTop) should be below Google Drive (top=$driveTop)", manualTop > driveTop)
        assertTrue("Cloud Sync (top=$cloudTop) should be below Backup & Restore (top=$manualTop)", cloudTop > manualTop)

        // Tapping Google Drive opens the dedicated Google Drive page cleanly (Access Notice moved to Admin Console)
        composeRule.onNodeWithTag("account_drive_backup_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_drive_backup_detail_page").assertIsDisplayed()
        composeRule.onNodeWithText("Access Notice").assertDoesNotExist()
        composeRule.onNodeWithTag("drive_last_backup_time_line").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drive_last_backup_size_line").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drive_backup_now_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drive_backup_restore_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_drive_change_account_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Switch account").assertIsDisplayed()
        composeRule.onNodeWithTag("account_drive_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_drive_backup_detail_page").assertDoesNotExist()

        // Switch signed-in user to charfeddine23aa@gmail.com (isPremium = true, isAdmin = true)
        activeUser = FirebaseUserInfo(
            uid = "admin_uid",
            email = "charfeddine23aa@gmail.com",
            displayName = "Charfeddine Admin",
            photoUrl = null
        )
        composeRule.waitForIdle()

        // Premium account hides Fluffy Crown VIP card and renders icon-only premium badge without "Premium" text pill
        composeRule.onNodeWithTag("luxury_premium_profile_card").assertDoesNotExist()
        composeRule.onNodeWithTag("account_tier_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Premium").assertDoesNotExist()

        // Admin Console is an action button that opens Admin Console page when tapped
        composeRule.onNodeWithTag("admin_premium_requests_card").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_console_open_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_console_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_premium_requests_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_request_item_u1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_approve_request_u1").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_reject_request_u2").performScrollTo().performClick()

        assertEquals(listOf("u1" to true, "u2" to false), reviewedDecisions)

        composeRule.onNodeWithTag("admin_console_close_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_console_dialog").assertDoesNotExist()
    }

    @Test
    fun `settings drawer account cloud removes edit profile button, gates VIP for non-premium, and puts cloud sync at bottom`() {
        var premiumState by mutableStateOf(false)
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Box(modifier = Modifier.width(420.dp).height(900.dp)) {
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
                            isCloudSignedIn = true,
                            isPremium = premiumState,
                            isAdminUser = true,
                            profileDisplayName = "Charfeddine",
                            profileEmail = "charfeddine23aa@gmail.com",
                            cloudSyncStatus = CloudSyncStatus.Synced(syncedCount = 5, lastSyncAt = 1_700_000_000_000L),
                            initialSubPage = "ACCOUNT_CLOUD"
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Edit Photo & Name button removed
        composeRule.onNodeWithTag("settings_profile_button").assertDoesNotExist()
        composeRule.onNodeWithText("Edit Photo & Name").assertDoesNotExist()

        // 3. Fluffy Crown VIP shown for non-premium account
        composeRule.onNodeWithTag("luxury_premium_profile_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Fluffy Crown VIP").assertIsDisplayed()

        // 4. Admin Console appears as an action button (not expanded inline)
        composeRule.onNodeWithTag("admin_premium_requests_card").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_console_open_btn").performScrollTo().assertIsDisplayed()

        // 5. Google Drive, Backup & Restore (Files / Drive), and Cloud Sync Active share ONE unified frame and each opens a dedicated settings sub-page when tapped
        composeRule.onNodeWithTag("settings_account_cloud_services_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_drive_backup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_drive_auto_backup_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_manual_backup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Backup & Restore (Files / Drive)").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_manual_backup_export").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_cloud_sync_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cloud Sync Active").assertIsDisplayed()
        composeRule.onNodeWithTag("firebase_sync_now_button").assertDoesNotExist()
        val driveTop = composeRule.onNodeWithTag("settings_drive_backup_card").fetchSemanticsNode().boundsInRoot.top
        val manualTop = composeRule.onNodeWithTag("settings_manual_backup_card").fetchSemanticsNode().boundsInRoot.top
        val cloudTop = composeRule.onNodeWithTag("settings_cloud_sync_card").fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Backup & Restore (top=$manualTop) must be below Drive (top=$driveTop)",
            manualTop > driveTop
        )
        assertTrue(
            "Cloud Sync (top=$cloudTop) must be below Backup & Restore (top=$manualTop)",
            cloudTop > manualTop
        )

        // Tap Google Drive row -> enters dedicated Google Drive settings page (Access Notice moved to Admin Console)
        composeRule.onNodeWithTag("settings_drive_backup_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_drive_backup_detail_page").assertIsDisplayed()
        composeRule.onNodeWithText("Access Notice").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_drive_auto_backup_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_drive_change_account_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Switch account").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // Tap Backup & Restore card -> enters dedicated Backup & Restore settings page
        composeRule.onNodeWithTag("settings_manual_backup_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_backup_restore_detail_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_manual_backup_export").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_manual_backup_restore").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // Tap Cloud Sync Active card -> enters dedicated Cloud Sync settings page
        composeRule.onNodeWithTag("settings_cloud_sync_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_cloud_sync_detail_card").assertIsDisplayed()
        composeRule.onNodeWithTag("firebase_sync_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("firebase_sign_out_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_subpage_back").performClick()
        composeRule.waitForIdle()

        // 2 & 3. Switching to Premium hides Fluffy Crown VIP and shows standalone Premium icon without container pill
        premiumState = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("luxury_premium_profile_card").assertDoesNotExist()
        composeRule.onNodeWithTag("account_tier_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Premium Account").assertIsDisplayed()
        composeRule.onNodeWithText("Premium").assertDoesNotExist()

        // Tapping Admin Console button opens the full Admin Console page
        composeRule.onNodeWithTag("admin_console_open_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_console_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_premium_requests_card").assertIsDisplayed()
    }

    @Test
    fun `premium upgrade dialog shows Fluffy Crown VIP gate and Request Premium action without redeem code field`() {
        var submittedNote: String? = null
        var submittedPlan: PremiumPlanDuration? = null
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    PremiumUpgradeDialog(
                        visible = true,
                        isPremium = false,
                        isDark = true,
                        isArabic = false,
                        isCloudLinked = true,
                        onSubmitActivationRequestWithPlan = { note, plan ->
                            submittedNote = note
                            submittedPlan = plan
                        },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fluffy Crown VIP").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_request_submit_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Request Premium").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_redeem_code_input").assertDoesNotExist()
        composeRule.onNodeWithTag("dialog_plan_yearly").performScrollTo().performClick()
        composeRule.onNodeWithTag("premium_request_note_input").performScrollTo().performTextInput("Unlock please")
        composeRule.onNodeWithTag("premium_request_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Unlock please", submittedNote)
        assertEquals(PremiumPlanDuration.YEARLY, submittedPlan)
    }

    @Test
    fun `admin console supports filter tabs search rejection reason plan selection delete and secondary admins`() {
        val requests = listOf(
            PremiumRequestItem(
                userId = "u1",
                userEmail = "alice@example.com",
                displayName = "Alice",
                note = "Pro designer",
                status = PremiumRequestStatus.PENDING.id,
                planDuration = PremiumPlanDuration.MONTHLY.id,
                updatedAt = 1_700_000_003_000L
            ),
            PremiumRequestItem(
                userId = "u2",
                userEmail = "bob@example.com",
                displayName = "Bob",
                note = "Student",
                status = PremiumRequestStatus.APPROVED.id,
                planDuration = PremiumPlanDuration.LIFETIME.id,
                updatedAt = 1_700_000_002_000L
            ),
            PremiumRequestItem(
                userId = "u3",
                userEmail = "carol@example.com",
                displayName = "Carol",
                note = "Spam",
                status = PremiumRequestStatus.REJECTED.id,
                rejectionReason = "Unverified",
                updatedAt = 1_700_000_001_000L
            )
        )
        var lastDecision: Triple<String, Boolean, Pair<String, PremiumPlanDuration>>? = null
        var deletedId: String? = null
        var addedAdminEmail: String? = null
        var removedAdminEmail: String? = null

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Column(
                        modifier = Modifier
                            .width(420.dp)
                            .height(900.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        AdminPremiumRequestsCard(
                            requests = requests,
                            reviewingUserId = null,
                            isDark = true,
                            isArabic = false,
                            onReviewRequestDetailed = { uid, approve, reason, plan ->
                                lastDecision = Triple(uid, approve, reason to plan)
                            },
                            onDeleteRequest = { uid -> deletedId = uid },
                            isPrimaryAdmin = true,
                            secondaryAdmins = listOf(AdminAccountEntry(email = "sub@example.com", addedByEmail = "charfeddine23aa@gmail.com")),
                            onAddSecondaryAdmin = { email -> addedAdminEmail = email },
                            onRemoveSecondaryAdmin = { email -> removedAdminEmail = email }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()

        // Filter to Pending -> only Alice is shown
        composeRule.onNodeWithTag("admin_filter_pending").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_request_item_u1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_request_item_u2").assertDoesNotExist()

        // Reject Alice with custom reason
        composeRule.onNodeWithTag("admin_reject_reason_toggle_u1").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_reject_reason_input_u1").performScrollTo().performTextInput("Need details")
        composeRule.onNodeWithTag("admin_reject_request_u1").performScrollTo().performClick()
        assertEquals("u1", lastDecision?.first)
        assertEquals(false, lastDecision?.second)
        assertEquals("Need details", lastDecision?.third?.first)

        // Scroll back to header vertically, then filter to Rejected & Delete Carol
        composeRule.onNodeWithTag("admin_pending_count_badge").performScrollTo()
        composeRule.onNodeWithTag("admin_filter_rejected").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_delete_request_u3").performScrollTo().performClick()
        assertEquals("u3", deletedId)

        // Primary admin manages secondary admins
        composeRule.onNodeWithTag("admin_team_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_add_admin_input").performScrollTo().performTextInput("newhelper@example.com")
        composeRule.onNodeWithTag("admin_add_admin_btn").performScrollTo().performClick()
        assertEquals("newhelper@example.com", addedAdminEmail)

        composeRule.onNodeWithTag("admin_remove_admin_sub@example.com").performScrollTo().performClick()
        assertEquals("sub@example.com", removedAdminEmail)
    }

    @Test
    fun `topbar and settings drawer show pending admin badge when requests are pending`() {
        var showDrawer by mutableStateOf(false)
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Box(modifier = Modifier.width(420.dp).height(880.dp)) {
                        if (!showDrawer) {
                            FluffyTopBar(
                                isDark = true,
                                isArabic = false,
                                isGridView = true,
                                searchQuery = "",
                                onSearchChange = {},
                                onOpenProfile = {},
                                onToggleViewMode = {},
                                onOpenSettings = { showDrawer = true },
                                pendingAdminRequestsCount = 3
                            )
                        } else {
                            SettingsDrawer(
                                isOpen = true,
                                onClose = { showDrawer = false },
                                isDark = true,
                                isArabic = false,
                                isGridView = true,
                                isBiometricEnabled = false,
                                onToggleBiometric = {},
                                onLockAppNow = {},
                                onToggleTheme = {},
                                onToggleViewMode = {},
                                pendingAdminRequestsCount = 3
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_admin_pending_badge", useUnmergedTree = true).assertIsDisplayed()

        showDrawer = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_admin_pending_badge", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `performSignOut wipes local notes folders vault versions and snapshots`(): Unit = runBlocking {
        val realDb = FluffyDatabase.getDatabase(app)
        realDb.noteDao().deleteAllNotes()
        realDb.noteFolderDao().deleteAllFolders()
        realDb.vaultDao().deleteAllVaultItems()
        realDb.noteVersionDao().deleteAllVersions()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)

        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val prefs = app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, "uid_account_a").commit()

        val accountANote = NoteEntity(
            id = 0L,
            syncId = "sync_a1",
            title = "Account A Secret Note",
            content = "Private content from Account A"
        )
        realDb.noteDao().insertNote(accountANote)
        realDb.noteFolderDao().insertFolder(NoteFolderEntity(name = "Account A Folder"))
        realDb.vaultDao().upsertEditedVaultItem(
            VaultItemEntity(
                id = "vault_a1",
                title = "Secret Vault Item",
                literalContent = "Secret",
                fileName = "",
                mimeType = "text/plain",
                localFilePath = "",
                byteSize = 6L,
                sha256 = "abc"
            )
        )
        realDb.noteVersionDao().insertVersion(
            NoteVersionEntity(
                noteSyncId = "sync_a1",
                title = "Account A Secret Note",
                content = "Private content from Account A"
            )
        )
        LocalDeviceStorageManager.saveNotesLiteralSnapshot(app, listOf(accountANote))
        FluffyWidgetCache.syncFromNotes(app, listOf(accountANote))

        assertEquals(1, realDb.noteDao().getAllNotesOnce().size)

        vm.performSignOut()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertTrue(realDb.noteDao().getAllNotesOnce().isEmpty())
        assertTrue(realDb.noteFolderDao().getAllFoldersOnce().isEmpty())
        assertTrue(realDb.vaultDao().getAllVaultItemsOnce().isEmpty())
        assertTrue(realDb.noteVersionDao().getVersionsForSyncIdOnce("sync_a1").isEmpty())
        assertTrue(LocalDeviceStorageManager.loadNotesLiteralSnapshot(app).isEmpty())
        assertTrue(FluffyWidgetCache.loadCachedNotes(app).isEmpty())
        assertEquals("", prefs.getString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, "").orEmpty())
    }

    @Test
    fun `switching directly from Account A to Account B clears Account A local data`(): Unit = runBlocking {
        val realDb = FluffyDatabase.getDatabase(app)
        realDb.noteDao().deleteAllNotes()
        realDb.noteFolderDao().deleteAllFolders()
        realDb.vaultDao().deleteAllVaultItems()
        realDb.noteVersionDao().deleteAllVersions()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)

        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val prefs = app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, "uid_account_a").commit()

        val accountANote = NoteEntity(
            id = 0L,
            syncId = "sync_direct_a",
            title = "Leftover Note A",
            content = "Must not leak to Account B"
        )
        realDb.noteDao().insertNote(accountANote)
        realDb.noteFolderDao().insertFolder(NoteFolderEntity(name = "Folder A"))
        LocalDeviceStorageManager.saveNotesLiteralSnapshot(app, listOf(accountANote))

        assertEquals(1, realDb.noteDao().getAllNotesOnce().size)

        vm.switchAccountDataOwnerIfNeeded("uid_account_b")
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertTrue(realDb.noteDao().getAllNotesOnce().isEmpty())
        assertTrue(realDb.noteFolderDao().getAllFoldersOnce().isEmpty())
        assertTrue(LocalDeviceStorageManager.loadNotesLiteralSnapshot(app).isEmpty())
        assertEquals("uid_account_b", prefs.getString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, ""))

        realDb.noteDao().deleteAllNotes()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
    }

    @Test
    fun `first sign in from guest mode keeps initial guest notes`(): Unit = runBlocking {
        val realDb = FluffyDatabase.getDatabase(app)
        realDb.noteDao().deleteAllNotes()
        realDb.noteFolderDao().deleteAllFolders()
        realDb.vaultDao().deleteAllVaultItems()
        realDb.noteVersionDao().deleteAllVersions()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)

        val prefs = app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        prefs.edit().remove(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID).commit()

        val guestNote = NoteEntity(
            id = 0L,
            syncId = "sync_guest_1",
            title = "Guest Draft Note",
            content = "Keep me on first login"
        )
        realDb.noteDao().insertNote(guestNote)

        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        vm.switchAccountDataOwnerIfNeeded("uid_first_user")
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val remainingNotes = realDb.noteDao().getAllNotesOnce()
        assertEquals(1, remainingNotes.size)
        assertEquals("Guest Draft Note", remainingNotes.first().title)
        assertEquals("uid_first_user", prefs.getString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, ""))

        realDb.noteDao().deleteAllNotes()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
    }

    @Test
    fun `google drive backup bundle schema v3 preserves folders hierarchy and notes folderId`(): Unit = runBlocking {
        val settings = FluffySettingsSnapshot(
            isDarkMode = true,
            isArabic = false,
            isGridView = true,
            isBiometricEnabled = false,
            selectedCategory = "ALL"
        )
        val rootFolder = NoteFolderEntity(
            id = 10L,
            name = "Work",
            parentFolderId = null,
            colorArgb = 0xFF3B82F6L
        )
        val childFolder = NoteFolderEntity(
            id = 11L,
            name = "Q4 Planning",
            parentFolderId = 10L,
            colorArgb = 0xFF10B981L
        )
        val note = NoteEntity(
            id = 55L,
            syncId = "sync_drive_folder_note",
            title = "Roadmap",
            content = "Ship Google Drive Auto Backup",
            folderId = 11L
        )

        val json = LocalDeviceStorageManager.buildAndPersistFullBackupJson(
            context = app,
            settings = settings,
            notes = listOf(note),
            vaultItems = emptyList(),
            folders = listOf(rootFolder, childFolder)
        )
        val parsed = LocalDeviceStorageManager.parseFullBackupBundle(json)

        assertEquals(3, parsed.schemaVersion)
        assertEquals(2, parsed.folders.size)
        val parsedChild = parsed.folders.firstOrNull { it.id == 11L }
        assertNotNull(parsedChild)
        assertEquals(10L, parsedChild?.parentFolderId)
        assertEquals("Q4 Planning", parsedChild?.name)
        assertEquals(1, parsed.notes.size)
        assertEquals(11L, parsed.notes.first().folderId)

        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
    }

    @Test
    fun `google drive repository prefs persistence and account reset roundtrip`() {
        val prefs = app.getSharedPreferences("fluffy_prefs_drive_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val savedState = GoogleDriveBackupUiState(
            autoBackupEnabled = true,
            isAuthorized = true,
            needsConsent = false,
            isBusy = true,
            isRestoring = true,
            lastBackupAt = 1_735_000_123_000L,
            lastBackupSizeBytes = 12_345L,
            lastError = "Temporary error",
            linkedAccountEmail = "backup.user@gmail.com"
        )
        GoogleDriveBackupRepository.saveStatusToPrefs(prefs, savedState)

        val loaded = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        assertTrue(loaded.autoBackupEnabled)
        assertTrue(loaded.isAuthorized)
        assertFalse(loaded.needsConsent)
        assertFalse(loaded.isBusy)
        assertFalse(loaded.isRestoring)
        assertEquals(1_735_000_123_000L, loaded.lastBackupAt)
        assertEquals(12_345L, loaded.lastBackupSizeBytes)
        assertEquals("Temporary error", loaded.lastError)
        assertEquals("backup.user@gmail.com", loaded.linkedAccountEmail)

        GoogleDriveBackupRepository.clearAccountDrivePrefs(prefs)
        val cleared = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        assertFalse(cleared.autoBackupEnabled)
        assertFalse(cleared.isAuthorized)
        assertFalse(cleared.needsConsent)
        assertEquals(0L, cleared.lastBackupAt)
        assertEquals(0L, cleared.lastBackupSizeBytes)
        assertNull(cleared.lastError)
        assertNull(cleared.linkedAccountEmail)
    }

    @Test
    fun `google drive repository rfc3339 parser handles drive timestamps`() {
        val withMillis = GoogleDriveBackupRepository.parseRfc3339Millis("2026-12-13T14:40:10.123Z")
        val withoutMillis = GoogleDriveBackupRepository.parseRfc3339Millis("2026-12-13T14:40:10Z")
        val invalid = GoogleDriveBackupRepository.parseRfc3339Millis("not-a-timestamp")

        assertTrue(withMillis > 0L)
        assertTrue(withoutMillis > 0L)
        assertEquals(123L, withMillis - withoutMillis)
        assertEquals(0L, invalid)
    }

    @Test
    fun `google drive backup schema v3 preserves and restores vault note metadata json`(): Unit = runBlocking {
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
        val originalNote = NoteEntity(
            id = 88L,
            syncId = "vault_meta_sync_88",
            title = "Secret Vault Blueprint",
            content = "Encrypted architectural plan #vault",
            category = "Work",
            colorPreset = "amethyst",
            isPinned = true,
            isFavorite = true,
            reminderAt = 1_800_000_000_000L
        )
        val savedVaultItem = LocalDeviceStorageManager.saveNoteAsVaultItem(app, originalNote)
        val settings = FluffySettingsSnapshot(
            isDarkMode = true,
            isArabic = false,
            isGridView = true,
            isBiometricEnabled = false,
            selectedCategory = "ALL"
        )

        val backupJson = LocalDeviceStorageManager.buildAndPersistFullBackupJson(
            context = app,
            settings = settings,
            notes = emptyList(),
            vaultItems = listOf(savedVaultItem),
            folders = emptyList()
        )
        val parsed = LocalDeviceStorageManager.parseFullBackupBundle(backupJson)
        assertEquals(1, parsed.vaultItems.size)
        val restorable = parsed.vaultItems.first()
        assertFalse(restorable.noteMetaJson.isNullOrBlank())

        // Simulate fresh device restore from Drive JSON
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
        assertNull(LocalDeviceStorageManager.loadVaultNoteMetadata(app, savedVaultItem.id))

        LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
            context = app,
            item = restorable.entity,
            base64Data = restorable.rawFileBase64,
            noteMetaJson = restorable.noteMetaJson
        )
        val restoredMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(app, savedVaultItem.id)
        assertNotNull(restoredMeta)
        assertEquals("Work", restoredMeta?.category)
        assertEquals(true, restoredMeta?.isPinned)
        assertEquals(true, restoredMeta?.isFavorite)
        assertEquals(1_800_000_000_000L, restoredMeta?.reminderAt)

        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
    }

    @Test
    fun `applyRestoredBackupBundle updates existing note by syncId when backup is newer`(): Unit = runBlocking {
        val realDb = FluffyDatabase.getDatabase(app)
        realDb.noteDao().deleteAllNotes()
        realDb.noteFolderDao().deleteAllFolders()
        realDb.vaultDao().deleteAllVaultItems()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)

        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val oldNote = NoteEntity(
            id = 0L,
            syncId = "sync_merge_note_1",
            title = "Old Local Title",
            content = "Old body",
            sortOrder = 2500L,
            createdAt = 1_000L,
            updatedAt = 2_000L
        )
        realDb.noteDao().insertNote(oldNote)

        val newerNote = oldNote.copy(
            id = 999L,
            title = "Newer Drive Title",
            content = "Updated content from Google Drive",
            sortOrder = 0L,
            updatedAt = 9_000L
        )
        val settings = FluffySettingsSnapshot(
            isDarkMode = true,
            isArabic = false,
            isGridView = true,
            isBiometricEnabled = false,
            selectedCategory = "ALL"
        )
        val backupJson = LocalDeviceStorageManager.buildAndPersistFullBackupJson(
            context = app,
            settings = settings,
            notes = listOf(newerNote),
            vaultItems = emptyList(),
            folders = emptyList()
        )

        vm.applyRestoredBackupBundle(backupJson)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val allAfter = realDb.noteDao().getAllNotesOnce().filter { it.syncId == "sync_merge_note_1" }
        assertEquals(1, allAfter.size)
        assertEquals("Newer Drive Title", allAfter.first().title)
        assertEquals("Updated content from Google Drive", allAfter.first().content)
        assertEquals(2500L, allAfter.first().sortOrder)

        realDb.noteDao().deleteAllNotes()
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
    }

    @Test
    fun `cancelling google drive consent resets pending auto backup toggle`() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        vm.pendingDriveAction = FluffyViewModel.DrivePendingAction.ENABLE_AUTO
        vm.driveDelegate.updateDriveState {
            it.copy(autoBackupEnabled = true, isAuthorized = false, needsConsent = true, isBusy = true)
        }
        assertTrue(vm.driveBackupState.value.autoBackupEnabled)

        vm.onGoogleDriveConsentResult(data = null, isCancelled = true)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(vm.driveBackupState.value.autoBackupEnabled)
        assertFalse(vm.driveBackupState.value.isBusy)
        assertFalse(vm.driveBackupState.value.isRestoring)
        assertNull(vm.pendingDriveAction)
    }

    @Test
    fun `google drive card displays concise labels and triggers change account action`() {
        var changeAccountClicks = 0
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    GoogleDriveBackupCard(
                        state = GoogleDriveBackupUiState(
                            autoBackupEnabled = true,
                            isAuthorized = true,
                            linkedAccountEmail = "second.drive@gmail.com"
                        ),
                        isDark = true,
                        isArabic = false,
                        onToggleAutoBackup = {},
                        onBackupNow = {},
                        onRestoreNow = {},
                        onChangeAccount = { changeAccountClicks++ }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Google Drive").assertIsDisplayed()
        composeRule.onNodeWithText("Free 15 GB quota").assertIsDisplayed()
        composeRule.onNodeWithText("Switch account").assertIsDisplayed()
        composeRule.onNodeWithText("Switch account (second.drive@gmail.com)").assertDoesNotExist()
        composeRule.onNodeWithTag("drive_change_account_button").assertIsDisplayed().performClick()
        assertEquals(1, changeAccountClicks)
    }

    @Test
    fun `changeGoogleDriveAccount triggers pendingDriveAccountPicker and consumes cleanly`() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(vm.pendingDriveAccountPicker.value)
        vm.changeGoogleDriveAccount()
        assertTrue(vm.pendingDriveAccountPicker.value)

        vm.consumePendingDriveAccountPicker()
        assertFalse(vm.pendingDriveAccountPicker.value)
    }

    @Test
    fun `parseDriveApiDisabledInfo extracts project number and activation url from 403 json`() {
        val sample403Json = """
            {
              "error": {
                "code": 403,
                "message": "Google Drive API has not been used in project 373915482886 before or it is disabled. Enable it by visiting https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=373915482886 then retry.",
                "details": [
                  {
                    "@type": "type.googleapis.com/google.rpc.ErrorInfo",
                    "reason": "SERVICE_DISABLED",
                    "metadata": {
                      "consumer": "projects/373915482886",
                      "activationUrl": "https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=373915482886"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val (projectRef, url) = GoogleDriveBackupRepository.parseDriveApiDisabledInfo(sample403Json)
        assertEquals("373915482886", projectRef)
        assertEquals(
            "https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=373915482886",
            url
        )
    }

    @Test
    fun `google drive card shows enable api button when disabledProjectUrl is set`() {
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    GoogleDriveBackupCard(
                        state = GoogleDriveBackupUiState(
                            lastError = "Google Drive API is disabled or still propagating in project 373915482886.",
                            disabledProjectUrl = "https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=373915482886"
                        ),
                        isDark = true,
                        isArabic = false,
                        onToggleAutoBackup = {},
                        onBackupNow = {},
                        onRestoreNow = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("drive_enable_api_button").assertIsDisplayed()
        composeRule.onNodeWithText("Enable Google Drive API").assertIsDisplayed()
    }

    @Test
    fun `localBackupStatus prefs round-trip persists timestamps and clears busy flags`() {
        val prefs = app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        GoogleDriveBackupRepository.saveLocalBackupStatusToPrefs(
            prefs,
            LocalFileBackupUiState(
                isExporting = true,
                isImporting = true,
                lastBackupAt = 1_700_000_000_000L,
                lastBackupSizeBytes = 4096L,
                lastRestoreAt = 1_700_000_500_000L,
                lastError = "Disk full"
            )
        )

        val restored = GoogleDriveBackupRepository.loadLocalBackupStatusFromPrefs(prefs)
        assertFalse(restored.isExporting)
        assertFalse(restored.isImporting)
        assertEquals(1_700_000_000_000L, restored.lastBackupAt)
        assertEquals(4096L, restored.lastBackupSizeBytes)
        assertEquals(1_700_000_500_000L, restored.lastRestoreAt)
        assertEquals("Disk full", restored.lastError)

        GoogleDriveBackupRepository.saveLocalBackupStatusToPrefs(prefs, restored.copy(lastError = null))
        assertNull(GoogleDriveBackupRepository.loadLocalBackupStatusFromPrefs(prefs).lastError)
    }

    @Test
    fun `validateAndParseManualBackupJson validates structure and suggested file name format`() = runBlocking {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        val suggested = vm.suggestedManualBackupFileName()
        assertTrue(suggested.startsWith("Fluffy_Backup_"))
        assertTrue(suggested.endsWith(".json"))

        listOf("", "   ", "{broken-json", """{"unrelated":"payload"}""").forEach { bad ->
            var threw = false
            try {
                vm.driveDelegate.validateAndParseManualBackupJson(bad)
            } catch (_: IllegalArgumentException) {
                threw = true
            }
            assertTrue("Expected IllegalArgumentException for payload: $bad", threw)
        }

        val note = NoteEntity(
            id = 1L,
            syncId = "manual_test_note_1",
            title = "Manual Backup Note",
            content = "Saved into JSON file",
            createdAt = 1_000L,
            updatedAt = 2_000L
        )
        val validJson = LocalDeviceStorageManager.buildAndPersistFullBackupJson(
            context = app,
            settings = FluffySettingsSnapshot(
                isDarkMode = true,
                isArabic = false,
                isGridView = false,
                isBiometricEnabled = false,
                selectedCategory = "ALL"
            ),
            notes = listOf(note),
            vaultItems = emptyList(),
            folders = emptyList()
        )
        val parsed = vm.driveDelegate.validateAndParseManualBackupJson(validJson)
        assertEquals(1, parsed.notes.size)
        assertEquals("Manual Backup Note", parsed.notes.first().title)
        LocalDeviceStorageManager.clearAccountWorkspaceData(app)
    }

    @Test
    fun `manual backup card shows Arabic status and disables actions while exporting`() {
        var isExporting by mutableStateOf(false)
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ARABIC) {
                    ManualBackupRestoreCard(
                        state = LocalFileBackupUiState(
                            isExporting = isExporting,
                            lastBackupAt = System.currentTimeMillis(),
                            lastBackupSizeBytes = 2048L
                        ),
                        isDark = true,
                        isArabic = true,
                        onExportToUri = {},
                        onImportFromUri = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("manual_backup_card").assertIsDisplayed()
        composeRule.onNodeWithText("النسخ والاستعادة (ملفات / Drive)").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_backup_export_button").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_backup_restore_button").assertIsDisplayed()

        isExporting = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("جاري تجهيز وحفظ ملف النسخة الاحتياطية...").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_backup_export_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("manual_backup_restore_button").assertIsNotEnabled()
    }

    @Test
    fun `account profile screen renders compact backup card and opens backup settings on click`() {
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    AccountProfileScreen(
                        currentUser = FirebaseUserInfo(
                            uid = "uid_123",
                            displayName = "Test User",
                            email = "test@example.com",
                            photoUrl = null
                        ),
                        isGuestMode = false,
                        firstName = "Test",
                        lastName = "User",
                        avatarChoice = "",
                        useGoogleAccountName = true,
                        cloudSyncStatus = CloudSyncStatus.Disconnected,
                        isDark = true,
                        isArabic = false,
                        onUpdateProfileName = { _, _ -> },
                        onToggleUseGoogleAccountName = {},
                        onSelectCustomPhoto = {},
                        onSelectPresetAvatar = {},
                        onUseGooglePhoto = {},
                        onUseInitialsAvatar = {},
                        onOpenAuthDialog = {},
                        onSyncCloudNow = {},
                        onSignOutFirebase = {},
                        driveBackupState = GoogleDriveBackupUiState(),
                        localBackupState = LocalFileBackupUiState(),
                        onToggleDriveAutoBackup = {},
                        onBackupToDriveNow = {},
                        onRestoreFromDriveNow = {},
                        onExportManualBackup = {},
                        onImportManualBackup = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("account_manual_backup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Backup & Restore (Files / Drive)").assertIsDisplayed()
        composeRule.onNodeWithTag("account_manual_backup_export_button").assertDoesNotExist()
        composeRule.onNodeWithTag("account_manual_backup_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_manual_backup_export_button").assertIsDisplayed()
        composeRule.onNodeWithTag("account_manual_backup_restore_button").assertIsDisplayed()
    }

    @Test
    fun `google drive dedicated page renders two-line last backup, clean switch account label, invite only notice, and admin request flow`() {
        var submittedNote: String? = null
        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        GoogleDriveSettingsContent(
                            state = GoogleDriveBackupUiState(
                                autoBackupEnabled = true,
                                isAuthorized = true,
                                linkedAccountEmail = "charfeddine23aa@gmail.com",
                                lastBackupAt = 1_700_000_000_000L,
                                lastBackupSizeBytes = 25_702L
                            ),
                            isDark = true,
                            isArabic = false,
                            onRequestDriveAccess = { note -> submittedNote = note },
                            onToggleAutoBackup = {},
                            onBackupNow = {},
                            onRestoreNow = {},
                            onChangeAccount = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_settings_detail_page").assertIsDisplayed()
        val timeBounds = composeRule.onNodeWithTag("drive_last_backup_time_line").fetchSemanticsNode().boundsInRoot
        val sizeBounds = composeRule.onNodeWithTag("drive_last_backup_size_line").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Size line (top=${sizeBounds.top}) must appear below Last backup timestamp line (bottom=${timeBounds.bottom})",
            sizeBounds.top >= timeBounds.bottom - 1f
        )
        composeRule.onNodeWithText("25.1 KB").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_change_account_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Switch account").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Switch account (charfeddine23aa@gmail.com)").assertDoesNotExist()
        composeRule.onNodeWithText("Access Notice").assertDoesNotExist()

        // Tapping Back up Now while unapproved opens the Invite only request dialog
        composeRule.onNodeWithTag("drive_backup_now_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_invite_only_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Invite only").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_request_note_input")
            .performTextInput("Please invite tester@gmail.com")
        composeRule.onNodeWithTag("drive_request_admin_button")
            .performClick()
        composeRule.waitForIdle()

        assertEquals("Please invite tester@gmail.com", submittedNote)
    }

    @Test
    fun `admin console dialog includes Access Notice tab with approve, revoke access, and delete request actions`() {
        val decisions = mutableListOf<Triple<String, Boolean, String>>()
        val deletedIds = mutableListOf<String>()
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
                        onReviewRequest = { _, _ -> },
                        driveRequests = listOf(
                            DriveAccessRequestItem(
                                userId = "d1",
                                userEmail = "invitee@gmail.com",
                                displayName = "Invitee User",
                                note = "Need Drive access",
                                status = PremiumRequestStatus.PENDING.id,
                                updatedAt = 1_700_000_000_000L
                            ),
                            DriveAccessRequestItem(
                                userId = "d2",
                                userEmail = "approved@gmail.com",
                                displayName = "Approved User",
                                note = "Approved earlier",
                                status = PremiumRequestStatus.APPROVED.id,
                                updatedAt = 1_700_000_100_000L
                            )
                        ),
                        reviewingDriveUserId = null,
                        onReviewDriveRequest = { uid, approve, reason ->
                            decisions.add(Triple(uid, approve, reason))
                        },
                        onDeleteDriveRequest = { uid ->
                            deletedIds.add(uid)
                        },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_section_drive").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_drive_requests_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_drive_invite_only_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_drive_request_item_d1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_approve_drive_request_d1").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_drive_request_item_d2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Revoke Access").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_reject_drive_request_d2").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_delete_drive_request_d2").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Triple("d1", true, ""), Triple("d2", false, "")), decisions)
        assertEquals(listOf("d2"), deletedIds)
    }
}
