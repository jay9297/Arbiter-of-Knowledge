package io.github.jay9297.arbiter.pipeline.extract

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reader for GGG's bundle container format (`*.bundle.bin`, and the outer
 * layer of `_.index.bin`). A bundle is a fixed header followed by a list of
 * independently Oodle-compressed blocks of [Header.granularity] uncompressed
 * bytes each (last block may be short).
 *
 * Format reference: https://github.com/poe-tool-dev/ggpk.discussion/wiki/Bundle-scheme
 * and `bundle_fixed_header` in zao/ooz `bun.cpp`.
 */
object BundleFile {

    /** `first_file_encode` values observed in the wild (Oodle codec ids). */
    const val ENCODE_KRAKEN = 8
    const val ENCODE_MERMAID = 9
    const val ENCODE_LEVIATHAN = 13

    private const val FIXED_HEADER_SIZE = 60

    class Header(
        val uncompressedSize: Long,
        val totalPayloadSize: Long,
        val firstFileEncode: Int,
        val granularity: Int,
        val blockSizes: IntArray,
    ) {
        val blockCount: Int get() = blockSizes.size

        /** Offset of the first compressed block within the bundle file. */
        val dataOffset: Int get() = FIXED_HEADER_SIZE + blockCount * 4

        /** Uncompressed size of block [index]. */
        fun blockUncompressedSize(index: Int): Int {
            val start = index.toLong() * granularity
            return minOf(granularity.toLong(), uncompressedSize - start).toInt()
        }
    }

    fun parseHeader(bundle: ByteArray): Header {
        require(bundle.size >= FIXED_HEADER_SIZE) {
            "Bundle too small to contain a header (${bundle.size} bytes)"
        }
        val reader = ByteBuffer.wrap(bundle).order(ByteOrder.LITTLE_ENDIAN)
        val firstFileEncode = reader.getInt(12)
        val uncompressedSize = reader.getLong(20)
        val totalPayloadSize = reader.getLong(28)
        val blockCount = reader.getInt(36)
        val granularity = reader.getInt(40)

        require(blockCount >= 0 && granularity > 0) {
            "Corrupt bundle header: blockCount=$blockCount granularity=$granularity"
        }
        require(bundle.size >= FIXED_HEADER_SIZE + blockCount.toLong() * 4) {
            "Bundle truncated: header declares $blockCount blocks"
        }
        val blockSizes = IntArray(blockCount) { reader.getInt(FIXED_HEADER_SIZE + it * 4) }

        return Header(
            uncompressedSize = uncompressedSize,
            totalPayloadSize = totalPayloadSize,
            firstFileEncode = firstFileEncode,
            granularity = granularity,
            blockSizes = blockSizes,
        )
    }

    /** Decompresses the entire bundle. */
    fun decompress(bundle: ByteArray, decompressor: Decompressor): ByteArray {
        val header = parseHeader(bundle)
        return decompressSlice(bundle, header, 0, header.uncompressedSize.toInt(), decompressor)
    }

    /**
     * Decompresses only the blocks overlapping the uncompressed range
     * `[sliceOffset, sliceOffset + sliceSize)` — this is how a single file is
     * pulled out of a large bundle without decompressing all of it.
     */
    fun decompressSlice(
        bundle: ByteArray,
        sliceOffset: Int,
        sliceSize: Int,
        decompressor: Decompressor,
    ): ByteArray = decompressSlice(bundle, parseHeader(bundle), sliceOffset, sliceSize, decompressor)

    private fun decompressSlice(
        bundle: ByteArray,
        header: Header,
        sliceOffset: Int,
        sliceSize: Int,
        decompressor: Decompressor,
    ): ByteArray {
        require(sliceOffset >= 0 && sliceSize >= 0 && sliceOffset + sliceSize.toLong() <= header.uncompressedSize) {
            "Slice [$sliceOffset, +$sliceSize) outside bundle of ${header.uncompressedSize} uncompressed bytes"
        }

        val out = ByteArray(sliceSize)
        var blockFileOffset = header.dataOffset
        var blockUncompressedOffset = 0L
        var written = 0

        for (i in 0 until header.blockCount) {
            val blockCompressedSize = header.blockSizes[i]
            val blockUncompressedSize = header.blockUncompressedSize(i)

            val overlapBegin = maxOf(blockUncompressedOffset, sliceOffset.toLong())
            val overlapEnd = minOf(blockUncompressedOffset + blockUncompressedSize, sliceOffset.toLong() + sliceSize)
            if (overlapBegin < overlapEnd) {
                val compressed = bundle.copyOfRange(blockFileOffset, blockFileOffset + blockCompressedSize)
                val raw = decompressor.decompress(compressed, blockUncompressedSize)
                if (raw.size != blockUncompressedSize) {
                    throw DecompressionException(
                        "Block $i decompressed to ${raw.size} bytes, expected $blockUncompressedSize"
                    )
                }
                val from = (overlapBegin - blockUncompressedOffset).toInt()
                val until = (overlapEnd - blockUncompressedOffset).toInt()
                raw.copyInto(out, destinationOffset = written, startIndex = from, endIndex = until)
                written += until - from
            }

            blockFileOffset += blockCompressedSize
            blockUncompressedOffset += blockUncompressedSize
        }

        check(written == sliceSize) { "Decompressed $written bytes, expected $sliceSize" }
        return out
    }
}
