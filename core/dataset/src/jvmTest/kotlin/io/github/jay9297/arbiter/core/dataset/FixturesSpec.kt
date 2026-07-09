package io.github.jay9297.arbiter.core.dataset

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.File

/**
 * The committed fixtures under `fixtures/` are the files Tracks A/B/C develop
 * against — this spec keeps them decodable under the current schema.
 */
class FixturesSpec : StringSpec({

    val fixturesDir = File(
        System.getProperty("arbiter.fixtures.dir")
            ?: error("arbiter.fixtures.dir system property not set (configured by the Gradle test task)"),
    )

    fun fixture(name: String): String = fixturesDir.resolve(name).readText()

    "manifest.json decodes and lists every artifact kind exactly once" {
        val manifest = DatasetJson.decode<DatasetManifest>(fixture("manifest.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<DatasetManifest>>()
            .artifact
        manifest.artifacts.map { it.kind }.sorted() shouldBe ArtifactKind.entries.sorted()
    }

    "tree.json decodes with nodes and edges" {
        val tree = DatasetJson.decode<TreeArtifact>(fixture("tree.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<TreeArtifact>>()
            .artifact
        tree.nodes.shouldNotBeEmpty()
        tree.edges.shouldNotBeEmpty()
    }

    "stats-catalog.json decodes with stats" {
        DatasetJson.decode<StatsCatalogArtifact>(fixture("stats-catalog.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<StatsCatalogArtifact>>()
            .artifact.stats.shouldNotBeEmpty()
    }

    "mods.json decodes with mods" {
        DatasetJson.decode<ModsArtifact>(fixture("mods.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<ModsArtifact>>()
            .artifact.mods.shouldNotBeEmpty()
    }

    "gems.json decodes with gems" {
        DatasetJson.decode<GemsArtifact>(fixture("gems.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<GemsArtifact>>()
            .artifact.gems.shouldNotBeEmpty()
    }

    "item-bases.json decodes with item bases" {
        DatasetJson.decode<ItemBasesArtifact>(fixture("item-bases.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<ItemBasesArtifact>>()
            .artifact.itemBases.shouldNotBeEmpty()
    }

    "fixture stat ids referenced by tree, mods, and gems all exist in the stats catalog" {
        val catalogIds = DatasetJson.decode<StatsCatalogArtifact>(fixture("stats-catalog.json"))
            .shouldBeInstanceOf<DatasetDecodeResult.Success<StatsCatalogArtifact>>()
            .artifact.stats.map { it.id }.toSet()

        val referenced = buildSet {
            DatasetJson.decode<TreeArtifact>(fixture("tree.json"))
                .shouldBeInstanceOf<DatasetDecodeResult.Success<TreeArtifact>>()
                .artifact.nodes.flatMap { it.stats }.forEach { add(it.statId) }
            DatasetJson.decode<ModsArtifact>(fixture("mods.json"))
                .shouldBeInstanceOf<DatasetDecodeResult.Success<ModsArtifact>>()
                .artifact.mods.flatMap { it.stats }.forEach { add(it.statId) }
            DatasetJson.decode<GemsArtifact>(fixture("gems.json"))
                .shouldBeInstanceOf<DatasetDecodeResult.Success<GemsArtifact>>()
                .artifact.gems.flatMap { gem -> gem.levels.flatMap { it.stats } }.forEach { add(it.statId) }
        }

        (referenced - catalogIds) shouldBe emptySet()
    }
})
