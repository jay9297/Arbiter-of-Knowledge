package io.github.jay9297.arbiter.core.dataset

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

/** Typed decode failures: mismatched schema versions and malformed input never throw (P0-2 acceptance criterion). */
class DatasetJsonSpec : StringSpec({

    "schema-version mismatch produces a typed error, not a parse crash" {
        val future = """{ "schemaVersion": 999, "stats": [] }"""
        DatasetJson.decode<StatsCatalogArtifact>(future) shouldBe
            DatasetDecodeResult.Failure.SchemaMismatch(expected = DatasetSchema.VERSION, actual = 999)
    }

    "schema mismatch is reported even when the payload would not parse under current models" {
        val future = """{ "schemaVersion": 2, "stats": "completely-different-shape" }"""
        DatasetJson.decode<StatsCatalogArtifact>(future) shouldBe
            DatasetDecodeResult.Failure.SchemaMismatch(expected = DatasetSchema.VERSION, actual = 2)
    }

    "missing schemaVersion is malformed, not a crash" {
        DatasetJson.decode<StatsCatalogArtifact>("""{ "stats": [] }""")
            .shouldBeInstanceOf<DatasetDecodeResult.Failure.Malformed>()
    }

    "garbage input is malformed, not a crash" {
        DatasetJson.decode<StatsCatalogArtifact>("not json at all")
            .shouldBeInstanceOf<DatasetDecodeResult.Failure.Malformed>()
    }

    "unknown keys are rejected so schema drift surfaces as an error" {
        val drifted = """{ "schemaVersion": 1, "stats": [], "surpriseField": true }"""
        DatasetJson.decode<StatsCatalogArtifact>(drifted)
            .shouldBeInstanceOf<DatasetDecodeResult.Failure.Malformed>()
    }

    "model invariants reject during decode as malformed" {
        val blankStatId = """{ "schemaVersion": 1, "stats": [ { "id": "  " } ] }"""
        DatasetJson.decode<StatsCatalogArtifact>(blankStatId)
            .shouldBeInstanceOf<DatasetDecodeResult.Failure.Malformed>()
    }
})
