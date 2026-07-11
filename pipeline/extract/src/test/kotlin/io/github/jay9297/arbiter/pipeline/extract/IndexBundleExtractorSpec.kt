package io.github.jay9297.arbiter.pipeline.extract

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlin.io.path.createDirectories
import kotlin.io.path.writeBytes
import kotlin.random.Random

class IndexBundleExtractorSpec : FunSpec({

    val decompressor = SyntheticBundles.storedDecompressor

    fun buildInstall(root: java.nio.file.Path): Pair<ByteArray, ByteArray> {
        val statsBytes = Random(7).nextBytes(1200)
        val modsBytes = Random(8).nextBytes(700)
        val bundlePayload = statsBytes + modsBytes

        val bundlesDir = root.resolve("Bundles2")
        bundlesDir.createDirectories()
        bundlesDir.resolve("Data.bundle.bin")
            .writeBytes(SyntheticBundles.writeBundle(bundlePayload, granularity = 512))
        bundlesDir.resolve(IndexBundleExtractor.INDEX_FILE_NAME).writeBytes(
            SyntheticBundles.writeIndex(
                bundles = listOf("Data" to bundlePayload.size),
                files = mapOf(
                    "data/stats.datc64" to SyntheticBundles.FileLocation(0, 0, statsBytes.size),
                    "data/mods.datc64" to SyntheticBundles.FileLocation(0, statsBytes.size, modsBytes.size),
                ),
                granularity = 512,
            )
        )
        return statsBytes to modsBytes
    }

    test("extracts files byte-for-byte from a synthetic install") {
        val root = tempdir().toPath()
        val (statsBytes, modsBytes) = buildInstall(root)

        val extractor = IndexBundleExtractor(IndexBundleExtractor.locateBundlesDir(root), decompressor)
        extractor.use {
            it.extract("data/stats.datc64") shouldBe statsBytes
            it.extract("data/mods.datc64") shouldBe modsBytes
            it.extract("DATA/Stats.datc64") shouldBe statsBytes // case-insensitive
            it.listPaths().sorted() shouldBe listOf("data/mods.datc64", "data/stats.datc64")
        }
    }

    test("resolves bundle files case-insensitively on disk") {
        val root = tempdir().toPath()
        val (statsBytes, _) = buildInstall(root)
        val bundlesDir = root.resolve("Bundles2")
        java.nio.file.Files.move(
            bundlesDir.resolve("Data.bundle.bin"),
            bundlesDir.resolve("dATA.bundle.bin"),
        )

        IndexBundleExtractor(bundlesDir, decompressor).use {
            it.extract("data/stats.datc64") shouldBe statsBytes
        }
    }

    test("throws for unknown paths") {
        val root = tempdir().toPath()
        buildInstall(root)

        IndexBundleExtractor(root.resolve("Bundles2"), decompressor).use {
            val e = shouldThrow<ExtractionException> { it.extract("data/unknown.datc64") }
            e.message shouldContain "not found"
        }
    }

    context("locateBundlesDir") {
        test("accepts the install root or the Bundles2 dir itself") {
            val root = tempdir().toPath()
            buildInstall(root)

            IndexBundleExtractor.locateBundlesDir(root) shouldBe root.resolve("Bundles2")
            IndexBundleExtractor.locateBundlesDir(root.resolve("Bundles2")) shouldBe root.resolve("Bundles2")
        }

        test("explains the GGPK limitation") {
            val root = tempdir().toPath()
            root.resolve("Content.ggpk").writeBytes(ByteArray(16))

            val e = shouldThrow<ExtractionException> { IndexBundleExtractor.locateBundlesDir(root) }
            e.message shouldContain "Content.ggpk"
        }
    }
})
