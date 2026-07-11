package io.github.jay9297.arbiter.pipeline.extract

/**
 * MurmurHash64A, the hash GGG uses to key virtual file/directory paths in the
 * bundle index since the 3.21.2 bundle-scheme change (PoE2 shipped after this
 * change, so it is the only scheme this module supports).
 *
 * Reference implementations: `murmur.cpp` in zao/ooz and `utils/murmur2.ts` in
 * SnosMe/poe-dat-viewer. All arithmetic is modulo 2^64, which maps directly to
 * Kotlin's two's-complement [Long].
 */
object MurmurHash64A {

    /** Seed observed in current PoE1/PoE2 indices. Not guaranteed stable — see [recoverSeed]. */
    const val DEFAULT_SEED: Long = 0x1337b33fL

    private const val M: Long = -0x395b586ca42e166bL // 0xC6A4A7935BD1E995
    private const val R: Int = 47

    /** Multiplicative inverse of [M] modulo 2^64 (0x5F7A0EA7E59B19BD); used by [recoverSeed]. */
    private const val M_INVERSE: Long = 0x5F7A0EA7E59B19BDL

    fun hash(data: ByteArray, seed: Long = DEFAULT_SEED): Long {
        var h = seed xor (data.size.toLong() * M)

        val blockBytes = data.size and 7.inv()
        var i = 0
        while (i < blockBytes) {
            var k = readLongLe(data, i)
            i += 8
            k *= M
            k = k xor (k ushr R)
            k *= M
            h = h xor k
            h *= M
        }

        if (i < data.size) {
            var tail = 0L
            var shift = 0
            while (i < data.size) {
                tail = tail or ((data[i].toLong() and 0xFF) shl shift)
                shift += 8
                i++
            }
            h = h xor tail
            h *= M
        }

        h = h xor (h ushr R)
        h *= M
        h = h xor (h ushr R)
        return h
    }

    /**
     * Hashes a virtual game path the way the index expects: trailing slashes
     * stripped, ASCII-lowercased (the reference tools lowercase byte-wise with
     * the C locale, so non-ASCII characters are left untouched).
     */
    fun hashPath(path: String, seed: Long = DEFAULT_SEED): Long {
        val normalized = buildString(path.length) {
            for (c in path.trimEnd('/')) {
                append(if (c in 'A'..'Z') c + 32 else c)
            }
        }
        return hash(normalized.encodeToByteArray(), seed)
    }

    /**
     * Recovers the hash seed from the root-directory record's hash.
     *
     * The root directory's path is the empty string, whose hash degenerates to
     * the finalizer applied to the seed (`h = seed ^ (0 * M)`, no blocks, no
     * tail). Every finalizer step is invertible mod 2^64, so the seed can be
     * recovered — this is how zao/ooz's `bun` stays working if GGG rotates the
     * seed on patch day. Callers must still validate the result against a
     * known directory record (see [BundleIndex]).
     */
    fun recoverSeed(rootDirectoryHash: Long): Long {
        var h = rootDirectoryHash
        h = h xor (h ushr R) // xorshift by >= 32 bits is its own inverse
        h *= M_INVERSE
        h = h xor (h ushr R)
        return h
    }

    private fun readLongLe(data: ByteArray, offset: Int): Long {
        var value = 0L
        for (j in 7 downTo 0) {
            value = (value shl 8) or (data[offset + j].toLong() and 0xFF)
        }
        return value
    }
}
