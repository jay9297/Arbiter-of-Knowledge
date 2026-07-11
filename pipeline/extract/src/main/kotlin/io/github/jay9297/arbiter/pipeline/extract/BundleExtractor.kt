package io.github.jay9297.arbiter.pipeline.extract

/**
 * Extracts named files (e.g. `data/stats.datc64`) from a local PoE2 install.
 *
 * This interface is the isolation boundary required by the P0-4 spike: the
 * rest of the pipeline depends only on this, so swapping the stopgap external
 * tool ([BunExtractFileTool]) for the in-process implementation
 * ([IndexBundleExtractor]) — or anything else — touches only this module.
 */
interface BundleExtractor : AutoCloseable {

    /** All virtual paths in the install, lowercased, `/`-separated. */
    fun listPaths(): List<String>

    /**
     * Returns the raw bytes of [gamePath] (case-insensitive virtual path,
     * e.g. `"data/stats.datc64"`).
     *
     * @throws ExtractionException if the path is unknown or extraction fails.
     */
    fun extract(gamePath: String): ByteArray

    override fun close() {}
}

class ExtractionException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
