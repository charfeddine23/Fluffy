package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Persistent internal storage and 900 KB local-only policy for images attached to notes.
 *
 * - Picked images (via zero-permission Android Photo Picker) are copied into
 *   `filesDir/fluffy_persistent_store/note_images/`.
 * - Any note whose combined payload + attached images size exceeds 900 KB
 *   ([NotePagesCodec.MAX_NOTE_BYTES]) is saved locally on the device only and
 *   excluded from Cloud Firestore sync.
 */
object NoteImageStorageManager {

    const val MAX_NOTE_LOCAL_THRESHOLD_BYTES: Long = NotePagesCodec.MAX_NOTE_BYTES // 900 KB (921,600 B)
    private const val IMAGES_DIR = "fluffy_persistent_store/note_images"
    private val IMAGE_LINE_REGEX = Regex("""^!\[([^\]]*)\]\(([^)]+)\)$""")

    data class StoredNoteImage(
        val filePath: String,
        val displayName: String,
        val byteSize: Long
    )

    fun imagesDir(context: Context): File =
        File(context.applicationContext.filesDir, IMAGES_DIR).apply {
            if (!exists()) mkdirs()
        }

    fun isInternalNoteImageFile(context: Context, path: String): Boolean {
        val clean = normalizeLocalPath(path)
        if (clean.isBlank()) return false
        val dirPath = imagesDir(context).absolutePath
        return File(clean).parentFile?.absolutePath == dirPath
    }

    fun normalizeLocalPath(rawPath: String): String {
        val trimmed = rawPath.trim()
        return when {
            trimmed.startsWith("file://") -> trimmed.removePrefix("file://")
            trimmed.startsWith("file:") -> trimmed.removePrefix("file:")
            else -> trimmed
        }
    }

    suspend fun copyImageUriToInternalStorage(
        context: Context,
        uri: Uri,
        displayNameOverride: String? = null
    ): StoredNoteImage? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val rawDisplayName = displayNameOverride?.takeIf { it.isNotBlank() } ?: runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull().orEmpty()

        val mimeType = runCatching { resolver.getType(uri) }.getOrNull().orEmpty().lowercase(Locale.US)
        val extFromName = rawDisplayName.substringAfterLast('.', "").lowercase(Locale.US)
        val ext = when {
            extFromName in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp") -> extFromName
            mimeType.contains("png") -> "png"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("gif") -> "gif"
            mimeType.contains("heic") -> "heic"
            else -> "jpg"
        }

        val dir = imagesDir(appContext)
        val uniqueName = "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
        val partFile = File(dir, "$uniqueName.part")
        val destFile = File(dir, uniqueName)

