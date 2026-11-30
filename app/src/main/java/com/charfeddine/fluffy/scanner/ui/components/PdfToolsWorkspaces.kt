package com.charfeddine.fluffy.scanner.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.charfeddine.fluffy.scanner.data.model.CompressionQuality
import com.charfeddine.fluffy.scanner.ui.theme.ScannerGlassPalette
import com.charfeddine.fluffy.scanner.ui.theme.formatScannerBytes
import com.charfeddine.fluffy.scanner.ui.theme.iosLiquidGlass
import com.charfeddine.fluffy.scanner.utils.PdfEngine

internal data class PdfUriMetadata(
    val displayName: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val previewBitmap: Bitmap?
)

@Composable
internal fun MergeWorkspaceSection(
    isArabic: Boolean,
    mergeUris: List<Uri>,
    metadataCache: Map<String, PdfUriMetadata>,
    outputTitle: String,
    textFieldColors: TextFieldColors,
    onPickFiles: () -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onOutputTitleChange: (String) -> Unit
) {
    val accent = ScannerGlassPalette.CyanGlow
    val totalPages = mergeUris.sumOf { metadataCache[it.toString()]?.pageCount ?: 0 }

    if (mergeUris.isEmpty()) {
        PdfFilePickerCard(
            title = if (isArabic) "اختر ملفين PDF أو أكثر للدمج" else "Select 2+ PDFs to Merge",
            subtitle = if (isArabic) "اضغط لاختيار الملفات وترتيبها في ملف واحد" else "Tap to choose local PDFs and arrange their order",
            icon = Icons.Default.MergeType,
            accent = accent,
            onClick = onPickFiles
        )
    } else {
        SelectedMultiPdfCard(
            headerTitle = if (isArabic) "الملفات المحددة (${mergeUris.size})" else "Selected PDFs (${mergeUris.size})",
            headerBadge = if (totalPages > 0) {
                if (isArabic) "$totalPages صفحة" else "$totalPages pages"
            } else {
                null
            },
            hintText = if (mergeUris.size == 1) {
                if (isArabic) "أضف ملف PDF واحداً إضافياً على الأقل لتفعيل الدمج" else "Add at least 1 more PDF to enable Merge"
            } else {
                null
            },
            uris = mergeUris,
            metadataCache = metadataCache,
            accent = accent,
            isArabic = isArabic,
            allowReorder = true,
            onAddFiles = onPickFiles,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onRemove = onRemove
        )
    }

    OutlinedTextField(
        value = outputTitle,
        onValueChange = onOutputTitleChange,
        label = { Text(if (isArabic) "اسم الملف المدموج (اختياري)" else "Output PDF Name (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = textFieldColors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_tool_output_name_input")
    )
}

@Composable
internal fun SplitWorkspaceSection(
    isArabic: Boolean,
    splitUri: Uri?,
    meta: PdfUriMetadata?,
    outputTitle: String,
    textFieldColors: TextFieldColors,
    onPickFile: () -> Unit,
    onOutputTitleChange: (String) -> Unit
) {
    val accent = ScannerGlassPalette.VioletGlow
    if (splitUri == null) {
        PdfFilePickerCard(
            title = if (isArabic) "اختر ملف PDF لتقسيم صفحاته" else "Select PDF to Split",
            subtitle = if (isArabic) "استخراج كل صفحة إلى ملف PDF مستقل" else "Extract every page into a separate PDF file",
            icon = Icons.AutoMirrored.Filled.CallSplit,
            accent = accent,
            onClick = onPickFile
        )
    } else {
        val splitNote = if (meta != null && meta.pageCount > 0) {
            if (isArabic) "${meta.pageCount} ملفات ستُستخرج" else "${meta.pageCount} PDFs output"
        } else {
            null
        }
        SelectedSinglePdfCard(
            meta = meta,
            accent = accent,
            isArabic = isArabic,
            extraBadge = splitNote,
            onClick = onPickFile
        )
    }

    OutlinedTextField(
        value = outputTitle,
        onValueChange = onOutputTitleChange,
        label = { Text(if (isArabic) "بادئة أسماء الصفحات (اختياري)" else "Split Prefix Name (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = textFieldColors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_tool_output_name_input")
    )
}

@Composable
internal fun CompressWorkspaceSection(
    isArabic: Boolean,
    compressUri: Uri?,
    meta: PdfUriMetadata?,
    selectedQuality: CompressionQuality,
    outputTitle: String,
    textFieldColors: TextFieldColors,
    onPickFile: () -> Unit,
    onSelectQuality: (CompressionQuality) -> Unit,
    onOutputTitleChange: (String) -> Unit
) {
    val accent = ScannerGlassPalette.EmeraldGlow
    val origBytes = meta?.sizeBytes ?: 0L
    val estimatedBytes = if (origBytes > 0L) PdfEngine.estimateCompressedSizeBytes(origBytes, selectedQuality) else 0L

    if (compressUri == null) {
        PdfFilePickerCard(
            title = if (isArabic) "اختر ملف PDF لضغط حجمه" else "Select PDF to Compress",
            subtitle = if (isArabic) "تقليل حجم الملف مع الحفاظ على الوضوح" else "Shrink file size while preserving legibility",
            icon = Icons.Default.Compress,
            accent = accent,
            onClick = onPickFile
        )
    } else {
        val estBadge = if (estimatedBytes > 0L) {
            "~${formatScannerBytes(estimatedBytes, isArabic)}"
        } else {
            null
        }
        SelectedSinglePdfCard(
            meta = meta,
            accent = accent,
            isArabic = isArabic,
            extraBadge = estBadge,
            onClick = onPickFile
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isArabic) "مستوى الضغط" else "Compression Preset",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = ScannerGlassPalette.TextSecondary
        )

        CompressionQuality.entries.forEach { preset ->
            val isSel = selectedQuality == preset
            val presetHint = when (preset) {
                CompressionQuality.LOW -> if (isArabic) "أصغر حجم للمشاركة السريعة" else "Smallest size for fast sharing"
                CompressionQuality.MEDIUM -> if (isArabic) "توازن مثالي بين الحجم والوضوح" else "Best balance of clarity & size"
                CompressionQuality.HIGH -> if (isArabic) "أعلى وضوح للنصوص والطباعة" else "Crisp clarity for print & archive"
            }
            val presetEst = if (origBytes > 0L) {
                formatScannerBytes(PdfEngine.estimateCompressedSizeBytes(origBytes, preset), isArabic)
            } else {
                null
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("pdf_compress_quality_${preset.id}")
                    .iosLiquidGlass(
                        shape = RoundedCornerShape(16.dp),
                        glowAccent = isSel,
                        fillAlpha = if (isSel) 0.86f else 0.54f
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onSelectQuality(preset) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isArabic) preset.labelAr else preset.labelEn,
                        fontSize = 13.5.sp,
                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSel) accent else ScannerGlassPalette.TextPrimary
                    )
                    Text(
                        text = presetHint,
                        fontSize = 11.5.sp,
                        color = ScannerGlassPalette.TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (presetEst != null) {
                        Text(
                            text = "~$presetEst",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) accent else ScannerGlassPalette.TextSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, if (isSel) accent else ScannerGlassPalette.SubtleStroke, CircleShape)
                            .background(if (isSel) accent else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSel) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(ScannerGlassPalette.contrastOn(accent))
                            )
                        }
                    }
                }
            }
        }
    }

    OutlinedTextField(
        value = outputTitle,
        onValueChange = onOutputTitleChange,
        label = { Text(if (isArabic) "اسم الملف المضغوط (اختياري)" else "Output File Name (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = textFieldColors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_tool_output_name_input")
    )
}

