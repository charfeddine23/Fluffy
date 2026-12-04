package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteTagExtractor
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.tr
import com.example.utils.NoteExportManager
import kotlinx.coroutines.launch

@Composable
fun NoteExportSheet(
    title: String,
    pages: List<String>,
    checklist: List<ChecklistItem>,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onSharePlainText: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busyLabel by remember { mutableStateOf<String?>(null) }

    val tags = remember(title, pages, checklist) {
        val list = LinkedHashSet<String>()
        list.addAll(NoteTagExtractor.extractTagsFromText(title))
        pages.forEach { list.addAll(NoteTagExtractor.extractTagsFromText(it)) }
        list.toList()
    }

    Dialog(onDismissRequest = { if (busyLabel == null) onDismiss() }) {
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.2.dp,
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("note_export_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("تصدير ومشاركة احترافية", "Export professionnel", "Pro Export & Share", "Asuffeɣ d beṭṭu"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                    if (busyLabel != null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = accentColor
                        )
                    }
                }

                ExportOptionTile(
                    icon = Icons.Rounded.PictureAsPdf,
                    tint = Color(0xFFEF4444),
                    title = tr("تصدير كملف PDF منسق", "Exporter en PDF", "Export Styled PDF", "Sufeɣ am PDF"),
                    subtitle = tr("شامل الصور والجداول والقوائم", "Avec images et listes", "Includes photos & checklists", "S tugniwin d tbdarin"),
                    textColor = textColor,
                    metaColor = metaColor,
                    isDark = isDark,
                    enabled = busyLabel == null,
                    testTag = "export_pdf_btn"
                ) {
                    busyLabel = "PDF"
                    scope.launch {
                        val artifact = NoteExportManager.exportAsPdf(
                            context = context,
                            title = title,
                            pages = pages,
                            checklist = checklist,
                            isArabic = isArabic,
                            tags = tags,
                            accentColorInt = accentColor.toArgb()
                        )
                        busyLabel = null
                        if (artifact != null) {
                            NoteExportManager.shareExportedArtifact(context, artifact, title)
                            onDismiss()
                        }
                    }
                }

                ExportOptionTile(
                    icon = Icons.Rounded.Image,
                    tint = Color(0xFF38BDF8),
                    title = tr("تصدير كبطاقة صورة طويلة", "Carte image longue", "Styled Long Image Card", "Takerrayt n tugna"),
                    subtitle = tr("تصميم أنيق جاهز لواتساب وإنستغرام", "Prête pour partage social", "Social-ready Obsidian card", "Ihegga i beṭṭu"),
                    textColor = textColor,
                    metaColor = metaColor,
                    isDark = isDark,
                    enabled = busyLabel == null,
                    testTag = "export_image_card_btn"
                ) {
                    busyLabel = "PNG"
                    scope.launch {
                        val artifact = NoteExportManager.exportAsLongImageCard(
                            context = context,
                            title = title,
                            pages = pages,
                            checklist = checklist,
                            accentColorInt = accentColor.toArgb(),
                            isDark = isDark,
                            isArabic = isArabic,
                            tags = tags
                        )
                        busyLabel = null
                        if (artifact != null) {
                            NoteExportManager.shareExportedArtifact(context, artifact, title)
                            onDismiss()
                        }
                    }
                }

                ExportOptionTile(
                    icon = Icons.Rounded.Code,
                    tint = Color(0xFFA855F7),
                    title = tr("تصدير ملف Markdown (.md)", "Exporter Markdown (.md)", "Export Markdown (.md)", "Sufeɣ Markdown (.md)"),
                    subtitle = tr("تنسيق قياسي للتطبيقات والأرشفة", "Format universel .md", "Universal plain Markdown file", "Amasal .md"),
                    textColor = textColor,
                    metaColor = metaColor,
                    isDark = isDark,
                    enabled = busyLabel == null,
                    testTag = "export_markdown_btn"
                ) {
                    busyLabel = "MD"
                    scope.launch {
                        val artifact = NoteExportManager.exportAsMarkdown(
                            context = context,
                            title = title,
                            pages = pages,
                            checklist = checklist,
                            isArabic = isArabic
                        )
                        busyLabel = null
                        if (artifact != null) {
                            NoteExportManager.shareExportedArtifact(context, artifact, title)
                            onDismiss()
                        }
                    }
                }

                ExportOptionTile(
                    icon = Icons.Rounded.Share,
                    tint = Color(0xFF10B981),
                    title = tr("مشاركة سريعة كنص", "Partager en texte", "Quick Text Share", "Bḍu am uḍris"),
                    subtitle = tr("نسخ أو إرسال المحتوى مباشرة", "Envoi texte immédiat", "Direct plain-text share", "Azen aḍris srid"),
                    textColor = textColor,
                    metaColor = metaColor,
                    isDark = isDark,
                    enabled = busyLabel == null,
                    testTag = "export_plain_text_btn"
                ) {
                    onDismiss()
                    onSharePlainText()
                }
            }
        }
    }
}

@Composable
private fun ExportOptionTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    textColor: Color,
    metaColor: Color,
    isDark: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .adaptiveGlassButtonSurface(
                shape = RoundedCornerShape(16.dp),
                isDark = isDark,
                accentTint = tint,
                fallbackBackground = if (isDark) Color(0x18FFFFFF) else Color(0x10000000),
                fallbackBorderColor = tint.copy(alpha = 0.25f)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = metaColor
            )
        }
    }
}
