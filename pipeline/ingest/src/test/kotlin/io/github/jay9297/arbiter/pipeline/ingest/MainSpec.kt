package io.github.jay9297.arbiter.pipeline.ingest

import io.github.jay9297.arbiter.core.dataset.DatasetSchema
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.string.shouldContain

class MainSpec : StringSpec({

    "banner reports the dataset schema version from :core:dataset" {
        banner() shouldContain "schema v${DatasetSchema.VERSION}"
    }
})
