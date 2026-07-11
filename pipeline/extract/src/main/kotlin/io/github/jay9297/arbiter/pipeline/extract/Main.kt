package io.github.jay9297.arbiter.pipeline.extract

import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeBytes
import kotlin.system.exitProcess

private const val USAGE = """
Extract named files from a local Path of Exile 2 install.

Usage:
  extract --install <poe2-install-dir> --out <output-dir> [options] <game-path>...
  extract --install <poe2-install-dir> --list [options]

Options:
  --install <dir>   PoE2 install root (or its Bundles2 directory)
  --out <dir>       Directory to write extracted files into (path structure preserved)
  --list            List all virtual paths in the index instead of extracting
  --libooz <path>   Path to the libooz shared library (default: ${'$'}ARBITER_LIBOOZ or system lookup)
  --tool <path>     Use the external bun_extract_file binary instead of the in-process extractor

Example:
  extract --install "C:/Games/Path of Exile 2" --out ./extracted data/stats.datc64 data/mods.datc64

Each extracted file's SHA-256 is printed so results can be hash-compared
against a reference extraction (see docs/spikes/P0-4-bundle-extraction.md).
"""

fun main(args: Array<String>) {
    val options = mutableMapOf<String, String>()
    val gamePaths = mutableListOf<String>()
    var list = false

    var i = 0
    while (i < args.size) {
        when (val arg = args[i]) {
            "--install", "--out", "--libooz", "--tool" -> {
                if (i + 1 >= args.size) usageError("Missing value for $arg")
                options[arg] = args[++i]
            }
            "--list" -> list = true
            "--help", "-h" -> { println(USAGE); return }
            else -> {
                if (arg.startsWith("--")) usageError("Unknown option $arg")
                gamePaths += arg
            }
        }
        i++
    }

    val installDir = options["--install"]?.let(::Path) ?: usageError("--install is required")
    if (!list && gamePaths.isEmpty()) usageError("Nothing to do: pass game paths or --list")
    val outDir = if (list) null else options["--out"]?.let(::Path) ?: usageError("--out is required")

    val extractor = createExtractor(options, installDir)

    extractor.use {
        if (list) {
            it.listPaths().forEach(::println)
            return
        }

        var failures = 0
        for (gamePath in gamePaths) {
            try {
                val bytes = it.extract(gamePath)
                val target = outDir!!.resolve(gamePath.lowercase())
                target.parent?.createDirectories()
                target.writeBytes(bytes)
                println("wrote $target (${bytes.size} bytes, sha256=${sha256(bytes)})")
            } catch (e: ExtractionException) {
                System.err.println("error: $gamePath: ${e.message}")
                failures++
            }
        }
        if (failures > 0) exitProcess(1)
    }
}

private fun createExtractor(options: Map<String, String>, installDir: Path): BundleExtractor {
    options["--tool"]?.let { tool ->
        return BunExtractFileTool(Path(tool), installDir)
    }
    val bundlesDir = IndexBundleExtractor.locateBundlesDir(installDir)
    return IndexBundleExtractor(bundlesDir, OozDecompressor(options["--libooz"]))
}

private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

private fun usageError(message: String): Nothing {
    System.err.println("error: $message")
    System.err.println(USAGE)
    exitProcess(2)
}
