package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteVersionEntity
import com.example.data.model.PremiumPolicy
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NoteVersionHistorySheet(
    visible: Boolean,
    versions: List<NoteVersionEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean = false,
    onRequestPremiumUpgrade: () -> Unit = {},
    onSaveCheckpoint: () -> Unit,
    onRestoreVersion: (NoteVersionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val preset = LocalAppThemePreset.current
    val visibleVersions = remember(versions, isPremium) {
        PremiumPolicy.visibleVersions(versions, isPremium)
    }
    val lockedOlderCount = remember(versions.size, isPremium) {
        PremiumPolicy.lockedOlderVersionsCount(versions.size, isPremium)
    }
    var previewVersion by remember(versions) { mutableStateOf<NoteVersionEntity?>(null) }
    val dateFmt = remember(isArabic) {
        SimpleDateFormat("dd MMM • HH:mm:ss", if (isArabic) Locale("ar") else Locale.ENGLISH)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.5.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_version_history_dialog")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = preset.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tr("سجل النسخ والاستعادة", "Historique des versions", "Version History", "Amazray n tmeddurin"),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, tr("إغلاق", "Fermer", "Close", "Mdel"), tint = preset.onSurface)
                        }
                    }

                    Button(
                        onClick = {
                            if (PremiumPolicy.canSaveManualCheckpoint(isPremium)) {
                                onSaveCheckpoint()
                            } else {
                                onRequestPremiumUpgrade()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPremium) preset.primary else Color(0xFFF59E0B),
                            contentColor = if (isPremium) Color.White else Color(0xFF1F1200)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("version_save_checkpoint_btn")
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (isPremium) {
                                tr("حفظ نقطة استعادة الآن", "Créer un instantané", "Save Checkpoint Now", "Ḥfeḍ tazmilt tura")
                            } else {
                                tr("حفظ نقطة استعادة الآن (PRO 👑)", "Instantané manuel (PRO 👑)", "Save Manual Checkpoint (PRO 👑)", "Ḥfeḍ s ufus (PRO 👑)")
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val selected = previewVersion
                    if (selected != null) {
                        val plainBody = remember(selected) {
                            NotePagesCodec.plainTextSnippet(selected.content).ifBlank {
                                val pages = NotePagesCodec.decodePages(selected.content, selected.pagesJson)
                                pages.joinToString("\n\n---\n\n") { NotePagesCodec.plainTextSnippet(it) }
                            }
                        }
                        val checklistCount = remember(selected.checklistJson) {
                            ChecklistItem.jsonToList(selected.checklistJson).size
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(preset.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.58f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selected.title.ifBlank { tr("بدون عنوان", "Sans titre", "Untitled", "War azwel") },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = preset.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = dateFmt.format(Date(selected.createdAt)),
                                    fontSize = 11.sp,
                                    color = preset.onSurfaceVariant
                                )
                            }
                            if (checklistCount > 0) {
                                Text(
                                    text = tr("$checklistCount عناصر قائمة", "$checklistCount tâches", "$checklistCount checklist items", "$checklistCount timahalin"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = preset.primary
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp, max = 210.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = plainBody.ifBlank { tr("محتوى فارغ", "Contenu vide", "Empty body", "D ilem") },
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = preset.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { previewVersion = null },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(tr("الكل", "Liste", "All Versions", "Uɣal"))
                                }
                                Button(
                                    onClick = {
                                        onRestoreVersion(selected)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("version_restore_confirm_btn")
                                ) {
                                    Icon(Icons.Default.Restore, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(tr("استعادة", "Restaurer", "Restore", "Erred"))
                                }
                            }
                        }
                    } else if (versions.isEmpty()) {
                        Text(
                            text = tr(
                                "سيتم تسجيل النسخ تلقائياً أثناء التعديل أو عند الضغط على حفظ نقطة استعادة.",
                                "Les versions sont enregistrées automatiquement pendant l'édition.",
                                "Snapshots are captured automatically as you edit or when you save a checkpoint.",
                                "Tameddurin ad ttwaḥefḍent s wudem awurman mi ara tettbeddileḍ."
                            ),
                            fontSize = 12.5.sp,
                            color = preset.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        val savedSnapshotLabel = tr("لقطة محفوظة", "Instantané", "Saved snapshot", "Tazmilt")
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleVersions, key = { it.id }) { ver ->
                                val preview = remember(ver, savedSnapshotLabel) {
                                    NotePagesCodec.plainTextSnippet(ver.content)
                                        .ifBlank { ver.title }
                                        .ifBlank { savedSnapshotLabel }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(preset.surface.copy(alpha = if (isDark) 0.42f else 0.65f))
                                        .border(
                                            width = 0.8.dp,
                                            color = preset.onSurfaceVariant.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable { previewVersion = ver }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("version_row_${ver.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (ver.isManualCheckpoint) Color(0xFF10B981).copy(alpha = 0.2f)
                                                        else preset.primary.copy(alpha = 0.16f)
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (ver.isManualCheckpoint) {
                                                        tr("نقطة حفظ", "Manuel", "Checkpoint", "Afus")
                                                    } else {
                                                        tr("تلقائي", "Auto", "Auto", "Awurman")
                                                    },
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (ver.isManualCheckpoint) Color(0xFF10B981) else preset.primary
                                                )
                                            }
                                            Text(
                                                text = dateFmt.format(Date(ver.createdAt)),
                                                fontSize = 11.sp,
                                                color = preset.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = ver.title.ifBlank { preview },
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = preset.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (ver.title.isNotBlank() && preview != ver.title) {
                                            Text(
                                                text = preview,
                                                fontSize = 12.sp,
                                                color = preset.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = tr("معاينة واستعادة", "Prévisualiser", "Preview & Restore", "Sken"),
                                        tint = preset.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            if (lockedOlderCount > 0) {
                                item(key = "locked_versions_upsell") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(0xFFF59E0B).copy(alpha = if (isDark) 0.16f else 0.12f))
                                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                            .clickable { onRequestPremiumUpgrade() }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("version_locked_upsell"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = tr(
                                                "يوجد $lockedOlderCount نسخ أقدم محفوظة — فعّل Premium لعرض 20 نسخة 👑",
                                                "$lockedOlderCount versions plus anciennes — Passez à Premium 👑",
                                                "$lockedOlderCount older snapshots locked — Unlock 20 with Premium 👑",
                                                "$lockedOlderCount n tmeddurin — Sermed Premium 👑"
                                            ),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFF59E0B),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
