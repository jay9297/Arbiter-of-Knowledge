package io.github.jay9297.arbiter.core.dataset

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

/** Model → JSON → model equality for every artifact type (P0-2 acceptance criterion). */
class RoundTripSpec : StringSpec({

    "manifest round-trips" {
        val json = DatasetJson.encode(SampleArtifacts.manifest)
        DatasetJson.decode<DatasetManifest>(json) shouldBe DatasetDecodeResult.Success(SampleArtifacts.manifest)
    }

    "tree round-trips" {
        val json = DatasetJson.encode(SampleArtifacts.tree)
        DatasetJson.decode<TreeArtifact>(json) shouldBe DatasetDecodeResult.Success(SampleArtifacts.tree)
    }

    "stats catalog round-trips" {
        val json = DatasetJson.encode(SampleArtifacts.statsCatalog)
        DatasetJson.decode<StatsCatalogArtifact>(json) shouldBe DatasetDecodeResult.Success(SampleArtifacts.statsCatalog)
    }

    "mods round-trip" {
        val json = DatasetJson.encode(SampleArtifacts.mods)
        DatasetJson.decode<ModsArtifact>(json) shouldBe DatasetDecodeResult.Success(SampleArtifacts.mods)
    }

    "gems round-trip" {
        val json = DatasetJson.encode(SampleArtifacts.gems)
        DatasetJson.decode<GemsArtifact>(json) shouldBe DatasetDecodeResult.Success(SampleArtifacts.gems)
    }

    "item bases round-trip" {
        val json = DatasetJson.encode(SampleArtifacts.itemBases)
        DatasetJson.decode<ItemBasesArtifact>(json) shouldBe DatasetDecodeResult.Success(SampleArtifacts.itemBases)
    }
})
