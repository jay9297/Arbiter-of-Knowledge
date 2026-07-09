package io.github.jay9297.arbiter.pipeline.extract

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readBytes

/**
 * Stopgap [BundleExtractor] that shells out to `bun_extract_file` from
 * zao/ooz — the same tool Path of Building (PoE2) uses for its data exports,
 * which makes it the reference implementation the spike's hash comparison is
 * measured against.
 *
 * CLI contract (zao/ooz `bun_extract_file.cpp`):
 * - `bun_extract_file list-files <ggpk-or-install-dir>`
 * - `bun_extract_file extract-files <ggpk-or-install-dir> <out-dir> <paths...>`
 *
 * Extracted files are written lowercased (post-3.21.2 indices no longer store
 * case). Unlike [IndexBundleExtractor], this also works with a standalone
 * client's `Content.ggpk`.
 */
class BunExtractFileTool(
    private val toolPath: Path,
    private val installDir: Path,
    private val runner: ProcessRunner = ProcessRunner.system(),
) : BundleExtractor {

    override fun listPaths(): List<String> {
        val result = run("list-files", installDir.toString())
        return result.stdout.lineSequence().filter { it.isNotBlank() }.toList()
    }

    override fun extract(gamePath: String): ByteArray {
        val outDir = Files.createTempDirectory("arbiter-extract")
        try {
            run("extract-files", installDir.toString(), outDir.toString(), gamePath)
            val extracted = outDir.resolve(gamePath.lowercase())
            if (!extracted.exists()) {
                throw ExtractionException(
                    "bun_extract_file reported success but did not produce $gamePath"
                )
            }
            return extracted.readBytes()
        } finally {
            outDir.toFile().deleteRecursively()
        }
    }

    private fun run(vararg args: String): ProcessResult {
        val command = listOf(toolPath.toString()) + args
        val result = try {
            runner.run(command)
        } catch (e: Exception) {
            throw ExtractionException("Failed to launch ${command.joinToString(" ")}", e)
        }
        if (result.exitCode != 0) {
            throw ExtractionException(
                "bun_extract_file failed (exit ${result.exitCode}): ${result.stderr.trim()}"
            )
        }
        return result
    }
}

data class ProcessResult(val exitCode: Int, val stdout: String, val stderr: String)

/** Seam for testing [BunExtractFileTool] without a real binary. */
fun interface ProcessRunner {
    fun run(command: List<String>): ProcessResult

    companion object {
        fun system(): ProcessRunner = ProcessRunner { command ->
            val process = ProcessBuilder(command).start()
            val stdout = process.inputStream.bufferedReader().readText()
            val stderr = process.errorStream.bufferedReader().readText()
            val exit = process.waitFor()
            ProcessResult(exit, stdout, stderr)
        }
    }
}
