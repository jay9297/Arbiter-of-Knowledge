package io.github.jay9297.arbiter.pipeline.ingest

import io.github.jay9297.arbiter.core.dataset.StatId
import io.github.jay9297.arbiter.core.dataset.StatValue
import io.github.jay9297.arbiter.core.dataset.TreeArtifact
import io.github.jay9297.arbiter.core.dataset.TreeEdge
import io.github.jay9297.arbiter.core.dataset.TreeNode
import io.github.jay9297.arbiter.core.dataset.TreeNodeKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Converts GGG's published passive tree JSON into a [TreeArtifact].
 *
 * Decoding is lenient — unknown JSON keys are never fatal. Instead they are
 * collected and returned as structured [IngestResult.warnings] so callers can
 * surface them to the operator without halting the pipeline. This makes the
 * ingester forward-compatible with patch-churn additions to the tree format.
 */
object TreeIngestor {

    /**
     * JSON fields we explicitly handle on each [GggNode].
     * Keys present on a node but absent from this set trigger a warning.
     */
    private val KNOWN_NODE_FIELDS = setOf(
        "skill", "name", "icon", "stats", "nodeStats",
        "isKeystone", "isNotable", "isJewelSocket",
        "ascendancyName", "isAscendancyStart", "classStartIndex",
        "group", "orbit", "orbitIndex",
        "out", "in",
        "reminderText", "flavourText",
        "isProxy", "isMultipleChoice", "isMultipleChoiceOption",
        "expansionJewel", "isMastery",
    )

    private val lenientJson = Json { ignoreUnknownKeys = true }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Parses [sourceJson] (GGG PoE2 tree JSON) and produces a [IngestResult]
     * containing the [TreeArtifact] and any collected warnings.
     *
     * This function never throws for well-formed JSON — malformed or unexpected
     * data is surfaced as warnings and/or skipped nodes with a warning.
     *
     * @throws kotlinx.serialization.SerializationException if [sourceJson] is
     *   not valid JSON at all (not a structural tree object).
     */
    fun ingest(sourceJson: String): IngestResult {
        val warnings = mutableListOf<String>()

        val input = lenientJson.decodeFromString(GggTreeInput.serializer(), sourceJson)
        val rawNodes = Json.parseToJsonElement(sourceJson).jsonObject["nodes"]
            ?.let { it as? JsonObject } ?: JsonObject(emptyMap())

        collectUnknownFieldWarnings(rawNodes, warnings)

        val nodes = mutableListOf<TreeNode>()
        val seenEdges = mutableSetOf<Pair<Long, Long>>()
        val edges = mutableListOf<TreeEdge>()
        var ascendancyNodeCount = 0
        var inputNodeCount = 0

        for ((nodeKey, gggNode) in input.nodes) {
            if (nodeKey == "root") continue
            inputNodeCount++

            val treeNode = convertNode(nodeKey, gggNode, input, warnings) ?: continue

            nodes.add(treeNode)
            if (treeNode.ascendancyId != null) ascendancyNodeCount++

            for (outKey in gggNode.out) {
                val outNode = input.nodes[outKey]
                if (outNode == null) {
                    warnings.add("Node $nodeKey connects to unknown node $outKey — edge skipped")
                    continue
                }
                if (outNode.skill < 0) continue // virtual entries (root) carry no real edges
                addEdgeIfNew(gggNode.skill, outNode.skill, seenEdges, edges)
            }
        }

        val stats = IngestStats(
            inputNodeCount = inputNodeCount,
            outputNodeCount = nodes.size,
            ascendancyNodeCount = ascendancyNodeCount,
            edgeCount = edges.size,
            warningCount = warnings.size,
        )

        return IngestResult(
            artifact = TreeArtifact(nodes = nodes, edges = edges),
            warnings = warnings,
            stats = stats,
        )
    }

    // -------------------------------------------------------------------------
    // Result types
    // -------------------------------------------------------------------------

    data class IngestResult(
        val artifact: TreeArtifact,
        val warnings: List<String>,
        val stats: IngestStats,
    )

