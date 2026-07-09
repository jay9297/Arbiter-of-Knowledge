package io.github.jay9297.arbiter.pipeline.extract

/**
 * Decompresses a single Oodle-compressed block from a bundle.
 *
 * This is the one seam in the module that requires native (or otherwise
 * non-JVM) code — everything else is pure Kotlin. Production code uses
 * [OozDecompressor] (JNA binding to libooz); tests substitute a fake.
 */
fun interface Decompressor {

    /**
     * Decompresses one block. [compressed] contains exactly one block's
     * payload; the result must be exactly [uncompressedSize] bytes.
     *
     * @throws DecompressionException if the block cannot be decompressed.
     */
    fun decompress(compressed: ByteArray, uncompressedSize: Int): ByteArray
}

class DecompressionException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
