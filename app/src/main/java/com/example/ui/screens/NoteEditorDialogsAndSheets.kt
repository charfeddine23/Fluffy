package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.model.RichTextCodec
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.tr

@Composable
internal fun EditorPagePickerDialog(
    pages: List<String>,
    pageTitles: List<String>,
    currentPage: Int,
    maxAllowedPages: Int,
    totalNoteSizeWithMediaBytes: Long,
    isLocalOnlyOver900Kb: Boolean,
    isEditMode: Boolean,
    isPremium: Boolean,
    isArabic: Boolean,
    effectiveDark: Boolean,
    selectedTint: GlassTint,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    pillFill: Color,
    onDismiss: () -> Unit,
    onRequestPremiumUpgrade: () -> Unit,
    onAddPageAndNavigate: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onRemovePageAt: (Int) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = selectedTint,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 1.4.dp,
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "صفحات المسودة (${pages.size}/$maxAllowedPages)" else "Draft Pages (${pages.size}/$maxAllowedPages)",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                        Text(
                            text = if (isArabic) {
                                "الحجم: ${NoteImageStorageManager.formatByteSize(totalNoteSizeWithMediaBytes, true)}" +
                                    if (isLocalOnlyOver900Kb) " (محلي فقط)" else " من 900 ك.ب"
                            } else {
                                "Size: ${NoteImageStorageManager.formatByteSize(totalNoteSizeWithMediaBytes, false)}" +
                                    if (isLocalOnlyOver900Kb) " (Local only)" else " / 900 KB"
                            },
                            fontSize = 12.sp,
                            color = if (isLocalOnlyOver900Kb) Color(0xFFF59E0B) else metaColor
                        )
                    }
                    if (isEditMode) {
                        val atFreeCap = !isPremium && pages.size >= maxAllowedPages
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (atFreeCap) Color(0xFFF59E0B).copy(alpha = 0.22f)
                                    else accentColor.copy(alpha = 0.2f)
                                )
                                .clickable {
                                    onDismiss()
                                    if (atFreeCap) {
                                        onRequestPremiumUpgrade()
                                    } else {
                                        onAddPageAndNavigate()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (atFreeCap) {
                                    if (isArabic) "ترقية (100) 👑" else "Upgrade (100) 👑"
                                } else {
                                    if (isArabic) "+ صفحة" else "+ Page"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (atFreeCap) Color(0xFFF59E0B) else accentColor
                            )
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    gridItemsIndexed(pages) { index, pageText ->
                        val isSelected = index == currentPage
                        val pTitle = pageTitles.getOrElse(index) { "" }
                        val previewSnippet = RichTextCodec.stripFormattingForPreview(pageText).trim()
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = if (effectiveDark) 0.28f else 0.18f)
                                    else pillFill.copy(alpha = 0.72f)
                                )
                                .border(
                                    width = if (isSelected) 1.4.dp else 0.8.dp,
                                    color = if (isSelected) accentColor else metaColor.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onDismiss()
                                    onSelectPage(index)
                                }
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "ص ${index + 1}" else "P${index + 1}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) accentColor else textColor
                                )
                                if (isEditMode && pages.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444).copy(alpha = 0.18f))
                                            .clickable { onRemovePageAt(index) }
                                            .testTag("picker_delete_page_$index"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = if (isArabic) "حذف الصفحة" else "Delete Page",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            if (pTitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = pTitle,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = previewSnippet.ifBlank { if (isArabic) "فارغة" else "Empty" },
                                fontSize = 10.5.sp,
                                color = metaColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorImageScanChooserDialog(
    effectiveDark: Boolean,
    isArabic: Boolean,
    selectedTint: GlassTint,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    pillFill: Color,
    onDismiss: () -> Unit,
    onAddImage: () -> Unit,
    onScanDocument: () -> Unit,
    onPickGalleryOcr: () -> Unit,
    onOpenScannerHub: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = selectedTint,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 1.2.dp,
            isOverlaySurface = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isArabic) "استخراج نص من صورة أو مستند" else "Scan or Pick Image (OCR)",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
                Text(
                    text = if (isArabic) {
                        "يتم تحليل النص وإدراجه مباشرة في الصفحة الحالية"
                    } else {
                        "Recognized text will be inserted directly into this page"
                    },
                    fontSize = 12.sp,
                    color = metaColor
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0EA5E9).copy(alpha = if (effectiveDark) 0.20f else 0.12f))
                        .border(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                        .clickable {
                            onDismiss()
                            onAddImage()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("attach_image_to_note_option"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = Color(0xFF0EA5E9),
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(
                                "إضافة صورة إلى الملاحظة",
                                "Ajouter une image à la note",
                                "Add Image to Note",
                                "Rnu tugna ɣer tezmilt"
                            ),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "إرفاق صورة مباشرة داخل الصفحة الحالية",
                                "Insérer la photo dans cette page",
                                "Embed photo directly inside this page",
                                "Sekcem tugna deg usebter-a"
                            ),
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentColor.copy(alpha = if (effectiveDark) 0.18f else 0.11f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .clickable {
                            onDismiss()
                            onScanDocument()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("ocr_scan_doc_option"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "مسح مستند بالكاميرا" else "Scan Document",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = if (isArabic) "تصوير ورقة واستخراج النص تلقائياً" else "Auto-crop page and extract text",
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(pillFill.copy(alpha = 0.72f))
                        .border(0.9.dp, metaColor.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .clickable {
                            onDismiss()
                            onPickGalleryOcr()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("ocr_pick_photo_option"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "اختيار صورة من المعرض" else "Pick Image from Gallery",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = if (isArabic) "قراءة النصوص العربية والإنجليزية" else "Extract Arabic & Latin text offline",
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(pillFill.copy(alpha = 0.72f))
                        .border(0.9.dp, metaColor.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .clickable {
                            onDismiss()
                            onOpenScannerHub()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("open_scanner_hub_option"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "فتح الماسح الضوئي الكامل" else "Open Document Scanner Hub",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = if (isArabic) "مسح متعدد الصفحات، PDF وبطاقات الهوية" else "Multi-page PDF & ID card scanner",
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorProcessingOverlay(
    isAttachingImage: Boolean,
    isArabic: Boolean,
    effectiveDark: Boolean,
    selectedTint: GlassTint,
    accentColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = selectedTint,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.4.dp,
                    color = accentColor
                )
                Text(
                    text = if (isAttachingImage) {
                        tr(
                            "جاري حفظ الصورة في الملاحظة...",
                            "Ajout de l'image...",
                            "Adding image to note...",
                            "Asekcem n tugna..."
                        )
                    } else {
                        if (isArabic) "جاري استخراج النص..." else "Extracting text..."
                    },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }
        }
    }
}

@Composable
internal fun EditorSize900KbWarningDialog(
    totalNoteSizeWithMediaBytes: Long,
    isArabic: Boolean,
    effectiveDark: Boolean,
    selectedTint: GlassTint,
    textColor: Color,
    metaColor: Color,
    onDismiss: () -> Unit
) {
    val formattedSize = NoteImageStorageManager.formatByteSize(totalNoteSizeWithMediaBytes, isArabic)
    val warningTint = Color(0xFFF59E0B)
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = selectedTint,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.4.dp,
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("note_size_900kb_warning_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(warningTint.copy(alpha = 0.18f))
                        .border(1.dp, warningTint.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = tr(
                            "حفظ محلي فقط",
                            "Stockage local uniquement",
                            "Local storage only",
                            "Aḥfaḍ deg tilifun kan"
                        ),
                        tint = warningTint,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = tr(
                        "تنبيه: الحجم تخطى 900 كيلوبايت",
                        "Attention : taille > 900 Ko",
                        "Warning: Note exceeds 900 KB",
                        "Alɣu: Tiddi tɛedda 900 KB"
                    ),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(warningTint.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tr(
                            "الحجم الحالي: $formattedSize",
                            "Taille actuelle : $formattedSize",
                            "Current size: $formattedSize",
                            "Tiddi tura: $formattedSize"
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = warningTint
                    )
                }

                Text(
                    text = tr(
                        "بسبب تخطي الملاحظة 900 كيلوبايت، سيتم حفظها محلياً وتخزينها تلقائياً في Google Drive عند تفعيله بدلاً من المزامنة السحابية العادية.",
                        "Comme cette note dépasse 900 Ko, elle sera enregistrée localement et stockée automatiquement sur Google Drive si activé au lieu du cloud standard.",
                        "Because this note exceeds 900 KB, it will be saved locally and automatically stored in Google Drive when enabled instead of regular cloud sync.",
                        "Imi tazmilt-a tɛedda 900 KB, ad tettwaḥfeḍ deg tilifun yerna s wudem awurman deg Google Drive mi ara yermed."
                    ),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = metaColor,
                    textAlign = TextAlign.Center
                )

                FluffyButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    accentTint = warningTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("note_size_900kb_warning_dismiss_btn")
                ) {
                    Text(
                        text = tr("فهمت", "Compris", "Got it", "Fehmeɣ"),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditorOcrPreviewDialog(
    recognizedText: String,
    effectiveDark: Boolean,
    selectedTint: GlassTint,
    accentColor: Color,
    textColor: Color,
    bodyColor: Color,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onInsert: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = selectedTint,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 1.2.dp,
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("image_ocr_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = tr("النص المستخرج من الصورة (OCR)", "Texte extrait (OCR)", "Extracted Photo Text (OCR)", "Aḍris yettwaksen (OCR)"),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
                SelectionContainer {
                    Text(
                        text = recognizedText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = bodyColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluffyButton(
                        onClick = onCopy,
                        shape = RoundedCornerShape(14.dp),
                        accentTint = accentColor,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 46.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("نسخ", "Copier", "Copy", "Nɣel"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    FluffyButton(
                        onClick = onInsert,
                        shape = RoundedCornerShape(14.dp),
                        accentTint = Color(0xFF10B981),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 46.dp)
                    ) {
                        Text(tr("إدراج في الملاحظة", "Insérer", "Insert", "Sekcem"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
