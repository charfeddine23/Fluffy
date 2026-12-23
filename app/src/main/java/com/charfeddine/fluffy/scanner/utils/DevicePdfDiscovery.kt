package com.charfeddine.fluffy.scanner.utils

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color as ComposeColor
import com.charfeddine.fluffy.scanner.data.local.PdfReadingProgressStore
import com.charfeddine.fluffy.scanner.data.model.DevicePdfEntry
import com.charfeddine.fluffy.scanner.data.model.PdfSourceKind
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Zero-permission device-wide PDF discovery and read-only rendering/export helper:
 *  - MediaStore.Files + MediaStore.Downloads
 *  - Readable shared directories (Downloads, Documents, root storage, Downloads/FluffyScans)
 *  - Unlocked internal Fluffy Scanner PDFs
 *  - Persisted Storage Access Framework (SAF) folder trees & individual PDF grants
 */
object DevicePdfDiscovery {

    suspend fun discoverAllDevicePdfs(
        context: Context,
        progressStore: PdfReadingProgressStore,
        scannerDocs: List<ScannedDocumentEntity> = emptyList()
    ): List<DevicePdfEntry> = withContext(Dispatchers.IO) {
        val discovered = mutableListOf<DevicePdfEntry>()
        val seenSignatures = HashSet<String>()
        val seenUriKeys = HashSet<String>()

        fun addIfUnique(entry: DevicePdfEntry) {
            if (entry.uriString.isBlank()) return
            if (!seenUriKeys.add(entry.key)) return
            val sig = "${entry.fileName.lowercase(Locale.ROOT)}:${entry.sizeBytes}"
            if (entry.sizeBytes > 0L && !seenSignatures.add(sig)) return
            discovered.add(entry)
        }

        // 1. Persisted SAF Folder Trees (scans entire user-granted folder trees recursively)
        runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .forEach { perm ->
                    val uri = perm.uri
                    if (DocumentsContract.isTreeUri(uri)) {
                        collectPdfsFromSafTree(context, uri, ::addIfUnique)
                    } else {
                        readSingleContentPdfEntry(context, uri, PdfSourceKind.SAF_DOC)?.let(::addIfUnique)
                    }
                }
        }

        // 2. Persisted manually-picked SAF URIs stored in preferences
        progressStore.getManualUris().forEach { rawUri ->
            runCatching {
                val uri = Uri.parse(rawUri)
                readSingleContentPdfEntry(context, uri, PdfSourceKind.SAF_DOC)?.let(::addIfUnique)
            }
        }

        // 3. MediaStore.Downloads + MediaStore.Files (all indexed & accessible PDFs on device)
        queryMediaStorePdfs(context, ::addIfUnique)

