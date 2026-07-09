package io.github.jay9297.arbiter.pipeline.extract

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Builds structurally-real bundle and index files for tests, with one
 * substitution: blocks are stored uncompressed and decompressed by
 * [storedDecompressor]. Every header field, section layout, path-reps
 * encoding, and hash is produced exactly as the real format specifies, so
 * everything except the Oodle codec itself is exercised by these fixtures.
 * The codec is covered separately by OozDecompressorSpec against a real
 * Kraken stream.
 */
object SyntheticBundles {

    /** Counterpart of the "stored" fake codec used by [writeBundle]. */
    val storedDecompressor: Decompressor = Decompressor { compressed, uncompressedSize ->
        check(compressed.size == uncompressedSize) {
            "stored block size mismatch: ${compressed.size} != $uncompressedSize"
        }
        compressed.copyOf()
    }

    fun writeBundle(payload: ByteArray, granularity: Int = 262144): ByteArray {
        require(granularity > 0)
        val blockCount = if (payload.isEmpty()) 0 else (payload.size + granularity - 1) / granularity
        val headPayloadSize = 48 + blockCount * 4

        val buffer = ByteBuffer.allocate(60 + blockCount * 4 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(payload.size)                 // uncompressed_size
        buffer.putInt(payload.size)                 // total_payload_size (blocks are stored)
        buffer.putInt(headPayloadSize)              // head_payload_size
        buffer.putInt(BundleFile.ENCODE_KRAKEN)     // first_file_encode
        buffer.putInt(0)                            // unk10
        buffer.putLong(payload.size.toLong())       // uncompressed_size2
        buffer.putLong(payload.size.toLong())       // total_payload_size2
        buffer.putInt(blockCount)
        buffer.putInt(granularity)
        repeat(4) { buffer.putInt(0) }              // unk[4]
        for (i in 0 until blockCount) {
            val start = i * granularity
            buffer.putInt(minOf(granularity, payload.size - start)) // stored: compressed == uncompressed
        }
        buffer.put(payload)
        return buffer.array()
    }

    /** A file's location inside one of the synthetic bundles. */
    data class FileLocation(val bundleIndex: Int, val offset: Int, val size: Int)

    /**
     * Writes a complete `_.index.bin` for the given bundles and files.
     * Directory records (including the root record whose hash encodes the
     * [seed]) and the path-reps blob are derived from the file paths.
     *
     * @param files virtual path (lowercase, `/`-separated) -> location
     * @param bundles bundle name (no extension) -> uncompressed size
     */
    fun writeIndex(
        bundles: List<Pair<String, Int>>,
        files: Map<String, FileLocation>,
        seed: Long = MurmurHash64A.DEFAULT_SEED,
        granularity: Int = 262144,
    ): ByteArray {
        val pathReps = ByteArrayOutputStream()
        val directoryRecords = mutableListOf<Triple<Long, Int, Int>>() // hash, offset, size

        // Root record: empty slice; its hash is what seed recovery inverts.
        directoryRecords += Triple(MurmurHash64A.hashPath("", seed), 0, 0)

        for ((dir, dirFiles) in files.keys.groupBy { it.substringBeforeLast('/', "") }.toSortedMap()) {
            val slice = ByteArrayOutputStream()
            slice.writeIntLe(0) // BASE_MODE on
            slice.writeIntLe(1) // new base (no prefix)
            slice.writeCString(if (dir.isEmpty()) "" else "$dir/")
            slice.writeIntLe(0) // BASE_MODE off
            for (path in dirFiles.sorted()) {
                slice.writeIntLe(1) // reference base 0
                slice.writeCString(path.substringAfterLast('/'))
            }
            val bytes = slice.toByteArray()
            directoryRecords += Triple(MurmurHash64A.hashPath(dir, seed), pathReps.size(), bytes.size)
            pathReps.write(bytes)
        }

        val payload = ByteArrayOutputStream()
        payload.writeIntLe(bundles.size)
        for ((name, size) in bundles) {
            val nameBytes = name.encodeToByteArray()
            payload.writeIntLe(nameBytes.size)
            payload.write(nameBytes)
            payload.writeIntLe(size)
        }

        payload.writeIntLe(files.size)
        for ((path, location) in files) {
            payload.writeLongLe(MurmurHash64A.hashPath(path, seed))
            payload.writeIntLe(location.bundleIndex)
            payload.writeIntLe(location.offset)
            payload.writeIntLe(location.size)
        }

        payload.writeIntLe(directoryRecords.size)
        for ((hash, offset, size) in directoryRecords) {
            payload.writeLongLe(hash)
            payload.writeIntLe(offset)
            payload.writeIntLe(size)
            payload.writeIntLe(size) // recursive size (flat hierarchy in tests)
        }

        payload.write(writeBundle(pathReps.toByteArray(), granularity))

        return writeBundle(payload.toByteArray(), granularity)
    }

    private fun ByteArrayOutputStream.writeIntLe(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }

    private fun ByteArrayOutputStream.writeLongLe(value: Long) {
        writeIntLe(value.toInt())
        writeIntLe((value ushr 32).toInt())
    }

    private fun ByteArrayOutputStream.writeCString(value: String) {
        write(value.encodeToByteArray())
        write(0)
    }
}
