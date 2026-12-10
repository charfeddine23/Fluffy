package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FluffyDatabase
import com.example.data.model.ChecklistItem
import com.example.data.model.FolderTreeHelper
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NoteVersionEntity
import com.example.ui.components.FlashcardDeckParser
import com.example.ui.components.GraphNodeKind
import com.example.ui.components.KnowledgeGraphBuilder
import com.example.ui.theme.AppLanguage
import com.example.utils.IncomingSharePayload
import com.example.utils.ShareIntentParser
import com.example.viewmodel.FluffyViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewFeaturesIntegrationTest {

    private lateinit var app: Application
    private lateinit var db: FluffyDatabase

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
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
}
