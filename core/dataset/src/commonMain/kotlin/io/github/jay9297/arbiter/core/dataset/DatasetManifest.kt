package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The manifest is the entry point of a versioned dataset: it names the game
 * patch the data was generated from and lists every artifact file with a
 * content hash, so consumers can verify integrity before loading anything.
 */
@Serializable
data class DatasetManifest(
    /** Schema version the dataset was written with. See [DatasetSchema.VERSION]. */
    override val schemaVersion: Int = DatasetSchema.VERSION,
    /** Game patch the dataset was generated from, exactly as GGG publishes it (e.g. "0.3.0b"). */
    val gamePatch: String,
    /** Generation timestamp, ISO-8601 UTC (e.g. "2026-07-03T12:00:00Z"). Kept as a string to keep the schema dependency-free. */
    val generatedAt: String,
    /** Every artifact file in the dataset. Exactly one entry per [ArtifactKind]. */
    val artifacts: List<ArtifactRef>,
) : DatasetArtifact

/**
 * A reference from the manifest to one artifact file in the same dataset.
 */
@Serializable
data class ArtifactRef(
    /** Which artifact this entry describes. */
    val kind: ArtifactKind,
    /** File name relative to the manifest (no directories). */
    val fileName: String,
    /** SHA-256 of the file bytes, lowercase hex — consumers must verify before loading. */
    val sha256: String,
    /** Exact file size in bytes. */
    val sizeBytes: Long,
)

/**
 * The closed set of artifact files a dataset contains, besides the manifest
 * itself. Serial names are the canonical artifact/file identifiers.
 */
@Serializable
enum class ArtifactKind {
    /** Passive tree graph: nodes, stats per node, connectivity. */
    @SerialName("tree")
    TREE,

    /** Catalog of every known stat id with informational display text. */
    @SerialName("stats-catalog")
    STATS_CATALOG,

    /** Item/flask/etc. modifiers with stat roll ranges and spawn weights. */
    @SerialName("mods")
    MODS,

    /** Skill and support gems with per-level stat values. */
    @SerialName("gems")
    GEMS,

    /** Base item types with implicits and base properties. */
    @SerialName("item-bases")
    ITEM_BASES,
}
