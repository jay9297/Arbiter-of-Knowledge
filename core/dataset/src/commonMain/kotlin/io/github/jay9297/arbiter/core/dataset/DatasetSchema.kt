package io.github.jay9297.arbiter.core.dataset

/**
 * Version constant for the dataset artifact schema.
 *
 * Every artifact file carries an explicit `schemaVersion` field so consumers can
 * refuse mismatched datasets instead of misreading them (P0-2 hard rule). Bump
 * [VERSION] on **any** breaking change to **any** artifact model; additive,
 * backwards-compatible fields do not require a bump (decoding is strict, so new
 * fields must ship with a default value to stay compatible).
 */
object DatasetSchema {
    /** The schema version this code reads and writes. */
    const val VERSION: Int = 1
}

/**
 * Common surface of every top-level dataset artifact file.
 *
 * All game data inside artifacts is keyed by GGG internal stat/object IDs —
 * display text is never parsed and never used as a key (DR-1).
 */
interface DatasetArtifact {
    /** Schema version the file was written with; must equal [DatasetSchema.VERSION] to be readable. */
    val schemaVersion: Int
}
