package io.github.jay9297.arbiter.pipeline.ingest

import io.github.jay9297.arbiter.core.dataset.DatasetJson
import io.github.jay9297.arbiter.core.dataset.DatasetSchema
import java.io.File

fun banner(): String =
    "Arbiter of Knowledge — ingest pipeline (stub, dataset schema v${DatasetSchema.VERSION})"

fun main(args: Array<String>) {
    println(banner())
    when (args.firstOrNull()) {
        null, "--help", "-h" -> printUsage()
        "ingest-tree" -> runTreeIngest(args.drop(1))
        else -> {
            System.err.println("Unknown command: ${args[0]}")
            System.err.println("Run with --help to see available commands.")
            System.exit(1)
        }
    }
}

private fun printUsage() {
    println(
        """
        Usage: arbiter-ingest <command> [options]

        Commands:
          ingest-tree   Convert a GGG passive-tree JSON file into a tree artifact.
                        Options:
                          --input  <path>   Path to the GGG tree JSON file (required)
                          --output <path>   Where to write the tree artifact JSON (required)
        """.trimIndent(),
    )
}

private fun runTreeIngest(args: List<String>) {
    val opts = parseArgs(args)
    val inputPath = opts["input"] ?: run {
        System.err.println("ingest-tree: --input is required")
        System.exit(1)
        return
    }
    val outputPath = opts["output"] ?: run {
        System.err.println("ingest-tree: --output is required")
        System.exit(1)
        return
    }

    val inputText = File(inputPath).readText()
    val result = TreeIngestor.ingest(inputText)

    for (warning in result.warnings) {
        System.err.println("[WARN] $warning")
    }

    File(outputPath).writeText(DatasetJson.encode(result.artifact))

    println(
        "ingest-tree: ${result.stats.outputNodeCount} nodes " +
            "(${result.stats.ascendancyNodeCount} ascendancy), " +
            "${result.stats.edgeCount} edges → $outputPath",
    )
    if (result.stats.outputNodeCount != result.stats.inputNodeCount) {
        System.err.println(
            "[WARN] ${result.stats.inputNodeCount - result.stats.outputNodeCount} node(s) " +
                "were skipped — see warnings above",
        )
    }
    if (result.warnings.isNotEmpty()) {
        println("${result.stats.warningCount} warning(s) emitted to stderr")
    }
}

private fun parseArgs(args: List<String>): Map<String, String> {
    val map = mutableMapOf<String, String>()
    var i = 0
    while (i < args.size) {
        val key = args[i]
        if (key.startsWith("--") && i + 1 < args.size) {
            map[key.removePrefix("--")] = args[i + 1]
            i += 2
        } else {
            i++
        }
    }
    return map
}
