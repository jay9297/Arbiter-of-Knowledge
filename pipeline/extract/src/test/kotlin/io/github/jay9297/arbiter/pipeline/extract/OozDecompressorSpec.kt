package io.github.jay9297.arbiter.pipeline.extract

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.annotation.EnabledCondition
import io.kotest.core.annotation.EnabledIf
import io.kotest.core.spec.Spec
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.reflect.KClass

/**
 * Integration test for the JNA -> libooz path, against a real Kraken stream.
 *
 * Opt-in: runs only when `ARBITER_LIBOOZ` points at a libooz shared library
 * (see OozDecompressor's KDoc for build instructions). The committed fixture
 * `kraken-block.bin` is a genuine Oodle Kraken stream produced by zao/ooz's
 * `ooz -z --kraken -4` from the plaintext in `kraken-block.raw`.
 */
@EnabledIf(OozAvailable::class)
class OozDecompressorSpec : FunSpec({

    fun resource(name: String): ByteArray =
        checkNotNull(OozDecompressorSpec::class.java.getResourceAsStream(name)) {
            "missing test resource $name"
        }.readBytes()

    test("decompresses a real Kraken block") {
        val compressed = resource("/kraken/kraken-block.bin")
        val expected = resource("/kraken/kraken-block.raw")

        val decompressor = OozDecompressor()
        decompressor.decompress(compressed, expected.size) shouldBe expected
    }

    test("rejects a truncated stream") {
        // Note: ooz is documented as NOT fuzz-safe — single flipped bytes can
        // decode to garbage without an error. Integrity of extracted tables
        // must be verified downstream (hash comparison / schema parsing), not
        // delegated to the codec. Truncation, however, is reliably detected.
        val compressed = resource("/kraken/kraken-block.bin")
        val expected = resource("/kraken/kraken-block.raw")

        shouldThrow<DecompressionException> {
            OozDecompressor().decompress(compressed.copyOf(compressed.size / 2), expected.size)
        }
    }
})

class OozAvailable : EnabledCondition {
    override fun enabled(kclass: KClass<out Spec>): Boolean =
        !System.getenv(OozDecompressor.ENV_VAR).isNullOrBlank()
}
