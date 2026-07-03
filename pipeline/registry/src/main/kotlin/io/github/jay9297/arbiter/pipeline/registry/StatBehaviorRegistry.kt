package io.github.jay9297.arbiter.pipeline.registry

/**
 * Stub for the stat-behavior registry: the one hand-curated layer mapping GGG
 * stat IDs to declarative calc-behavior descriptors.
 *
 * Registry format, loading, and validation land in P0-6
 * (https://github.com/jay9297/Arbiter-of-Knowledge/issues/7); the
 * unmapped-stats report and CI gate in P0-7
 * (https://github.com/jay9297/Arbiter-of-Knowledge/issues/8).
 */
object StatBehaviorRegistry {

    /** Number of loaded registry entries. Always zero until P0-6 defines the format. */
    fun entryCount(): Int = 0
}
