package com.lynxlock.app.data.share

import com.lynxlock.app.ui.model.CHUNK_SIZE_OPTIONS
import com.lynxlock.app.ui.model.Reviewer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

@Serializable
data class ReviewerShareItem(
    val prompt: String,
    val exactAnswer: String,
    val alternateAnswers: List<String> = emptyList(),
    val difficulty: Int = 1,
)

@Serializable
data class ReviewerShareChunk(
    val orderIndex: Int = 0,
    val items: List<ReviewerShareItem>,
)

@Serializable
data class ReviewerSharePayload(
    val schemaVersion: Int = ReviewerShareCodec.SCHEMA_VERSION,
    val title: String,
    val chunkSize: Int = 7,
    val chunks: List<ReviewerShareChunk>,
)

/**
 * Versioned offline sharing format (schemaVersion = 1). One payload holds a reviewer with its
 * chunks and recall items; a JSON array of payloads exports several reviewers at once.
 */
object ReviewerShareCodec {

    const val SCHEMA_VERSION = 1
    const val MAX_PAYLOAD_CHARS = 2_000_000
    const val MAX_ITEMS_PER_REVIEWER = 5_000

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(payload: ReviewerSharePayload): String = json.encodeToString(payload)

    fun encodeAll(payloads: List<ReviewerSharePayload>): String = json.encodeToString(payloads)

    /** Encodes UI reviewers (from Room state) preserving their chunk order. */
    fun encodeReviewers(reviewers: List<Reviewer>): String =
        encodeAll(reviewers.map { reviewer -> reviewer.toSharePayload() })

    fun decode(raw: String): ReviewerSharePayload {
        val payloads = parsePayloads(raw)
        if (payloads.size != 1) {
            throw IllegalArgumentException("The JSON must contain exactly one reviewer.")
        }
        return payloads.single()
    }

    fun decodeAll(raw: String): List<ReviewerSharePayload> = parsePayloads(raw)

    fun Reviewer.toSharePayload(): ReviewerSharePayload = ReviewerSharePayload(
        schemaVersion = SCHEMA_VERSION,
        title = title.trim(),
        chunkSize = if (chunkSize in CHUNK_SIZE_OPTIONS) chunkSize else 7,
        chunks = chunks.mapIndexed { position, chunk ->
            ReviewerShareChunk(
                orderIndex = chunk.index.takeIf { it >= 0 } ?: position,
                items = chunk.items.map { item ->
                    ReviewerShareItem(prompt = item.term, exactAnswer = item.definition)
                },
            )
        },
    )

    private fun parsePayloads(raw: String): List<ReviewerSharePayload> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Paste a reviewer JSON export first.")
        }
        if (trimmed.length > MAX_PAYLOAD_CHARS) {
            throw IllegalArgumentException("That reviewer JSON is too large to import.")
        }
        val root = try {
            json.parseToJsonElement(trimmed)
        } catch (error: SerializationException) {
            throw IllegalArgumentException("That text is not a valid LynxLock reviewer export.")
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("That text is not a valid LynxLock reviewer export.")
        }

        val elements: List<JsonElement> = when (root) {
            is JsonObject -> listOf(root)
            is JsonArray -> root.toList()
            else -> throw IllegalArgumentException("That text is not a valid LynxLock reviewer export.")
        }
        if (elements.isEmpty()) {
            throw IllegalArgumentException("The JSON does not contain any reviewers.")
        }
        return elements.mapIndexed { index, element -> parseSingle(element, index) }
    }

    private fun parseSingle(element: JsonElement, index: Int): ReviewerSharePayload {
        if (element !is JsonObject) {
            throw IllegalArgumentException("Reviewer ${index + 1} is not a JSON object.")
        }
        val payload = try {
            json.decodeFromJsonElement<ReviewerSharePayload>(element)
        } catch (error: SerializationException) {
            throw IllegalArgumentException("That text is not a valid LynxLock reviewer export.")
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("That text is not a valid LynxLock reviewer export.")
        }
        return validate(payload)
    }

    private fun validate(payload: ReviewerSharePayload): ReviewerSharePayload {
        if (payload.schemaVersion != SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Unsupported reviewer schema version ${payload.schemaVersion}. This build reads version $SCHEMA_VERSION."
            )
        }
        val title = payload.title.trim()
        if (title.isEmpty()) {
            throw IllegalArgumentException("A reviewer in the JSON has no title.")
        }
        val chunkSize = if (payload.chunkSize in CHUNK_SIZE_OPTIONS) payload.chunkSize else 7
        var totalItems = 0
        val cleanChunks = payload.chunks.mapIndexedNotNull { position, chunk ->
            val items = chunk.items.mapNotNull { item ->
                val prompt = item.prompt.trim()
                val answer = item.exactAnswer.trim()
                if (prompt.isEmpty() || answer.isEmpty()) {
                    null
                } else {
                    ReviewerShareItem(
                        prompt = prompt,
                        exactAnswer = answer,
                        alternateAnswers = item.alternateAnswers.map { it.trim() }.filter { it.isNotEmpty() },
                        difficulty = item.difficulty.coerceIn(1, 5),
                    )
                }
            }
            totalItems += items.size
            if (totalItems > MAX_ITEMS_PER_REVIEWER) {
                throw IllegalArgumentException(
                    "Reviewer \"$title\" has too many items (max $MAX_ITEMS_PER_REVIEWER)."
                )
            }
            if (items.isEmpty()) {
                null
            } else {
                ReviewerShareChunk(
                    orderIndex = chunk.orderIndex.takeIf { it >= 0 } ?: position,
                    items = items,
                )
            }
        }
        if (cleanChunks.isEmpty()) {
            throw IllegalArgumentException("Reviewer \"$title\" has no valid term and definition pairs.")
        }
        return ReviewerSharePayload(
            schemaVersion = SCHEMA_VERSION,
            title = title,
            chunkSize = chunkSize,
            chunks = cleanChunks,
        )
    }
}
