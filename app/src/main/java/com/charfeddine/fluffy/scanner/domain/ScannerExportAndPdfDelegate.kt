package com.charfeddine.fluffy.scanner.domain

import android.app.Application
import android.net.Uri
import com.charfeddine.fluffy.scanner.data.model.CompressionQuality
import com.charfeddine.fluffy.scanner.data.model.PageAnnotations
import com.charfeddine.fluffy.scanner.data.model.PdfPageSizePreset
import com.charfeddine.fluffy.scanner.data.model.SavedSignatureEntity
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.charfeddine.fluffy.scanner.data.model.ScannedPageEntity
import com.charfeddine.fluffy.scanner.data.model.SignaturePlacement
import com.charfeddine.fluffy.scanner.data.model.WatermarkConfig
import com.charfeddine.fluffy.scanner.data.repository.ScannerRepository
import com.charfeddine.fluffy.scanner.utils.DocumentImageProcessor
import com.charfeddine.fluffy.scanner.utils.OfflineOcrAndBarcodeEngine
import com.charfeddine.fluffy.scanner.utils.PdfEngine
import com.charfeddine.fluffy.scanner.utils.PdfRenderedPageInput
import com.example.data.repository.ScannerDriveSyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal class ScannerExportAndPdfDelegate(
    private val application: Application,
    private val scope: CoroutineScope,
    private val repository: ScannerRepository,
    private val savedSignatures: StateFlow<List<SavedSignatureEntity>>,
    private val isBusy: MutableStateFlow<Boolean>,
    private val statusMessage: MutableStateFlow<String?>,
    private val markDocumentModified: (String) -> Unit
) {

    fun runOfflineOcrOnPage(page: ScannedPageEntity, isArabic: Boolean, onResult: (String) -> Unit) {
        scope.launch {
            isBusy.value = true
            try {
                val extracted = withContext(Dispatchers.IO) {
                    val bmp = repository.decodeSampledPageBitmap(page.processedImagePath, 2000) ?: return@withContext ""
                    val res = try {
                        runCatching { OfflineOcrAndBarcodeEngine.extractTextOffline(bmp) }.getOrNull()
                    } finally {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                    val fullText = res?.fullText.orEmpty()
                    if (fullText.isNotBlank()) {
                        repository.upsertPage(page.copy(ocrText = fullText))
                        repository.syncDocumentStats(page.documentId)
                        markDocumentModified(page.documentId)
                        ScannerDriveSyncManager.onScannerDocumentUpsertedOrModified(
                            context = application,
                            docId = page.documentId,
                            pdfContentChanged = true
                        )
                    }
                    fullText
                }
                onResult(extracted)
                if (extracted.isBlank()) {
                    statusMessage.value = if (isArabic) "لم يتم العثور على نص واضح في الصفحة" else "No readable text detected on this page"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                statusMessage.value = if (isArabic) "تعذر استخراج النص من الصفحة" else "Unable to extract text from page"
            } finally {
                isBusy.value = false
            }
        }
    }

    fun exportDocument(
        doc: ScannedDocumentEntity,
        pageSize: PdfPageSizePreset,
        asImages: Boolean,
        searchableOcr: Boolean,
        password: String?,
        shareInsteadOfDownload: Boolean,
        isArabic: Boolean
    ) {
        scope.launch {
            isBusy.value = true
            try {
                val pages = repository.getPagesOnce(doc.id)
                val sigs = savedSignatures.value.associateBy { it.id }

                val resultMsg = withContext(Dispatchers.IO) {
                    val renderedBitmaps = mutableListOf<PdfRenderedPageInput>()
                    try {
                        pages.forEach { p ->
                            val base = repository.decodeSampledPageBitmap(p.processedImagePath, 1800) ?: return@forEach
                            val ann = PageAnnotations.fromJson(p.annotationsJson)
                            val placements = SignaturePlacement.listFromJson(p.signaturesJson).mapNotNull { pl ->
                                val sigEnt = sigs[pl.signatureId] ?: return@mapNotNull null
                                val sigBmp = repository.loadEncryptedSignatureBitmap(sigEnt) ?: return@mapNotNull null
                                pl to sigBmp
                            }
                            val wm = WatermarkConfig.fromJson(p.watermarkJson)
                            val composited = DocumentImageProcessor.compositePageWithMarkups(base, ann, placements, wm)
                            if (composited !== base && !base.isRecycled) base.recycle()
                            placements.forEach { if (!it.second.isRecycled) it.second.recycle() }

                            val ocrLines = if (searchableOcr && !asImages) {
                                runCatching { OfflineOcrAndBarcodeEngine.extractTextOffline(composited).lines }
                                    .getOrDefault(emptyList())
                            } else {
                                emptyList()
                            }
                            renderedBitmaps.add(PdfRenderedPageInput(composited, ocrLines))
                        }

                        if (renderedBitmaps.isEmpty()) {
                            return@withContext if (isArabic) "لا توجد صفحات قابلة للتصدير" else "No pages available to export"
                        }

                        val safeTitle = doc.title.replace(Regex("[^A-Za-z0-9\\u0600-\\u06FF_-]"), "_").ifBlank { "FluffyScan" }
                        if (asImages) {
                            var savedPath: String? = null
                            var savedCount = 0
                            val files = renderedBitmaps.mapIndexed { idx, input ->
                                val fileName = "${safeTitle}_p${idx + 1}.jpg"
                                val tempFile = File(repository.shareCacheDir, fileName)
                                DocumentImageProcessor.saveBitmapAsJpeg(input.bitmap, tempFile, 94)
                                if (!input.bitmap.isRecycled) input.bitmap.recycle()
                                if (!shareInsteadOfDownload) {
                                    val dest = PdfEngine.saveToDownloadsFluffyScans(
                                        application,
                                        tempFile,
                                        fileName,
                                        "image/jpeg"
                                    )
                                    if (dest != null) {
                                        savedPath = dest
                                        savedCount++
                                    }
                                }
                                tempFile
                            }
                            if (shareInsteadOfDownload && files.isNotEmpty()) {
                                val launched = withContext(Dispatchers.Main) {
                                    PdfEngine.shareFileViaSheet(application, files.first(), "image/jpeg", doc.title)
                                }
                                if (launched) {
                                    if (isArabic) "تم فتح قائمة المشاركة" else "Opened Share Sheet"
                                } else {
                                    if (isArabic) "تعذر فتح قائمة المشاركة" else "Unable to open Share Sheet"
                                }
                            } else if (savedCount > 0) {
                                if (isArabic) "تم تصدير الصور إلى ${savedPath ?: "Downloads/FluffyScans"} ✓"
                                else "Images saved to ${savedPath ?: "Downloads/FluffyScans"} ✓"
                            } else {
                                if (isArabic) "تعذر حفظ الصور" else "Unable to save exported images"
                            }
                        } else {
                            val fileName = "$safeTitle.pdf"
                            val outFile = File(repository.shareCacheDir, fileName)
                            if (!password.isNullOrBlank()) {
                                PdfEngine.writeEncryptedPdfFromBitmaps(
                                    bitmaps = renderedBitmaps.map { it.bitmap },
                                    userPassword = password,
                                    destFile = outFile
                                )
                            } else {
                                PdfEngine.buildPdfFromBitmaps(
                                    destFile = outFile,
                                    pages = renderedBitmaps,
                                    pageSizePreset = pageSize,
                                    searchableOcr = searchableOcr
                                )
                            }
                            renderedBitmaps.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }

                            if (shareInsteadOfDownload) {
                                val launched = withContext(Dispatchers.Main) {
                                    PdfEngine.shareFileViaSheet(application, outFile, "application/pdf", doc.title)
                                }
                                if (launched) {
                                    if (isArabic) "تم تجهيز ملف PDF للمشاركة ✓" else "PDF ready to share ✓"
                                } else {
                                    if (isArabic) "تعذر فتح قائمة المشاركة" else "Unable to open Share Sheet"
                                }
                            } else {
                                val saved = PdfEngine.saveToDownloadsFluffyScans(
                                    application,
                                    outFile,
                                    fileName,
                                    "application/pdf"
                                )
                                if (saved != null) {
                                    if (isArabic) "تم حفظ PDF في $saved ✓" else "PDF saved to $saved ✓"
                                } else {
                                    if (isArabic) "تعذر حفظ ملف PDF" else "Unable to save PDF file"
                                }
                            }
                        }
                    } finally {
                        renderedBitmaps.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
                    }
                }
                statusMessage.value = resultMsg
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                statusMessage.value = if (isArabic) "تعذر تصدير المستند، حاول مجدداً" else "Unable to export document, please retry"
            } finally {
                isBusy.value = false
            }
        }
    }

    fun mergePdfs(uris: List<Uri>, outputName: String, isArabic: Boolean) {
        if (uris.size < 2) return
        scope.launch {
            isBusy.value = true
            try {
                val saved = withContext(Dispatchers.IO) {
                    val safeName = outputName.trim().ifBlank { "Merged_${System.currentTimeMillis()}" } + ".pdf"
                    val temp = File(repository.exportsDir, safeName)
                    PdfEngine.mergePdfUris(application, uris, temp)
                    PdfEngine.saveToDownloadsFluffyScans(application, temp, safeName, "application/pdf")
                }
                statusMessage.value = if (saved != null) {
                    if (isArabic) "تم دمج ملفات PDF في $saved ✓" else "Merged PDF saved to $saved ✓"
                } else {
                    if (isArabic) "تعذر حفظ الملف المدمج" else "Unable to save merged PDF"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                statusMessage.value = if (isArabic) "تعذر دمج ملفات PDF" else "Unable to merge selected PDFs"
            } finally {
                isBusy.value = false
            }
        }
    }

    fun splitPdf(uri: Uri, baseName: String, isArabic: Boolean) {
        scope.launch {
            isBusy.value = true
            try {
                val count = withContext(Dispatchers.IO) {
                    val safe = baseName.trim().ifBlank { "Split_${System.currentTimeMillis()}" }
                    val files = PdfEngine.splitPdfUri(application, uri, repository.exportsDir, safe)
                    var savedCount = 0
                    files.forEach { file ->
                        if (PdfEngine.saveToDownloadsFluffyScans(application, file, file.name, "application/pdf") != null) {
                            savedCount++
                        }
                    }
                    savedCount
                }
                statusMessage.value = if (count > 0) {
                    if (isArabic) "تم تقسيم PDF إلى $count ملفات في Downloads/FluffyScans ✓"
                    else "Split into $count PDFs in Downloads/FluffyScans ✓"
                } else {
                    if (isArabic) "تعذر تقسيم ملف PDF" else "Unable to split PDF file"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                statusMessage.value = if (isArabic) "تعذر تقسيم ملف PDF" else "Unable to split PDF file"
            } finally {
                isBusy.value = false
            }
        }
    }

    fun compressPdf(uri: Uri, quality: CompressionQuality, outputName: String, isArabic: Boolean) {
        scope.launch {
            isBusy.value = true
            try {
                val info = withContext(Dispatchers.IO) {
                    val safeName = outputName.trim().ifBlank { "Compressed_${System.currentTimeMillis()}" } + ".pdf"
                    val temp = File(repository.exportsDir, safeName)
                    PdfEngine.compressPdfUri(application, uri, temp, quality)
                    val saved = PdfEngine.saveToDownloadsFluffyScans(application, temp, safeName, "application/pdf")
                    val kb = (temp.length() / 1024L).coerceAtLeast(1L)
                    saved to kb
                }
                statusMessage.value = if (info.first != null) {
                    if (isArabic) {
                        "تم ضغط PDF (${info.second} ك.ب) في ${info.first} ✓"
                    } else {
                        "Compressed PDF (${info.second} KB) saved to ${info.first} ✓"
                    }
                } else {
                    if (isArabic) "تعذر حفظ ملف PDF المضغوط" else "Unable to save compressed PDF"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                statusMessage.value = if (isArabic) "تعذر ضغط ملف PDF" else "Unable to compress PDF file"
            } finally {
                isBusy.value = false
            }
        }
    }

    fun passwordProtectPdf(uri: Uri, password: String, outputName: String, isArabic: Boolean) {
        if (password.isBlank()) return
        scope.launch {
            isBusy.value = true
            try {
                val saved = withContext(Dispatchers.IO) {
                    val safeName = outputName.trim().ifBlank { "Protected_${System.currentTimeMillis()}" } + ".pdf"
                    val temp = File(repository.exportsDir, safeName)
                    PdfEngine.createPasswordProtectedPdfFromUri(application, uri, password, temp)
                    PdfEngine.saveToDownloadsFluffyScans(application, temp, safeName, "application/pdf")
                }
                statusMessage.value = if (saved != null) {
                    if (isArabic) {
                        "تم تشفير PDF بكلمة مرور وحفظه في $saved 🔒"
                    } else {
                        "Password-protected PDF saved to $saved 🔒"
                    }
                } else {
                    if (isArabic) "تعذر حفظ الملف المحمي" else "Unable to save password-protected PDF"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                statusMessage.value = if (isArabic) "تعذر تشفير ملف PDF" else "Unable to password-protect PDF"
            } finally {
                isBusy.value = false
            }
        }
    }
}
