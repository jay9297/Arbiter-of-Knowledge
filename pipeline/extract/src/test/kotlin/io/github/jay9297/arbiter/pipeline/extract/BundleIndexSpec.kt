package io.github.jay9297.arbiter.pipeline.extract

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

class BundleIndexSpec : FunSpec({

    val decompressor = SyntheticBundles.storedDecompressor

    val bundles = listOf("Data" to 5000, "Data/Second" to 300)
    val files = mapOf(
        "data/stats.datc64" to SyntheticBundles.FileLocation(0, 0, 1200),
        "data/mods.datc64" to SyntheticBundles.FileLocation(0, 1200, 3800),
        "data/gems.datc64" to SyntheticBundles.FileLocation(1, 0, 300),
        "metadata/statdescriptions/stat_descriptions.csd" to SyntheticBundles.FileLocation(0, 4000, 1000),
    )

    context("with the default seed") {
        val index = BundleIndex.parse(SyntheticBundles.writeIndex(bundles, files), decompressor)

        test("parses bundle records") {
            index.bundles.map { it.name } shouldBe listOf("Data", "Data/Second")
            index.bundles[0].uncompressedSize shouldBe 5000L
        }

        test("detects the seed") {
            index.hashSeed shouldBe MurmurHash64A.DEFAULT_SEED
        }

        test("finds files by path") {
            val record = index.findFile("data/mods.datc64").shouldNotBeNull()
            record.bundleIndex shouldBe 0
            record.offset shouldBe 1200
            record.size shouldBe 3800
        }

        test("lookup is case-insensitive") {
            index.findFile("Data/Mods.DATC64").shouldNotBeNull()
        }

        test("returns null for unknown paths") {
            index.findFile("data/nope.datc64").shouldBeNull()
        }

        test("lists every path") {
            index.listPaths() shouldContainExactlyInAnyOrder files.keys.toList()
            index.fileCount shouldBe files.size
        }
    }

    test("recovers a non-default seed from the root directory record") {
        val rotatedSeed = 0x0badc0ffee12345L
        val index = BundleIndex.parse(
            SyntheticBundles.writeIndex(bundles, files, seed = rotatedSeed),
            decompressor,
        )

        index.hashSeed shouldBe rotatedSeed
        index.findFile("data/stats.datc64").shouldNotBeNull()
    }

    test("fails loudly when no seed validates") {
        // Build a structurally valid index, then corrupt every directory hash
        // so neither the default seed nor recovery can be validated.
        val bytes = SyntheticBundles.writeIndex(bundles, files)
        val payload = BundleFile.decompress(bytes, decompressor)
        // Directory section follows bundles+files sections; simplest reliable
        // corruption is rebuilding with garbage hashes via a hostile seed pair:
        // hash records with one seed but path-rep content from another is not
        // constructible through the builder, so flip bits in the payload where
        // the root record hash lives and re-wrap.
        val fileSectionStart = run {
            var offset = 4
            repeat(2) { // two bundle records
                val nameLen = java.nio.ByteBuffer.wrap(payload, offset, 4)
                    .order(java.nio.ByteOrder.LITTLE_ENDIAN).int
                offset += 4 + nameLen + 4
            }
            offset
        }
        val fileCount = java.nio.ByteBuffer.wrap(payload, fileSectionStart, 4)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        val dirSectionStart = fileSectionStart + 4 + fileCount * 20
        val dirCount = java.nio.ByteBuffer.wrap(payload, dirSectionStart, 4)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        for (i in 0 until dirCount) {
            payload[dirSectionStart + 4 + i * 20] = payload[dirSectionStart + 4 + i * 20].let { (it + 1).toByte() }
        }
        val corrupted = SyntheticBundles.writeBundle(payload)

        shouldThrow<IllegalStateException> {
            BundleIndex.parse(corrupted, decompressor)
        }
    }
})
