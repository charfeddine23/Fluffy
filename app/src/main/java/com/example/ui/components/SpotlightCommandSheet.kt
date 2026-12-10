package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteTagExtractor
import com.example.data.model.VaultItemEntity
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr

private data class SpotlightActionItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
fun SpotlightCommandSheet(
    isDark: Boolean,
    isArabic: Boolean,
    notes: List<NoteEntity>,
    archivedNotes: List<NoteEntity>,
    vaultItems: List<VaultItemEntity>,
    vaultUnlocked: Boolean,
    scannedDocuments: List<ScannedDocumentEntity>,
    onDismiss: () -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onOpenVaultItem: (VaultItemEntity) -> Unit,
    onOpenScannedDocument: (ScannedDocumentEntity) -> Unit,
    onNewNote: () -> Unit,
    onNewChecklist: () -> Unit,
    onNewVoiceMemo: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenTemplates: (() -> Unit)? = null,
    onOpenKnowledgeGraph: (() -> Unit)? = null,
    onOpenFreeAi: (() -> Unit)? = null
) {
    val preset = LocalAppThemePreset.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val matchedNotes = remember(notes, q) {
        if (q.isEmpty()) notes.take(4)
        else notes.filter { note ->
            if (note.isLocked) {
                note.title.lowercase().contains(q) || note.category.lowercase().contains(q)
            } else {
                note.title.lowercase().contains(q) ||
                    NotePagesCodec.plainTextSnippet(note).lowercase().contains(q) ||
                    note.category.lowercase().contains(q) ||
                    NoteTagExtractor.extractTags(note).any { "#${it.lowercase()}".contains(q) } ||
                    ChecklistItem.jsonToList(note.checklistJson).any { it.text.lowercase().contains(q) }
            }
        }.take(12)
    }

    val matchedArchived = remember(archivedNotes, q) {
        if (q.isEmpty()) emptyList()
        else archivedNotes.filter { note ->
            if (note.isLocked) {
                note.title.lowercase().contains(q) || note.category.lowercase().contains(q)
            } else {
                note.title.lowercase().contains(q) ||
                    NotePagesCodec.plainTextSnippet(note).lowercase().contains(q) ||
                    note.category.lowercase().contains(q)
            }
        }.take(8)
    }

    val matchedVault = remember(vaultItems, q, vaultUnlocked) {
        if (!vaultUnlocked) emptyList()
        else if (q.isEmpty()) vaultItems.take(3)
        else vaultItems.filter { item ->
            item.title.lowercase().contains(q) ||
                item.fileName.lowercase().contains(q) ||
                item.literalContent.lowercase().contains(q)
        }.take(8)
    }

    val matchedScans = remember(scannedDocuments, q) {
        if (q.isEmpty()) scannedDocuments.take(3)
        else scannedDocuments.filter { doc ->
            doc.title.lowercase().contains(q) ||
                doc.ocrFullText.lowercase().contains(q) ||
                doc.tagsCsv.lowercase().contains(q)
        }.take(8)
    }

    val quickActions = buildList {
        add(
            SpotlightActionItem("new_note", tr("ملاحظة", "Note", "New Note", "Tira"), Icons.Default.EditNote, preset.primary) {
                onDismiss(); onNewNote()
            }
        )
        if (onOpenTemplates != null) {
            add(
                SpotlightActionItem("templates", tr("قوالب", "Modèles", "Templates", "Imedyaten"), Icons.Default.DashboardCustomize, Color(0xFF0EA5E9)) {
                    onDismiss(); onOpenTemplates()
                }
            )
        }
        add(
            SpotlightActionItem("checklist", tr("مهام", "Tâches", "Checklist", "Tabdart"), Icons.Default.CheckBox, Color(0xFF10B981)) {
                onDismiss(); onNewChecklist()
            }
        )
        add(
            SpotlightActionItem("voice", tr("صوت", "Vocal", "Voice", "Imesli"), Icons.Default.Mic, Color(0xFFEC4899)) {
                onDismiss(); onNewVoiceMemo()
            }
        )
        add(
            SpotlightActionItem("scanner", tr("الماسح", "Scanner", "Scanner", "Scanner"), Icons.Default.DocumentScanner, Color(0xFF38BDF8)) {
                onDismiss(); onOpenScanner()
            }
        )
        add(
            SpotlightActionItem("pdf_studio", tr("PDF", "PDF Studio", "PDF Studio", "PDF Studio"), Icons.Default.PictureAsPdf, Color(0xFFF59E0B)) {
                onDismiss(); onOpenPdfStudio()
            }
        )
        add(
            SpotlightActionItem("vault", tr("الخزنة", "Coffre", "Vault", "Vault"), Icons.Default.Shield, Color(0xFFC084FC)) {
                onDismiss(); onOpenVault()
            }
        )
        add(
            SpotlightActionItem("stats", tr("الإحصائيات", "Stats", "Stats", "Tidaddanin"), Icons.Default.Insights, Color(0xFF6366F1)) {
                onDismiss(); onOpenStats()
            }
        )
        if (onOpenFreeAi != null) {
            add(
                SpotlightActionItem("free_ai", tr("مساعد AI", "Assistant IA", "AI Helper", "Amɛiwen AI"), Icons.Default.AutoAwesome, Color(0xFF8B5CF6)) {
                    onDismiss(); onOpenFreeAi()
                }
            )
        }
        if (onOpenKnowledgeGraph != null) {
            add(
                SpotlightActionItem("knowledge_graph", tr("خريطة الروابط", "Graphe", "Knowledge Graph", "Azeṭṭa"), Icons.Default.Hub, Color(0xFF06B6D4)) {
                    onDismiss(); onOpenKnowledgeGraph()
                }
            )
        }
        add(
            SpotlightActionItem("themes", tr("السمات", "Thèmes", "Themes", "Isental"), Icons.Default.Palette, Color(0xFFFB7185)) {
                onDismiss(); onOpenThemes()
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(preset.background.copy(alpha = 0.95f))
                .systemBarsPadding()
                .imePadding()
                .clickable(onClick = onDismiss)
                .testTag("spotlight_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .clickable(enabled = false, onClick = {}),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Search Capsule
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(24.dp),
                    borderWidth = 1.4.dp,
                    isOverlaySurface = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Spotlight Search",
                            tint = preset.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = tr(
                                        "بحث شامل أو أمر سريع...",
                                        "Recherche globale ou action...",
                                        "Search notes, Vault, scans, PDFs...",
                                        "Nadi di kullec neɣ tigawt..."
                                    ),
                                    color = preset.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = preset.onSurface
                                ),
                                cursorBrush = SolidColor(preset.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("spotlight_search_input")
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("spotlight_clear_input")
                            ) {
                                Icon(Icons.Default.Close, "Clear query", tint = preset.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("spotlight_close_button")
                        ) {
                            Icon(Icons.Default.Close, tr("إغلاق", "Fermer", "Close", "Mdel"), tint = preset.onSurface)
                        }
                    }
                }

                // Quick Actions Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickActions.forEach { act ->
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .adaptiveGlassButtonSurface(
                                    shape = CircleShape,
                                    isDark = isDark,
                                    accentTint = act.tint,
                                    fallbackBackground = act.tint.copy(alpha = if (isDark) 0.18f else 0.12f),
                                    fallbackBorderColor = act.tint.copy(alpha = 0.4f)
                                )
                                .clickable(onClick = act.onClick)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("spotlight_action_${act.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(act.icon, act.label, tint = act.tint, modifier = Modifier.size(16.dp))
                            Text(
                                text = act.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = preset.onSurface
                            )
                        }
                    }
                }

                // Unified Results
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (matchedNotes.isNotEmpty()) {
                        item(key = "hdr_notes") {
                            SpotlightSectionLabel(
                                text = tr("الملاحظات", "Notes", "Notes", "Tira"),
                                color = preset.primary
                            )
                        }
                        items(matchedNotes, key = { "n_${it.id}" }) { note ->
                            SpotlightResultRow(
                                title = note.title.ifBlank {
                                    if (note.isLocked) LockedNoteMask.lockedShortLabel(isArabic)
                                    else tr("مسودة بدون عنوان", "Sans titre", "Untitled Draft", "Tira war azwel")
                                },
                                subtitle = if (note.isLocked) LockedNoteMask.maskedCardSnippet(isArabic)
                                else NotePagesCodec.plainTextSnippet(note).ifBlank { note.category },
                                badge = if (note.isLocked) tr("مقفلة", "Verrouillée", "Locked", "Tameddelt") else note.category,
                                icon = if (note.isLocked) Icons.Default.Lock else Icons.Default.EditNote,
                                accentColor = if (note.isLocked) Color(0xFFF59E0B) else preset.primary,
                                isDark = isDark,
                                testTag = "spotlight_result_note_${note.id}",
                                onClick = {
                                    onDismiss()
                                    onOpenNote(note)
                                }
                            )
                        }
                    }

                    if (matchedScans.isNotEmpty()) {
                        item(key = "hdr_scans") {
                            SpotlightSectionLabel(
                                text = tr("المستندات الممسوحة", "Documents scannés", "Scanned Docs & PDFs", "Isemliyen"),
                                color = Color(0xFF38BDF8)
                            )
                        }
                        items(matchedScans, key = { "s_${it.id}" }) { doc ->
                            SpotlightResultRow(
                                title = doc.title.ifBlank { tr("مستند ممسوح", "Document scanné", "Scanned Document", "Asemli") },
                                subtitle = doc.ocrFullText.lineSequence().firstOrNull()?.take(80).orEmpty()
                                    .ifBlank { "${doc.pageCount}p" },
                                badge = "PDF / ${doc.pageCount}p",
                                icon = Icons.Default.DocumentScanner,
                                accentColor = Color(0xFF38BDF8),
                                isDark = isDark,
                                testTag = "spotlight_result_scan_${doc.id}",
                                onClick = {
                                    onDismiss()
                                    onOpenScannedDocument(doc)
                                }
                            )
                        }
                    }

                    if (vaultUnlocked && matchedVault.isNotEmpty()) {
                        item(key = "hdr_vault") {
                            SpotlightSectionLabel(
                                text = tr("الخزنة", "Coffre", "Vault", "Vault"),
                                color = Color(0xFFC084FC)
                            )
                        }
                        items(matchedVault, key = { "v_${it.id}" }) { item ->
                            SpotlightResultRow(
                                title = item.title.ifBlank { item.fileName }.ifBlank { "Vault" },
                                subtitle = item.literalContent.lineSequence().firstOrNull()?.take(80).orEmpty()
                                    .ifBlank { item.fileName },
                                badge = "Vault",
                                icon = Icons.Default.Shield,
                                accentColor = Color(0xFFC084FC),
                                isDark = isDark,
                                testTag = "spotlight_result_vault_${item.id}",
                                onClick = {
                                    onDismiss()
                                    onOpenVaultItem(item)
                                }
                            )
                        }
                    } else if (!vaultUnlocked && q.isNotEmpty()) {
                        item(key = "vault_locked_hint") {
                            SpotlightResultRow(
                                title = tr("افتح الخزنة للبحث داخلها", "Déverrouiller le coffre pour chercher", "Unlock Vault to search encrypted items", "Ldi Vault i unadi"),
                                subtitle = tr("اضغط لفتح الخزنة", "Appuyez pour déverrouiller", "Tap to unlock", "Senned i ldi"),
                                badge = "Locked",
                                icon = Icons.Default.Lock,
                                accentColor = Color(0xFFC084FC),
                                isDark = isDark,
                                testTag = "spotlight_unlock_vault_prompt",
                                onClick = {
                                    onDismiss()
                                    onOpenVault()
                                }
                            )
                        }
                    }

                    if (matchedArchived.isNotEmpty()) {
                        item(key = "hdr_archive") {
                            SpotlightSectionLabel(
                                text = tr("الأرشيف", "Archives", "Archive", "Aɣbar"),
                                color = Color(0xFFF59E0B)
                            )
                        }
                        items(matchedArchived, key = { "a_${it.id}" }) { note ->
                            SpotlightResultRow(
                                title = note.title.ifBlank {
                                    if (note.isLocked) LockedNoteMask.lockedShortLabel(isArabic)
                                    else tr("مؤرشف", "Archivé", "Archived", "Deg uɣbar")
                                },
                                subtitle = if (note.isLocked) LockedNoteMask.maskedCardSnippet(isArabic)
                                else NotePagesCodec.plainTextSnippet(note).ifBlank { note.category },
                                badge = tr("أرشيف", "Archive", "Archive", "Aɣbar"),
                                icon = if (note.isLocked) Icons.Default.Lock else Icons.Default.Archive,
                                accentColor = Color(0xFFF59E0B),
                                isDark = isDark,
                                testTag = "spotlight_result_archive_${note.id}",
                                onClick = {
                                    onDismiss()
                                    onOpenNote(note)
                                }
                            )
                        }
                    }

                    if (q.isNotEmpty() && matchedNotes.isEmpty() && matchedScans.isEmpty() && matchedVault.isEmpty() && matchedArchived.isEmpty()) {
                        item(key = "no_matches") {
                            LiquidGlassCard(
                                isDark = isDark,
                                tint = GlassTint.FROST,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = tr("لا توجد نتائج مطابقة", "Aucun résultat", "No matching results", "Ulac igemmuden"),
                                    fontSize = 13.sp,
                                    color = preset.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightSectionLabel(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.ExtraBold,
        color = color,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun SpotlightResultRow(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accentColor: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val preset = LocalAppThemePreset.current
    LiquidGlassCard(
        isDark = isDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(16.dp),
        borderWidth = 1.dp,
        onClick = onClick,
        testTag = testTag,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accentColor, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = preset.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = preset.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1
                )
            }
        }
    }
}
