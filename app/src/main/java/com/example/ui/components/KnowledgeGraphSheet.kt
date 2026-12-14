package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NoteEntity
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr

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

    val backdropTop = preset.background
    val canvasSurfaceBg = if (effectiveDark) {
        Color(0xFF0A101D).copy(alpha = 0.94f)
    } else {
        preset.surface.copy(alpha = 0.96f)
    }

    BackHandler(onBack = onDismiss)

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
            .pointerInput(Unit) { }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
        ) {
            val availableHeight = maxHeight
            val isCompactPhone = maxWidth < 380.dp
            val isWidePane = maxWidth >= 600.dp
            val isUltraShortViewport = availableHeight < 500.dp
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
