package io.github.jay9297.arbiter.pipeline.extract

import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes

/**
 * In-process [BundleExtractor]: parses `_.index.bin` with [BundleIndex] and
 * pulls file slices out of the referenced `*.bundle.bin` files, using the
 * supplied [Decompressor] for the Oodle blocks. This is the long-term path
 * chosen by the P0-4 decision doc.
 *
 * @param bundlesDir the `Bundles2` directory of a PoE2 install (see [locateBundlesDir]).
 */
class IndexBundleExtractor(
    private val bundlesDir: Path,
    private val decompressor: Decompressor,
) : BundleExtractor {

    private val index: BundleIndex by lazy {
        val indexFile = bundlesDir.resolve(INDEX_FILE_NAME)
        if (!indexFile.exists()) {
            throw ExtractionException("No $INDEX_FILE_NAME in $bundlesDir")
        }
        try {
            BundleIndex.parse(indexFile.readBytes(), decompressor)
        } catch (e: Exception) {
            throw ExtractionException("Failed to parse $indexFile", e)
        }
    }

    override fun listPaths(): List<String> = index.listPaths()

    override fun extract(gamePath: String): ByteArray {
        val record = index.findFile(gamePath)
            ?: throw ExtractionException("Path not found in index: $gamePath")
        val bundleRecord = index.bundles.getOrNull(record.bundleIndex)
            ?: throw ExtractionException("File record for $gamePath references unknown bundle #${record.bundleIndex}")

        val bundlePath = resolveBundlePath("${bundleRecord.name}$BUNDLE_EXTENSION")
            ?: throw ExtractionException("Bundle file not found on disk: ${bundleRecord.name}$BUNDLE_EXTENSION")

        try {
            return BundleFile.decompressSlice(bundlePath.readBytes(), record.offset, record.size, decompressor)
        } catch (e: Exception) {
            throw ExtractionException("Failed to extract $gamePath from $bundlePath", e)
        }
    }

    /**
     * Resolves a bundle's on-disk path from its index name (`/`-separated,
     * no extension). Tries the exact name first, then falls back to a
     * case-insensitive match per segment — index names and on-disk casing
     * have diverged before, and Linux filesystems care.
     */
    private fun resolveBundlePath(relativeName: String): Path? {
        val exact = bundlesDir.resolve(relativeName)
        if (exact.exists()) return exact

        var current = bundlesDir
        for (segment in relativeName.split('/')) {
            if (!current.isDirectory()) return null
            current = current.listDirectoryEntries()
                .firstOrNull { it.name.equals(segment, ignoreCase = true) }
                ?: return null
        }
        return current
    }

    companion object {
        const val INDEX_FILE_NAME = "_.index.bin"
        private const val BUNDLE_EXTENSION = ".bundle.bin"

        /**
         * Finds the `Bundles2` directory for [installDir], which may be the
         * install root or the `Bundles2` directory itself.
         *
         * @throws ExtractionException if none is found. A standalone-client
         *   `Content.ggpk` container is not supported by this implementation
         *   (Steam/Epic installs use loose bundles) — use [BunExtractFileTool]
         *   for those.
         */
        fun locateBundlesDir(installDir: Path): Path {
            for (candidate in listOf(installDir, installDir.resolve("Bundles2"))) {
                if (candidate.resolve(INDEX_FILE_NAME).exists()) return candidate
            }
            val hint = if (installDir.resolve("Content.ggpk").exists()) {
                " (found Content.ggpk — GGPK containers require the external bun_extract_file tool)"
            } else {
                ""
            }
            throw ExtractionException("No Bundles2/$INDEX_FILE_NAME under $installDir$hint")
        }
    }
}
