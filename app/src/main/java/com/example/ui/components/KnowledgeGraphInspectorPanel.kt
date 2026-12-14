package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr

@Composable
internal fun GraphInspectorPanel(
    isPremium: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    isCompactPhone: Boolean,
    selectedNode: GraphNode?,
    neighborNodes: List<GraphNode>,
    topHubNodes: List<GraphNode>,
    notesCount: Int,
    tagsCount: Int,
    edgesCount: Int,
    onSelectNode: (String) -> Unit,
    onClearSelection: () -> Unit,
    onResetView: () -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onFilterByTag: (String) -> Unit,
    onRequestPremiumUpgrade: () -> Unit
) {
    val preset = LocalAppThemePreset.current

    if (!isPremium) {
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.AMBER,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.3.dp,
            testTag = "knowledge_graph_premium_banner",
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr(
                                "معاينة خريطة المعرفة • وضع Premium",
                                "Aperçu du graphe • Mode Premium",
                                "Knowledge Graph Preview • Premium",
                                "Taskant n tmussni • Premium"
                            ),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = preset.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tr(
                                "افتح البحث الفوري، الفلاتر، فحص العقد والانتقال المباشر.",
                                "Débloquez recherche, filtres et navigation directe.",
                                "Unlock live search, filters & direct node navigation.",
                                "Ldi anadi, imzizdigen d tulya srid."
                            ),
                            fontSize = 11.5.sp,
                            color = preset.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isCompactPhone) {
                        Button(
                            onClick = onRequestPremiumUpgrade,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF59E0B),
                                contentColor = Color(0xFF1A1200)
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("knowledge_graph_upgrade_btn")
                        ) {
                            Text(
                                text = tr("ترقية 👑", "Débloquer 👑", "Unlock 👑", "Rnu 👑"),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (isCompactPhone) {
                    Button(
                        onClick = onRequestPremiumUpgrade,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF59E0B),
                            contentColor = Color(0xFF1A1200)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("knowledge_graph_upgrade_btn")
                    ) {
                        Text(
                            text = tr("فتح الخريطة التفاعلية 👑", "Débloquer le graphe 👑", "Unlock Interactive Graph 👑", "Ldi takarḍa 👑"),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    } else if (selectedNode != null) {
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.2.dp,
            testTag = "knowledge_graph_selected_card",
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (val kind = selectedNode.kind) {
                    is GraphNodeKind.Note -> {
                        val note = kind.note
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        (if (note.isLocked) Color(0xFFF59E0B) else preset.primary).copy(alpha = 0.18f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (note.isLocked) Icons.Default.Lock else Icons.Default.Description,
                                    contentDescription = null,
                                    tint = if (note.isLocked) Color(0xFFF59E0B) else preset.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = note.title.ifBlank { tr("بدون عنوان", "Sans titre", "Untitled", "War azwel") },
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = preset.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (note.isLocked) {
                                        LockedNoteMask.lockedShortLabel(isArabic)
                                    } else {
                                        NotePagesCodec.plainTextSnippet(note).ifBlank { note.category }
                                    },
                                    fontSize = 11.5.sp,
                                    color = preset.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = tr("إلغاء التحديد", "Désélectionner", "Clear selection", "Sfeḍ"),
                                    tint = preset.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (neighborNodes.isNotEmpty()) {
                            NeighborChipsStrip(
                                neighborNodes = neighborNodes,
                                accent = preset.primary,
                                onSelectNode = onSelectNode
                            )
                        }
                        Button(
                            onClick = { onOpenNote(note) },
                            colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("فتح الملاحظة", "Ouvrir la note", "Open Note", "Ldi tazmilt"), fontWeight = FontWeight.Bold)
                        }
                    }

                    is GraphNodeKind.Tag -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF10B981).copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Tag, null, tint = Color(0xFF10B981), modifier = Modifier.size(19.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "#${kind.tagName}",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = preset.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tr(
                                        "مرتبط بـ ${selectedNode.degree} ملاحظات",
                                        "Lié à ${selectedNode.degree} notes",
                                        "Connected to ${selectedNode.degree} notes",
                                        "Yeqqen ɣer ${selectedNode.degree}"
                                    ),
                                    fontSize = 11.5.sp,
                                    color = preset.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = tr("إلغاء التحديد", "Désélectionner", "Clear selection", "Sfeḍ"),
                                    tint = preset.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (neighborNodes.isNotEmpty()) {
                            NeighborChipsStrip(
                                neighborNodes = neighborNodes,
                                accent = Color(0xFF10B981),
                                onSelectNode = onSelectNode
                            )
                        }
                        Button(
                            onClick = { onFilterByTag(kind.tagName) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(tr("تصفية الملاحظات بهذا الوسم", "Filtrer les notes", "Filter Notes by Tag", "Zizdeg s #tag"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    } else {
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.1.dp,
            testTag = "knowledge_graph_summary_card",
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr(
                            "ملاحظات: $notesCount  •  وسوم: $tagsCount  •  روابط: $edgesCount",
                            "Notes : $notesCount  •  Tags : $tagsCount  •  Liens : $edgesCount",
                            "Notes: $notesCount  •  Tags: $tagsCount  •  Links: $edgesCount",
                            "Tizmimin: $notesCount  •  Tags: $tagsCount  •  Iseɣwan: $edgesCount"
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = preset.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = tr(
                        "اضغط على أي عقدة في الخريطة أو اختر من العقد السريعة أدناه:",
                        "Touchez un nœud ou sélectionnez-en un ci-dessous :",
                        "Tap any node on the map or pick a quick node below:",
                        "Senned ɣef yiwet n tkerrist:"
                    ),
                    fontSize = 11.sp,
                    color = preset.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (topHubNodes.isNotEmpty()) {
                    NeighborChipsStrip(
                        neighborNodes = topHubNodes,
                        accent = preset.primary,
                        onSelectNode = onSelectNode
                    )
                }
                val primaryHub = topHubNodes.firstOrNull()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetView,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("knowledge_graph_reset_btn")
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tr("إعادة التمركز", "Recentrer", "Reset View", "Err-d"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (primaryHub != null) {
                        Button(
                            onClick = { onSelectNode(primaryHub.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("knowledge_graph_inspect_top_btn")
                        ) {
                            Icon(Icons.Default.Hub, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tr("فحص أبرز عقدة", "Inspecter", "Inspect Top", "Sfeqd"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeighborChipsStrip(
    neighborNodes: List<GraphNode>,
    accent: Color,
    onSelectNode: (String) -> Unit
) {
    val preset = LocalAppThemePreset.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        neighborNodes.forEach { n ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.8.dp, accent.copy(alpha = 0.35f), CircleShape)
                    .clickable { onSelectNode(n.id) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = n.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = preset.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun GraphFilterPill(
    label: String,
    selected: Boolean,
    locked: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val preset = LocalAppThemePreset.current
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(
                if (selected) accent.copy(alpha = 0.22f)
                else preset.surfaceVariant.copy(alpha = 0.50f)
            )
            .border(
                width = if (selected) 1.3.dp else 0.9.dp,
                color = if (selected) accent else preset.onSurfaceVariant.copy(alpha = 0.30f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (locked) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = Color(0xFFF59E0B),
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else preset.onSurface,
            maxLines = 1
        )
    }
}
