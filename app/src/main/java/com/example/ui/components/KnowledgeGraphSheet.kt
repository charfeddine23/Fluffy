package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteBacklinkCodec
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteTagExtractor
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

sealed interface GraphNodeKind {
    data class Note(val note: NoteEntity) : GraphNodeKind
    data class Tag(val tagName: String) : GraphNodeKind
}

data class GraphNode(
    val id: String,
    val label: String,
    val kind: GraphNodeKind,
    val nx: Float, // normalized 0.1f..0.9f
    val ny: Float,
    val degree: Int
)

data class GraphEdge(
    val fromId: String,
    val toId: String,
    val isBacklink: Boolean
)

data class KnowledgeGraphData(
    val nodes: List<GraphNode>,
    val edges: List<GraphEdge>
)

object KnowledgeGraphBuilder {

    fun build(notes: List<NoteEntity>): KnowledgeGraphData {
        val visibleNotes = notes.filter { !it.isDeleted && !it.isArchived }
        if (visibleNotes.isEmpty()) return KnowledgeGraphData(emptyList(), emptyList())

        val noteNodeIdByNoteKey = LinkedHashMap<String, String>()
        val titleToNoteId = LinkedHashMap<String, String>()
        val rawNoteByNodeId = LinkedHashMap<String, NoteEntity>()

        visibleNotes.forEach { note ->
            val stableKey = note.syncId.ifBlank { "id_${note.id}" }
            val nodeId = "note_$stableKey"
            noteNodeIdByNoteKey[stableKey] = nodeId
            rawNoteByNodeId[nodeId] = note
            val cleanTitle = note.title.trim().lowercase()
            if (cleanTitle.isNotEmpty() && cleanTitle !in titleToNoteId) {
                titleToNoteId[cleanTitle] = nodeId
            }
        }

        val tagDisplayByKey = LinkedHashMap<String, String>()
        val edges = mutableListOf<GraphEdge>()
        val seenEdgeKeys = HashSet<String>()

        fun addEdge(a: String, b: String, isBacklink: Boolean) {
            if (a == b) return
            val ordered = if (a < b) "$a->$b" else "$b->$a"
            val key = "$ordered|$isBacklink"
            if (seenEdgeKeys.add(key)) {
                edges.add(GraphEdge(fromId = a, toId = b, isBacklink = isBacklink))
            }
        }

        // Security rule: never extract tags or outgoing links from locked notes.
        visibleNotes.forEach { note ->
            if (note.isLocked) return@forEach
            val fromId = noteNodeIdByNoteKey[note.syncId.ifBlank { "id_${note.id}" }] ?: return@forEach

            NoteTagExtractor.extractTags(note).forEach { tag ->
                val tagKey = tag.lowercase()
                if (tagKey !in tagDisplayByKey) {
                    tagDisplayByKey[tagKey] = tag
                }
                addEdge(fromId, "tag_$tagKey", isBacklink = false)
            }

            NoteBacklinkCodec.extractOutgoingLinks(note).forEach { targetTitle ->
                val targetId = titleToNoteId[targetTitle.trim().lowercase()]
                if (targetId != null) {
                    addEdge(fromId, targetId, isBacklink = true)
                }
            }
        }

        val degreeMap = HashMap<String, Int>()
        edges.forEach { e ->
            degreeMap[e.fromId] = (degreeMap[e.fromId] ?: 0) + 1
            degreeMap[e.toId] = (degreeMap[e.toId] ?: 0) + 1
        }

        val tempNodes = mutableListOf<Pair<String, GraphNodeKind>>()
        rawNoteByNodeId.forEach { (nodeId, note) ->
            tempNodes.add(nodeId to GraphNodeKind.Note(note))
        }
        tagDisplayByKey.forEach { (tagKey, display) ->
            tempNodes.add("tag_$tagKey" to GraphNodeKind.Tag(display))
        }

        // Initial radial placement sorted by degree so hubs anchor the interior
        val sortedIds = tempNodes.sortedByDescending { degreeMap[it.first] ?: 0 }
        val count = sortedIds.size
        val posX = FloatArray(count)
        val posY = FloatArray(count)
        val idToIdx = HashMap<String, Int>(count)

        sortedIds.forEachIndexed { idx, (id, kind) ->
            idToIdx[id] = idx
            val angle = (2.0 * PI * idx) / count.coerceAtLeast(1)
            val baseRadius = when {
                idx == 0 && count > 4 -> 0.06f
                kind is GraphNodeKind.Tag -> 0.24f
                (degreeMap[id] ?: 0) > 0 -> 0.34f
                else -> 0.43f
            }
            posX[idx] = (0.5f + baseRadius * cos(angle).toFloat()).coerceIn(0.08f, 0.92f)
            posY[idx] = (0.5f + baseRadius * sin(angle).toFloat()).coerceIn(0.08f, 0.92f)
        }

        // Deterministic lightweight spring-repulsion passes
        val edgePairs = edges.mapNotNull { e ->
            val u = idToIdx[e.fromId]
            val v = idToIdx[e.toId]
            if (u != null && v != null) u to v else null
        }

        repeat(28) {
            val dispX = FloatArray(count)
            val dispY = FloatArray(count)
            for (i in 0 until count) {
                for (j in i + 1 until count) {
                    val dx = posX[i] - posX[j]
                    val dy = posY[i] - posY[j]
                    val dist = hypot(dx, dy).coerceAtLeast(0.015f)
                    if (dist < 0.30f) {
                        val force = 0.0014f / (dist * dist)
                        val fx = (dx / dist) * force.coerceAtMost(0.03f)
                        val fy = (dy / dist) * force.coerceAtMost(0.03f)
                        dispX[i] += fx
                        dispY[i] += fy
                        dispX[j] -= fx
                        dispY[j] -= fy
                    }
                }
            }
            for ((u, v) in edgePairs) {
                val dx = posX[v] - posX[u]
                val dy = posY[v] - posY[u]
                val dist = hypot(dx, dy).coerceAtLeast(0.001f)
                val targetDist = 0.16f
                val pull = (dist - targetDist) * 0.14f
                val fx = (dx / dist) * pull
                val fy = (dy / dist) * pull
                dispX[u] += fx
                dispY[u] += fy
                dispX[v] -= fx
                dispY[v] -= fy
            }
            for (i in 0 until count) {
                // Gentle gravity toward center
                dispX[i] += (0.5f - posX[i]) * 0.03f
                dispY[i] += (0.5f - posY[i]) * 0.03f
                posX[i] = (posX[i] + dispX[i]).coerceIn(0.08f, 0.92f)
                posY[i] = (posY[i] + dispY[i]).coerceIn(0.08f, 0.92f)
            }
        }

        val graphNodes = sortedIds.mapIndexed { idx, (id, kind) ->
            val label = when (kind) {
                is GraphNodeKind.Note -> kind.note.title.ifBlank { "#${kind.note.id}" }
                is GraphNodeKind.Tag -> "#${kind.tagName}"
            }
            GraphNode(
                id = id,
                label = label,
                kind = kind,
                nx = posX[idx],
                ny = posY[idx],
                degree = degreeMap[id] ?: 0
            )
        }

        return KnowledgeGraphData(nodes = graphNodes, edges = edges)
    }
}

