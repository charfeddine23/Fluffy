package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.charfeddine.fluffy.scanner.data.local.ScannerDatabase
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.charfeddine.fluffy.scanner.data.model.ScannedPageEntity
import com.charfeddine.fluffy.scanner.data.repository.ScannerRepository
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.charfeddine.fluffy.scanner.utils.DocumentImageProcessor
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.ScannerDriveSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    shadows = [
        TestPdfDocumentShadow::class,
        TestPdfRendererShadow::class,
        TestPdfRendererPageShadow::class
    ]
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScannerDriveSyncTest {

    private lateinit var app: Application
    private lateinit var db: ScannerDatabase
    private lateinit var repository: ScannerRepository
    private lateinit var fakeDrive: FakeDriveServerInterceptor

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("fluffy_scanner_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        ScannerDriveSyncManager.clearAllSyncState(app)

        db = ScannerDatabase.getDatabase(app)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        repository = ScannerRepository(app, db.scannerDao())
        repository.docsRootDir.listFiles()?.forEach { it.deleteRecursively() }

        fakeDrive = FakeDriveServerInterceptor()
        GoogleDriveBackupRepository.clientOverride = OkHttpClient.Builder()
            .addInterceptor(fakeDrive)
            .build()
    }

    @After
    fun tearDown() {
        GoogleDriveBackupRepository.clientOverride = null
        ScannerDriveSyncManager.clearAllSyncState(app)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        repository.docsRootDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    @Test
    fun `syncAllScannerDocsWithDrive uploads all active docs including page-only docs and skips unchanged`() = runBlocking {
        // Doc 1: already has a PDF file
        val doc1Id = "doc-with-pdf-1"
        val doc1Pdf = File(repository.docsRootDir, "doc_$doc1Id.pdf")
        createSamplePdf(doc1Pdf, "Invoice 1")
        val doc1 = ScannedDocumentEntity(
            id = doc1Id,
            title = "Invoice 1",
            createdAt = 1000L,
            updatedAt = 2000L,
            pageCount = 1,
            pdfPath = doc1Pdf.absolutePath
        )

        // Doc 2: missing PDF on disk, only has a processed page image -> manager builds PDF automatically
        val doc2Id = "doc-image-only-2"
        val pageImg = File(repository.docsRootDir, "page_2.jpg")
        val bmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(Color.WHITE)
        DocumentImageProcessor.saveBitmapAsJpeg(bmp, pageImg, 90)
        bmp.recycle()
        val doc2 = ScannedDocumentEntity(
            id = doc2Id,
            title = "Receipt Scan",
            createdAt = 1500L,
            updatedAt = 2500L,
            pageCount = 1,
            pdfPath = ""
        )
        val page2 = ScannedPageEntity(
            id = "page-2-1",
            documentId = doc2Id,
            pageOrder = 0,
            originalImagePath = pageImg.absolutePath,
            processedImagePath = pageImg.absolutePath
        )

        repository.upsertDocument(doc1)
        repository.upsertDocument(doc2)
        repository.upsertPage(page2)

        val summary1 = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertEquals(2, summary1.uploadedCount)
        assertEquals(0, summary1.deletedCount)
        assertEquals(2, fakeDrive.filesById.size)
        assertTrue(fakeDrive.filesById.values.any { it.docId == doc1Id && it.bytes.isNotEmpty() })
        assertTrue(fakeDrive.filesById.values.any { it.docId == doc2Id && it.bytes.isNotEmpty() })

        // Second sync with no modifications should perform 0 uploads
        val uploadsBefore = fakeDrive.uploadCalls.get()
        val summary2 = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertEquals(0, summary2.uploadedCount)
        assertEquals(uploadsBefore, fakeDrive.uploadCalls.get())

        // Modifying Doc 1 updates the existing Drive file via PATCH
        repository.updateDocument(doc1.copy(title = "Invoice 1 Renamed", updatedAt = 3000L))
        val summary3 = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertEquals(1, summary3.uploadedCount)
        assertEquals(2, fakeDrive.filesById.size)
        assertEquals(1, fakeDrive.patchCalls.get())
    }

    @Test
    fun `deleting scanner doc in ViewModel automatically deletes corresponding file from Google Drive`() = runBlocking {
        val docId = "doc-delete-sync-1"
        val docPdf = File(repository.docsRootDir, "doc_$docId.pdf")
        createSamplePdf(docPdf, "Contract")
        val doc = ScannedDocumentEntity(
            id = docId,
            title = "Contract",
            createdAt = 1000L,
            updatedAt = 2000L,
            pageCount = 1,
            pdfPath = docPdf.absolutePath
        )
        repository.upsertDocument(doc)

        // Initial upload to Drive
        val uploadSummary = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertEquals(1, uploadSummary.uploadedCount)
        assertEquals(1, fakeDrive.filesById.size)

        // Enable Google Drive auto-backup preference
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("drive_auto_backup_enabled", true)
            .putBoolean("drive_is_authorized", true)
            .commit()

        val vm = ScannerViewModel(app)
        vm.moveToTrash(docId, isArabic = false)

        val deadline = System.currentTimeMillis() + 5_000L
        while (docId !in ScannerDriveSyncManager.getPendingDeleteDocIds(app) &&
            fakeDrive.deleteCalls.get() == 0 &&
            System.currentTimeMillis() < deadline
        ) {
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            Thread.sleep(25L)
        }
        assertTrue(
            "Deleted doc must be tracked for Drive deletion or already deleted",
            docId in ScannerDriveSyncManager.getPendingDeleteDocIds(app) || fakeDrive.deleteCalls.get() > 0
        )

        // When Drive sync runs (e.g. WorkManager or immediate token call), remote file is deleted from Drive
        val syncAfterDelete = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertTrue(syncAfterDelete.deletedCount >= 1 || fakeDrive.filesById.isEmpty())
        assertTrue(fakeDrive.filesById.isEmpty())
        assertFalse(docId in ScannerDriveSyncManager.getPendingDeleteDocIds(app))

        // Restoring from trash clears pending delete and re-uploads doc to Drive
        vm.restoreFromTrash(docId)
        val restoreDeadline = System.currentTimeMillis() + 5_000L
        while (runBlocking { repository.getDocumentOnce(docId)?.isTrashed != false } &&
            System.currentTimeMillis() < restoreDeadline
        ) {
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            Thread.sleep(25L)
        }
        val syncAfterRestore = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertEquals(1, syncAfterRestore.uploadedCount)
        assertEquals(1, fakeDrive.filesById.size)

        // Permanent deletion removes from both local DB and Google Drive
        vm.deleteDocumentPermanentlyNow(docId)
        val syncAfterPermDelete = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(app, "fake-token")
        assertTrue(fakeDrive.filesById.isEmpty())
        assertFalse(docId in ScannerDriveSyncManager.getPendingDeleteDocIds(app))
    }

    @Test
    fun `deleteFile treats HTTP 404 as already deleted and restoreMissingScannerDocsFromDrive skips deleted docs`() = runBlocking {
        // Deleting missing Drive file ID returns success (404 idempotent)
        val delMissing = GoogleDriveBackupRepository.deleteFile("fake-token", "non-existent-file-id")
        assertTrue(delMissing.isSuccess)

        // Put two scanner PDFs on Drive
        val pdfA = File(app.cacheDir, "remote_a.pdf")
        val pdfB = File(app.cacheDir, "remote_b.pdf")
        createSamplePdf(pdfA, "Remote A")
        createSamplePdf(pdfB, "Remote B")

        val upA = GoogleDriveBackupRepository.uploadScannerPdf(
            accessToken = "fake-token",
            docId = "remote-doc-a",
            driveFileName = "Remote_A__remotedo.pdf",
            pdfFile = pdfA,
            updatedAtMs = 5000L
        ).getOrThrow()
        val upB = GoogleDriveBackupRepository.uploadScannerPdf(
            accessToken = "fake-token",
            docId = "remote-doc-b",
            driveFileName = "Remote_B__remotedo.pdf",
            pdfFile = pdfB,
            updatedAtMs = 6000L
        ).getOrThrow()
        pdfA.delete()
        pdfB.delete()
        assertNotNull(upA.fileId)
        assertNotNull(upB.fileId)

        // Mark remote-doc-b as deleted locally so restore won't resurrect it
        ScannerDriveSyncManager.onScannerDocumentsDeleted(app, listOf("remote-doc-b"))

        val restored = ScannerDriveSyncManager.restoreMissingScannerDocsFromDrive(app, "fake-token")
        assertEquals(1, restored)

        val localDocs = repository.getActiveDocumentsOnce()
        assertEquals(1, localDocs.size)
        assertEquals("remote-doc-a", localDocs.first().id)
        assertEquals("Remote_A", localDocs.first().title)
        assertTrue(File(localDocs.first().pdfPath).exists())
    }

    private fun createSamplePdf(dest: File, label: String) {
        dest.parentFile?.mkdirs()
        dest.writeBytes(buildMinimalPdfBytes(pageCount = 1, label = label))
    }

    private class FakeDriveServerInterceptor : Interceptor {
        data class StoredFile(
            val fileId: String,
            val name: String,
            val docId: String,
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
                    val docIdMatch = Regex("""key='fluffyDocId'\s+and\s+value='([^']+)'""").find(q)?.groupValues?.getOrNull(1)
                    val matching = filesById.values.filter { file ->
                        docIdMatch == null || file.docId == docIdMatch
                    }
                    val arr = JSONArray()
                    matching.forEach { f ->
                        arr.put(fileJson(f))
                    }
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
                            .body(found.bytes.toResponseBody("application/pdf".toMediaType()))
                            .build()
                    }
                }

                method == "POST" && path == "/upload/drive/v3/files" -> {
                    uploadCalls.incrementAndGet()
                    val (meta, payload) = parseMultipartBody(req)
                    val id = "drive_file_${seq.getAndIncrement()}"
                    val stored = buildStoredFile(id, meta, payload)
                    filesById[id] = stored
                    jsonResponse(req, 200, fileJson(stored).toString())
                }

                method == "PATCH" && path.startsWith("/upload/drive/v3/files/") -> {
                    uploadCalls.incrementAndGet()
                    patchCalls.incrementAndGet()
                    val id = path.removePrefix("/upload/drive/v3/files/")
                    if (!filesById.containsKey(id)) {
                        jsonResponse(req, 404, """{"error":{"code":404,"message":"File not found"}}""")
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
            val mp = req.body as okhttp3.MultipartBody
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
                name = meta.optString("name", "scan.pdf"),
                docId = appProps?.optString("fluffyDocId", "") ?: "",
                updatedAtMs = appProps?.optString("fluffyUpdatedAt", "0")?.toLongOrNull() ?: 0L,
                modifiedTime = "2026-12-16T10:00:00.000Z",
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
                    put("fluffyType", "scanner_doc")
                    put("fluffyDocId", f.docId)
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

private fun buildMinimalPdfBytes(pageCount: Int, label: String = "Scan"): ByteArray {
    val safeCount = pageCount.coerceAtLeast(1)
    val objects = mutableListOf<String>()
    val kidsRefs = (0 until safeCount).joinToString(" ") { idx -> "${3 + idx} 0 R" }
    objects.add("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
    objects.add("2 0 obj\n<< /Type /Pages /Kids [$kidsRefs] /Count $safeCount >>\nendobj\n")
    for (i in 0 until safeCount) {
        val objId = 3 + i
        objects.add("$objId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 320 460] >>\nendobj\n")
    }
    val sb = StringBuilder("%PDF-1.4\n% $label\n")
    val offsets = mutableListOf<Int>()
    for (obj in objects) {
        offsets.add(sb.length)
        sb.append(obj)
    }
    val xrefStart = sb.length
    sb.append("xref\n0 ${objects.size + 1}\n")
    sb.append("0000000000 65535 f \n")
    for (offset in offsets) {
        sb.append(String.format(Locale.US, "%010d 00000 n \n", offset))
    }
    sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\n")
    sb.append("startxref\n$xrefStart\n%%EOF\n")
    return sb.toString().toByteArray(Charsets.US_ASCII)
}

@Implements(PdfDocument::class)
class TestPdfDocumentShadow {
    private var pagesCount = 0

    @Implementation
    fun __constructor__() {
        pagesCount = 0
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        val w = pageInfo.pageWidth.coerceAtLeast(100)
        val h = pageInfo.pageHeight.coerceAtLeast(100)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        pagesCount++
        return ReflectionHelpers.callConstructor(
            PdfDocument.Page::class.java,
            ReflectionHelpers.ClassParameter.from(Canvas::class.java, canvas),
            ReflectionHelpers.ClassParameter.from(PdfDocument.PageInfo::class.java, pageInfo)
        )
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        // No-op on JVM test shadow
    }

    @Implementation
    fun writeTo(out: OutputStream) {
        out.write(buildMinimalPdfBytes(pagesCount.coerceAtLeast(1), "Built"))
    }

    @Implementation
    fun close() {
        // No-op on JVM test shadow
    }
}

@Implements(PdfRenderer::class)
class TestPdfRendererShadow {
    private var pagesCount = 1

    @Implementation
    fun __constructor__(input: ParcelFileDescriptor) {
        val bytes = FileInputStream(input.fileDescriptor).use { it.readBytes() }
        val text = String(bytes, Charsets.US_ASCII)
        if (!text.contains("%PDF-")) {
            throw IOException("Invalid PDF header")
        }
        val match = Regex("/Count\\s+(\\d+)").find(text)
        pagesCount = match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
    }

    @Implementation
    fun getPageCount(): Int = pagesCount

    @Implementation
    fun openPage(index: Int): PdfRenderer.Page {
        val page = Shadow.newInstanceOf(PdfRenderer.Page::class.java)
        val pageShadow = Shadow.extract<TestPdfRendererPageShadow>(page)
        pageShadow.pageIndex = index
        return page
    }

    @Implementation
    fun close() {
        // No-op on JVM test shadow
    }
}

@Implements(PdfRenderer.Page::class)
class TestPdfRendererPageShadow {
    var pageIndex: Int = 0

    @Implementation
    fun getWidth(): Int = 320

    @Implementation
    fun getHeight(): Int = 460

    @Implementation
    fun render(destination: Bitmap, destClip: Rect?, transform: Matrix?, renderMode: Int) {
        val canvas = Canvas(destination)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 20f
        }
        canvas.drawText("Page ${pageIndex + 1}", 24f, 64f, paint)
    }

    @Implementation
    fun close() {
        // No-op on JVM test shadow
    }
}
