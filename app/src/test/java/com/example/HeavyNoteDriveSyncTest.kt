package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FluffyDatabase
import com.example.data.model.NoteEntity
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.HeavyNoteDriveSyncManager
import com.example.data.storage.NoteImageStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HeavyNoteDriveSyncTest {

    private lateinit var app: Application
    private lateinit var db: FluffyDatabase
    private lateinit var fakeDrive: FakeHeavyNoteDriveInterceptor

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        HeavyNoteDriveSyncManager.clearAllSyncState(app)

        db = FluffyDatabase.getDatabase(app)
        runBlocking(Dispatchers.IO) {
            db.noteDao().deleteAllNotes()
        }
        NoteImageStorageManager.imagesDir(app).listFiles()?.forEach { it.delete() }

        fakeDrive = FakeHeavyNoteDriveInterceptor()
        GoogleDriveBackupRepository.clientOverride = OkHttpClient.Builder()
            .addInterceptor(fakeDrive)
            .build()
    }

    @After
    fun tearDown() {
        GoogleDriveBackupRepository.clientOverride = null
        HeavyNoteDriveSyncManager.clearAllSyncState(app)
        runBlocking(Dispatchers.IO) {
            db.noteDao().deleteAllNotes()
        }
        NoteImageStorageManager.imagesDir(app).listFiles()?.forEach { it.delete() }
    }

    @Test
    fun `notes exceeding 900 KB auto-upload to Drive and small notes are skipped`() = runBlocking {
        val imgDir = NoteImageStorageManager.imagesDir(app)
        val smallImg = File(imgDir, "small_photo.jpg").apply {
            writeBytes(ByteArray(12 * 1024) { 0x11 })
        }
        val bigImg = File(imgDir, "big_photo.jpg").apply {
            writeBytes(ByteArray(940 * 1024) { 0x2A })
        }

        val smallNote = NoteEntity(
            title = "Small Note",
            content = "Just a short note\n![Small](${smallImg.absolutePath})",
            syncId = "note-small-1",
            createdAt = 1000L,
            updatedAt = 2000L
        )
        val heavyNote = NoteEntity(
            title = "Heavy Photo Note",
            content = "Attached photo exceeds 900 KB\n![Big](${bigImg.absolutePath})",
            syncId = "note-heavy-1",
            createdAt = 1500L,
            updatedAt = 2500L
        )

        db.noteDao().insertNote(smallNote)
        db.noteDao().insertNote(heavyNote)

        val summary1 = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(1, summary1.uploadedCount)
        assertEquals(0, summary1.deletedCount)
        assertEquals(1, fakeDrive.filesById.size)
        val uploaded = fakeDrive.filesById.values.first()
        assertEquals("note-heavy-1", uploaded.syncId)
        assertEquals("heavy_note", uploaded.fluffyType)
        assertTrue(uploaded.bytes.isNotEmpty())

        // Second sync without changes performs 0 uploads
        val uploadsBefore = fakeDrive.uploadCalls.get()
        val summary2 = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(0, summary2.uploadedCount)
        assertEquals(uploadsBefore, fakeDrive.uploadCalls.get())

        // Updating the >900 KB note patches the existing Drive file
        val storedHeavy = db.noteDao().getNoteBySyncId("note-heavy-1")!!
        db.noteDao().updateNote(storedHeavy.copy(title = "Heavy Photo Updated", updatedAt = 3500L))
        val summary3 = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(1, summary3.uploadedCount)
        assertEquals(1, fakeDrive.filesById.size)
        assertEquals(1, fakeDrive.patchCalls.get())
    }

    @Test
    fun `shrinking note below 900 KB or deleting heavy note removes file from Google Drive`() = runBlocking {
        val bigText = "A".repeat(930 * 1024)
        val heavyTextNote = NoteEntity(
            title = "Large Text Note",
            content = bigText,
            syncId = "note-heavy-text-1",
            createdAt = 1000L,
            updatedAt = 2000L
        )
        db.noteDao().insertNote(heavyTextNote)

        val uploadSummary = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(1, uploadSummary.uploadedCount)
        assertEquals(1, fakeDrive.filesById.size)

        // Shrinking the note below 900 KB removes its heavy bundle from Drive on next sync
        val current = db.noteDao().getNoteBySyncId("note-heavy-text-1")!!
        val shrunk = current.copy(content = "Shortened below 900 KB", updatedAt = 3000L)
        db.noteDao().updateNote(shrunk)
        HeavyNoteDriveSyncManager.onNoteUpsertedOrModified(app, shrunk)

        val afterShrink = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(1, afterShrink.deletedCount)
        assertTrue(fakeDrive.filesById.isEmpty())

        // Re-expand over 900 KB, upload, then delete permanently
        val expanded = shrunk.copy(content = bigText, updatedAt = 4000L)
        db.noteDao().updateNote(expanded)
        HeavyNoteDriveSyncManager.onNoteUpsertedOrModified(app, expanded)
        val afterExpand = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(1, afterExpand.uploadedCount)
        assertEquals(1, fakeDrive.filesById.size)

        // Permanent deletion deletes from Google Drive immediately when auto-backup is enabled
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("drive_auto_backup_enabled", true)
            .putBoolean("drive_is_authorized", true)
            .commit()

        db.noteDao().deleteNote(expanded)
        HeavyNoteDriveSyncManager.deleteHeavyNotesFromDriveNowOrSchedule(app, listOf("note-heavy-text-1"))
        assertTrue(
            "Deleted heavy note must be queued for Drive deletion or already deleted",
            "note-heavy-text-1" in HeavyNoteDriveSyncManager.getPendingDeleteSyncIds(app) ||
                fakeDrive.deleteCalls.get() > afterShrink.deletedCount
        )

        val afterDeleteSync = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertTrue(afterDeleteSync.deletedCount >= 1 || fakeDrive.deleteCalls.get() > afterShrink.deletedCount)
        assertTrue(fakeDrive.filesById.isEmpty())
        assertFalse("note-heavy-text-1" in HeavyNoteDriveSyncManager.getPendingDeleteSyncIds(app))
    }

    @Test
    fun `restoreMissingHeavyNotesFromDrive restores note and attached image bytes even after metadata-only restore`() = runBlocking {
        val imgDir = NoteImageStorageManager.imagesDir(app)
        val origBytes = ByteArray(935 * 1024) { idx -> (idx % 199).toByte() }
        val origImg = File(imgDir, "original_scan_attachment.jpg").apply {
            writeBytes(origBytes)
        }
        val syncId = "note-heavy-restore-1"
        val heavyNote = NoteEntity(
            title = "Trip Photos",
            content = "Photos from vacation\n![Trip](${origImg.absolutePath})",
            syncId = syncId,
            createdAt = 1000L,
            updatedAt = 5000L
        )
        db.noteDao().insertNote(heavyNote)

        val uploaded = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(app, "fake-token")
        assertEquals(1, uploaded.uploadedCount)
        assertEquals(1, fakeDrive.filesById.size)

        // Simulate device wipe / metadata-only JSON restore where note row exists but image file is missing on disk
        origImg.delete()
        assertFalse(origImg.exists())
        HeavyNoteDriveSyncManager.clearAllSyncState(app)
        val existingRow = db.noteDao().getNoteBySyncId(syncId)!!
        db.noteDao().updateNote(
            existingRow.copy(
                content = "Photos from vacation\n![Trip](/old/missing/path/original_scan_attachment.jpg)",
                updatedAt = 5000L
            )
        )

        val restoredCount = HeavyNoteDriveSyncManager.restoreMissingHeavyNotesFromDrive(app, "fake-token")
        assertEquals(1, restoredCount)

        val restoredNote = db.noteDao().getNoteBySyncId(syncId)
        assertNotNull(restoredNote)
        assertTrue(NoteImageStorageManager.isNoteOverLocalLimit(restoredNote!!))
        val restoredPaths = NoteImageStorageManager.extractImagePaths(restoredNote)
        assertEquals(1, restoredPaths.size)
        val restoredFile = File(restoredPaths.first())
        assertTrue(restoredFile.exists())
        assertEquals(origBytes.size.toLong(), restoredFile.length())
    }

    private class FakeHeavyNoteDriveInterceptor : Interceptor {
        data class StoredFile(
            val fileId: String,
            val name: String,
            val fluffyType: String,
            val syncId: String,
            val updatedAtMs: Long,
            val modifiedTime: String,
            val bytes: ByteArray
        )

        val filesById = ConcurrentHashMap<String, StoredFile>()
        val uploadCalls = AtomicInteger(0)
        val patchCalls = AtomicInteger(0)
        val deleteCalls = AtomicInteger(0)
        private val seq = AtomicInteger(1)

        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            val url = req.url
            val path = url.encodedPath
            val method = req.method

            return when {
                method == "GET" && path == "/drive/v3/files" -> {
                    val q = url.queryParameter("q").orEmpty()
                    val typeMatch = Regex("""key='fluffyType'\s+and\s+value='([^']+)'""").find(q)?.groupValues?.getOrNull(1)
                    val docIdMatch = Regex("""key='fluffyDocId'\s+and\s+value='([^']+)'""").find(q)?.groupValues?.getOrNull(1)
                    val matching = filesById.values.filter { file ->
                        (typeMatch == null || file.fluffyType == typeMatch) &&
                            (docIdMatch == null || file.syncId == docIdMatch)
                    }
                    val arr = JSONArray()
                    matching.forEach { arr.put(fileJson(it)) }
                    jsonResponse(req, 200, JSONObject().put("files", arr).toString())
                }

                method == "GET" && path.startsWith("/drive/v3/files/") && url.queryParameter("alt") == "media" -> {
                    val id = path.removePrefix("/drive/v3/files/")
                    val found = filesById[id]
                    if (found == null) {
                        jsonResponse(req, 404, """{"error":{"code":404,"message":"Not found"}}""")
                    } else {
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(found.bytes.toResponseBody("application/zip".toMediaType()))
                            .build()
                    }
                }

                method == "POST" && path == "/upload/drive/v3/files" -> {
                    uploadCalls.incrementAndGet()
                    val (meta, payload) = parseMultipartBody(req)
                    val id = "drive_heavy_${seq.getAndIncrement()}"
                    val stored = buildStoredFile(id, meta, payload)
                    filesById[id] = stored
                    jsonResponse(req, 200, fileJson(stored).toString())
                }

                method == "PATCH" && path.startsWith("/upload/drive/v3/files/") -> {
                    uploadCalls.incrementAndGet()
                    patchCalls.incrementAndGet()
                    val id = path.removePrefix("/upload/drive/v3/files/")
                    if (!filesById.containsKey(id)) {
                        jsonResponse(req, 404, """{"error":{"code":404,"message":"Not found"}}""")
                    } else {
                        val (meta, payload) = parseMultipartBody(req)
                        val stored = buildStoredFile(id, meta, payload)
                        filesById[id] = stored
                        jsonResponse(req, 200, fileJson(stored).toString())
                    }
                }

                method == "DELETE" && path.startsWith("/drive/v3/files/") -> {
                    deleteCalls.incrementAndGet()
                    val id = path.removePrefix("/drive/v3/files/")
                    val removed = filesById.remove(id)
                    if (removed == null) {
                        jsonResponse(req, 404, """{"error":{"code":404,"message":"Not found"}}""")
                    } else {
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(204)
                            .message("No Content")
                            .body("".toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                }

                else -> jsonResponse(req, 400, """{"error":{"code":400,"message":"Unhandled $method $path"}}""")
            }
        }

        private fun parseMultipartBody(req: okhttp3.Request): Pair<JSONObject, ByteArray> {
            val mp = req.body as MultipartBody
            val metaBuf = Buffer()
            mp.part(0).body.writeTo(metaBuf)
            val metaJson = JSONObject(metaBuf.readUtf8())

            val payloadBuf = Buffer()
            mp.part(1).body.writeTo(payloadBuf)
            return metaJson to payloadBuf.readByteArray()
        }

        private fun buildStoredFile(id: String, meta: JSONObject, payload: ByteArray): StoredFile {
            val appProps = meta.optJSONObject("appProperties")
            return StoredFile(
                fileId = id,
                name = meta.optString("name", "note.fluffynote.zip"),
                fluffyType = appProps?.optString("fluffyType", "") ?: "",
                syncId = appProps?.optString("fluffyDocId", "") ?: "",
                updatedAtMs = appProps?.optString("fluffyUpdatedAt", "0")?.toLongOrNull() ?: 0L,
                modifiedTime = "2026-12-16T11:45:00.000Z",
                bytes = payload
            )
        }

        private fun fileJson(f: StoredFile): JSONObject = JSONObject().apply {
            put("id", f.fileId)
            put("name", f.name)
            put("modifiedTime", f.modifiedTime)
            put("size", f.bytes.size.toString())
            put(
                "appProperties",
                JSONObject().apply {
                    put("fluffyType", f.fluffyType)
                    put("fluffyDocId", f.syncId)
                    put("fluffyUpdatedAt", f.updatedAtMs.toString())
                }
            )
        }

        private fun jsonResponse(req: okhttp3.Request, code: Int, json: String): Response =
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("HTTP $code")
                .body(json.toResponseBody("application/json".toMediaType()))
                .build()
    }
}