@Composable
internal fun ProtectWorkspaceSection(
    isArabic: Boolean,
    protectUri: Uri?,
    meta: PdfUriMetadata?,
    password: String,
    showPassword: Boolean,
    outputTitle: String,
    textFieldColors: TextFieldColors,
    onPickFile: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onOutputTitleChange: (String) -> Unit
) {
    val accent = ScannerGlassPalette.AmberGlow
    if (protectUri == null) {
        PdfFilePickerCard(
            title = if (isArabic) "اختر ملف PDF لحمايته بكلمة مرور" else "Select PDF to Protect",
            subtitle = if (isArabic) "تشفير محلي آمن لحماية المستندات الحساسة" else "Local password encryption for sensitive documents",
            icon = Icons.Default.Lock,
            accent = accent,
            onClick = onPickFile
        )
    } else {
        SelectedSinglePdfCard(
            meta = meta,
            accent = accent,
            isArabic = isArabic,
            onClick = onPickFile
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text(if (isArabic) "كلمة مرور التشفير" else "Document Password") },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = onTogglePasswordVisibility,
                    modifier = Modifier.testTag("pdf_protect_visibility_toggle")
                ) {
                    Icon(
                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (isArabic) "إظهار أو إخفاء كلمة المرور" else "Toggle password visibility",
                        tint = ScannerGlassPalette.TextSecondary
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = textFieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pdf_protect_password_input")
        )

        if (password.isNotEmpty()) {
            val strength = when {
                password.length >= 8 && (password.any { it.isDigit() } || password.any { !it.isLetterOrDigit() }) -> 3
                password.length >= 5 -> 2
                else -> 1
            }
            val strengthColor = when (strength) {
                3 -> ScannerGlassPalette.EmeraldGlow
                2 -> accent
                else -> ScannerGlassPalette.RoseGlow
            }
            val strengthLabel = when (strength) {
                3 -> if (isArabic) "قوية" else "Strong"
                2 -> if (isArabic) "متوسطة" else "Medium"
                else -> if (isArabic) "ضعيفة" else "Weak"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(3) { step ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (step < strength) strengthColor else ScannerGlassPalette.SubtleChipBg
                                )
                        )
                    }
                }
                Text(
                    text = strengthLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = strengthColor
                )
            }
        }
    }

    OutlinedTextField(
        value = outputTitle,
        onValueChange = onOutputTitleChange,
        label = { Text(if (isArabic) "اسم الملف المحمي (اختياري)" else "Output File Name (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = textFieldColors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_tool_output_name_input")
    )
}

