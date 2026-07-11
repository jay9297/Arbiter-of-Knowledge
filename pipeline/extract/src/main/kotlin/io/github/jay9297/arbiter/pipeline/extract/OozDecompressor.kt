package io.github.jay9297.arbiter.pipeline.extract

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer

/**
 * [Decompressor] backed by libooz (the open-source Oodle reimplementation,
 * zao/ooz) via JNA.
 *
 * The shared library is not bundled with this repository — build it from
 * https://github.com/zao/ooz (`cmake -DCMAKE_BUILD_TYPE=Release && make libooz`,
 * output `liblibooz.so`/`libooz.dll`) and point [libraryPath] or the
 * `ARBITER_LIBOOZ` environment variable at it. See
 * docs/spikes/P0-4-bundle-extraction.md for per-OS notes.
 */
class OozDecompressor(libraryPath: String? = null) : Decompressor {

    @Suppress("FunctionNaming", "LongParameterList")
    private interface OozLibrary : Library {
        // int Ooz_Decompress(uint8_t const* src_buf, int src_len, uint8_t* dst, size_t dst_size,
        //                    int fuzz_safe, int check_crc, int verbosity,
        //                    uint8_t* dst_base, size_t e, void* cb, void* cb_ctx,
        //                    void* scratch, size_t scratch_size, int thread_phase)
        // (mirrors the OodleLZ_Decompress signature; only the first four arguments matter)
        fun Ooz_Decompress(
            srcBuf: ByteArray, srcLen: Int, dst: ByteArray, dstSize: Long,
            fuzzSafe: Int, checkCrc: Int, verbosity: Int,
            dstBase: Pointer?, e: Long, cb: Pointer?, cbCtx: Pointer?,
            scratch: Pointer?, scratchSize: Long, threadPhase: Int,
        ): Int
    }

    private val lib: OozLibrary = run {
        val name = libraryPath
            ?: System.getenv(ENV_VAR)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_LIBRARY_NAME
        try {
            Native.load(name, OozLibrary::class.java)
        } catch (e: UnsatisfiedLinkError) {
            throw DecompressionException(
                "Could not load libooz ('$name'). Build it from zao/ooz and set \$$ENV_VAR to its path.", e
            )
        }
    }

    override fun decompress(compressed: ByteArray, uncompressedSize: Int): ByteArray {
        // ooz documents that the decompressor may write up to 64 bytes past
        // the end of the destination (SAFE_SPACE in kraken.cpp).
        val dst = ByteArray(uncompressedSize + SAFE_SPACE)
        val written = lib.Ooz_Decompress(
            compressed, compressed.size, dst, uncompressedSize.toLong(),
            0, 0, 0, null, 0, null, null, null, 0, 0,
        )
        if (written != uncompressedSize) {
            throw DecompressionException(
                "Ooz_Decompress returned $written, expected $uncompressedSize (corrupt block or unsupported codec?)"
            )
        }
        return dst.copyOf(uncompressedSize)
    }

    companion object {
        const val ENV_VAR = "ARBITER_LIBOOZ"
        const val DEFAULT_LIBRARY_NAME = "libooz"
        private const val SAFE_SPACE = 64
    }
}