        // 4. Readable shared storage directories (Downloads, Documents, FluffyScans, external root)
        val scanRoots = linkedMapOf<File, String>()
        runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)?.let {
                scanRoots[it] = "Downloads"
            }
        }
        runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)?.let {
                scanRoots[it] = "Documents"
            }
        }
        runCatching {
            Environment.getExternalStorageDirectory()?.let {
                scanRoots[it] = "Storage"
            }
        }
        scanRoots.forEach { (rootDir, fallbackLabel) ->
            scanDirectoryForPdfs(
                dir = rootDir,
                fallbackFolder = fallbackLabel,
                maxDepth = 5,
                onFound = ::addIfUnique
            )
        }

        // 5. Unlocked Fluffy Scanner generated PDFs
        val scannerDocByPdfPath = scannerDocs
            .filter { !it.isLocked && !it.isTrashed && it.pdfPath.isNotBlank() }
            .associateBy { runCatching { File(it.pdfPath).canonicalPath }.getOrDefault(it.pdfPath) }
        val lockedOrTrashedPaths = scannerDocs
            .filter { (it.isLocked || it.isTrashed) && it.pdfPath.isNotBlank() }
            .mapTo(HashSet()) { runCatching { File(it.pdfPath).canonicalPath }.getOrDefault(it.pdfPath) }

        val docsDir = File(context.filesDir, "scanner_docs")
        if (docsDir.exists() && docsDir.isDirectory) {
            docsDir.listFiles()?.forEach { file ->
                if (!file.isFile || !file.name.endsWith(".pdf", ignoreCase = true) || file.length() <= 0L) {
                    return@forEach
                }
                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                if (canonical in lockedOrTrashedPaths) return@forEach
                val docMeta = scannerDocByPdfPath[canonical]
                val uriStr = Uri.fromFile(file).toString()
                val title = docMeta?.title?.takeIf { it.isNotBlank() }
                    ?: file.nameWithoutExtension
                addIfUnique(
                    DevicePdfEntry(
                        key = PdfReadingProgressStore.buildStablePdfKey(uriStr, file.name, file.length()),
                        uriString = uriStr,
                        title = title,
                        fileName = file.name,
                        sizeBytes = file.length(),
                        lastModifiedMs = docMeta?.updatedAt ?: file.lastModified(),
                        folderLabel = "Fluffy Scanner",
                        pageCount = docMeta?.pageCount ?: 0,
                        sourceKind = PdfSourceKind.SCANNER_DOC
                    )
                )
            }
        }

        discovered.sortedByDescending { it.lastModifiedMs }
    }

    private fun queryMediaStorePdfs(
        context: Context,
        onFound: (DevicePdfEntry) -> Unit
    ) {
        val resolver = context.contentResolver
        val collections = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }
            add(MediaStore.Files.getContentUri("external"))
        }

        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.MediaColumns.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.MediaColumns.MIME_TYPE} = ? OR LOWER(${MediaStore.MediaColumns.DISPLAY_NAME}) LIKE ?"
        val selectionArgs = arrayOf("application/pdf", "%.pdf")

        collections.forEach { collectionUri ->
            runCatching {
                resolver.query(
                    collectionUri,
                    projection,
                    selection,
                    selectionArgs,
                    "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                    val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    } else -1
                    @Suppress("DEPRECATION")
                    val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    } else -1

                    while (cursor.moveToNext()) {
                        val id = if (idCol >= 0) cursor.getLong(idCol) else continue
                        val fileName = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                            ?.takeIf { it.isNotBlank() } ?: continue
                        if (!fileName.endsWith(".pdf", ignoreCase = true)) continue
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        val modSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L

                        val dataFile = if (dataCol >= 0) {
                            cursor.getString(dataCol)?.let(::File)?.takeIf { it.exists() && it.canRead() }
                        } else null

                        val contentUri = ContentUris.withAppendedId(collectionUri, id)
                        val resolvedUri = dataFile?.let { Uri.fromFile(it) } ?: contentUri
                        val uriStr = resolvedUri.toString()
                        val canOpen = runCatching {
                            resolver.openFileDescriptor(resolvedUri, "r")?.use { true } ?: false
                        }.getOrDefault(false)
                        if (!canOpen) continue

                        val folder = when {
                            relCol >= 0 -> cursor.getString(relCol)
                                ?.trim('/')
                                ?.substringAfterLast('/')
                                ?.takeIf { it.isNotBlank() }
                                ?: "Device"
                            dataFile != null -> dataFile.parentFile?.name ?: "Device"
                            else -> "Device"
                        }

                        onFound(
                            DevicePdfEntry(
                                key = PdfReadingProgressStore.buildStablePdfKey(uriStr, fileName, size),
                                uriString = uriStr,
                                title = fileName.removeSuffix(".pdf").removeSuffix(".PDF"),
                                fileName = fileName,
                                sizeBytes = size,
                                lastModifiedMs = if (modSec > 0L) modSec * 1000L else System.currentTimeMillis(),
                                folderLabel = folder,
                                sourceKind = PdfSourceKind.MEDIA_STORE
                            )
                        )
                    }
                }
            }
        }
    }

    private fun scanDirectoryForPdfs(
        dir: File,
        fallbackFolder: String,
        maxDepth: Int,
        currentDepth: Int = 0,
        onFound: (DevicePdfEntry) -> Unit
    ) {
        if (currentDepth > maxDepth || !dir.exists() || !dir.isDirectory || !dir.canRead()) return
        val name = dir.name
        if (name.startsWith(".") || name.equals("Android", ignoreCase = true)) return

        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                scanDirectoryForPdfs(child, fallbackFolder, maxDepth, currentDepth + 1, onFound)
            } else if (child.isFile &&
                child.canRead() &&
                child.length() > 0L &&
                child.name.endsWith(".pdf", ignoreCase = true)
            ) {
                val uriStr = Uri.fromFile(child).toString()
                val folder = child.parentFile?.name?.takeIf { it.isNotBlank() } ?: fallbackFolder
                onFound(
                    DevicePdfEntry(
                        key = PdfReadingProgressStore.buildStablePdfKey(uriStr, child.name, child.length()),
                        uriString = uriStr,
                        title = child.nameWithoutExtension,
                        fileName = child.name,
                        sizeBytes = child.length(),
                        lastModifiedMs = child.lastModified(),
                        folderLabel = folder,
                        sourceKind = PdfSourceKind.LOCAL_FILE
                    )
                )
            }
        }
    }

    private fun collectPdfsFromSafTree(
        context: Context,
        treeUri: Uri,
        onFound: (DevicePdfEntry) -> Unit
    ) {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return
        val resolver = context.contentResolver

        fun walk(parentDocId: String, folderName: String, depth: Int) {
            if (depth > 8) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (!name.startsWith(".") && !name.equals("Android", ignoreCase = true)) {
                                walk(docId, name, depth + 1)
                            }
                        } else if (mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val uriStr = docUri.toString()
                            val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                            val mod = if (modIdx >= 0) cursor.getLong(modIdx) else System.currentTimeMillis()
                            onFound(
                                DevicePdfEntry(
                                    key = PdfReadingProgressStore.buildStablePdfKey(uriStr, name, size),
                                    uriString = uriStr,
                                    title = name.removeSuffix(".pdf").removeSuffix(".PDF"),
                                    fileName = name,
                                    sizeBytes = size,
                                    lastModifiedMs = mod,
                                    folderLabel = folderName.ifBlank { "Folder" },
                                    sourceKind = PdfSourceKind.SAF_TREE
                                )
                            )
                        }
                    }
                }
            }
        }

        walk(rootDocId, "Device Folder", 0)
    }

    fun readSingleContentPdfEntry(
        context: Context,
        uri: Uri,
        sourceKind: PdfSourceKind = PdfSourceKind.SAF_DOC
    ): DevicePdfEntry? {
        val resolver = context.contentResolver
        val canRead = runCatching {
            resolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (!canRead) return null

        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
        var sizeBytes = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) c.getString(nIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    if (sIdx >= 0) sizeBytes = c.getLong(sIdx).coerceAtLeast(0L)
                }
            }
        }
        if (sizeBytes <= 0L) {
            sizeBytes = PdfEngine.getFileSizeBytes(context, uri)
        }
        val cleanFileName = if (displayName.endsWith(".pdf", ignoreCase = true)) displayName else "$displayName.pdf"
        val uriStr = uri.toString()
        val folderLabel = if (uri.scheme == "file") {
            uri.path?.let { File(it).parentFile?.name } ?: "Local"
        } else {
            "Imported"
        }

        return DevicePdfEntry(
            key = PdfReadingProgressStore.buildStablePdfKey(uriStr, cleanFileName, sizeBytes),
            uriString = uriStr,
            title = cleanFileName.removeSuffix(".pdf").removeSuffix(".PDF"),
            fileName = cleanFileName,
            sizeBytes = sizeBytes,
            lastModifiedMs = System.currentTimeMillis(),
            folderLabel = folderLabel,
            sourceKind = sourceKind
        )
    }

    /**
     * Safely resolves an external [Intent.ACTION_VIEW] PDF [uri] on [Dispatchers.IO] by
     * streaming it via [ContentResolver] into a local seekable cache file, verifying valid PDF
     * structure via [PdfRenderer] (and `%PDF-` magic header), and returning a ready-to-read
     * [DevicePdfEntry] without failing on expiring external URI grants or non-seekable streams.
     */
    suspend fun resolveIncomingPdfUri(
        context: Context,
        uri: Uri
    ): DevicePdfEntry? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        var rawDisplayName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
            ?.takeIf { it.isNotBlank() } ?: "Document.pdf"
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { rawDisplayName = it }
                    }
                }
            }
        }
        val cleanFileName = if (rawDisplayName.endsWith(".pdf", ignoreCase = true)) {
            rawDisplayName
        } else {
            "$rawDisplayName.pdf"
        }

        val cacheFolder = File(context.cacheDir, "external_opened_pdfs").apply { mkdirs() }
        val stagingFile = File(cacheFolder, "stage_${System.currentTimeMillis()}.pdf")

        val copiedOk = runCatching {
            val streamFromResolver = runCatching { resolver.openInputStream(uri) }.getOrNull()
            if (streamFromResolver != null) {
                streamFromResolver.use { input ->
                    FileOutputStream(stagingFile).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
            } else {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { input ->
                        FileOutputStream(stagingFile).use { output ->
                            input.copyTo(output, bufferSize = 32 * 1024)
                        }
                    }
                } ?: return@runCatching false
            }
            stagingFile.exists() && stagingFile.length() >= 8L
        }.getOrDefault(false)

        if (!copiedOk) {
            stagingFile.delete()
            return@withContext null
        }

        // Verify valid PDF signature & readable page count so corrupted/non-PDF URIs fail cleanly
        val headerBytes = ByteArray(1024)
        val headerLen = runCatching {
            FileInputStream(stagingFile).use { it.read(headerBytes) }
        }.getOrDefault(0)
        val hasPdfMagic = headerLen >= 5 && String(headerBytes, 0, headerLen, Charsets.US_ASCII).contains("%PDF-")
        val pageCount = runCatching {
            ParcelFileDescriptor.open(stagingFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)

        if (!hasPdfMagic && pageCount <= 0) {
            stagingFile.delete()
            return@withContext null
        }
        if (pageCount <= 0) {
            stagingFile.delete()
            return@withContext null
        }

        val fileSize = stagingFile.length()
        val safeBase = cleanFileName
            .replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF ]"), "_")
            .trim()
            .ifBlank { "Document.pdf" }
        val sigHash = Integer.toHexString("${cleanFileName.lowercase(Locale.ROOT)}:$fileSize".hashCode())
        val finalFile = File(cacheFolder, "ext_${sigHash}_$safeBase")

        if (finalFile.exists() && finalFile.length() == fileSize) {
            stagingFile.delete()
        } else {
            if (finalFile.exists()) finalFile.delete()
            if (!stagingFile.renameTo(finalFile)) {
                stagingFile.copyTo(finalFile, overwrite = true)
                stagingFile.delete()
            }
        }

        // Prune older external PDF cache files beyond 12 most recent entries
        runCatching {
            val cached = cacheFolder.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
            cached.drop(12).forEach { stale ->
                if (stale.absolutePath != finalFile.absolutePath) stale.delete()
            }
        }

        val cachedUriStr = Uri.fromFile(finalFile).toString()
        val progressKey = if (uri.scheme.equals("file", ignoreCase = true)) {
            PdfReadingProgressStore.buildStablePdfKey(uri.toString(), cleanFileName, fileSize)
        } else {
            "ext:${cleanFileName.lowercase(Locale.ROOT)}:$fileSize"
        }

        DevicePdfEntry(
            key = progressKey,
            uriString = cachedUriStr,
            title = cleanFileName.removeSuffix(".pdf").removeSuffix(".PDF"),
            fileName = cleanFileName,
            sizeBytes = fileSize,
            lastModifiedMs = System.currentTimeMillis(),
            folderLabel = "External",
            pageCount = pageCount,
            sourceKind = PdfSourceKind.SAF_DOC
        )
    }

    suspend fun loadPdfMetadataAndThumb(
        context: Context,
        uri: Uri,
        maxThumbSide: Int = 240
    ): Pair<Int, Bitmap?> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@use 0 to null
                    val thumb = renderer.openPage(0).use { page ->
                        val pw = page.width.coerceAtLeast(1)
                        val ph = page.height.coerceAtLeast(1)
                        val scale = maxThumbSide.toFloat() / maxOf(pw, ph)
                        val w = (pw * scale).roundToInt().coerceIn(72, maxThumbSide)
                        val h = (ph * scale).roundToInt().coerceIn(72, maxThumbSide)
                        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                    count to thumb
                }
            } ?: (0 to null)
        }.getOrDefault(0 to null)
    }

    suspend fun renderPdfPageBitmap(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        targetMaxWidth: Int = 1480
    ): Pair<Bitmap?, Int> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0 || pageIndex !in 0 until count) return@use null to count
                    val bmp = renderer.openPage(pageIndex).use { page ->
                        val pw = page.width.coerceAtLeast(1)
                        val ph = page.height.coerceAtLeast(1)
                        val scale = (targetMaxWidth.toFloat() / maxOf(pw, ph)).coerceIn(0.4f, 3.2f)
                        val w = (pw * scale).roundToInt().coerceIn(180, 2200)
                        val h = (ph * scale).roundToInt().coerceIn(180, 3000)
                        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { canvasBmp ->
                            Canvas(canvasBmp).drawColor(Color.WHITE)
                            page.render(canvasBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                    bmp to count
                }
            } ?: (null to 0)
        }.getOrDefault(null to 0)
    }

    /**
     * Samples the outer perimeter of a rendered PDF page to adapt Focus Mode's surrounding
     * reading surface smoothly to the document's natural lighting & paper warmth.
     */
    fun sampleAdaptiveBackdropColor(
        bitmap: Bitmap?,
        preferDarkEnvironment: Boolean
    ): ComposeColor {
        if (preferDarkEnvironment) {
            return ComposeColor(0xFF0A0D14)
        }
        if (bitmap == null || bitmap.isRecycled || bitmap.width < 12 || bitmap.height < 12) {
            return ComposeColor(0xFFF3EFE6)
        }
        val w = bitmap.width
        val h = bitmap.height
        val sampleCoords = listOf(
            4 to 4, w - 5 to 4, 4 to h - 5, w - 5 to h - 5,
            w / 2 to 4, w / 2 to h - 5, 4 to h / 2, w - 5 to h / 2
        )
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        sampleCoords.forEach { (sx, sy) ->
            val p = bitmap.getPixel(sx.coerceIn(0, w - 1), sy.coerceIn(0, h - 1))
            rSum += Color.red(p)
            gSum += Color.green(p)
            bSum += Color.blue(p)
        }
        val n = sampleCoords.size
        val avgR = (rSum / n).toInt()
        val avgG = (gSum / n).toInt()
        val avgB = (bSum / n).toInt()
        val lum = (avgR * 77 + avgG * 150 + avgB * 29) shr 8
        return if (lum < 110) {
            // Document page itself has a dark background -> blend deeply around it
            ComposeColor(
                red = (avgR * 0.78f / 255f).coerceIn(0.02f, 0.25f),
                green = (avgG * 0.78f / 255f).coerceIn(0.02f, 0.25f),
                blue = (avgB * 0.78f / 255f).coerceIn(0.02f, 0.28f),
                alpha = 1f
            )
        } else {
            // Soften harsh pure white edges slightly into warm matte reading paper
            val softR = ((avgR * 0.70f + 242f * 0.30f) / 255f).coerceIn(0.84f, 0.96f)
            val softG = ((avgG * 0.70f + 237f * 0.30f) / 255f).coerceIn(0.82f, 0.95f)
            val softB = ((avgB * 0.70f + 225f * 0.30f) / 255f).coerceIn(0.76f, 0.93f)
            ComposeColor(red = softR, green = softG, blue = softB, alpha = 1f)
        }
    }

    suspend fun savePdfPageAsImageToGallery(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        titleBase: String,
        asPng: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        var bmp: Bitmap? = null
        val tmpFile = File(context.cacheDir, "pdf_page_save_${System.currentTimeMillis()}.${if (asPng) "png" else "jpg"}")
        try {
            val (rendered, _) = renderPdfPageBitmap(context, uri, pageIndex, targetMaxWidth = 2000)
            bmp = rendered
            if (rendered == null) return@withContext null
            val safeTitle = titleBase.replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_").trim().ifBlank { "PDF" }
            val ext = if (asPng) "png" else "jpg"
            val mime = if (asPng) "image/png" else "image/jpeg"
            FileOutputStream(tmpFile).use { fos ->
                rendered.compress(
                    if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                    95,
                    fos
                )
            }
            PdfEngine.saveImageToGallery(
                context = context,
                sourceFile = tmpFile,
                displayName = "${safeTitle}_p${pageIndex + 1}.$ext",
                mimeType = mime
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            if (bmp != null && !bmp.isRecycled) bmp.recycle()
            runCatching { tmpFile.delete() }
        }
    }

    suspend fun savePdfPagesAsStandalonePdf(
        context: Context,
        uri: Uri,
        pageIndices: List<Int>,
        titleBase: String
    ): String? = withContext(Dispatchers.IO) {
        if (pageIndices.isEmpty()) return@withContext null
        val safeTitle = titleBase.replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_").trim().ifBlank { "PDF" }
        val outTmp = File(context.cacheDir, "pdf_extract_${System.currentTimeMillis()}.pdf")
        val pdfDoc = PdfDocument()
        try {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            var outPageNum = 1
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    pageIndices.distinct().sorted().filter { it in 0 until count }.forEach { idx ->
                        val srcPage = renderer.openPage(idx)
                        val w = srcPage.width.coerceIn(400, 1800)
                        val h = srcPage.height.coerceIn(400, 2400)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        try {
                            Canvas(bmp).drawColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            srcPage.close()

                            val info = PdfDocument.PageInfo.Builder(595, (595f * h / w).toInt().coerceAtLeast(300), outPageNum++).create()
                            val page = pdfDoc.startPage(info)
                            page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, info.pageWidth.toFloat(), info.pageHeight.toFloat()), paint)
                            pdfDoc.finishPage(page)
                        } finally {
                            if (!bmp.isRecycled) bmp.recycle()
                        }
                    }
                }
            }
            if (outPageNum == 1) return@withContext null
            FileOutputStream(outTmp).use { pdfDoc.writeTo(it) }
            val suffix = if (pageIndices.size == 1) "page_${pageIndices.first() + 1}" else "saved_${pageIndices.size}_pages"
            PdfEngine.saveToDownloadsFluffyScans(
                context = context,
                sourceFile = outTmp,
                displayName = "${safeTitle}_$suffix.pdf",
                mimeType = "application/pdf"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            runCatching { pdfDoc.close() }
            runCatching { outTmp.delete() }
        }
    }

    suspend fun shareSinglePdfPageImage(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        titleBase: String,
        chooserTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        var bmp: Bitmap? = null
        try {
            val (rendered, _) = renderPdfPageBitmap(context, uri, pageIndex, targetMaxWidth = 1800)
            bmp = rendered
            if (rendered == null) return@withContext false
            val safeTitle = titleBase.replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_").trim().ifBlank { "PDF" }
            val shareDir = File(context.cacheDir, "shared_pdf_pages").apply { mkdirs() }
            val shareFile = File(shareDir, "${safeTitle}_page_${pageIndex + 1}.jpg")
            FileOutputStream(shareFile).use { fos ->
                rendered.compress(Bitmap.CompressFormat.JPEG, 94, fos)
            }
            withContext(Dispatchers.Main) {
                PdfEngine.shareFileViaSheet(context, shareFile, "image/jpeg", chooserTitle)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        } finally {
            if (bmp != null && !bmp.isRecycled) bmp.recycle()
        }
    }

    private fun sanitizePdfBaseName(titleBase: String): String {
        var cleaned = titleBase.trim()
        while (cleaned.endsWith(".pdf", ignoreCase = true)) {
            cleaned = cleaned.dropLast(4).trim()
        }
        return cleaned
            .replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_")
            .trim(' ', '_', '.')
            .ifBlank { "PDF" }
    }

    private suspend fun copyPdfUriToFile(
        context: Context,
        uri: Uri,
        targetFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            targetFile.parentFile?.mkdirs()
            val copied = when {
                uri.scheme.equals("file", ignoreCase = true) -> {
                    val srcFile = uri.path?.let { File(it) }
                    if (srcFile != null && srcFile.exists() && srcFile.canRead()) {
                        FileInputStream(srcFile).use { input ->
                            FileOutputStream(targetFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        true
                    } else {
                        false
                    }
                }
                else -> {
                    val fromStream = context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(targetFile).use { output ->
                            input.copyTo(output)
                        }
                        true
                    } ?: false
                    if (fromStream) {
                        true
                    } else {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                                FileOutputStream(targetFile).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            true
                        } ?: false
                    }
                }
            }
            copied && targetFile.exists() && targetFile.length() > 0L
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        }
    }

    suspend fun saveFullPdfToDownloads(
        context: Context,
        uri: Uri,
        titleBase: String
    ): String? = withContext(Dispatchers.IO) {
        val safeBase = sanitizePdfBaseName(titleBase)
        val tmpFile = File(context.cacheDir, "full_pdf_${System.currentTimeMillis()}.pdf")
        try {
            if (!copyPdfUriToFile(context, uri, tmpFile)) return@withContext null
            PdfEngine.saveToDownloadsFluffyScans(
                context = context,
                sourceFile = tmpFile,
                displayName = "$safeBase.pdf",
                mimeType = "application/pdf"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            runCatching { tmpFile.delete() }
        }
    }

    suspend fun shareFullPdf(
        context: Context,
        uri: Uri,
        titleBase: String,
        chooserTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val safeBase = sanitizePdfBaseName(titleBase)
            val shareDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
            val shareFile = File(shareDir, "$safeBase.pdf")
            if (!copyPdfUriToFile(context, uri, shareFile)) return@withContext false
            withContext(Dispatchers.Main) {
                PdfEngine.shareFileViaSheet(context, shareFile, "application/pdf", chooserTitle)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        }
    }

    data class PdfBatchDeleteResult(
        val deletedEntries: List<DevicePdfEntry>,
        val pendingIntentSender: IntentSender?,
        val pendingMediaEntries: List<DevicePdfEntry>,
        val failedEntries: List<DevicePdfEntry>
    )

    /**
     * Deletes one or more [DevicePdfEntry] items across all supported Android storage sources
     * without requiring legacy broad storage permissions:
     *  - App-owned Fluffy Scanner PDFs (deletes file + matching Scanner DB record)
     *  - Local readable storage PDFs (`file://`) + best-effort MediaStore index cleanup
     *  - Persisted SAF PDFs (`DocumentsContract.deleteDocument`)
     *  - Scoped MediaStore PDFs (`ContentResolver.delete`, falling back to `MediaStore.createDeleteRequest`
     *    on Android 11+ or `RecoverableSecurityException` on Android 10 for user confirmation)
     */
    suspend fun deleteDevicePdfs(
        context: Context,
        entries: List<DevicePdfEntry>,
        scannerDocs: List<ScannedDocumentEntity>,
        onDeleteScannerDoc: suspend (ScannedDocumentEntity) -> Unit
    ): PdfBatchDeleteResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val scannerDocByPath = scannerDocs
            .filter { it.pdfPath.isNotBlank() }
            .associateBy { runCatching { File(it.pdfPath).canonicalPath }.getOrDefault(it.pdfPath) }

        val deletedEntries = mutableListOf<DevicePdfEntry>()
        val failedEntries = mutableListOf<DevicePdfEntry>()
        val mediaUrisNeedingConsent = mutableListOf<Uri>()
        val pendingMediaEntries = mutableListOf<DevicePdfEntry>()
        var singleRecoverableSender: IntentSender? = null

        for (entry in entries) {
            val uri = runCatching { Uri.parse(entry.uriString) }.getOrNull()
            if (uri == null) {
                failedEntries.add(entry)
                continue
            }

            when (entry.sourceKind) {
                PdfSourceKind.SCANNER_DOC -> {
                    val path = uri.path
                    val file = path?.let(::File)
                    val canonical = file?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
                    val matchedDoc = canonical?.let { scannerDocByPath[it] }
                    if (matchedDoc != null) {
                        runCatching { onDeleteScannerDoc(matchedDoc) }
                    }
                    val deletedFile = file == null || !file.exists() || runCatching { file.delete() }.getOrDefault(false)
                    if (deletedFile || matchedDoc != null) {
                        deletedEntries.add(entry)
                    } else {
                        failedEntries.add(entry)
                    }
                }

                PdfSourceKind.LOCAL_FILE -> {
                    val path = uri.path
                    val file = path?.let(::File)
                    val directDeleted = if (file != null) {
                        !file.exists() || runCatching { file.delete() }.getOrDefault(false)
                    } else {
                        false
                    }
                    if (directDeleted) {
                        if (file != null) {
                            removeMediaStoreIndexByFile(context, file)
                        }
                        deletedEntries.add(entry)
                    } else {
                        val msUri = file?.let { findMediaStoreUriForFile(context, it) }
                        if (msUri != null) {
                            handleMediaStoreUriDelete(
                                context = context,
                                entry = entry,
                                contentUri = msUri,
                                deletedEntries = deletedEntries,
                                failedEntries = failedEntries,
                                mediaUrisNeedingConsent = mediaUrisNeedingConsent,
                                pendingMediaEntries = pendingMediaEntries,
                                onCaptureRecoverableSender = { sender ->
                                    if (singleRecoverableSender == null) singleRecoverableSender = sender
                                }
                            )
                        } else {
                            failedEntries.add(entry)
                        }
                    }
                }

                PdfSourceKind.SAF_DOC, PdfSourceKind.SAF_TREE -> {
                    if (uri.scheme.equals("file", ignoreCase = true)) {
                        val file = uri.path?.let(::File)
                        val removed = file == null || !file.exists() || runCatching { file.delete() }.getOrDefault(false)
                        if (removed) deletedEntries.add(entry) else failedEntries.add(entry)
                    } else {
                        val deletedSaf = runCatching {
                            DocumentsContract.deleteDocument(resolver, uri)
                        }.getOrElse {
                            runCatching { resolver.delete(uri, null, null) > 0 }.getOrDefault(false)
                        }
                        if (deletedSaf) {
                            deletedEntries.add(entry)
                        } else {
                            failedEntries.add(entry)
                        }
                    }
                }

                PdfSourceKind.MEDIA_STORE -> {
                    if (uri.scheme.equals("file", ignoreCase = true)) {
                        val file = uri.path?.let(::File)
                        val directDeleted = file != null && (!file.exists() || runCatching { file.delete() }.getOrDefault(false))
                        if (directDeleted) {
                            if (file != null) removeMediaStoreIndexByFile(context, file)
                            deletedEntries.add(entry)
                        } else {
                            val msUri = file?.let { findMediaStoreUriForFile(context, it) }
                            if (msUri != null) {
                                handleMediaStoreUriDelete(
                                    context = context,
                                    entry = entry,
                                    contentUri = msUri,
                                    deletedEntries = deletedEntries,
                                    failedEntries = failedEntries,
                                    mediaUrisNeedingConsent = mediaUrisNeedingConsent,
                                    pendingMediaEntries = pendingMediaEntries,
                                    onCaptureRecoverableSender = { sender ->
                                        if (singleRecoverableSender == null) singleRecoverableSender = sender
                                    }
                                )
                            } else {
                                failedEntries.add(entry)
                            }
                        }
                    } else {
                        handleMediaStoreUriDelete(
                            context = context,
                            entry = entry,
                            contentUri = uri,
                            deletedEntries = deletedEntries,
                            failedEntries = failedEntries,
                            mediaUrisNeedingConsent = mediaUrisNeedingConsent,
                            pendingMediaEntries = pendingMediaEntries,
                            onCaptureRecoverableSender = { sender ->
                                if (singleRecoverableSender == null) singleRecoverableSender = sender
                            }
                        )
                    }
                }
            }
        }

        val consentSender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaUrisNeedingConsent.isNotEmpty()) {
            runCatching {
                MediaStore.createDeleteRequest(resolver, mediaUrisNeedingConsent).intentSender
            }.getOrNull() ?: singleRecoverableSender
        } else {
            singleRecoverableSender
        }

        if (consentSender == null && pendingMediaEntries.isNotEmpty()) {
            failedEntries.addAll(pendingMediaEntries)
            pendingMediaEntries.clear()
        }

        PdfBatchDeleteResult(
            deletedEntries = deletedEntries,
            pendingIntentSender = consentSender,
            pendingMediaEntries = pendingMediaEntries,
            failedEntries = failedEntries
        )
    }

    private fun handleMediaStoreUriDelete(
        context: Context,
        entry: DevicePdfEntry,
        contentUri: Uri,
        deletedEntries: MutableList<DevicePdfEntry>,
        failedEntries: MutableList<DevicePdfEntry>,
        mediaUrisNeedingConsent: MutableList<Uri>,
        pendingMediaEntries: MutableList<DevicePdfEntry>,
        onCaptureRecoverableSender: (IntentSender) -> Unit
    ) {
        val resolver = context.contentResolver
        try {
            val rows = resolver.delete(contentUri, null, null)
            if (rows > 0) {
                deletedEntries.add(entry)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                mediaUrisNeedingConsent.add(contentUri)
                pendingMediaEntries.add(entry)
            } else {
                failedEntries.add(entry)
            }
        } catch (sec: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                mediaUrisNeedingConsent.add(contentUri)
                pendingMediaEntries.add(entry)
            } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                onCaptureRecoverableSender(sec.userAction.actionIntent.intentSender)
                pendingMediaEntries.add(entry)
            } else {
                failedEntries.add(entry)
            }
        } catch (_: Exception) {
            failedEntries.add(entry)
        }
    }

    private fun removeMediaStoreIndexByFile(context: Context, file: File) {
        val msUri = findMediaStoreUriForFile(context, file) ?: return
        runCatching { context.contentResolver.delete(msUri, null, null) }
    }

    private fun findMediaStoreUriForFile(context: Context, file: File): Uri? {
        val resolver = context.contentResolver
        val collections = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }
            add(MediaStore.Files.getContentUri("external"))
        }
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?"
        val args = arrayOf(file.name, file.length().toString())
        collections.forEach { collectionUri ->
            runCatching {
                resolver.query(collectionUri, projection, selection, args, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                        if (idIdx >= 0) {
                            return ContentUris.withAppendedId(collectionUri, cursor.getLong(idIdx))
                        }
                    }
                }
            }
        }
        return null
    }
}