@Composable
internal fun EditPdfWorkspaceSection(
    isArabic: Boolean,
    editUris: List<Uri>,
    metadataCache: Map<String, PdfUriMetadata>,
    onPickFiles: () -> Unit,
    onRemove: (Int) -> Unit
) {
    val accent = ScannerGlassPalette.RoseGlow
    val totalPages = editUris.sumOf { metadataCache[it.toString()]?.pageCount ?: 0 }

    if (editUris.isEmpty()) {
        PdfFilePickerCard(
            title = if (isArabic) "اختر ملف PDF للتعديل والتحرير" else "Select PDF(s) to Edit",
            subtitle = if (isArabic) "استيراد الصفحات إلى محرر الماسح للقص والفلاتر والتوقيع" else "Import PDF pages into the scanner editor for crop, filters & markup",
            icon = Icons.Default.Edit,
            accent = accent,
            onClick = onPickFiles
        )
    } else {
        SelectedMultiPdfCard(
            headerTitle = if (isArabic) "ملفات التعديل (${editUris.size})" else "PDFs to Edit (${editUris.size})",
            headerBadge = if (totalPages > 0) {
                if (isArabic) "$totalPages صفحة" else "$totalPages pages"
            } else {
                null
            },
            hintText = if (isArabic) "تُفتح الصفحات داخل محرر الماسح للقص والفلاتر وإعادة الترتيب" else "Pages open directly in Doc Scanner Editor for crop, filters & reordering",
            uris = editUris,
            metadataCache = metadataCache,
            accent = accent,
            isArabic = isArabic,
            allowReorder = false,
            onAddFiles = onPickFiles,
            onMoveUp = {},
            onMoveDown = {},
            onRemove = onRemove
        )
    }
}

