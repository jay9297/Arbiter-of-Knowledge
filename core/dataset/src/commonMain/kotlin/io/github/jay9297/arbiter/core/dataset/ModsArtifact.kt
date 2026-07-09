package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.Serializable

/**
 * Item/flask/etc. modifiers: everything that can roll on gear, keyed by GGG
 * internal mod id. Consumed by item import (P2-5), crafting UI, and the
 * referential-integrity suite (P0-10).
 */
@Serializable
data class ModsArtifact(
    /** Schema version the file was written with. See [DatasetSchema.VERSION]. */
    override val schemaVersion: Int = DatasetSchema.VERSION,
    /** Every mod definition, unique by [ModDefinition.id]. */
    val mods: List<ModDefinition>,
) : DatasetArtifact

/**
 * One modifier definition.
 */
@Serializable
data class ModDefinition(
    /** GGG internal mod id (e.g. "IncreasedLife1") — the only key for mod references. */
    val id: String,
    /** Mod domain exactly as GGG names it (e.g. "item", "flask"). Kept as a string: the domain set changes across patches and must not break decoding. */
    val domain: String,
    /** Generation type exactly as GGG names it (e.g. "prefix", "suffix", "implicit", "corrupted"). String for the same reason as [domain]. */
    val generationType: String,
    /** Minimum item level required for the mod to roll. */
    val requiredLevel: Int,
    /** Stat roll ranges the mod grants. */
    val stats: List<StatRange>,
    /** Tag-weighted spawn table; a weight of 0 explicitly disables the mod for that tag. Empty for mods that never spawn naturally (e.g. implicits). */
    val spawnWeights: List<SpawnWeight> = emptyList(),
)

/**
 * One entry of a mod's spawn-weight table.
 */
@Serializable
data class SpawnWeight(
    /** GGG item tag the weight applies to (e.g. "body_armour", "ring"). */
    val tag: String,
    /** Relative spawn weight for that tag; 0 disables. */
    val weight: Int,
)
