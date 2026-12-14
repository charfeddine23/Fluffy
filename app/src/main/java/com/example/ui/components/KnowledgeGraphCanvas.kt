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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import kotlin.math.hypot

@Composable
internal fun GraphConstellationCanvasCard(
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
internal fun LegendDot(color: Color, label: String) {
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