        try {
            val copiedBytes = resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        total += read
                    }
                    output.fd.sync()
                    total
                }
            } ?: run {
                val uriPath = normalizeLocalPath(uri.toString())
                val srcFile = File(uriPath)
                if (srcFile.exists() && srcFile.isFile) {
                    srcFile.inputStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    partFile.length()
                } else {
                    0L
                }
            }

            if (copiedBytes <= 0L || !partFile.exists()) {
                partFile.delete()
                return@withContext null
            }

            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                partFile.delete()
            }

            if (!destFile.exists() || destFile.length() <= 0L) {
                destFile.delete()
                return@withContext null
            }

            val cleanAlt = rawDisplayName
                .substringBeforeLast('.', rawDisplayName)
                .replace("[", "")
                .replace("]", "")
                .replace("\n", " ")
                .trim()
                .ifBlank { "Image" }

            StoredNoteImage(
                filePath = destFile.absolutePath,
                displayName = cleanAlt,
                byteSize = destFile.length()
            )
        } catch (_: Exception) {
            partFile.delete()
            null
        }
    }

    fun extractImagePaths(pages: List<String>): List<String> {
        if (pages.isEmpty()) return emptyList()
        val seen = LinkedHashSet<String>()
        pages.forEach { rawPage ->
            if (rawPage.isBlank()) return@forEach
            val lines = rawPage.split('\n')
            var inCodeFence = false
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.startsWith("```")) {
                    inCodeFence = !inCodeFence
                    continue
                }
                if (inCodeFence) continue
                val match = IMAGE_LINE_REGEX.matchEntire(trimmed)
                if (match != null) {
                    val path = match.groupValues[2].trim()
                    if (path.isNotEmpty()) {
                        seen.add(path)
                    }
                }
            }
        }
        return seen.toList()
    }

    fun extractImagePaths(note: NoteEntity): List<String> {
        return extractImagePaths(NotePagesCodec.decodePages(note.content, note.pagesJson))
    }

    fun countImages(pages: List<String>): Int = extractImagePaths(pages).size

    fun countImages(note: NoteEntity): Int = extractImagePaths(note).size

    fun firstExistingImageFile(note: NoteEntity): File? {
        for (raw in extractImagePaths(note)) {
            val clean = normalizeLocalPath(raw)
            if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("content://")) {
                continue
            }
            val file = File(clean)
            if (file.exists() && file.isFile && file.length() > 0L) {
                return file
            }
        }
        return null
    }

    fun resolveLocalFileByteSize(rawPath: String): Long {
        val clean = normalizeLocalPath(rawPath)
        if (clean.isBlank() ||
            clean.startsWith("http://") ||
            clean.startsWith("https://") ||
            clean.startsWith("content://")
        ) {
            return 0L
        }
        val file = File(clean)
        return if (file.exists() && file.isFile) file.length().coerceAtLeast(0L) else 0L
    }

    fun calculateAttachedImagesBytes(pages: List<String>): Long {
        return extractImagePaths(pages).sumOf { resolveLocalFileByteSize(it) }
    }

    fun calculateAttachedImagesBytes(note: NoteEntity): Long {
        return extractImagePaths(note).sumOf { resolveLocalFileByteSize(it) }
    }

    fun calculateTotalNoteBytes(
        title: String,
        encodedPages: List<String>,
        checklist: List<ChecklistItem>
    ): Long {
        return NotePagesCodec.estimateNoteBytes(title, encodedPages, checklist) +
            calculateAttachedImagesBytes(encodedPages)
    }

    fun calculateTotalNoteBytes(note: NoteEntity): Long {
        return NotePagesCodec.estimateNoteBytes(note) + calculateAttachedImagesBytes(note)
    }

    fun isOverLocalThreshold(totalBytes: Long): Boolean =
        totalBytes > MAX_NOTE_LOCAL_THRESHOLD_BYTES

    fun isNoteOverLocalLimit(note: NoteEntity): Boolean =
        isOverLocalThreshold(calculateTotalNoteBytes(note))

    fun canSyncNoteToCloud(note: NoteEntity): Boolean =
        !isNoteOverLocalLimit(note)

    fun formatByteSize(bytes: Long, isArabic: Boolean): String {
        if (bytes < 1024L) {
            return if (isArabic) "$bytes ب" else "$bytes B"
        }
        val kb = bytes.toDouble() / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> {
                val formatted = String.format(Locale.US, "%.2f", mb)
                if (isArabic) "$formatted م.ب" else "$formatted MB"
            }
            kb >= 100.0 -> {
                val formatted = String.format(Locale.US, "%.0f", kb)
                if (isArabic) "$formatted ك.ب" else "$formatted KB"
            }
            else -> {
                val formatted = String.format(Locale.US, "%.1f", kb)
                if (isArabic) "$formatted ك.ب" else "$formatted KB"
            }
        }
    }

    /**
     * Deletes internal note image files referenced by a permanently deleted note
     * only if no other remaining note or Vault draft still references the same path.
     */
    fun cleanupOrphanedImages(
        context: Context,
        candidatePaths: List<String>,
        remainingNotes: List<NoteEntity>,
        remainingVaultMetaNotes: List<NoteEntity> = emptyList()
    ) {
        if (candidatePaths.isEmpty()) return
        val appContext = context.applicationContext
        val referenced = HashSet<String>()
        remainingNotes.forEach { n ->
            extractImagePaths(n).forEach { referenced.add(normalizeLocalPath(it)) }
        }
        remainingVaultMetaNotes.forEach { n ->
            extractImagePaths(n).forEach { referenced.add(normalizeLocalPath(it)) }
        }
        candidatePaths.forEach { raw ->
            val clean = normalizeLocalPath(raw)
            if (clean !in referenced && isInternalNoteImageFile(appContext, clean)) {
                runCatching { File(clean).delete() }
            }
        }
    }
}
