package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FluffyDatabase
import com.example.data.model.AiDailyQuotaTracker
import com.example.data.model.ChecklistItem
import com.example.data.model.FolderTreeHelper
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NoteVersionEntity
import com.example.data.model.PremiumPolicy
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.OperationType
import com.example.ui.components.FlashcardDeckParser
import com.example.ui.components.GraphNodeKind
import com.example.ui.components.KnowledgeGraphBuilder
import com.example.ui.components.KnowledgeGraphSheet
import com.example.ui.components.LuxuryPremiumProfileCard
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FluffyTheme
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
    fun `viewModel gates premium themes checkpoints and ai quota until vip code unlocks premium`() {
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

        // Invalid VIP key does not unlock; Charfeddine23a unlocks everything
        assertFalse(vm.redeemPremiumCode("WRONG-KEY"))
        assertFalse(vm.isPremium.value)

        assertTrue(vm.redeemPremiumCode("Charfeddine23a"))
        assertTrue(vm.isPremium.value)
        assertEquals(Int.MAX_VALUE, vm.remainingFreeAiQuota.value)

        // Now luxury themes and unlimited AI calls work seamlessly
        vm.selectTheme(luxuryTheme)
        assertEquals(luxuryTheme.id, vm.selectedThemeId.value)
        assertTrue(vm.consumeAiQuotaIfAllowed())
    }

    @Test
    fun `luxury premium profile card activates vip mode interactively with redeem key`() {
        composeRule.mainClock.autoAdvance = false
        var premiumState by mutableStateOf(false)
        var detailsOpened = false

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            FluffyTheme(darkTheme = preset.isDark, themePreset = preset) {
                LuxuryPremiumProfileCard(
                    isPremium = premiumState,
                    isDark = true,
                    isArabic = false,
                    onRedeemCode = { code ->
                        val ok = code.trim().equals("Charfeddine23a", ignoreCase = true)
                        if (ok) premiumState = true
                        ok
                    },
                    onOpenFullDetails = { detailsOpened = true }
                )
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("luxury_premium_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_premium_toggle_key_btn").performClick()
        repeat(4) { composeRule.mainClock.advanceTimeBy(120) }

        composeRule.onNodeWithTag("profile_premium_code_input").performTextInput("Charfeddine23a")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("profile_premium_redeem_btn").performClick()
        repeat(4) { composeRule.mainClock.advanceTimeBy(120) }

        assertTrue(premiumState)
        composeRule.onNodeWithText("VIP ✓").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_premium_details_btn").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        assertTrue(detailsOpened)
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
}
