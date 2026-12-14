package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.ChecklistItem
import com.example.data.model.NotePagesCodec
import com.example.data.storage.NoteImageStorageManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExportedArtifact(
    val file: File,
    val mimeType: String,
    val displayName: String
)

object NoteExportManager {

    private const val EXPORT_DIR_NAME = "note_exports"

    private fun ensureExportDir(context: Context): File =
        File(context.applicationContext.cacheDir, EXPORT_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private fun safeBaseFileName(rawTitle: String, fallback: String): String {
        val cleaned = rawTitle
            .replace(Regex("""[^\p{L}\p{N}_-]+"""), "_")
            .trim('_')
            .take(36)
        return cleaned.ifBlank { fallback }
    }

    suspend fun exportAsMarkdown(
        context: Context,
        title: String,
        pages: List<String>,
        checklist: List<ChecklistItem>,
        isArabic: Boolean
    ): ExportedArtifact? = withContext(Dispatchers.IO) {
        try {
            val dir = ensureExportDir(context)
            val baseName = safeBaseFileName(title, "fluffy_note")
            val outFile = File(dir, "${baseName}_${System.currentTimeMillis()}.md")
            val sb = StringBuilder()
            if (title.isNotBlank()) {
                sb.append("# ").append(title.trim()).append("\n\n")
            }
            val validChecklist = checklist.filter { it.text.isNotBlank() }
            if (validChecklist.isNotEmpty()) {
                validChecklist.forEach { item ->
                    sb.append(if (item.isDone) "- [x] " else "- [ ] ").append(item.text.trim()).append('\n')
                }
                sb.append('\n')
            }
            pages.forEachIndexed { idx, rawPage ->
                val pTitle = NotePagesCodec.extractPageTitle(rawPage)
                val pBody = NotePagesCodec.extractPageBody(rawPage)
                if (pages.size > 1 || pTitle.isNotBlank()) {
                    val header = if (pTitle.isNotBlank()) pTitle else if (isArabic) "صفحة ${idx + 1}" else "Page ${idx + 1}"
                    sb.append("## ").append(header).append("\n\n")
                }
                if (pBody.isNotBlank()) {
                    sb.append(pBody.trim()).append("\n\n")
                }
            }
            outFile.writeText(sb.toString().trim() + "\n", Charsets.UTF_8)
            ExportedArtifact(
                file = outFile,
                mimeType = "text/markdown",
                displayName = outFile.name
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            android.util.Log.w("NoteExportManager", "exportAsMarkdown failed: ${e.message}", e)
            null
        }
    }

    suspend fun exportAsPdf(
        context: Context,
        title: String,
        pages: List<String>,
        checklist: List<ChecklistItem>,
        isArabic: Boolean,
        tags: List<String> = emptyList(),
        accentColorInt: Int = 0xFF38BDF8.toInt()
    ): ExportedArtifact? = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            val margin = 42f
            val contentW = (pageW - margin * 2).toInt()
            var pageNum = 1

            var pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var canvas = pdfPage.canvas
            var cursorY = margin

            fun startNextPage() {
                doc.finishPage(pdfPage)
                pageNum++
                pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = pdfPage.canvas
                cursorY = margin
            }

            fun drawStaticBlock(text: String, paint: TextPaint, spacingAfter: Float) {
                if (text.isBlank()) return
                val alignment = if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
                val layout = StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, contentW)
                    .setAlignment(alignment)
                    .setLineSpacing(4f, 1.15f)
                    .build()

                var lineStart = 0
                while (lineStart < layout.lineCount) {
                    val availH = pageH - margin - cursorY
                    if (availH < 28f) {
                        startNextPage()
                    }
                    val usableH = pageH - margin - cursorY
                    var endLine = lineStart
                    val baseTop = layout.getLineTop(lineStart).toFloat()
                    while (endLine < layout.lineCount) {
                        val nextBottom = layout.getLineBottom(endLine).toFloat() - baseTop
                        if (nextBottom > usableH && endLine > lineStart) break
                        endLine++
                    }
                    if (endLine == lineStart) endLine = lineStart + 1

                    canvas.save()
                    canvas.translate(margin, cursorY - baseTop)
                    val sliceBottom = layout.getLineBottom(endLine - 1).toFloat()
                    canvas.clipRect(0f, baseTop, contentW.toFloat(), sliceBottom)
                    layout.draw(canvas)
                    canvas.restore()

                    cursorY += (sliceBottom - baseTop)
                    lineStart = endLine
                    if (lineStart < layout.lineCount) {
                        startNextPage()
                    }
                }
                cursorY += spacingAfter
            }

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColorInt
            }
            canvas.drawRoundRect(RectF(margin, cursorY, pageW - margin, cursorY + 5f), 3f, 3f, accentPaint)
            cursorY += 16f

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
            }
            val displayTitle = title.ifBlank { if (isArabic) "ملاحظة Fluffy" else "Fluffy Note" }
            drawStaticBlock(displayTitle, titlePaint, 8f)

            if (tags.isNotEmpty()) {
                val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColorInt
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                }
                drawStaticBlock(tags.joinToString("  ") { "#$it" }, tagPaint, 10f)
            }

            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E293B.toInt()
                textSize = 12.5f
            }
            val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF334155.toInt()
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
            }

            val validChecklist = checklist.filter { it.text.isNotBlank() }
            if (validChecklist.isNotEmpty()) {
                val clText = validChecklist.joinToString("\n") {
                    "${if (it.isDone) "☑" else "☐"} ${it.text}"
                }
                drawStaticBlock(clText, bodyPaint, 12f)
            }

            val imagePaths = NoteImageStorageManager.extractImagePaths(pages)
            pages.forEachIndexed { idx, rawPage ->
                val pTitle = NotePagesCodec.extractPageTitle(rawPage)
                val pBody = NotePagesCodec.plainTextSnippet(rawPage)
                if (pages.size > 1 || pTitle.isNotBlank()) {
                    val hdr = pTitle.ifBlank { if (isArabic) "صفحة ${idx + 1}" else "Page ${idx + 1}" }
                    drawStaticBlock(hdr, subHeaderPaint, 6f)
                }
                if (pBody.isNotBlank()) {
                    drawStaticBlock(pBody, bodyPaint, 10f)
                }
            }

            for (path in imagePaths.take(4)) {
                val f = File(NoteImageStorageManager.normalizeLocalPath(path))
                if (!f.exists()) continue
                val bmp = BitmapFactory.decodeFile(f.absolutePath) ?: continue
                try {
                    val ratio = contentW.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
                    val drawW = contentW
                    val drawH = (bmp.height * ratio).toInt().coerceIn(80, 260)
                    if (cursorY + drawH > pageH - margin) {
                        startNextPage()
                    }
                    val dest = RectF(margin, cursorY, margin + drawW, cursorY + drawH)
                    canvas.drawBitmap(bmp, null, dest, null)
                    cursorY += drawH + 12f
                } finally {
                    bmp.recycle()
                }
            }

            doc.finishPage(pdfPage)
            val dir = ensureExportDir(context)
            val baseName = safeBaseFileName(displayTitle, "fluffy_note")
            val outFile = File(dir, "${baseName}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
            ExportedArtifact(
                file = outFile,
                mimeType = "application/pdf",
                displayName = outFile.name
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            android.util.Log.w("NoteExportManager", "exportAsPdf failed: ${e.message}", e)
            null
        } finally {
            runCatching { doc.close() }
        }
    }

    suspend fun exportAsLongImageCard(
        context: Context,
        title: String,
        pages: List<String>,
        checklist: List<ChecklistItem>,
        accentColorInt: Int,
        isDark: Boolean,
        isArabic: Boolean,
        tags: List<String> = emptyList()
    ): ExportedArtifact? = withContext(Dispatchers.IO) {
        try {
            val width = 1080
            val outerPad = 48f
            val innerPad = 44f
            val textW = (width - outerPad * 2 - innerPad * 2).toInt()

            val displayTitle = title.ifBlank { if (isArabic) "ملاحظة Fluffy" else "Fluffy Note" }
            val bodySb = StringBuilder()
            val validChecklist = checklist.filter { it.text.isNotBlank() }
            if (validChecklist.isNotEmpty()) {
                validChecklist.forEach { item ->
                    bodySb.append(if (item.isDone) "☑ " else "☐ ").append(item.text.trim()).append('\n')
                }
                bodySb.append('\n')
            }
            pages.forEachIndexed { idx, rawPage ->
                val pTitle = NotePagesCodec.extractPageTitle(rawPage)
                val pBody = NotePagesCodec.plainTextSnippet(rawPage)
                if (pages.size > 1 && pTitle.isNotBlank()) {
                    bodySb.append("• ").append(pTitle).append('\n')
                }
                if (pBody.isNotBlank()) {
                    bodySb.append(pBody.trim()).append("\n\n")
                } else if (pages.size > 1 && idx == 0) {
                    bodySb.append('\n')
                }
            }
            val bodyText = bodySb.toString().trim().take(2800)

            val align = if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
                textSize = 46f
                typeface = Typeface.DEFAULT_BOLD
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFFE2E8F0.toInt() else 0xFF1E293B.toInt()
                textSize = 31f
            }
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColorInt
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
                textSize = 23f
            }

            val titleLayout = StaticLayout.Builder.obtain(displayTitle, 0, displayTitle.length, titlePaint, textW)
                .setAlignment(align)
                .setLineSpacing(6f, 1.15f)
                .build()
            val bodyLayout = if (bodyText.isNotEmpty()) {
                StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, textW)
                    .setAlignment(align)
                    .setLineSpacing(8f, 1.25f)
                    .build()
            } else null
            val tagsText = if (tags.isNotEmpty()) tags.joinToString("   ") { "#$it" } else ""
            val tagsLayout = if (tagsText.isNotEmpty()) {
                StaticLayout.Builder.obtain(tagsText, 0, tagsText.length, tagPaint, textW)
                    .setAlignment(align)
                    .build()
            } else null

            val totalHeight = (outerPad * 2 +
                innerPad * 2 +
                28f +
                titleLayout.height +
                (if (tagsLayout != null) tagsLayout.height + 24f else 0f) +
                (if (bodyLayout != null) bodyLayout.height + 32f else 0f) +
                56f).toInt().coerceIn(520, 4600)

            val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), totalHeight.toFloat(),
                    if (isDark) intArrayOf(0xFF060A14.toInt(), 0xFF0F172A.toInt())
                    else intArrayOf(0xFFF1F5F9.toInt(), 0xFFE2E8F0.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), bgPaint)

            val cardRect = RectF(outerPad, outerPad, width - outerPad, totalHeight - outerPad)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xEE11192D.toInt() else 0xF8FFFFFF.toInt()
            }
            canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = accentColorInt
                alpha = 115
            }
            canvas.drawRoundRect(cardRect, 44f, 44f, rimPaint)

            var y = outerPad + innerPad
            val accentPill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColorInt }
            canvas.drawRoundRect(RectF(outerPad + innerPad, y, outerPad + innerPad + 120f, y + 10f), 5f, 5f, accentPill)
            y += 30f

            canvas.save()
            canvas.translate(outerPad + innerPad, y)
            titleLayout.draw(canvas)
            canvas.restore()
            y += titleLayout.height + 22f

            if (tagsLayout != null) {
                canvas.save()
                canvas.translate(outerPad + innerPad, y)
                tagsLayout.draw(canvas)
                canvas.restore()
                y += tagsLayout.height + 22f
            }

            if (bodyLayout != null) {
                canvas.save()
                canvas.translate(outerPad + innerPad, y)
                bodyLayout.draw(canvas)
                canvas.restore()
                y += bodyLayout.height + 28f
            }

            canvas.drawText("Fluffy Notes", outerPad + innerPad, totalHeight - outerPad - 24f, footerPaint)

            val dir = ensureExportDir(context)
            val baseName = safeBaseFileName(displayTitle, "fluffy_card")
            val outFile = File(dir, "${baseName}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()

            ExportedArtifact(
                file = outFile,
                mimeType = "image/png",
                displayName = outFile.name
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            android.util.Log.w("NoteExportManager", "exportAsLongImageCard failed: ${e.message}", e)
            null
        }
    }

    fun shareExportedArtifact(
        context: Context,
        artifact: ExportedArtifact,
        shareSubject: String
    ) {
        runCatching {
            AppLockSuppression.markExternalSystemFlow()
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                artifact.file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = artifact.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, shareSubject.ifBlank { "Export" }).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.onFailure {
            AppLockSuppression.clearOnResume()
        }
    }
}
