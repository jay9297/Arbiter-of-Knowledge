package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.Serializable

/**
 * Base item types (the craftable/droppable bases mods roll on), keyed by GGG
 * internal object id. Consumed by the loot-filter editor (Phase 1) and item
 * import (Phase 2).
 */
@Serializable
data class ItemBasesArtifact(
    /** Schema version the file was written with. See [DatasetSchema.VERSION]. */
    override val schemaVersion: Int = DatasetSchema.VERSION,
    /** Every base item definition, unique by [ItemBaseDefinition.id]. */
    val itemBases: List<ItemBaseDefinition>,
) : DatasetArtifact

/**
 * One base item definition.
 */
@Serializable
data class ItemBaseDefinition(
    /** GGG internal object id (e.g. "Metadata/Items/Armours/BodyArmours/BodyStrInt1") — the only key for base references. */
    val id: String,
    /** Display name; informational only, never a key, never parsed (DR-1). */
    val name: String,
    /** GGG item class exactly as the game data names it (e.g. "Body Armour", "One Hand Mace"). String: the class set changes across patches. */
    val itemClass: String,
    /** Lowest area/monster level the base can drop at. */
    val dropLevel: Int,
    /** GGG item tags (e.g. "armour", "body_armour"); mods' [SpawnWeight.tag] entries resolve against these. */
    val tags: List<String> = emptyList(),
    /** Implicit mods by GGG mod id, resolved against the mods artifact. */
    val implicitModIds: List<String> = emptyList(),
    /** Numeric base properties keyed by GGG property id (e.g. "armour", "physical_damage_min"). A map because the property set varies by item class. */
    val properties: Map<String, Double> = emptyMap(),
)
