package com.example.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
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
    val nx: Float, // normalized 0.14f..0.86f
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

private enum class GraphFilterMode {
    ALL,
    LINKED,
    NOTES,
    TAGS
}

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
                kind is GraphNodeKind.Tag -> 0.22f
                (degreeMap[id] ?: 0) > 0 -> 0.30f
                else -> 0.37f
            }
            posX[idx] = (0.5f + baseRadius * cos(angle).toFloat()).coerceIn(0.14f, 0.86f)
            posY[idx] = (0.5f + baseRadius * sin(angle).toFloat()).coerceIn(0.14f, 0.84f)
        }

        // Deterministic lightweight spring-repulsion passes
        val edgePairs = edges.mapNotNull { e ->
            val u = idToIdx[e.fromId]
            val v = idToIdx[e.toId]
            if (u != null && v != null) u to v else null
        }

        repeat(32) {
            val dispX = FloatArray(count)
            val dispY = FloatArray(count)
            for (i in 0 until count) {
                for (j in i + 1 until count) {
                    val dx = posX[i] - posX[j]
                    val dy = posY[i] - posY[j]
                    val dist = hypot(dx, dy).coerceAtLeast(0.018f)
                    if (dist < 0.32f) {
                        val force = 0.0015f / (dist * dist)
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
                val targetDist = 0.17f
                val pull = (dist - targetDist) * 0.14f
                val fx = (dx / dist) * pull
                val fy = (dy / dist) * pull
                dispX[u] += fx
                dispY[u] += fy
                dispX[v] -= fx
                dispY[v] -= fy
            }
            for (i in 0 until count) {
                dispX[i] += (0.5f - posX[i]) * 0.032f
                dispY[i] += (0.5f - posY[i]) * 0.032f
                posX[i] = (posX[i] + dispX[i]).coerceIn(0.14f, 0.86f)
                posY[i] = (posY[i] + dispY[i]).coerceIn(0.14f, 0.84f)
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
    val effectiveDark = preset.isDark || isDark
    val graphData = remember(notes) { KnowledgeGraphBuilder.build(notes) }

    var searchText by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(GraphFilterMode.ALL) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    val notesCount = remember(graphData) { graphData.nodes.count { it.kind is GraphNodeKind.Note } }
    val tagsCount = remember(graphData) { graphData.nodes.count { it.kind is GraphNodeKind.Tag } }
    val linkedCount = remember(graphData) { graphData.nodes.count { it.degree > 0 } }
    val hasLockedNotes = remember(graphData) {
        graphData.nodes.any { (it.kind as? GraphNodeKind.Note)?.note?.isLocked == true }
    }

    val q = if (isPremium) searchText.trim().lowercase() else ""
    val activeFilter = if (isPremium) filterMode else GraphFilterMode.ALL

    val filteredNodes = remember(graphData, q, activeFilter) {
        graphData.nodes.filter { node ->
            val matchesMode = when (activeFilter) {
                GraphFilterMode.ALL -> true
                GraphFilterMode.LINKED -> node.degree > 0
                GraphFilterMode.NOTES -> node.kind is GraphNodeKind.Note
                GraphFilterMode.TAGS -> node.kind is GraphNodeKind.Tag
            }
            val matchesQuery = q.isEmpty() || node.label.lowercase().contains(q)
            matchesMode && matchesQuery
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
    val neighborNodes = remember(filteredNodes, neighborIds, selectedNodeId) {
        if (selectedNodeId == null) emptyList()
        else filteredNodes.filter { it.id != selectedNodeId && it.id in neighborIds }
    }
    val topHubNodes = remember(filteredNodes) {
        filteredNodes
            .sortedByDescending { it.degree }
            .take(6)
    }

    val backdropTop = if (effectiveDark) preset.background else preset.background
    val canvasSurfaceBg = if (effectiveDark) {
        Color(0xFF0A101D).copy(alpha = 0.94f)
    } else {
        preset.surface.copy(alpha = 0.96f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        SideEffect {
            if (dialogWindow != null) {
                runCatching {
                    WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                    dialogWindow.setLayout(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    dialogWindow.setDimAmount(0f)
                    dialogWindow.setBackgroundDrawableResource(android.R.color.transparent)
                    WindowInsetsControllerCompat(dialogWindow, dialogView).apply {
                        isAppearanceLightStatusBars = !effectiveDark
                        isAppearanceLightNavigationBars = !effectiveDark
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            backdropTop,
                            preset.surface.copy(alpha = if (effectiveDark) 0.99f else 0.96f),
                            backdropTop
                        )
                    )
                )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
            ) {
                val availableHeight = maxHeight
                val isCompactPhone = maxWidth < 380.dp
                val isWidePane = maxWidth >= 600.dp
                val isUltraShortViewport = availableHeight < 470.dp
                val outerPad = if (isCompactPhone) 10.dp else 12.dp

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize()
                        .then(if (isWidePane) Modifier.widthIn(max = 1280.dp) else Modifier.fillMaxWidth())
                        .padding(horizontal = outerPad, vertical = 6.dp)
                        .testTag("knowledge_graph_dialog"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                // 1. Responsive Top Header Bar (never overflows horizontally)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            preset.primary.copy(alpha = 0.28f),
                                            preset.secondary.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                                .border(1.dp, preset.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = null,
                                tint = preset.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(
                                    "خريطة المعرفة والروابط",
                                    "Graphe de connaissances",
                                    "Knowledge Graph",
                                    "Takarḍa n tmussni"
                                ),
                                fontSize = if (isCompactPhone) 15.5.sp else 17.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tr(
                                    "${filteredNodes.size} عقدة • ${filteredEdges.size} رابط",
                                    "${filteredNodes.size} nœuds • ${filteredEdges.size} liens",
                                    "${filteredNodes.size} nodes • ${filteredEdges.size} links",
                                    "${filteredNodes.size} tikerrasin • ${filteredEdges.size} iseɣwan"
                                ),
                                fontSize = 11.5.sp,
                                color = preset.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(preset.surfaceVariant.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = tr("إعادة التمركز", "Recentrer", "Reset View", "Err-d"),
                                tint = preset.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(preset.surfaceVariant.copy(alpha = 0.45f))
                                .testTag("knowledge_graph_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                                tint = preset.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // 2. Full-Width Glass Search Bar + Horizontally Scrollable Filter Chips (zero phone width overflow)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(preset.surfaceVariant.copy(alpha = if (effectiveDark) 0.52f else 0.72f))
                            .border(
                                width = 1.dp,
                                color = preset.onSurfaceVariant.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = preset.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchText.isEmpty()) {
                                    Text(
                                        text = tr(
                                            "ابحث عن ملاحظة أو #وسم...",
                                            "Rechercher note ou #tag...",
                                            "Search note or #tag...",
                                            "Nadi tazmilt neɣ #tag..."
                                        ),
                                        fontSize = 13.sp,
                                        color = preset.onSurfaceVariant.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchText,
                                    onValueChange = {
                                        if (isPremium) searchText = it else onRequestPremiumUpgrade()
                                    },
                                    readOnly = !isPremium,
                                    singleLine = true,
                                    cursorBrush = SolidColor(preset.primary),
                                    textStyle = TextStyle(
                                        color = preset.onBackground,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("knowledge_graph_search")
                                )
                            }
                            if (isPremium && searchText.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = tr("مسح", "Effacer", "Clear", "Sfeḍ"),
                                    tint = preset.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { searchText = "" }
                                )
                            } else if (!isPremium) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFF59E0B).copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "PRO",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFF59E0B)
                                    )
                                }
                            }
                        }
                        if (!isPremium) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { onRequestPremiumUpgrade() }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GraphFilterPill(
                            label = tr("الكل (${graphData.nodes.size})", "Tout (${graphData.nodes.size})", "All (${graphData.nodes.size})", "Akk (${graphData.nodes.size})"),
                            selected = activeFilter == GraphFilterMode.ALL,
                            locked = false,
                            accent = preset.primary,
                            onClick = {
                                filterMode = GraphFilterMode.ALL
                                selectedNodeId = null
                            }
                        )
                        GraphFilterPill(
                            label = tr("المترابطة ($linkedCount)", "Connectés ($linkedCount)", "Linked ($linkedCount)", "Ycudden ($linkedCount)"),
                            selected = activeFilter == GraphFilterMode.LINKED,
                            locked = !isPremium,
                            accent = Color(0xFF38BDF8),
                            onClick = {
                                if (isPremium) {
                                    filterMode = if (filterMode == GraphFilterMode.LINKED) GraphFilterMode.ALL else GraphFilterMode.LINKED
                                    selectedNodeId = null
                                } else {
                                    onRequestPremiumUpgrade()
                                }
                            }
                        )
                        GraphFilterPill(
                            label = tr("الملاحظات ($notesCount)", "Notes ($notesCount)", "Notes ($notesCount)", "Tizmimin ($notesCount)"),
                            selected = activeFilter == GraphFilterMode.NOTES,
                            locked = !isPremium,
                            accent = preset.secondary,
                            onClick = {
                                if (isPremium) {
                                    filterMode = if (filterMode == GraphFilterMode.NOTES) GraphFilterMode.ALL else GraphFilterMode.NOTES
                                    selectedNodeId = null
                                } else {
                                    onRequestPremiumUpgrade()
                                }
                            }
                        )
                        GraphFilterPill(
                            label = tr("الوسوم ($tagsCount)", "Tags ($tagsCount)", "Tags ($tagsCount)", "Tags ($tagsCount)"),
                            selected = activeFilter == GraphFilterMode.TAGS,
                            locked = !isPremium,
                            accent = Color(0xFF10B981),
                            onClick = {
                                if (isPremium) {
                                    filterMode = if (filterMode == GraphFilterMode.TAGS) GraphFilterMode.ALL else GraphFilterMode.TAGS
                                    selectedNodeId = null
                                } else {
                                    onRequestPremiumUpgrade()
                                }
                            }
                        )
                    }
                }

                // 3. Main Content: Phone Stacked vs Tablet/Wide Supporting Pane
                if (isWidePane) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GraphConstellationCanvasCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            filteredNodes = filteredNodes,
                            filteredEdges = filteredEdges,
                            selectedNodeId = selectedNodeId,
                            neighborIds = neighborIds,
                            hasLockedNotes = hasLockedNotes,
                            zoomScale = zoomScale,
                            panOffset = panOffset,
                            canvasSize = canvasSize,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            isPremium = isPremium,
                            canvasSurfaceBg = canvasSurfaceBg,
                            textMeasurer = textMeasurer,
                            onCanvasSizeChange = { canvasSize = it },
                            onTransform = { pan, zoom ->
                                zoomScale = (zoomScale * zoom).coerceIn(0.6f, 3.2f)
                                panOffset += pan
                            },
                            onZoomStep = { delta ->
                                zoomScale = (zoomScale + delta).coerceIn(0.6f, 3.2f)
                            },
                            onResetView = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            onNodeTap = { id ->
                                selectedNodeId = if (id == selectedNodeId) null else id
                            },
                            onResetFilters = {
                                searchText = ""
                                filterMode = GraphFilterMode.ALL
                            },
                            onRequestPremiumUpgrade = onRequestPremiumUpgrade
                        )

                        Column(
                            modifier = Modifier
                                .width(320.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GraphInspectorPanel(
                                isPremium = isPremium,
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                isCompactPhone = false,
                                selectedNode = selectedNode,
                                neighborNodes = neighborNodes,
                                topHubNodes = topHubNodes,
                                notesCount = notesCount,
                                tagsCount = tagsCount,
                                edgesCount = filteredEdges.size,
                                onSelectNode = { selectedNodeId = it },
                                onClearSelection = { selectedNodeId = null },
                                onResetView = {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                },
                                onOpenNote = { n ->
                                    onDismiss()
                                    onOpenNote(n)
                                },
                                onFilterByTag = { t ->
                                    onDismiss()
                                    onFilterByTag(t)
                                },
                                onRequestPremiumUpgrade = onRequestPremiumUpgrade
                            )
                        }
                    }
                } else {
                    val portraitContainerModifier = if (isUltraShortViewport) {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    }
                    val canvasModifier = if (isUltraShortViewport) {
                        Modifier
                            .fillMaxWidth()
                            .height((availableHeight * 0.56f).coerceAtLeast(210.dp))
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 220.dp)
                    }

                    Column(
                        modifier = portraitContainerModifier,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GraphConstellationCanvasCard(
                            modifier = canvasModifier,
                            filteredNodes = filteredNodes,
                            filteredEdges = filteredEdges,
                            selectedNodeId = selectedNodeId,
                            neighborIds = neighborIds,
                            hasLockedNotes = hasLockedNotes,
                            zoomScale = zoomScale,
                            panOffset = panOffset,
                            canvasSize = canvasSize,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            isPremium = isPremium,
                            canvasSurfaceBg = canvasSurfaceBg,
                            textMeasurer = textMeasurer,
                            onCanvasSizeChange = { canvasSize = it },
                            onTransform = { pan, zoom ->
                                zoomScale = (zoomScale * zoom).coerceIn(0.6f, 3.2f)
                                panOffset += pan
                            },
                            onZoomStep = { delta ->
                                zoomScale = (zoomScale + delta).coerceIn(0.6f, 3.2f)
                            },
                            onResetView = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            onNodeTap = { id ->
                                selectedNodeId = if (id == selectedNodeId) null else id
                            },
                            onResetFilters = {
                                searchText = ""
                                filterMode = GraphFilterMode.ALL
                            },
                            onRequestPremiumUpgrade = onRequestPremiumUpgrade
                        )

                        GraphInspectorPanel(
                            isPremium = isPremium,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            isCompactPhone = isCompactPhone,
                            selectedNode = selectedNode,
                            neighborNodes = neighborNodes,
                            topHubNodes = topHubNodes,
                            notesCount = notesCount,
                            tagsCount = tagsCount,
                            edgesCount = filteredEdges.size,
                            onSelectNode = { selectedNodeId = it },
                            onClearSelection = { selectedNodeId = null },
                            onResetView = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            onOpenNote = { n ->
                                onDismiss()
                                onOpenNote(n)
                            },
                            onFilterByTag = { t ->
                                onDismiss()
                                onFilterByTag(t)
                            },
                            onRequestPremiumUpgrade = onRequestPremiumUpgrade
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun GraphConstellationCanvasCard(
    modifier: Modifier,
    filteredNodes: List<GraphNode>,
    filteredEdges: List<GraphEdge>,
    selectedNodeId: String?,
    neighborIds: Set<String>,
    hasLockedNotes: Boolean,
    zoomScale: Float,
    panOffset: Offset,
    canvasSize: IntSize,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean,
    canvasSurfaceBg: Color,
    textMeasurer: TextMeasurer,
    onCanvasSizeChange: (IntSize) -> Unit,
    onTransform: (pan: Offset, zoom: Float) -> Unit,
    onZoomStep: (Float) -> Unit,
    onResetView: () -> Unit,
    onNodeTap: (String?) -> Unit,
    onResetFilters: () -> Unit,
    onRequestPremiumUpgrade: () -> Unit
) {
    val preset = LocalAppThemePreset.current

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clipToBounds()
            .background(canvasSurfaceBg)
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        preset.primary.copy(alpha = 0.42f),
                        preset.onSurfaceVariant.copy(alpha = 0.22f),
                        preset.secondary.copy(alpha = 0.34f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        if (filteredNodes.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(preset.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        tint = preset.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = tr(
                        "لا توجد عقد مطابقة حالياً",
                        "Aucun nœud correspondant",
                        "No matching graph nodes",
                        "Ulac tikerrasin imṣadan"
                    ),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = preset.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = tr(
                        "أضف وسوماً مثل #دراسة أو روابط [[عنوان الملاحظة]] داخل ملاحظاتك لبناء شبكتك.",
                        "Ajoutez des #tags ou [[liens]] pour construire votre graphe.",
                        "Add #tags or [[Note Links]] inside your notes to visualize connections.",
                        "Rnu #tags neɣ [[iseɣwan]] deg tezmimin-ik."
                    ),
                    fontSize = 12.sp,
                    color = preset.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onResetFilters,
                    colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text(tr("عرض كل العقد", "Tout afficher", "Show All Nodes", "Sken akk"))
                }
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged(onCanvasSizeChange)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            onTransform(pan, zoom)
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
                            var minDistance = 46f * zoomScale.coerceAtLeast(1f)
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
                            onNodeTap(closestId)
                        }
                    }
                    .testTag("knowledge_graph_canvas")
            ) {
                val w = size.width
                val h = size.height
                val center = Offset(w / 2f, h / 2f)

                // Soft central nebula glow + dot-matrix constellation grid
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            preset.primary.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxOf(w, h) * 0.55f
                    ),
                    center = center,
                    radius = maxOf(w, h) * 0.55f
                )

                val stepPx = 28.dp.toPx()
                val dotColor = preset.onSurfaceVariant.copy(alpha = if (isDark) 0.16f else 0.14f)
                var gx = stepPx * 0.6f
                while (gx < w) {
                    var gy = stepPx * 0.6f
                    while (gy < h) {
                        drawCircle(color = dotColor, radius = 1.25.dp.toPx(), center = Offset(gx, gy))
                        gy += stepPx
                    }
                    gx += stepPx
                }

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

                // Curved constellation links
                val backlinkColor = Color(0xFF38BDF8)
                val tagEdgeColor = Color(0xFFA78BFA)
                filteredEdges.forEach { edge ->
                    val p1 = posById[edge.fromId] ?: return@forEach
                    val p2 = posById[edge.toId] ?: return@forEach
                    val highlighted = selectedNodeId == null ||
                        edge.fromId == selectedNodeId ||
                        edge.toId == selectedNodeId
                    val baseColor = if (edge.isBacklink) backlinkColor else tagEdgeColor
                    val alpha = if (highlighted) {
                        if (selectedNodeId != null) 0.90f else 0.62f
                    } else {
                        0.12f
                    }

                    val dx = p2.x - p1.x
                    val dy = p2.y - p1.y
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val curveBend = (len * 0.10f).coerceAtMost(28.dp.toPx())
                    val nx = -dy / len
                    val ny = dx / len
                    val ctrl = Offset(
                        x = (p1.x + p2.x) * 0.5f + nx * curveBend,
                        y = (p1.y + p2.y) * 0.5f + ny * curveBend
                    )
                    val path = Path().apply {
                        moveTo(p1.x, p1.y)
                        quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
                    }

                    if (highlighted && selectedNodeId != null) {
                        drawPath(
                            path = path,
                            color = baseColor.copy(alpha = 0.24f),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    drawPath(
                        path = path,
                        color = baseColor.copy(alpha = alpha),
                        style = Stroke(
                            width = if (highlighted && selectedNodeId != null) 2.4.dp.toPx() else 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                }

                // Multi-layered glass nodes + clamped frosted label pills
                val noteColor = preset.primary
                val tagColor = Color(0xFF10B981)
                val lockedColor = Color(0xFFF59E0B)
                val pillFill = (if (isDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)).copy(alpha = 0.84f)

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
                    val radius = (7.5.dp.toPx() + (node.degree.coerceAtMost(6) * 1.4.dp.toPx())) *
                        zoomScale.coerceIn(0.85f, 1.4f)
                    val alpha = if (isNeighbor) 1f else 0.24f

                    // Outer ambient glow halo for hubs / selected nodes
                    if (isSelected || node.degree > 0) {
                        drawCircle(
                            color = fillColor.copy(alpha = alpha * if (isSelected) 0.30f else 0.16f),
                            radius = radius * if (isSelected) 1.85f else 1.55f,
                            center = pos
                        )
                    }
                    drawCircle(
                        color = fillColor.copy(alpha = alpha),
                        radius = radius,
                        center = pos
                    )
                    // Specular inner rim highlight
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.45f),
                        radius = radius,
                        center = pos,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    if (isSelected) {
                        drawCircle(
                            color = preset.onSurface,
                            radius = radius + 4.dp.toPx(),
                            center = pos,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    val shortLabel = if (node.label.length > 18) "${node.label.take(17)}…" else node.label
                    val measured = textMeasurer.measure(
                        text = shortLabel,
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            fontWeight = if (isSelected || node.degree > 0) FontWeight.Bold else FontWeight.Medium,
                            color = preset.onSurface.copy(alpha = alpha)
                        )
                    )
                    val hPad = 6.dp.toPx()
                    val vPad = 2.5.dp.toPx()
                    val pillW = measured.size.width + hPad * 2f
                    val pillH = measured.size.height + vPad * 2f
                    val rawPillLeft = pos.x - pillW / 2f
                    val clampedPillLeft = rawPillLeft.coerceIn(
                        minimumValue = 6.dp.toPx(),
                        maximumValue = (w - pillW - 6.dp.toPx()).coerceAtLeast(6.dp.toPx())
                    )
                    val pillTop = (pos.y + radius + 4.dp.toPx()).coerceIn(
                        minimumValue = 6.dp.toPx(),
                        maximumValue = (h - pillH - 6.dp.toPx()).coerceAtLeast(6.dp.toPx())
                    )

                    drawRoundRect(
                        color = pillFill.copy(alpha = pillFill.alpha * alpha),
                        topLeft = Offset(clampedPillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(clampedPillLeft + hPad, pillTop + vPad)
                    )
                }
            }
        }

        // Top-Start Frosted Legend HUD Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(CircleShape)
                .background((if (isDark) Color(0xFF0F172A) else preset.background).copy(alpha = 0.82f))
                .border(0.8.dp, preset.onSurfaceVariant.copy(alpha = 0.25f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = preset.primary, label = tr("ملاحظة", "Note", "Note", "Tazmilt"))
            LegendDot(color = Color(0xFF10B981), label = tr("#وسم", "#Tag", "#Tag", "#Tag"))
            if (hasLockedNotes) {
                LegendDot(color = Color(0xFFF59E0B), label = tr("مقفلة", "Verrou", "Locked", "Isekker"))
            }
        }

        // Top-End Compact Zoom Controls HUD Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(CircleShape)
                .background((if (isDark) Color(0xFF0F172A) else preset.background).copy(alpha = 0.82f))
                .border(0.8.dp, preset.onSurfaceVariant.copy(alpha = 0.25f), CircleShape)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { onZoomStep(-0.25f) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = tr("تصغير", "Dézoomer", "Zoom out", "Semẓi"),
                    tint = preset.onSurface,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = "${(zoomScale * 100).toInt()}%",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = preset.primary,
                modifier = Modifier
                    .clickable { onResetView() }
                    .padding(horizontal = 5.dp)
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { onZoomStep(+0.25f) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = tr("تكبير", "Zoomer", "Zoom in", "Semɣer"),
                    tint = preset.onSurface,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun GraphInspectorPanel(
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
private fun NeighborChipsStrip(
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
private fun GraphFilterPill(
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
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = preset.onBackground,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
