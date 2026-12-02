package com.example

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextRange
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.EditorPageSegment
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.RichTextCodec
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.components.NoteCard
import com.example.ui.components.insertImageInSegmentedPage
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteImageAndLocalLimitTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun copyImageUriToInternalStorage_persistsFileAndDetectsSize() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Application>()
            val sourceFile = File(context.cacheDir, "sample_photo.png").apply {
                writeBytes(ByteArray(4096) { 0x42 })
            }
            val stored = NoteImageStorageManager.copyImageUriToInternalStorage(
                context = context,
                uri = Uri.fromFile(sourceFile),
                displayNameOverride = "trip_photo.png"
            )
            assertNotNull(stored)
            val storedFile = File(stored!!.filePath)
            assertTrue(storedFile.exists())
            assertEquals(4096L, stored.byteSize)
            assertEquals("trip_photo", stored.displayName)
            assertTrue(NoteImageStorageManager.isInternalNoteImageFile(context, stored.filePath))
            storedFile.delete()
            sourceFile.delete()
        }
    }

    @Test
    fun insertAndDeleteImageInSegmentedPage_preservesSurroundingText() {
        val initial = "مقدمة الملاحظة\nخاتمة الملاحظة"
        val updated = insertImageInSegmentedPage(
            pageText = initial,
            preferredSegmentIndex = 0,
            segmentSelections = mapOf(0 to TextRange(14)),
            imagePath = "/data/local/photo_1.jpg",
            alt = "Photo 1"
        )
        assertTrue(updated.contains("![Photo 1](/data/local/photo_1.jpg)"))

        val segments = RichTextCodec.splitPageIntoEditorSegments(updated)
        val imageSeg = segments.filterIsInstance<EditorPageSegment.ImageSegment>().firstOrNull()
        assertNotNull(imageSeg)
        assertEquals("/data/local/photo_1.jpg", imageSeg!!.path)

        val cleaned = RichTextCodec.deleteImageAtRange(updated, imageSeg.startOffset, imageSeg.endOffset)
        assertFalse(cleaned.contains("photo_1.jpg"))
        assertTrue(cleaned.contains("مقدمة الملاحظة"))
        assertTrue(cleaned.contains("خاتمة الملاحظة"))
    }

    @Test
    fun nineHundredKbThreshold_enforcesLocalOnlyStorageAndSkipsCloudSync() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val imgDir = NoteImageStorageManager.imagesDir(context)

        // Small image (10 KB) + short note -> allowed in cloud
        val smallImg = File(imgDir, "small_test.jpg").apply {
            writeBytes(ByteArray(10 * 1024) { 1 })
        }
        val smallNote = NoteEntity(
            id = 1L,
            title = "Small note",
            content = "Hello\n![Small](${smallImg.absolutePath})",
            syncId = "sync-small"
        )
        assertFalse(NoteImageStorageManager.isNoteOverLocalLimit(smallNote))
        assertTrue(NoteImageStorageManager.canSyncNoteToCloud(smallNote))

        // Large image (925 KB > 900 KB) -> local only, never synced to cloud
        val bigImg = File(imgDir, "big_test.jpg").apply {
            writeBytes(ByteArray(925 * 1024) { 2 })
        }
        val bigNote = NoteEntity(
            id = 2L,
            title = "Large photo note",
            content = "Text\n![Big](${bigImg.absolutePath})",
            syncId = "sync-big"
        )
        assertTrue(NoteImageStorageManager.isNoteOverLocalLimit(bigNote))
        assertFalse(NoteImageStorageManager.canSyncNoteToCloud(bigNote))

        // Exact 900 KB payload boundary check
        assertFalse(NoteImageStorageManager.isOverLocalThreshold(NotePagesCodec.MAX_NOTE_BYTES))
        assertTrue(NoteImageStorageManager.isOverLocalThreshold(NotePagesCodec.MAX_NOTE_BYTES + 1L))

        // Orphan cleanup keeps shared image and deletes unreferenced image
        val orphanImg = File(imgDir, "orphan_test.jpg").apply {
            writeBytes(ByteArray(2048) { 3 })
        }
        NoteImageStorageManager.cleanupOrphanedImages(
            context = context,
            candidatePaths = listOf(smallImg.absolutePath, orphanImg.absolutePath),
            remainingNotes = listOf(smallNote)
        )
        assertTrue(smallImg.exists())
        assertFalse(orphanImg.exists())

        smallImg.delete()
        bigImg.delete()
    }

    @Test
    fun noteEditor_displays900KbLocalWarningWithoutBlockingLocalSave() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val bigImg = File(NoteImageStorageManager.imagesDir(context), "ui_big_editor_950kb.jpg").apply {
            writeBytes(ByteArray(950 * 1024) { 7 })
        }
        val oversizedNote = NoteEntity(
            id = 42L,
            title = "رحلة الجبل",
            content = "ذكريات جميلة\n![Mountain](${bigImg.absolutePath})",
            syncId = "ui-big-42"
        )

        var savedTitle: String? = null
        var savedContent: String? = null

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ARABIC,
                LocalAppThemePreset provides preset
            ) {
                NoteEditorScreen(
                    note = oversizedNote,
                    isCreatingNew = false,
                    initialEditMode = true,
                    isDark = true,
                    isArabic = true,
                    onBack = {},
                    onSave = { title, content, _, _, _, _, _, _, _, _, _, _, _, _ ->
                        savedTitle = title
                        savedContent = content
                    },
                    onDelete = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_local_size_warning_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_add_image_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("رحلة الجبل", savedTitle)
        assertTrue(savedContent.orEmpty().contains(bigImg.absolutePath))

        bigImg.delete()
    }

    @Test
    fun noteCard_displaysImagePreviewCountAndLocalLimitBadge() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val bigImg = File(NoteImageStorageManager.imagesDir(context), "ui_big_card_950kb.jpg").apply {
            writeBytes(ByteArray(950 * 1024) { 8 })
        }
        val oversizedNote = NoteEntity(
            id = 43L,
            title = "رحلة البحر",
            content = "ذكريات\n![Sea](${bigImg.absolutePath})",
            syncId = "ui-big-43"
        )

        composeRule.setContent {
            val preset = AppThemeRegistry.defaultDark
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ARABIC,
                LocalAppThemePreset provides preset
            ) {
                NoteCard(
                    note = oversizedNote,
                    isDark = true,
                    isArabic = true,
                    onClick = {},
                    onTogglePin = {},
                    onToggleFavorite = {},
                    onToggleChecklistItem = {},
                    onDelete = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("note_card_image_count_43", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("note_card_image_preview_43", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("note_card_local_limit_43", useUnmergedTree = true).assertIsDisplayed()

        bigImg.delete()
    }
}
