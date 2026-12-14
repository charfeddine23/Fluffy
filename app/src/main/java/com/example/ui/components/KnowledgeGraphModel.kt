package com.example.ui.components

import com.example.data.model.NoteBacklinkCodec
import com.example.data.model.NoteEntity
import com.example.data.model.NoteTagExtractor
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

internal enum class GraphFilterMode {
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
