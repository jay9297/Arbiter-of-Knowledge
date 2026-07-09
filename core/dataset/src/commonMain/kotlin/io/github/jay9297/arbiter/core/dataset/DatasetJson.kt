package io.github.jay9297.arbiter.core.dataset

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/**
 * Outcome of decoding a dataset artifact file. Schema-version mismatch is a
 * typed value, not an exception: consumers must be able to refuse a mismatched
 * dataset gracefully (P0-2 hard rule).
 */
sealed interface DatasetDecodeResult<out T> {

    /** The file decoded cleanly at the expected schema version. */
    data class Success<T>(val artifact: T) : DatasetDecodeResult<T>

    /** The file could not be used. */
    sealed interface Failure : DatasetDecodeResult<Nothing> {

        /** The file declares a different schema version than this code reads — refuse rather than misread. */
        data class SchemaMismatch(val expected: Int, val actual: Int) : Failure

        /** The file is not valid JSON for the artifact (including a missing `schemaVersion` field). */
        data class Malformed(val message: String) : Failure
    }
}

/**
 * The single JSON codec for dataset artifacts.
 *
 * Decoding is **strict**: unknown keys fail, so schema drift surfaces as an
 * error instead of silent data loss. The schema version is probed leniently
 * first, so a version mismatch is reported as
 * [DatasetDecodeResult.Failure.SchemaMismatch] even when the rest of the file
 * would not parse under the current models.
 */
object DatasetJson {

    /** Strict format used for artifact encode/decode; pretty-printed for diffable fixtures and pipeline output. */
    val format: Json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        // Always write defaulted fields — schemaVersion in particular must be
        // present in every emitted file, and explicit files diff better.
        encodeDefaults = true
    }

    /** Lenient format used only to read the `schemaVersion` field ahead of full decoding. */
    private val probeFormat: Json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class SchemaVersionProbe(val schemaVersion: Int)

    /** Encodes [artifact] with the strict, pretty-printing [format]. */
    fun <T : DatasetArtifact> encode(serializer: KSerializer<T>, artifact: T): String =
        format.encodeToString(serializer, artifact)

    /**
     * Decodes one artifact file, returning a typed result instead of throwing:
     * wrong schema version → [DatasetDecodeResult.Failure.SchemaMismatch];
     * anything unparseable → [DatasetDecodeResult.Failure.Malformed].
     */
    fun <T : DatasetArtifact> decode(serializer: KSerializer<T>, text: String): DatasetDecodeResult<T> {
        val probe = try {
            probeFormat.decodeFromString(SchemaVersionProbe.serializer(), text)
        } catch (e: SerializationException) {
            return DatasetDecodeResult.Failure.Malformed(e.message ?: "not a dataset artifact")
        }
        if (probe.schemaVersion != DatasetSchema.VERSION) {
            return DatasetDecodeResult.Failure.SchemaMismatch(
                expected = DatasetSchema.VERSION,
                actual = probe.schemaVersion,
            )
        }
        return try {
            DatasetDecodeResult.Success(format.decodeFromString(serializer, text))
        } catch (e: SerializationException) {
            DatasetDecodeResult.Failure.Malformed(e.message ?: "invalid artifact JSON")
        } catch (e: IllegalArgumentException) {
            // Model invariants (e.g. blank StatId) reject during construction.
            DatasetDecodeResult.Failure.Malformed(e.message ?: "artifact violates a model invariant")
        }
    }

    /** Reified convenience over [decode]. */
    inline fun <reified T : DatasetArtifact> decode(text: String): DatasetDecodeResult<T> =
        decode(format.serializersModule.serializer<T>(), text)

    /** Reified convenience over [encode]. */
    inline fun <reified T : DatasetArtifact> encode(artifact: T): String =
        encode(format.serializersModule.serializer<T>(), artifact)
}