    data class IngestStats(
        /** Non-root nodes found in the source JSON. */
        val inputNodeCount: Int,
        /** Nodes successfully emitted in the artifact (should equal [inputNodeCount]). */
        val outputNodeCount: Int,
        /** Nodes with a non-null [TreeNode.ascendancyId]. */
        val ascendancyNodeCount: Int,
        /** Undirected edges in the artifact. */
        val edgeCount: Int,
        val warningCount: Int,
    )

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private fun convertNode(
        nodeKey: String,
        gggNode: GggNode,
        input: GggTreeInput,
        warnings: MutableList<String>,
    ): TreeNode? {
        if (gggNode.skill < 0) {
            warnings.add("Node $nodeKey has invalid skill id ${gggNode.skill} — skipped")
            return null
        }

        val (x, y) = computePosition(nodeKey, gggNode, input.groups, input.constants, warnings)
        val kind = mapKind(gggNode)
        val stats = buildStats(nodeKey, gggNode.nodeStats, warnings)
        val ascendancyId = gggNode.ascendancyName.takeIf { it.isNotBlank() }

        return TreeNode(
            id = gggNode.skill,
            kind = kind,
            name = gggNode.name,
            stats = stats,
            x = x,
            y = y,
            ascendancyId = ascendancyId,
        )
    }

    private fun mapKind(node: GggNode): TreeNodeKind = when {
        node.classStartIndex >= 0 -> TreeNodeKind.CLASS_START
        node.isJewelSocket -> TreeNodeKind.JEWEL_SOCKET
        node.isKeystone -> TreeNodeKind.KEYSTONE
        node.isNotable -> TreeNodeKind.NOTABLE
        else -> TreeNodeKind.NORMAL
    }

    private fun buildStats(
        nodeKey: String,
        nodeStats: List<GggNodeStat>,
        warnings: MutableList<String>,
    ): List<StatValue> = nodeStats.mapNotNull { s ->
        if (s.id.isBlank()) {
            warnings.add("Node $nodeKey has a stat entry with a blank id — skipped")
            return@mapNotNull null
        }
        StatValue(StatId(s.id), s.values)
    }

    private fun computePosition(
        nodeKey: String,
        node: GggNode,
        groups: Map<String, GggGroup>,
        constants: GggConstants,
        warnings: MutableList<String>,
    ): Pair<Double, Double> {
        val group = groups[node.group.toString()]
        if (group == null) {
            if (node.group >= 0) {
                warnings.add("Node $nodeKey references unknown group ${node.group} — position set to (0, 0)")
            }
            return 0.0 to 0.0
        }

        val orbit = node.orbit.coerceIn(0, (constants.orbitRadii.size - 1).coerceAtLeast(0))
        val radius = constants.orbitRadii.getOrElse(orbit) { 0 }.toDouble()
        val count = constants.skillsPerOrbit.getOrElse(orbit) { 1 }.coerceAtLeast(1)
        val angle = if (count == 1) 0.0 else (2.0 * PI * node.orbitIndex / count)

        return (group.x + radius * sin(angle)) to (group.y - radius * cos(angle))
    }

    private fun addEdgeIfNew(
        fromSkill: Long,
        toSkill: Long,
        seen: MutableSet<Pair<Long, Long>>,
        edges: MutableList<TreeEdge>,
    ) {
        val canonical = if (fromSkill < toSkill) fromSkill to toSkill else toSkill to fromSkill
        if (seen.add(canonical)) {
            edges.add(TreeEdge(fromSkill, toSkill))
        }
    }

    private fun collectUnknownFieldWarnings(
        rawNodes: JsonObject,
        warnings: MutableList<String>,
    ) {
        for ((nodeKey, nodeElement) in rawNodes) {
            if (nodeKey == "root") continue
            val nodeObj = nodeElement as? JsonObject ?: continue
            val unknown = nodeObj.keys - KNOWN_NODE_FIELDS
            if (unknown.isNotEmpty()) {
                warnings.add(
                    "Node $nodeKey has unknown field(s): ${unknown.sorted()} " +
                        "— ignored; may indicate a new game version",
                )
            }
        }
    }
}
