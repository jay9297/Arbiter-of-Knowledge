package io.github.jay9297.arbiter.pipeline.extract

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class MurmurHash64ASpec : FunSpec({

    context("hash") {
        // Expected values generated with an independent Python port of the
        // canonical MurmurHash64A C implementation (seed 0x1337b33f).
        val vectors = mapOf(
            "" to 0xf42a94e69cff42feuL.toLong(),
            "a" to 0xf8d232a19e90f23cuL.toLong(),
            "data" to 0x4c966f26e5a9161buL.toLong(),
            "data/stats.datc64" to 0x50915701cc2396d8uL.toLong(),
            "12345678" to 0xb56784a5fc980741uL.toLong(), // exactly one 8-byte block
            "1234567812345678" to 0xe12f2b68b72f18d9uL.toLong(), // two blocks, no tail
            "metadata/statdescriptions/stat_descriptions.csd" to 0x93faffffd08ffaf1uL.toLong(),
        )

        vectors.forEach { (input, expected) ->
            test("hash(\"$input\")") {
                MurmurHash64A.hash(input.encodeToByteArray()) shouldBe expected
            }
        }
    }

    context("hashPath") {
        test("lowercases ASCII") {
            MurmurHash64A.hashPath("Data/Stats.DATC64") shouldBe
                MurmurHash64A.hashPath("data/stats.datc64")
        }

        test("strips trailing slashes") {
            MurmurHash64A.hashPath("data/") shouldBe MurmurHash64A.hashPath("data")
            MurmurHash64A.hashPath("data//") shouldBe MurmurHash64A.hashPath("data")
        }

        test("empty path hashes the empty string") {
            MurmurHash64A.hashPath("") shouldBe MurmurHash64A.hash(ByteArray(0))
        }
    }

    context("recoverSeed") {
        test("inverts the finalizer for the default seed") {
            val rootHash = MurmurHash64A.hash(ByteArray(0), MurmurHash64A.DEFAULT_SEED)
            MurmurHash64A.recoverSeed(rootHash) shouldBe MurmurHash64A.DEFAULT_SEED
        }

        test("inverts the finalizer for arbitrary seeds") {
            val seeds = listOf(0L, 1L, -1L, 0x123456789abcdefL, Long.MIN_VALUE, 0x1eefdeadbeefL)
            for (seed in seeds) {
                val rootHash = MurmurHash64A.hash(ByteArray(0), seed)
                MurmurHash64A.recoverSeed(rootHash) shouldBe seed
            }
        }
    }
})
