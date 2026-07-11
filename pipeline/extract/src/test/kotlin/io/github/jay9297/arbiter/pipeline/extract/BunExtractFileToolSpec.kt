package io.github.jay9297.arbiter.pipeline.extract

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeBytes

class BunExtractFileToolSpec : FunSpec({

    val tool = Path("/opt/bun_extract_file")
    val install = Path("/games/poe2")

    test("extract invokes the documented CLI and reads the lowercased output") {
        val payload = byteArrayOf(1, 2, 3, 4)
        var seenCommand: List<String>? = null

        val runner = ProcessRunner { command ->
            seenCommand = command
            // bun_extract_file writes extracted paths lowercased into <out-dir>.
            val outDir = Path(command[3])
            val target = outDir.resolve("data/stats.datc64")
            target.parent.createDirectories()
            target.writeBytes(payload)
            ProcessResult(0, "", "")
        }

        val bytes = BunExtractFileTool(tool, install, runner).extract("Data/Stats.datc64")

        bytes shouldBe payload
        val command = seenCommand!!
        command[0] shouldBe tool.toString()
        command[1] shouldBe "extract-files"
        command[2] shouldBe install.toString()
        command[4] shouldBe "Data/Stats.datc64"
    }

    test("extract surfaces tool failures with stderr") {
        val runner = ProcessRunner { ProcessResult(1, "", "no such file in index") }

        val e = shouldThrow<ExtractionException> {
            BunExtractFileTool(tool, install, runner).extract("data/stats.datc64")
        }
        e.message shouldContain "no such file in index"
    }

    test("extract fails when the tool succeeds but produces nothing") {
        val runner = ProcessRunner { ProcessResult(0, "", "") }

        shouldThrow<ExtractionException> {
            BunExtractFileTool(tool, install, runner).extract("data/stats.datc64")
        }
    }

    test("listPaths parses one path per line") {
        val runner = ProcessRunner { command ->
            command[1] shouldBe "list-files"
            ProcessResult(0, "data/stats.datc64\ndata/mods.datc64\n\n", "")
        }

        BunExtractFileTool(tool, install, runner).listPaths() shouldBe
            listOf("data/stats.datc64", "data/mods.datc64")
    }
})
