package io.github.jay9297.arbiter.pipeline.registry

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class StatBehaviorRegistrySpec : StringSpec({

    "stub registry is empty until P0-6 defines the format" {
        StatBehaviorRegistry.entryCount() shouldBe 0
    }
})
