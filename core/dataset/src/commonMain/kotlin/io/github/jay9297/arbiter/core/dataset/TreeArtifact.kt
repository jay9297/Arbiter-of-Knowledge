package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The passive tree as a flat graph. Produced from GGG's published tree JSON
 * (P0-3); the app's tree model (`:core:tree`, Phase 1) builds its indices from
 * this artifact.
 */
@Serializable
data class TreeArtifact(
    /** Schema version the file was written with. See [DatasetSchema.VERSION]. */
    override val schemaVersion: Int = DatasetSchema.VERSION,
    /** Every node on the main tree and all ascendancy sub-trees. */
    val nodes: List<TreeNode>,
    /** Undirected connections between nodes; each pair appears once. */
    val edges: List<TreeEdge>,
) : DatasetArtifact

/**
 * One passive tree node.
 */
@Serializable
data class TreeNode(
    /** GGG numeric node id from the published tree JSON — the only key for node references. */
    val id: Long,
    /** Node kind, which drives rendering and allocation rules. */
    val kind: TreeNodeKind,
    /** Display name; informational only, never a key, never parsed (DR-1). */
    val name: String,
    /** Stats granted when the node is allocated; empty for sockets and class starts. */
    val stats: List<StatValue> = emptyList(),
    /** Layout x coordinate in tree-space units (pipeline flattens GGG's group/orbit layout). */
    val x: Double,
    /** Layout y coordinate in tree-space units. */
    val y: Double,
    /** GGG internal id of the ascendancy this node belongs to; null for main-tree nodes. */
    val ascendancyId: String? = null,
)

/**
 * The closed set of node kinds the schema distinguishes.
 */
@Serializable
enum class TreeNodeKind {
    /** Small passive. */
    @SerialName("normal")
    NORMAL,

    /** Notable passive. */
    @SerialName("notable")
    NOTABLE,

    /** Keystone passive. */
    @SerialName("keystone")
    KEYSTONE,

    /** Jewel socket; grants no stats itself. */
    @SerialName("jewel-socket")
    JEWEL_SOCKET,

    /** A character class's starting node; grants no stats itself. */
    @SerialName("class-start")
    CLASS_START,
}

/**
 * An undirected connection between two nodes, by GGG node id.
 */
@Serializable
data class TreeEdge(
    /** One endpoint's node id. */
    val from: Long,
    /** The other endpoint's node id. */
    val to: Long,
)
