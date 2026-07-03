package io.github.jay9297.arbiter.core.dataset

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * A GGG internal stat identifier (e.g. `base_maximum_life`, `physical_damage_+%`).
 *
 * The single key type for everything stat-shaped in the dataset and, later, the
 * calc engine: tree nodes, mods, gems, and the stat-behavior registry all refer
 * to stats through this id. Display text is never a key and never parsed (DR-1).
 *
 * Per DR-5 this is a value class over a string rather than a generated enum:
 * closed enums explode per patch and break on dynamically-composed ids.
 * Serializes inline as a plain JSON string.
 */
@Serializable
@JvmInline
value class StatId(val value: String) {
    init {
        require(value.isNotBlank()) { "StatId must not be blank" }
    }

    override fun toString(): String = value
}