@Composable
fun KnowledgeGraphSheet(
    visible: Boolean,
    notes: List<NoteEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean = false,
    onRequestPremiumUpgrade: () -> Unit = {},
    onOpenNote: (NoteEntity) -> Unit,
    onFilterByTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    val preset = LocalAppThemePreset.current
    val graphData = remember(notes) { KnowledgeGraphBuilder.build(notes) }
    var searchText by remember { mutableStateOf("") }
    var onlyConnected by remember { mutableStateOf(false) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    val q = searchText.trim().lowercase()
    val filteredNodes = remember(graphData, q, onlyConnected) {
        graphData.nodes.filter { node ->
            val matchesConn = !onlyConnected || node.degree > 0
            val matchesQuery = q.isEmpty() || node.label.lowercase().contains(q)
            matchesConn && matchesQuery
        }
    }
    val visibleNodeIds = remember(filteredNodes) { filteredNodes.map { it.id }.toHashSet() }
    val filteredEdges = remember(graphData, visibleNodeIds) {
        graphData.edges.filter { it.fromId in visibleNodeIds && it.toId in visibleNodeIds }
    }
    val selectedNode = remember(filteredNodes, selectedNodeId) {
        filteredNodes.firstOrNull { it.id == selectedNodeId }
    }
    val neighborIds = remember(filteredEdges, selectedNodeId) {
        val target = selectedNodeId ?: return@remember emptySet<String>()
        buildSet {
            add(target)
            filteredEdges.forEach { edge ->
                if (edge.fromId == target) add(edge.toId)
                if (edge.toId == target) add(edge.fromId)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(preset.background.copy(alpha = 0.96f))
                .systemBarsPadding()
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("knowledge_graph_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Hub, null, tint = preset.primary, modifier = Modifier.size(22.dp))
                        Column {
                            Text(
                                text = tr("خريطة المعرفة والروابط", "Graphe de connaissances", "Knowledge Graph", "Takarḍa n tmussni"),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onBackground
                            )
                            Text(
                                text = tr(
                                    "${filteredNodes.size} عقدة • ${filteredEdges.size} رابط",
                                    "${filteredNodes.size} nœuds • ${filteredEdges.size} liens",
                                    "${filteredNodes.size} nodes • ${filteredEdges.size} links",
                                    "${filteredNodes.size} tikerrasin • ${filteredEdges.size} iseɣwan"
                                ),
                                fontSize = 11.5.sp,
                                color = preset.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, tr("إعادة التمركز", "Recentrer", "Reset View", "Err-d"), tint = preset.primary)
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("knowledge_graph_close_btn")
                        ) {
                            Icon(Icons.Default.Close, tr("إغلاق", "Fermer", "Close", "Mdel"), tint = preset.onBackground)
                        }
                    }
                }

                // Search + Filter Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = {
                                if (isPremium) searchText = it else onRequestPremiumUpgrade()
                            },
                            readOnly = !isPremium,
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (!isPremium) {
                                {
                                    Icon(
                                        Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            placeholder = {
                                Text(tr("ابحث عن ملاحظة أو #وسم...", "Rechercher note ou #tag...", "Filter node or #tag...", "Nadi..."), fontSize = 12.5.sp)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = preset.primary,
                                unfocusedBorderColor = preset.onSurfaceVariant.copy(alpha = 0.42f),
                                focusedTextColor = preset.onBackground,
                                unfocusedTextColor = preset.onBackground
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("knowledge_graph_search")
                        )
                        if (!isPremium) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { onRequestPremiumUpgrade() }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (onlyConnected && isPremium) preset.primary.copy(alpha = 0.22f)
                                else preset.surfaceVariant.copy(alpha = 0.48f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (onlyConnected && isPremium) preset.primary else preset.onSurfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (isPremium) onlyConnected = !onlyConnected else onRequestPremiumUpgrade()
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!isPremium) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = tr("المترابطة", "Connectés", "Linked", "Ycudden"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (onlyConnected && isPremium) preset.primary else preset.onSurface
                            )
                        }
                    }
                }

                // Interactive Canvas Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(preset.surface.copy(alpha = if (isDark) 0.48f else 0.72f))
                        .border(1.2.dp, preset.onSurfaceVariant.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                ) {
                    if (filteredNodes.isEmpty()) {
                        Text(
                            text = tr(
                                "أضف وسوماً مثل #دراسة أو روابط [[عنوان الملاحظة]] لرؤية شبكتك هنا.",
                                "Ajoutez des #tags ou [[liens]] pour voir votre graphe ici.",
                                "Add #tags or [[Note Links]] inside your notes to visualize your knowledge graph.",
                                "Rnu #tags neɣ [[iseɣwan]] akken ad twaliḍ takarḍa."
                            ),
                            fontSize = 13.sp,
                            color = preset.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                        )
                    } else {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (zoomScale * zoom).coerceIn(0.6f, 3.2f)
                                        zoomScale = nextScale
                                        panOffset += pan
                                    }
                                }
                                .pointerInput(filteredNodes, zoomScale, panOffset, canvasSize, isPremium) {
                                    detectTapGestures { tapOffset ->
                                        if (!isPremium) {
                                            onRequestPremiumUpgrade()
                                            return@detectTapGestures
                                        }
                                        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                        val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                        val center = Offset(w / 2f, h / 2f)
                                        var closestId: String? = null
                                        var minDistance = 42f * zoomScale.coerceAtLeast(1f)
                                        for (node in filteredNodes) {
                                            val rawX = node.nx * w
                                            val rawY = node.ny * h
                                            val sx = (rawX - center.x) * zoomScale + center.x + panOffset.x
                                            val sy = (rawY - center.y) * zoomScale + center.y + panOffset.y
                                            val d = hypot(tapOffset.x - sx, tapOffset.y - sy)
                                            if (d < minDistance) {
                                                minDistance = d
                                                closestId = node.id
                                            }
                                        }
                                        selectedNodeId = if (closestId == selectedNodeId) null else closestId
                                    }
                                }
                                .testTag("knowledge_graph_canvas")
                        ) {
                            val w = size.width
                            val h = size.height
                            val center = Offset(w / 2f, h / 2f)
                            fun toScreen(node: GraphNode): Offset {
                                val rawX = node.nx * w
                                val rawY = node.ny * h
                                return Offset(
                                    x = (rawX - center.x) * zoomScale + center.x + panOffset.x,
                                    y = (rawY - center.y) * zoomScale + center.y + panOffset.y
                                )
                            }

                            val posById = HashMap<String, Offset>(filteredNodes.size)
                            filteredNodes.forEach { n -> posById[n.id] = toScreen(n) }

                            // Draw edges
                            val backlinkColor = Color(0xFF38BDF8)
                            val tagEdgeColor = Color(0xFFA78BFA)
                            filteredEdges.forEach { edge ->
                                val p1 = posById[edge.fromId] ?: return@forEach
                                val p2 = posById[edge.toId] ?: return@forEach
                                val highlighted = selectedNodeId == null ||
                                    edge.fromId == selectedNodeId ||
                                    edge.toId == selectedNodeId
                                val baseColor = if (edge.isBacklink) backlinkColor else tagEdgeColor
                                drawLine(
                                    color = baseColor.copy(alpha = if (highlighted) 0.72f else 0.14f),
                                    start = p1,
                                    end = p2,
                                    strokeWidth = if (highlighted && selectedNodeId != null) 3.2f else 1.8f
                                )
                            }

                            // Draw nodes & crisp labels
                            val noteColor = preset.primary
                            val tagColor = Color(0xFF10B981)
                            val lockedColor = Color(0xFFF59E0B)

                            filteredNodes.forEach { node ->
                                val pos = posById[node.id] ?: return@forEach
                                val isSelected = node.id == selectedNodeId
                                val isNeighbor = selectedNodeId == null || node.id in neighborIds
                                val isLockedNote = (node.kind as? GraphNodeKind.Note)?.note?.isLocked == true

                                val fillColor = when {
                                    isLockedNote -> lockedColor
                                    node.kind is GraphNodeKind.Tag -> tagColor
                                    else -> noteColor
                                }
                                val radius = (12f + (node.degree.coerceAtMost(6) * 2.5f)) *
                                    zoomScale.coerceIn(0.85f, 1.45f)
                                val alpha = if (isNeighbor) 1f else 0.28f

                                drawCircle(
                                    color = fillColor.copy(alpha = alpha * if (isSelected) 1f else 0.88f),
                                    radius = radius,
                                    center = pos
                                )
                                if (isSelected) {
                                    drawCircle(
                                        color = preset.onSurface,
                                        radius = radius + 4.5f,
                                        center = pos,
                                        style = Stroke(width = 2.5f)
                                    )
                                }

                                val shortLabel = if (node.label.length > 16) "${node.label.take(15)}…" else node.label
                                val measured = textMeasurer.measure(
                                    text = shortLabel,
                                    style = TextStyle(
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = preset.onSurface.copy(alpha = alpha)
                                    )
                                )
                                drawText(
                                    textLayoutResult = measured,
                                    topLeft = Offset(
                                        x = pos.x - measured.size.width / 2f,
                                        y = pos.y + radius + 4f
                                    )
                                )
                            }
                        }
                    }

                    // Legend Overlay
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(preset.background.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = preset.primary, label = tr("ملاحظة", "Note", "Note", "Tazmilt"))
                        LegendDot(color = Color(0xFF10B981), label = tr("#وسم", "#Tag", "#Tag", "#Tag"))
                    }
                }

                // Selected Node Preview Action Card (Premium) or Preview Upgrade Banner (Free)
                if (!isPremium) {
                    LiquidGlassCard(
                        isDark = isDark,
                        tint = GlassTint.AMBER,
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("knowledge_graph_premium_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(24.dp)
                            )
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
                                    color = preset.onSurface
                                )
                                Text(
                                    text = tr(
                                        "افتح البحث الفوري، فحص العقد والانتقال المباشر للملاحظات والوسوم.",
                                        "Débloquez la recherche, l'inspection et l'ouverture directe.",
                                        "Unlock live search, node inspection & one-tap navigation.",
                                        "Ldi anadi d tulya srid n tezmimin."
                                    ),
                                    fontSize = 11.5.sp,
                                    color = preset.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = onRequestPremiumUpgrade,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF59E0B),
                                    contentColor = Color(0xFF1A1200)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("knowledge_graph_upgrade_btn")
                            ) {
                                Text(
                                    text = tr("ترقية 👑", "Débloquer 👑", "Unlock 👑", "Rnu 👑"),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                } else if (selectedNode != null) {
                    LiquidGlassCard(
                        isDark = isDark,
                        tint = GlassTint.FROST,
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("knowledge_graph_selected_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (val kind = selectedNode.kind) {
                                is GraphNodeKind.Note -> {
                                    val note = kind.note
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (note.isLocked) {
                                                Icon(Icons.Default.Lock, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                                            }
                                            Text(
                                                text = note.title.ifBlank { tr("بدون عنوان", "Sans titre", "Untitled", "War azwel") },
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = preset.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (note.isLocked) {
                                                LockedNoteMask.lockedShortLabel(isArabic)
                                            } else {
                                                NotePagesCodec.plainTextSnippet(note).ifBlank { note.category }
                                            },
                                            fontSize = 12.sp,
                                            color = preset.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onOpenNote(note)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(tr("فتح", "Ouvrir", "Open", "Ldi"))
                                    }
                                }
                                is GraphNodeKind.Tag -> {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.Tag, null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "#${kind.tagName}",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = preset.onSurface
                                            )
                                        }
                                        Text(
                                            text = tr(
                                                "مرتبط بـ ${selectedNode.degree} ملاحظات",
                                                "Lié à ${selectedNode.degree} notes",
                                                "Connected to ${selectedNode.degree} notes",
                                                "Yeqqen ɣer ${selectedNode.degree}"
                                            ),
                                            fontSize = 12.sp,
                                            color = preset.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onFilterByTag(kind.tagName)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                    ) {
                                        Text(tr("تصفية الملاحظات", "Filtrer", "Filter Notes", "Zizdeg"))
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

@Composable
private fun LegendDot(color: Color, label: String) {
    val preset = LocalAppThemePreset.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, fontSize = 10.5.sp, color = preset.onBackground, fontWeight = FontWeight.SemiBold)
    }
}
