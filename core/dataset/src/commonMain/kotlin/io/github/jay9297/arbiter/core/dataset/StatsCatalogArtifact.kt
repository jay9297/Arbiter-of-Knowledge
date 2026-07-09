package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.Serializable

/**
 * Catalog of every stat id known to the dataset. The reference the
 * stat-behavior registry (P0-6) validates against, and the source of
 * informational display text for the UI.
 */
@Serializable
data class StatsCatalogArtifact(
    /** Schema version the file was written with. See [DatasetSchema.VERSION]. */
    override val schemaVersion: Int = DatasetSchema.VERSION,
    /** Every known stat definition, unique by [StatDefinition.id]. */
    val stats: List<StatDefinition>,
) : DatasetArtifact

/**
 * One stat definition.
 */
@Serializable
data class StatDefinition(
    /** GGG internal stat id — the key everything else references. */
    val id: StatId,
    /** English display template as GGG publishes it; informational only, never parsed (DR-1). Null when GGG publishes none (hidden/flag stats). */
    val displayText: String? = null,
    /** True when the stat applies locally to the object granting it (e.g. a weapon's own damage) rather than to the character. */
    val isLocal: Boolean = false,
)
