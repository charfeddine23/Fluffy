package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.charfeddine.fluffy.scanner.data.local.ScannerDatabase
import com.charfeddine.fluffy.scanner.data.model.PageAnnotations
import com.charfeddine.fluffy.scanner.data.model.PdfPageSizePreset
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.charfeddine.fluffy.scanner.data.model.ScannedPageEntity
import com.charfeddine.fluffy.scanner.data.model.ScannerFilterType
import com.charfeddine.fluffy.scanner.data.model.SignaturePlacement
import com.charfeddine.fluffy.scanner.data.model.WatermarkConfig
import com.charfeddine.fluffy.scanner.data.repository.ScannerRepository
import com.charfeddine.fluffy.scanner.utils.DocumentImageProcessor
import com.charfeddine.fluffy.scanner.utils.OfflineOcrAndBarcodeEngine
import com.charfeddine.fluffy.scanner.utils.PdfEngine
import com.charfeddine.fluffy.scanner.utils.PdfRenderedPageInput
import com.example.workers.GoogleDriveBackupScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ScannerDriveSyncSummary(
    val uploadedCount: Int = 0,
    val deletedCount: Int = 0,
    val totalRemoteBytes: Long = 0L
)

data class SyncedScannerDocRecord(
    val docId: String,
    val driveFileId: String,
    val syncedUpdatedAt: Long,
    val sizeBytes: Long
)

object ScannerDriveSyncManager {

    private const val SYNC_PREFS_NAME = "fluffy_scanner_drive_sync_prefs"
    private const val KEY_SYNCED_DOCS_JSON = "synced_docs_json"
    private const val KEY_PENDING_DELETES_JSON = "pending_deletes_json"
    private const val KEY_DIRTY_PDF_DOC_IDS = "dirty_pdf_doc_ids"

    private val syncMutex = Mutex()
    private val prefsLock = Any()

