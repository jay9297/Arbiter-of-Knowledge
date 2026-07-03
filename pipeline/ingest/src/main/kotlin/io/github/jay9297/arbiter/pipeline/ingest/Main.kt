package io.github.jay9297.arbiter.pipeline.ingest

import io.github.jay9297.arbiter.core.dataset.DatasetStub

/**
 * Stub CLI for the dataset ingest pipeline.
 *
 * Real behavior arrives with P0-3 (tree JSON ingestion), P0-4/P0-5 (game-file
 * extraction and .datc64 parsing), and P0-9 (orchestration). For now it only
 * proves the module wiring: a runnable JVM entry point that consumes a type
 * from :core:dataset.
 */
fun banner(): String =
    "Arbiter of Knowledge — ingest pipeline (stub, dataset schema v${DatasetStub.SCHEMA_VERSION})"

fun main(args: Array<String>) {
    println(banner())
    if (args.isNotEmpty()) {
        println("Arguments are not handled yet; received: ${args.joinToString(" ")}")
    }
    println("No ingest steps are implemented yet. See the Phase 0 epic: https://github.com/jay9297/Arbiter-of-Knowledge/issues/1")
}
