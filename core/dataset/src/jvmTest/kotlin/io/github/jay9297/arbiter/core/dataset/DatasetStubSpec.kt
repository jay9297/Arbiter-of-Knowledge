package io.github.jay9297.arbiter.core.dataset

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json

class DatasetStubSpec : StringSpec({

    "round-trips through JSON" {
        val original = DatasetStub(note = "scaffold smoke test")
        val decoded = Json.decodeFromString<DatasetStub>(Json.encodeToString(DatasetStub.serializer(), original))
        decoded shouldBe original
    }

    "carries an explicit schema version" {
        DatasetStub(note = "x").schemaVersion shouldBe DatasetStub.SCHEMA_VERSION
    }
})
