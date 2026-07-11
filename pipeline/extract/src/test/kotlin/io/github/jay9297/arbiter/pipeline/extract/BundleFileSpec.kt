package io.github.jay9297.arbiter.pipeline.extract

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.random.Random

class BundleFileSpec : FunSpec({

    val decompressor = SyntheticBundles.storedDecompressor

    test("parses the header fields") {
        val payload = Random(1).nextBytes(1000)
        val bundle = SyntheticBundles.writeBundle(payload, granularity = 256)

        val header = BundleFile.parseHeader(bundle)
        header.uncompressedSize shouldBe 1000L
        header.granularity shouldBe 256
        header.blockCount shouldBe 4
        header.firstFileEncode shouldBe BundleFile.ENCODE_KRAKEN
        header.blockSizes.toList() shouldBe listOf(256, 256, 256, 232)
        header.blockUncompressedSize(3) shouldBe 232
    }

    test("decompresses a single-block bundle") {
        val payload = Random(2).nextBytes(100)
        val bundle = SyntheticBundles.writeBundle(payload, granularity = 256)

        BundleFile.decompress(bundle, decompressor) shouldBe payload
    }

    test("decompresses a multi-block bundle") {
        val payload = Random(3).nextBytes(1000)
        val bundle = SyntheticBundles.writeBundle(payload, granularity = 256)

        BundleFile.decompress(bundle, decompressor) shouldBe payload
    }

    test("handles a payload that is an exact multiple of the granularity") {
        val payload = Random(4).nextBytes(512)
        val bundle = SyntheticBundles.writeBundle(payload, granularity = 256)

        BundleFile.parseHeader(bundle).blockUncompressedSize(1) shouldBe 256
        BundleFile.decompress(bundle, decompressor) shouldBe payload
    }

    context("decompressSlice") {
        val payload = Random(5).nextBytes(1000)
        val bundle = SyntheticBundles.writeBundle(payload, granularity = 256)

        test("slice within a single block") {
            BundleFile.decompressSlice(bundle, 10, 50, decompressor) shouldBe
                payload.copyOfRange(10, 60)
        }

        test("slice spanning multiple blocks only touches overlapping blocks") {
            val touched = mutableListOf<Int>()
            val counting = Decompressor { compressed, size ->
                touched += size
                decompressor.decompress(compressed, size)
            }
            // Range [200, 600) overlaps blocks 0, 1, 2 but not 3.
            BundleFile.decompressSlice(bundle, 200, 400, counting) shouldBe
                payload.copyOfRange(200, 600)
            touched.size shouldBe 3
        }

        test("slice covering the whole bundle") {
            BundleFile.decompressSlice(bundle, 0, 1000, decompressor) shouldBe payload
        }

        test("rejects slices outside the decompressed size") {
            shouldThrow<IllegalArgumentException> {
                BundleFile.decompressSlice(bundle, 900, 200, decompressor)
            }
        }
    }

    test("rejects truncated headers") {
        shouldThrow<IllegalArgumentException> {
            BundleFile.parseHeader(ByteArray(10))
        }
    }
})
