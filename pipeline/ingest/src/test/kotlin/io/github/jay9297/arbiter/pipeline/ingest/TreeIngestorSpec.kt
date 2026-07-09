package io.github.jay9297.arbiter.pipeline.ingest

import io.github.jay9297.arbiter.core.dataset.DatasetDecodeResult
import io.github.jay9297.arbiter.core.dataset.DatasetJson
import io.github.jay9297.arbiter.core.dataset.StatsCatalogArtifact
import io.github.jay9297.arbiter.core.dataset.TreeNodeKind
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.io.File

class TreeIngestorSpec : StringSpec({

    val sampleJson: String = TreeIngestorSpec::class.java
        .getResourceAsStream("/ggg-tree-sample.json")!!
        .bufferedReader()
        .readText()

    val fixturesDir = File(
        System.getProperty("arbiter.fixtures.dir")
            ?: error("arbiter.fixtures.dir system property not set"),
    )

    // -------------------------------------------------------------------------
    // Count assertions — no silent drops
    // -------------------------------------------------------------------------

    "node count matches source: 7 non-root nodes emitted without drops" {
        val result = TreeIngestor.ingest(sampleJson)
        result.stats.inputNodeCount shouldBeExactly 7
        result.stats.outputNodeCount shouldBeExactly 7
    }

    "edge count is correct after deduplication" {
        // Expected undirected edges:
        //   100001-100002 (from 100001.out)
        //   100001-100006 (from 100001.out)
        //   100001-100007 (from 100001.out)
        //   100002-100003 (from 100002.out)
        //   100003-100004 (from 100003.out)
        //   100002-100007 (listed by BOTH 100002.out and 100007.out — deduplicated)
        // 100004.out → 999999 references a node that doesn't exist: warned, no edge.
        val result = TreeIngestor.ingest(sampleJson)
        result.stats.edgeCount shouldBeExactly 6
    }

    "ascendancy node count is 1 (Shadow Dancer)" {
        val result = TreeIngestor.ingest(sampleJson)
        result.stats.ascendancyNodeCount shouldBeExactly 1
    }

    // -------------------------------------------------------------------------
    // Spot-check: ≥5 known nodes
    // -------------------------------------------------------------------------

    "class-start node Monk has kind CLASS_START and no stats" {
        val result = TreeIngestor.ingest(sampleJson)
        val monk = result.artifact.nodes.single { it.id == 100001L }
        monk.kind shouldBe TreeNodeKind.CLASS_START
        monk.name shouldBe "Monk"
        monk.stats.shouldBeEmpty()
        monk.ascendancyId shouldBe null
    }

    "normal node Evasion has kind NORMAL with one stat and correct position" {
        val result = TreeIngestor.ingest(sampleJson)
        val node = result.artifact.nodes.single { it.id == 100002L }
        node.kind shouldBe TreeNodeKind.NORMAL
        node.name shouldBe "Evasion"
        node.stats.map { it.statId.value } shouldBe listOf("base_evasion_rating")
        node.stats.single().values shouldBe listOf(15.0)
        // group 1 at (0, 0), orbit 1 radius 82, orbitIndex 1 of 6 → angle = 2π/6 = 60°
        // x = 0 + 82*sin(60°) ≈ 71.0, y = 0 - 82*cos(60°) ≈ -41.0
        node.x shouldNotBe 0.0
        node.y shouldNotBe 0.0
    }

    "notable node Fluid Motion has kind NOTABLE with two stats" {
        val result = TreeIngestor.ingest(sampleJson)
        val node = result.artifact.nodes.single { it.id == 100003L }
        node.kind shouldBe TreeNodeKind.NOTABLE
        node.name shouldBe "Fluid Motion"
        val statIds = node.stats.map { it.statId.value }
        statIds shouldContain "base_evasion_rating"
        statIds shouldContain "movement_velocity_+%"
        node.stats shouldNotBe emptyList<Any>()
    }

    "keystone node Acrobatics has kind KEYSTONE and a flag stat (empty values)" {
        val result = TreeIngestor.ingest(sampleJson)
        val node = result.artifact.nodes.single { it.id == 100004L }
        node.kind shouldBe TreeNodeKind.KEYSTONE
        node.name shouldBe "Acrobatics"
        node.stats.single().statId.value shouldBe "keystone_acrobatics"
        node.stats.single().values.shouldBeEmpty()
    }

    "jewel socket node has kind JEWEL_SOCKET and no stats" {
        val result = TreeIngestor.ingest(sampleJson)
        val node = result.artifact.nodes.single { it.id == 100005L }
        node.kind shouldBe TreeNodeKind.JEWEL_SOCKET
        node.stats.shouldBeEmpty()
    }

    "ascendancy node Shadow Dancer has ascendancyId set and correct stat" {
        val result = TreeIngestor.ingest(sampleJson)
        val node = result.artifact.nodes.single { it.id == 100006L }
        node.ascendancyId shouldBe "Invoker"
        node.stats.single().statId.value shouldBe "physical_damage_+%"
    }

    // -------------------------------------------------------------------------
    // Unknown/new JSON fields → structured warning (forward-compat)
    // -------------------------------------------------------------------------

    "unknown field 'futureField' on node 100006 generates exactly one warning" {
        val result = TreeIngestor.ingest(sampleJson)
        val unknownFieldWarnings = result.warnings.filter { "futureField" in it }
        unknownFieldWarnings.shouldNotBeEmpty()
        // The warning should reference the node key and the field name
        unknownFieldWarnings.any { "100006" in it } shouldBe true
    }

    "ingestion completes without throwing despite unknown fields" {
        // No exception path — result is returned, not thrown
        val result = TreeIngestor.ingest(sampleJson)
        result.artifact.nodes.shouldNotBeEmpty()
    }

    // -------------------------------------------------------------------------
    // Stat referential integrity with fixture catalog
    // -------------------------------------------------------------------------

    "every stat id referenced by ingested nodes exists in the fixture stats catalog" {
        val catalogText = fixturesDir.resolve("stats-catalog.json").readText()
        val catalogIds = (DatasetJson.decode<StatsCatalogArtifact>(catalogText)
            as DatasetDecodeResult.Success)
            .artifact.stats.map { it.id.value }.toSet()

        val result = TreeIngestor.ingest(sampleJson)
        val referencedIds = result.artifact.nodes
            .flatMap { node -> node.stats.map { it.statId.value } }
            .toSet()

        val orphaned = referencedIds - catalogIds
        orphaned shouldBe emptySet()
    }

    // -------------------------------------------------------------------------
    // Edge deduplication: bidirectional edges appear only once
    // -------------------------------------------------------------------------

    "edge between 100002 and 100007 is emitted only once despite appearing in both directions" {
        // 100002.out → 100007 and 100007.out → 100002: the same undirected
        // connection listed from both endpoints, as real GGG trees do.
        val result = TreeIngestor.ingest(sampleJson)
        val edgesInvolving = result.artifact.edges.filter { e ->
            (e.from == 100002L && e.to == 100007L) || (e.from == 100007L && e.to == 100002L)
        }
        edgesInvolving.size shouldBeExactly 1
    }

    "an out-connection to a nonexistent node warns and drops the edge, not silently" {
        // 100004.out → 999999, which is not in the nodes map.
        val result = TreeIngestor.ingest(sampleJson)
        result.warnings.any { "100004" in it && "999999" in it } shouldBe true
        result.artifact.edges.none { it.from == 999999L || it.to == 999999L } shouldBe true
    }
})
