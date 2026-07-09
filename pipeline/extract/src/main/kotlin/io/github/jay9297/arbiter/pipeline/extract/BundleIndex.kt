package io.github.jay9297.arbiter.pipeline.extract

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Parsed form of `Bundles2/_.index.bin`.
 *
 * The index file is itself a bundle ([BundleFile]); its decompressed payload
 * has four sections:
 *
 * 1. bundle records — name (no extension) + uncompressed size
 * 2. file records — murmur64a(path) -> (bundle index, offset, size)
 * 3. directory records — murmur64a(dir path) -> slice of the path-reps blob
 * 4. path-reps — a nested bundle whose payload encodes all path strings
 *
 * Format reference: https://github.com/poe-tool-dev/ggpk.discussion/wiki/Bundle-scheme#bundle-index-format
 * (matches `index-bundle.ts`/`index-paths.ts` in SnosMe/poe-dat-viewer and
 * `BunIndex` in zao/ooz `bun.cpp`).
 */
class BundleIndex private constructor(
    val bundles: List<BundleRecord>,
    private val filesByPathHash: Map<Long, FileRecord>,
    val directories: List<DirectoryRecord>,
    private val pathReps: ByteArray,
    /** The path-hash seed in effect for this index (detected, see [MurmurHash64A.recoverSeed]). */
    val hashSeed: Long,
) {

    class BundleRecord(val name: String, val uncompressedSize: Long)

    class FileRecord(val pathHash: Long, val bundleIndex: Int, val offset: Int, val size: Int)

    class DirectoryRecord(val pathHash: Long, val offset: Int, val size: Int, val recursiveSize: Int)

    val fileCount: Int get() = filesByPathHash.size

    /** Looks up a file by virtual path (case-insensitive), e.g. `"data/stats.datc64"`. */
    fun findFile(gamePath: String): FileRecord? =
        filesByPathHash[MurmurHash64A.hashPath(gamePath, hashSeed)]

    /** Expands every path in the index. Paths are stored lowercased. */
    fun listPaths(): List<String> = unpackPaths(pathReps)

    companion object {

        /** [indexFileBytes] is the raw content of `_.index.bin`. */
        fun parse(indexFileBytes: ByteArray, decompressor: Decompressor): BundleIndex {
            val payload = BundleFile.decompress(indexFileBytes, decompressor)
            val reader = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)

            val bundles = buildList {
                repeat(reader.int) {
                    val nameLen = reader.int
                    val name = ByteArray(nameLen).also(reader::get).decodeToString()
                    val uncompressedSize = reader.int.toLong() and 0xFFFFFFFFL
                    add(BundleRecord(name, uncompressedSize))
                }
            }

            val files = buildMap {
                repeat(reader.int) {
                    val record = FileRecord(
                        pathHash = reader.long,
                        bundleIndex = reader.int,
                        offset = reader.int,
                        size = reader.int,
                    )
                    put(record.pathHash, record)
                }
            }

            val directories = buildList {
                repeat(reader.int) {
                    add(
                        DirectoryRecord(
                            pathHash = reader.long,
                            offset = reader.int,
                            size = reader.int,
                            recursiveSize = reader.int,
                        )
                    )
                }
            }

            val pathRepsBundle = payload.copyOfRange(reader.position(), payload.size)
            val pathReps = BundleFile.decompress(pathRepsBundle, decompressor)

            val seed = detectSeed(directories, pathReps)

            return BundleIndex(bundles, files, directories, pathReps, seed)
        }

        /**
         * Determines the path-hash seed and validates it against the index's
         * own directory records. Tries the well-known seed first, then seed
         * recovery from the root-directory hash (same strategy as zao/ooz's
         * `bun`, which keeps extraction working if GGG rotates the seed).
         *
         * @throws IllegalStateException if no candidate seed validates — the
         *   loud patch-day failure mode for a hash-scheme change.
         */
        private fun detectSeed(directories: List<DirectoryRecord>, pathReps: ByteArray): Long {
            if (directories.isEmpty()) return MurmurHash64A.DEFAULT_SEED

            val candidates = buildList {
                add(MurmurHash64A.DEFAULT_SEED)
                // Only the true root record ("" path) yields the real seed —
                // it is the first record in practice, but tolerate reordering.
                // Validation rejects the wrong guesses.
                for (root in directories.take(8)) {
                    add(MurmurHash64A.recoverSeed(root.pathHash))
                }
            }.distinct()

            for (candidate in candidates) {
                if (validateSeed(candidate, directories, pathReps)) return candidate
            }
            throw IllegalStateException(
                "Could not detect the index path-hash seed; the bundle scheme may have changed in this patch"
            )
        }

        private fun validateSeed(
            seed: Long,
            directories: List<DirectoryRecord>,
            pathReps: ByteArray,
        ): Boolean {
            for (record in directories) {
                val paths = unpackPaths(pathReps.copyOfRange(record.offset, record.offset + record.size))
                val first = paths.firstOrNull() ?: continue
                val slash = first.lastIndexOf('/')
                if (slash < 0) continue
                val dirPath = first.substring(0, slash)
                return MurmurHash64A.hashPath(dirPath, seed) == record.pathHash
            }
            return false
        }

        /**
         * Decodes the path-reps encoding: a stream of 4-byte indices and
         * NUL-terminated strings. A zero index toggles "base mode"; in base
         * mode decoded strings become reusable prefixes, otherwise they are
         * emitted as complete paths. A non-zero index `n` prefixes the string
         * with base `n - 1` when that base exists.
         */
        internal fun unpackPaths(data: ByteArray): List<String> {
            val reader = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            var baseMode = false
            var bases = mutableListOf<String>()
            val paths = mutableListOf<String>()

            while (reader.remaining() >= 4) {
                val index = reader.int - 1
                if (index == -1) {
                    baseMode = !baseMode
                    if (baseMode) bases = mutableListOf()
                    continue
                }

                val start = reader.position()
                var end = start
                while (data[end] != 0.toByte()) end++
                reader.position(end + 1)

                var path = data.decodeToString(start, end)
                if (index < bases.size) {
                    path = bases[index] + path
                }
                if (baseMode) bases.add(path) else paths.add(path)
            }

            return paths
        }
    }
}
