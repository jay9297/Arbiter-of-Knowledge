package io.github.jay9297.arbiter.pipeline.ingest

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * GGG passive tree JSON input format for PoE2.
 *
 * Decoded leniently (ignoreUnknownKeys = true on the [TreeIngestor] parser) so
 * that new fields added in patch updates don't break ingestion — unknown fields
 * are detected separately and surfaced as structured warnings.
 */
@Serializable
data class GggTreeInput(
    /** All nodes, keyed by node id string. Includes the virtual "root" entry. */
    val nodes: Map<String, GggNode>,
    /** Layout groups, keyed by group id string. */
    val groups: Map<String, GggGroup> = emptyMap(),
    /** Orbit geometry constants. */
    val constants: GggConstants = GggConstants(),
    @SerialName("min_x") val minX: Double = 0.0,
    @SerialName("max_x") val maxX: Double = 0.0,
    @SerialName("min_y") val minY: Double = 0.0,
    @SerialName("max_y") val maxY: Double = 0.0,
)

/**
 * One passive tree node from GGG's tree JSON.
 *
 * `stats` contains GGG display strings (informational only, never parsed for
 * keys — DR-1). Structured stat data comes from [nodeStats] which carries GGG
 * internal stat IDs and numeric values as extracted by the data-mining pipeline.
 */
@Serializable
data class GggNode(
    /** GGG numeric node id; -1 for virtual entries (e.g. "root"). */
    val skill: Long = -1L,
    /** Display name — informational, never a key (DR-1). */
    val name: String = "",
    /** Asset icon path — kept for the future renderer. */
    val icon: String = "",
    /** GGG stat display strings — human-readable, not used as keys or parsed. */
    val stats: List<String> = emptyList(),
    /** Structured stat data: GGG internal stat ids + numeric values. */
    val nodeStats: List<GggNodeStat> = emptyList(),
    val isKeystone: Boolean = false,
    val isNotable: Boolean = false,
    val isJewelSocket: Boolean = false,
    /** Non-empty string for ascendancy nodes; names the ascendancy class. */
    val ascendancyName: String = "",
    val isAscendancyStart: Boolean = false,
    /** ≥ 0 for character class-start nodes; -1 otherwise. */
    val classStartIndex: Int = -1,
    /** Id of the layout group this node belongs to; -1 for groupless nodes. */
    val group: Long = -1L,
    val orbit: Int = 0,
    val orbitIndex: Int = 0,
    /** Outgoing connections to neighboring node ids. */
    val out: List<String> = emptyList(),
    /** Incoming connections, symmetric to [out]. Present in the source format; edges are built from [out] alone. */
    @SerialName("in") val incoming: List<String> = emptyList(),
)

/** One stat entry on a [GggNode], with a GGG internal stat id and numeric values. */
@Serializable
data class GggNodeStat(
    /** GGG internal stat id (e.g. "base_maximum_life"). */
    val id: String,
    /** Numeric magnitudes in GGG's order; empty for flag stats (keystones). */
    val values: List<Double> = emptyList(),
)

/** One layout group that positions a cluster of nodes on the tree canvas. */
@Serializable
data class GggGroup(
    val x: Double,
    val y: Double,
    val orbits: List<Int> = emptyList(),
    val nodes: List<String> = emptyList(),
)

/**
 * Orbit geometry constants used to compute node canvas positions.
 *
 * [skillsPerOrbit] and [orbitRadii] are parallel lists indexed by orbit number.
 */
@Serializable
data class GggConstants(
    @SerialName("skills_per_orbit")
    val skillsPerOrbit: List<Int> = listOf(1, 6, 12, 12, 40),
    @SerialName("orbit_radii")
    val orbitRadii: List<Int> = listOf(0, 82, 162, 335, 493),
)