    private fun syncPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)

    private fun mainPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)

    fun isDriveAutoSyncEnabled(context: Context): Boolean =
        GoogleDriveBackupRepository.isAutoBackupEnabled(mainPrefs(context))

    fun isDriveAutoSyncActive(context: Context): Boolean =
        GoogleDriveBackupRepository.isAutoBackupActive(mainPrefs(context))

    fun markPdfDirty(context: Context, docId: String) {
        if (docId.isBlank()) return
        synchronized(prefsLock) {
            val prefs = syncPrefs(context)
            val dirty = loadStringSetLocked(prefs, KEY_DIRTY_PDF_DOC_IDS).toMutableSet()
            if (dirty.add(docId)) {
                saveStringSetLocked(prefs, KEY_DIRTY_PDF_DOC_IDS, dirty)
            }
        }
    }

    fun clearPdfDirty(context: Context, docId: String) {
        if (docId.isBlank()) return
        synchronized(prefsLock) {
            val prefs = syncPrefs(context)
            val dirty = loadStringSetLocked(prefs, KEY_DIRTY_PDF_DOC_IDS).toMutableSet()
            if (dirty.remove(docId)) {
                saveStringSetLocked(prefs, KEY_DIRTY_PDF_DOC_IDS, dirty)
            }
        }
    }

    fun isPdfDirty(context: Context, docId: String): Boolean {
        if (docId.isBlank()) return false
        synchronized(prefsLock) {
            return docId in loadStringSetLocked(syncPrefs(context), KEY_DIRTY_PDF_DOC_IDS)
        }
    }

    fun clearSyncMappingKeepPendingDeletes(context: Context) {
        synchronized(prefsLock) {
            syncPrefs(context).edit()
                .remove(KEY_SYNCED_DOCS_JSON)
                .apply()
        }
    }

    fun clearAllSyncState(context: Context) {
        synchronized(prefsLock) {
            syncPrefs(context).edit().clear().commit()
        }
    }

    fun onScannerDocumentUpsertedOrModified(
        context: Context,
        docId: String,
        pdfContentChanged: Boolean = false
    ) {
        if (docId.isBlank()) return
        val appContext = context.applicationContext
        if (pdfContentChanged) {
            markPdfDirty(appContext, docId)
        }
        synchronized(prefsLock) {
            val prefs = syncPrefs(appContext)
            val pending = loadPendingDeletesLocked(prefs).toMutableMap()
            if (pending.remove(docId) != null) {
                savePendingDeletesLocked(prefs, pending)
            }
        }
        if (isDriveAutoSyncEnabled(appContext)) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(appContext, delaySeconds = 4L)
        }
    }

    fun onScannerDocumentRestoredFromTrash(context: Context, docId: String) {
        if (docId.isBlank()) return
        val appContext = context.applicationContext
        synchronized(prefsLock) {
            val prefs = syncPrefs(appContext)
            val pending = loadPendingDeletesLocked(prefs).toMutableMap()
            pending.remove(docId)
            savePendingDeletesLocked(prefs, pending)

            val synced = loadSyncedDocsLocked(prefs).toMutableMap()
            synced.remove(docId)
            saveSyncedDocsLocked(prefs, synced)
        }
        if (isDriveAutoSyncEnabled(appContext)) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(appContext, delaySeconds = 3L)
        }
    }

    fun onScannerDocumentsDeleted(context: Context, docIds: Collection<String>) {
        val cleanIds = docIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return
        val appContext = context.applicationContext
        synchronized(prefsLock) {
            val prefs = syncPrefs(appContext)
            val synced = loadSyncedDocsLocked(prefs).toMutableMap()
            val pending = loadPendingDeletesLocked(prefs).toMutableMap()
            val dirty = loadStringSetLocked(prefs, KEY_DIRTY_PDF_DOC_IDS).toMutableSet()

            cleanIds.forEach { docId ->
                val knownFileId = synced[docId]?.driveFileId.orEmpty()
                val existingPending = pending[docId].orEmpty()
                pending[docId] = knownFileId.ifBlank { existingPending }
                synced.remove(docId)
                dirty.remove(docId)
            }
            saveSyncedDocsLocked(prefs, synced)
            savePendingDeletesLocked(prefs, pending)
            saveStringSetLocked(prefs, KEY_DIRTY_PDF_DOC_IDS, dirty)
        }
    }

    suspend fun deleteDeletedScannerDocsFromDriveNowOrSchedule(
        context: Context,
        docIds: Collection<String>
    ) {
        val appContext = context.applicationContext
        onScannerDocumentsDeleted(appContext, docIds)
        if (!isDriveAutoSyncEnabled(appContext)) return

        val prefs = mainPrefs(appContext)
        val status = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        val email = status.linkedAccountEmail?.trim()?.takeIf { it.isNotEmpty() }

        var syncedOk = false
        try {
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = appContext,
                    accountEmail = email
                )
            ) {
                is DriveTokenResult.Authorized -> {
                    syncAllScannerDocsWithDrive(appContext, tokenResult.accessToken)
                    syncedOk = true
                }
                is DriveTokenResult.NeedsConsent -> {
                    GoogleDriveBackupRepository.saveStatusToPrefs(
                        prefs,
                        status.copy(isAuthorized = false, needsConsent = true)
                    )
                }
                is DriveTokenResult.Failed -> Unit
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: DriveUnauthorizedException) {
            val latest = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
            GoogleDriveBackupRepository.saveStatusToPrefs(
                prefs,
                latest.copy(isAuthorized = false, needsConsent = true)
            )
        } catch (_: Exception) {
            // Leave in pendingDeletes; WorkManager with NetworkType.CONNECTED retries automatically.
        }

        if (!syncedOk || hasPendingDeletes(appContext)) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(appContext, delaySeconds = 2L)
        }
    }

    fun hasPendingDeletes(context: Context): Boolean = synchronized(prefsLock) {
        loadPendingDeletesLocked(syncPrefs(context)).isNotEmpty()
    }

    fun getPendingDeleteDocIds(context: Context): Set<String> = synchronized(prefsLock) {
        loadPendingDeletesLocked(syncPrefs(context)).keys.toSet()
    }

    fun getSyncedDocsMap(context: Context): Map<String, SyncedScannerDocRecord> = synchronized(prefsLock) {
        loadSyncedDocsLocked(syncPrefs(context))
    }

    suspend fun syncAllScannerDocsWithDrive(
        context: Context,
        accessToken: String
    ): ScannerDriveSyncSummary = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val appContext = context.applicationContext
            val dao = ScannerDatabase.getDatabase(appContext).scannerDao()
            val repository = ScannerRepository(appContext, dao)

            val remoteFiles = GoogleDriveBackupRepository.listScannerFiles(accessToken).getOrThrow()
            val remoteByDocId = HashMap<String, MutableList<DriveScannerFileInfo>>()
            remoteFiles.forEach { file ->
                if (file.docId.isNotBlank()) {
                    remoteByDocId.getOrPut(file.docId) { mutableListOf() }.add(file)
                }
            }

            val activeDocs = dao.getActiveDocumentsOnce()
            val activeDocIds = activeDocs.mapTo(HashSet()) { it.id }
            val trashedDocs = dao.getTrashedDocumentsOnce()
            val trashedDocIds = trashedDocs.mapTo(HashSet()) { it.id }

            val initialSynced = synchronized(prefsLock) { loadSyncedDocsLocked(syncPrefs(appContext)) }
            val initialPending = synchronized(prefsLock) { loadPendingDeletesLocked(syncPrefs(appContext)) }

            val docIdsToDelete = linkedSetOf<String>()
            docIdsToDelete.addAll(initialPending.keys)
            docIdsToDelete.addAll(trashedDocIds)
            initialSynced.keys.forEach { syncedDocId ->
                if (syncedDocId !in activeDocIds) {
                    docIdsToDelete.add(syncedDocId)
                }
            }

            var deletedCount = 0
            for (docId in docIdsToDelete) {
                val candidateFileIds = linkedSetOf<String>()
                initialPending[docId]?.takeIf { it.isNotBlank() }?.let { candidateFileIds.add(it) }
                initialSynced[docId]?.driveFileId?.takeIf { it.isNotBlank() }?.let { candidateFileIds.add(it) }
                remoteByDocId[docId]?.forEach { candidateFileIds.add(it.fileId) }

                if (candidateFileIds.isEmpty()) {
                    // Nothing known locally or in initial listing; confirm by docId query before clearing pending delete
                    val queried = GoogleDriveBackupRepository.findScannerFilesByDocId(accessToken, docId).getOrThrow()
                    queried.forEach { candidateFileIds.add(it.fileId) }
                }

                var allDeleted = true
                for (fileId in candidateFileIds) {
                    val res = GoogleDriveBackupRepository.deleteFile(accessToken, fileId)
                    if (res.isFailure) {
                        val err = res.exceptionOrNull()
                        if (err is DriveUnauthorizedException || err is DriveApiDisabledException) {
                            throw err
                        }
                        allDeleted = false
                    } else {
                        deletedCount++
                        remoteByDocId[docId]?.removeAll { it.fileId == fileId }
                    }
                }

                if (allDeleted) {
                    synchronized(prefsLock) {
                        val prefs = syncPrefs(appContext)
                        val pending = loadPendingDeletesLocked(prefs).toMutableMap()
                        pending.remove(docId)
                        savePendingDeletesLocked(prefs, pending)

                        val synced = loadSyncedDocsLocked(prefs).toMutableMap()
                        synced.remove(docId)
                        saveSyncedDocsLocked(prefs, synced)
                    }
                }
            }

            var uploadedCount = 0
            for (doc in activeDocs) {
                if (doc.id in trashedDocIds) continue
                val currentlyPendingDelete = synchronized(prefsLock) {
                    doc.id in loadPendingDeletesLocked(syncPrefs(appContext))
                }
                if (currentlyPendingDelete) continue

                val remoteMatches = remoteByDocId[doc.id].orEmpty()
                val syncedRecord = synchronized(prefsLock) {
                    loadSyncedDocsLocked(syncPrefs(appContext))[doc.id]
                }
                val isDirty = isPdfDirty(appContext, doc.id)
                val remoteHasCurrentFile = syncedRecord != null &&
                    remoteMatches.any { it.fileId == syncedRecord.driveFileId }
                val alreadyUpToDate = !isDirty &&
                    syncedRecord != null &&
                    syncedRecord.syncedUpdatedAt == doc.updatedAt &&
                    remoteHasCurrentFile

                if (alreadyUpToDate) {
                    continue
                }

                val prepared = ensureUploadablePdfFile(appContext, repository, doc) ?: continue
                try {
                    val targetExistingFileId = syncedRecord?.driveFileId
                        ?.takeIf { id -> remoteMatches.any { it.fileId == id } }
                        ?: remoteMatches.firstOrNull()?.fileId

                    val uploaded = GoogleDriveBackupRepository.uploadScannerPdf(
                        accessToken = accessToken,
                        docId = doc.id,
                        driveFileName = buildDrivePdfFileName(doc),
                        pdfFile = prepared.file,
                        updatedAtMs = doc.updatedAt,
                        existingFileId = targetExistingFileId
                    ).getOrThrow()

                    // Clean up any duplicate remote copies for the same docId
                    remoteMatches
                        .filter { it.fileId != uploaded.fileId }
                        .forEach { dup ->
                            GoogleDriveBackupRepository.deleteFile(accessToken, dup.fileId)
                        }

                    val stillDeletedWhileUploading = synchronized(prefsLock) {
                        doc.id in loadPendingDeletesLocked(syncPrefs(appContext))
                    }
                    if (stillDeletedWhileUploading) {
                        GoogleDriveBackupRepository.deleteFile(accessToken, uploaded.fileId)
                    } else {
                        synchronized(prefsLock) {
                            val prefs = syncPrefs(appContext)
                            val synced = loadSyncedDocsLocked(prefs).toMutableMap()
                            synced[doc.id] = SyncedScannerDocRecord(
                                docId = doc.id,
                                driveFileId = uploaded.fileId,
                                syncedUpdatedAt = doc.updatedAt,
                                sizeBytes = uploaded.sizeBytes
                            )
                            saveSyncedDocsLocked(prefs, synced)
                        }
                        clearPdfDirty(appContext, doc.id)
                        remoteByDocId[doc.id] = mutableListOf(uploaded)
                        uploadedCount++
                    }
                } finally {
                    if (prepared.isTemporary) {
                        runCatching { prepared.file.delete() }
                    }
                }
            }

            val finalSyncedBytes = synchronized(prefsLock) {
                loadSyncedDocsLocked(syncPrefs(appContext)).values.sumOf { it.sizeBytes }
            }
            ScannerDriveSyncSummary(
                uploadedCount = uploadedCount,
                deletedCount = deletedCount,
                totalRemoteBytes = finalSyncedBytes
            )
        }
    }

    suspend fun restoreMissingScannerDocsFromDrive(
        context: Context,
        accessToken: String
    ): Int = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val appContext = context.applicationContext
            val dao = ScannerDatabase.getDatabase(appContext).scannerDao()
            val repository = ScannerRepository(appContext, dao)
            val remoteFiles = GoogleDriveBackupRepository.listScannerFiles(accessToken).getOrThrow()
            val pendingDeletes = getPendingDeleteDocIds(appContext)
            var restoredCount = 0

            val uniqueByDocId = linkedMapOf<String, DriveScannerFileInfo>()
            remoteFiles.sortedByDescending { it.modifiedTimeMs }.forEach { file ->
                if (file.docId.isNotBlank() && file.docId !in uniqueByDocId) {
                    uniqueByDocId[file.docId] = file
                }
            }

            for ((docId, remote) in uniqueByDocId) {
                if (docId in pendingDeletes) continue
                if (dao.getDocumentById(docId) != null) continue

                val destPdf = File(repository.docsRootDir, "doc_$docId.pdf")
                val downloaded = GoogleDriveBackupRepository.downloadFileToDest(
                    accessToken = accessToken,
                    fileId = remote.fileId,
                    destFile = destPdf
                )
                if (downloaded.isFailure) {
                    val err = downloaded.exceptionOrNull()
                    if (err is DriveUnauthorizedException || err is DriveApiDisabledException) {
                        throw err
                    }
                    continue
                }

                val pages = renderPdfPagesToLocalImages(repository, docId, destPdf)
                val now = System.currentTimeMillis()
                val updatedAt = remote.updatedAtMs.takeIf { it > 0L }
                    ?: remote.modifiedTimeMs.takeIf { it > 0L }
                    ?: now
                val title = extractDisplayTitleFromDriveName(remote.name)
                val totalBytes = pages.sumOf { File(it.processedImagePath).length() } +
                    (destPdf.takeIf { it.exists() }?.length() ?: 0L)
                val docEntity = ScannedDocumentEntity(
                    id = docId,
                    title = title,
                    createdAt = updatedAt,
                    updatedAt = updatedAt,
                    pageCount = pages.size,
                    totalSizeBytes = totalBytes,
                    coverThumbnailPath = pages.firstOrNull()?.processedImagePath.orEmpty(),
                    pdfPath = destPdf.absolutePath,
                    isSearchablePdf = true,
                    sortOrder = repository.nextTopSortOrder()
                )
                repository.upsertDocument(docEntity)
                if (pages.isNotEmpty()) {
                    repository.upsertPages(pages)
                }
                synchronized(prefsLock) {
                    val prefs = syncPrefs(appContext)
                    val synced = loadSyncedDocsLocked(prefs).toMutableMap()
                    synced[docId] = SyncedScannerDocRecord(
                        docId = docId,
                        driveFileId = remote.fileId,
                        syncedUpdatedAt = updatedAt,
                        sizeBytes = remote.sizeBytes.takeIf { it > 0L } ?: destPdf.length()
                    )
                    saveSyncedDocsLocked(prefs, synced)
                }
                restoredCount++
            }
            restoredCount
        }
    }

    private data class PreparedPdf(
        val file: File,
        val isTemporary: Boolean
    )

    private suspend fun ensureUploadablePdfFile(
        context: Context,
        repository: ScannerRepository,
        doc: ScannedDocumentEntity
    ): PreparedPdf? {
        val dirty = isPdfDirty(context, doc.id)
        val existingPdf = doc.pdfPath.takeIf { it.isNotBlank() }?.let(::File)
        if (!dirty && existingPdf != null && existingPdf.exists() && existingPdf.length() > 0L) {
            return PreparedPdf(existingPdf, isTemporary = false)
        }

        val pages = repository.getPagesOnce(doc.id)
        if (pages.isEmpty()) {
            return if (existingPdf != null && existingPdf.exists() && existingPdf.length() > 0L) {
                PreparedPdf(existingPdf, isTemporary = false)
            } else {
                null
            }
        }

        val sigs = runCatching { repository.savedSignatures.first() }
            .getOrDefault(emptyList())
            .associateBy { it.id }

        val pdfInputs = mutableListOf<PdfRenderedPageInput>()
        try {
            for (page in pages) {
                val base = repository.decodeSampledPageBitmap(page.processedImagePath, 1600) ?: continue
                val ann = PageAnnotations.fromJson(page.annotationsJson)
                val placements = SignaturePlacement.listFromJson(page.signaturesJson).mapNotNull { pl ->
                    val sigEnt = sigs[pl.signatureId] ?: return@mapNotNull null
                    val sigBmp = repository.loadEncryptedSignatureBitmap(sigEnt) ?: return@mapNotNull null
                    pl to sigBmp
                }
                val wm = WatermarkConfig.fromJson(page.watermarkJson)
                val composited = DocumentImageProcessor.compositePageWithMarkups(base, ann, placements, wm)
                if (composited !== base && !base.isRecycled) base.recycle()
                placements.forEach { if (!it.second.isRecycled) it.second.recycle() }

                val ocrLines = if (doc.isSearchablePdf) {
                    runCatching { OfflineOcrAndBarcodeEngine.extractTextOffline(composited).lines }
                        .getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val srcAspect = composited.width.toFloat() / composited.height.coerceAtLeast(1).toFloat()
                val isA4Sheet = composited.width >= 1600 && kotlin.math.abs(srcAspect - (210f / 297f)) < 0.015f
                pdfInputs.add(PdfRenderedPageInput(composited, ocrLines, exactA4Sheet = isA4Sheet))
            }

            if (pdfInputs.isEmpty()) {
                return if (existingPdf != null && existingPdf.exists() && existingPdf.length() > 0L) {
                    PreparedPdf(existingPdf, isTemporary = false)
                } else {
                    null
                }
            }

            val destFile = if (doc.isLocked) {
                File(context.cacheDir, "drive_tmp_${doc.id}_${UUID.randomUUID()}.pdf")
            } else {
                File(repository.docsRootDir, "doc_${doc.id}.pdf")
            }
            PdfEngine.buildPdfFromBitmaps(
                destFile = destFile,
                pages = pdfInputs,
                pageSizePreset = PdfPageSizePreset.A4,
                searchableOcr = doc.isSearchablePdf
            )
            if (!doc.isLocked && doc.pdfPath != destFile.absolutePath) {
                repository.updateDocument(doc.copy(pdfPath = destFile.absolutePath))
            }
            return PreparedPdf(destFile, isTemporary = doc.isLocked)
        } finally {
            pdfInputs.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
        }
    }

    private fun renderPdfPagesToLocalImages(
        repository: ScannerRepository,
        docId: String,
        pdfFile: File
    ): List<ScannedPageEntity> {
        if (!pdfFile.exists() || pdfFile.length() == 0L) return emptyList()
        val createdPages = mutableListOf<ScannedPageEntity>()
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val renderer = PdfRenderer(pfd)
                try {
                    val limit = renderer.pageCount.coerceAtMost(60)
                    for (idx in 0 until limit) {
                        val page = renderer.openPage(idx)
                        val maxSide = kotlin.math.max(page.width, page.height).coerceAtLeast(1)
                        val scale = 1800f / maxSide
                        val renderW = (page.width * scale).toInt().coerceIn(480, 2000)
                        val renderH = (page.height * scale).toInt().coerceIn(480, 2600)
                        val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val imgFile = File(repository.docsRootDir, "restored_${docId}_${idx}_${UUID.randomUUID()}.jpg")
                        DocumentImageProcessor.saveBitmapAsJpeg(bmp, imgFile, 92)
                        bmp.recycle()

                        createdPages.add(
                            ScannedPageEntity(
                                documentId = docId,
                                pageOrder = idx,
                                originalImagePath = imgFile.absolutePath,
                                processedImagePath = imgFile.absolutePath,
                                filterId = ScannerFilterType.ORIGINAL.id
                            )
                        )
                    }
                } finally {
                    renderer.close()
                }
            }
        }
        return createdPages
    }

    internal fun buildDrivePdfFileName(doc: ScannedDocumentEntity): String {
        val safeTitle = doc.title
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .ifBlank { "FluffyScan" }
            .take(80)
        val shortId = doc.id.replace("-", "").take(8).ifBlank { "doc" }
        return "${safeTitle}__${shortId}.pdf"
    }

    internal fun extractDisplayTitleFromDriveName(driveName: String): String {
        val withoutExt = driveName.trim()
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
        val stripped = withoutExt.replace(Regex("__[A-Za-z0-9]{4,12}$"), "")
        return stripped.ifBlank { "Scanned Document" }
    }

    private fun loadSyncedDocsLocked(prefs: SharedPreferences): Map<String, SyncedScannerDocRecord> {
        val raw = prefs.getString(KEY_SYNCED_DOCS_JSON, null)?.takeIf { it.isNotBlank() } ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val docId = keys.next()
                    val item = root.optJSONObject(docId) ?: continue
                    val fileId = item.optString("driveFileId", "").trim()
                    if (fileId.isEmpty()) continue
                    put(
                        docId,
                        SyncedScannerDocRecord(
                            docId = docId,
                            driveFileId = fileId,
                            syncedUpdatedAt = item.optLong("syncedUpdatedAt", 0L),
                            sizeBytes = item.optLong("sizeBytes", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveSyncedDocsLocked(prefs: SharedPreferences, map: Map<String, SyncedScannerDocRecord>) {
        val root = JSONObject()
        map.forEach { (docId, record) ->
            root.put(
                docId,
                JSONObject().apply {
                    put("driveFileId", record.driveFileId)
                    put("syncedUpdatedAt", record.syncedUpdatedAt)
                    put("sizeBytes", record.sizeBytes)
                }
            )
        }
        prefs.edit().putString(KEY_SYNCED_DOCS_JSON, root.toString()).apply()
    }

    private fun loadPendingDeletesLocked(prefs: SharedPreferences): Map<String, String> {
        val raw = prefs.getString(KEY_PENDING_DELETES_JSON, null)?.takeIf { it.isNotBlank() } ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val docId = keys.next()
                    put(docId, root.optString(docId, ""))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun savePendingDeletesLocked(prefs: SharedPreferences, map: Map<String, String>) {
        val root = JSONObject()
        map.forEach { (docId, fileId) ->
            root.put(docId, fileId)
        }
        prefs.edit().putString(KEY_PENDING_DELETES_JSON, root.toString()).apply()
    }

    private fun loadStringSetLocked(prefs: SharedPreferences, key: String): Set<String> {
        val raw = prefs.getString(key, null)?.takeIf { it.isNotBlank() } ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun saveStringSetLocked(prefs: SharedPreferences, key: String, values: Set<String>) {
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
