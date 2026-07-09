package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.Serializable

/**
 * A stat with its fixed value(s), as granted by a tree node or a gem level.
 *
 * Most stats carry a single value; stats with multiple magnitudes (e.g. an
 * "adds X to Y damage" pair modelled as one stat) carry them in order. Stats
 * that are pure flags (keystones, boolean behaviors) carry an empty list.
 */
@Serializable
data class StatValue(
    /** The stat being granted. */
    val statId: StatId,
    /** Magnitudes in GGG's declared order; empty for flag-only stats. */
    val values: List<Double> = emptyList(),
)

/**
 * A stat with a roll range, as granted by an item mod.
 *
 * [min] == [max] represents a fixed (non-rolling) magnitude.
 */
@Serializable
data class StatRange(
    /** The stat being granted. */
    val statId: StatId,
    /** Lowest possible roll, inclusive. */
    val min: Double,
    /** Highest possible roll, inclusive. */
    val max: Double,
)
