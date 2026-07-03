package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.Serializable

/**
 * Skill and support gems with their per-level stat progression, keyed by GGG
 * internal gem id.
 */
@Serializable
data class GemsArtifact(
    /** Schema version the file was written with. See [DatasetSchema.VERSION]. */
    override val schemaVersion: Int = DatasetSchema.VERSION,
    /** Every gem definition, unique by [GemDefinition.id]. */
    val gems: List<GemDefinition>,
) : DatasetArtifact

/**
 * One gem definition.
 */
@Serializable
data class GemDefinition(
    /** GGG internal gem id (e.g. "Metadata/Items/Gems/SkillGemFireball") — the only key for gem references. */
    val id: String,
    /** Display name; informational only, never a key, never parsed (DR-1). */
    val name: String,
    /** GGG gem tags (e.g. "spell", "projectile", "fire"), used for support-gem applicability and filtering. */
    val tags: List<String> = emptyList(),
    /** Per-gem-level stat values, ascending by [GemLevelStats.level]; at least one entry. */
    val levels: List<GemLevelStats>,
)

/**
 * The stats a gem grants at one gem level.
 */
@Serializable
data class GemLevelStats(
    /** Gem level this entry describes (1-based). */
    val level: Int,
    /** Character level required to use the gem at this level. */
    val requiredCharacterLevel: Int,
    /** Stat values granted at this level. */
    val stats: List<StatValue>,
)