@Composable
private fun PdfFilePickerCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("pdf_tool_file_picker")
            .iosLiquidGlass(shape = shape, glowAccent = true, fillAlpha = 0.62f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { onClick() }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = accent.copy(alpha = 0.42f),
                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                style = Stroke(
                    width = 1.3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                )
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.30f),
                                accent.copy(alpha = 0.08f)
                            )
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.48f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = ScannerGlassPalette.TextPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = ScannerGlassPalette.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SelectedSinglePdfCard(
    meta: PdfUriMetadata?,
    accent: Color,
    isArabic: Boolean,
    extraBadge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("pdf_tool_file_picker")
            .iosLiquidGlass(shape = RoundedCornerShape(22.dp), glowAccent = true, fillAlpha = 0.74f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PdfThumbnailFrame(bitmap = meta?.previewBitmap, accent = accent, widthDp = 50, heightDp = 64)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = meta?.displayName ?: (if (isArabic) "ملف PDF محدد" else "Selected PDF"),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = ScannerGlassPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (meta != null && meta.pageCount > 0) {
                    MetaGlassTag(
                        text = if (isArabic) "${meta.pageCount} ص" else "${meta.pageCount}p",
                        accent = accent
                    )
                }
                if (meta != null && meta.sizeBytes > 0L) {
                    MetaGlassTag(
                        text = formatScannerBytes(meta.sizeBytes, isArabic),
                        accent = ScannerGlassPalette.TextSecondary
                    )
                }
                if (extraBadge != null) {
                    MetaGlassTag(
                        text = extraBadge,
                        accent = accent
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = if (isArabic) "تغيير الملف" else "Change file",
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isArabic) "تغيير" else "Change",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun SelectedMultiPdfCard(
    headerTitle: String,
    headerBadge: String?,
    hintText: String?,
    uris: List<Uri>,
    metadataCache: Map<String, PdfUriMetadata>,
    accent: Color,
    isArabic: Boolean,
    allowReorder: Boolean,
    onAddFiles: () -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemove: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_tool_file_picker")
            .iosLiquidGlass(shape = RoundedCornerShape(22.dp), glowAccent = true, fillAlpha = 0.72f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = headerTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ScannerGlassPalette.TextPrimary
                )
                if (headerBadge != null) {
                    MetaGlassTag(text = headerBadge, accent = accent)
                }
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.8.dp, accent.copy(alpha = 0.42f), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onAddFiles() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(
                    text = if (isArabic) "إضافة" else "Add",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }

        uris.forEachIndexed { index, uri ->
            val meta = metadataCache[uri.toString()]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(ScannerGlassPalette.FrostedCardDark)
                    .border(0.8.dp, ScannerGlassPalette.SubtleStroke, RoundedCornerShape(15.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (allowReorder) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                }

                PdfThumbnailFrame(bitmap = meta?.previewBitmap, accent = accent, widthDp = 36, heightDp = 46)

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = meta?.displayName ?: "PDF #${index + 1}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ScannerGlassPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val infoParts = buildList {
                        if (meta != null && meta.pageCount > 0) {
                            add(if (isArabic) "${meta.pageCount} ص" else "${meta.pageCount}p")
                        }
                        if (meta != null && meta.sizeBytes > 0L) {
                            add(formatScannerBytes(meta.sizeBytes, isArabic))
                        }
                    }.joinToString(" • ")
                    if (infoParts.isNotEmpty()) {
                        Text(
                            text = infoParts,
                            fontSize = 11.sp,
                            color = ScannerGlassPalette.TextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allowReorder) {
                        IconButton(
                            onClick = { onMoveUp(index) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = if (isArabic) "تحريك للأعلى" else "Move Up",
                                tint = if (index > 0) ScannerGlassPalette.TextPrimary else ScannerGlassPalette.TextSecondary.copy(alpha = 0.30f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveDown(index) },
                            enabled = index < uris.lastIndex,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isArabic) "تحريك للأسفل" else "Move Down",
                                tint = if (index < uris.lastIndex) ScannerGlassPalette.TextPrimary else ScannerGlassPalette.TextSecondary.copy(alpha = 0.30f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onRemove(index) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isArabic) "إزالة" else "Remove",
                            tint = ScannerGlassPalette.RoseGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (!hintText.isNullOrBlank()) {
            Text(
                text = hintText,
                fontSize = 11.5.sp,
                color = ScannerGlassPalette.TextSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PdfThumbnailFrame(
    bitmap: Bitmap?,
    accent: Color,
    widthDp: Int,
    heightDp: Int
) {
    val img = remember(bitmap) { bitmap?.asImageBitmap() }
    Box(
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ScannerGlassPalette.ThumbnailFrame)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MetaGlassTag(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .border(0.7.dp, accent.copy(alpha = 0.34f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}

internal fun readPdfUriMetadata(context: Context, uri: Uri): PdfUriMetadata {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"

    val size = PdfEngine.getFileSizeBytes(context, uri)
    val pages = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        } ?: 0
    }.getOrDefault(0)
    val preview = PdfEngine.renderPdfFirstPagePreview(context, uri)

    return PdfUriMetadata(
        displayName = name,
        sizeBytes = size,
        pageCount = pages,
        previewBitmap = preview
    )
}
