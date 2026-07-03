package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.Serializable

/**
 * Placeholder artifact model proving the serialization toolchain end to end
 * (KMP commonMain, kotlinx.serialization plugin, JVM + wasmJs compilation).
 *
 * Replaced by the real manifest/artifact schema in P0-2
 * (https://github.com/jay9297/Arbiter-of-Knowledge/issues/3).
 */
@Serializable
data class DatasetStub(
    /** Explicit schema version so consumers can refuse mismatched datasets. */
    val schemaVersion: Int = SCHEMA_VERSION,
    /** Free-form note; exists only to give the stub a second field to round-trip. */
    val note: String,
) {
    companion object {
        /** Version 0: pre-schema scaffold. P0-2 bumps this to 1 with the real contract. */
        const val SCHEMA_VERSION: Int = 0
    }
}
