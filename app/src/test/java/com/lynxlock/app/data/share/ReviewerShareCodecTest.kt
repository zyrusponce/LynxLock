package com.lynxlock.app.data.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ReviewerShareCodecTest {

    private fun samplePayload(title: String = "NCM 112 — Fluids") = ReviewerSharePayload(
        schemaVersion = 1,
        title = title,
        chunkSize = 7,
        chunks = listOf(
            ReviewerShareChunk(
                orderIndex = 0,
                items = listOf(
                    ReviewerShareItem(prompt = "Osmosis", exactAnswer = "Water moves across a membrane."),
                    ReviewerShareItem(
                        prompt = "Diffusion",
                        exactAnswer = "Particles spread from high to low concentration.",
                        alternateAnswers = listOf("Passive movement down a gradient"),
                        difficulty = 2,
                    ),
                ),
            ),
        ),
    )

    @Test
    fun roundTripsSingleReviewerWithChunksAndItems() {
        val payload = samplePayload()
        val decoded = ReviewerShareCodec.decode(ReviewerShareCodec.encode(payload))

        assertEquals(payload, decoded)
        assertEquals(1, decoded.schemaVersion)
        assertEquals(2, decoded.chunks.first().items.size)
    }

    @Test
    fun roundTripsMultipleReviewers() {
        val payloads = listOf(samplePayload("Deck A"), samplePayload("Deck B"))
        val decoded = ReviewerShareCodec.decodeAll(ReviewerShareCodec.encodeAll(payloads))

        assertEquals(2, decoded.size)
        assertEquals(listOf("Deck A", "Deck B"), decoded.map { it.title })
    }

    @Test
    fun rejectsUnknownSchemaVersion() {
        val json = ReviewerShareCodec.encode(samplePayload()).replace("\"schemaVersion\":1", "\"schemaVersion\":2")
        assertRejected(json, "schema version")
    }

    @Test
    fun rejectsEmptyItemsAndEmptyChunks() {
        val noItems = """{"schemaVersion":1,"title":"Empty","chunkSize":7,"chunks":[]}"""
        assertRejected(noItems, "no valid term")

        val blankItems = """{"schemaVersion":1,"title":"Blank","chunkSize":7,"chunks":[{"orderIndex":0,"items":[{"prompt":" ","exactAnswer":""}]}]}"""
        assertRejected(blankItems, "no valid term")

        val missingTitle = """{"schemaVersion":1,"title":"   ","chunkSize":7,"chunks":[{"orderIndex":0,"items":[{"prompt":"A","exactAnswer":"B"}]}]}"""
        assertRejected(missingTitle, "title")
    }

    @Test
    fun rejectsMalformedAndOversizedJson() {
        assertRejected("not json at all", "valid LynxLock reviewer export")
        assertRejected("", "Paste")

        val oversized = "{\"schemaVersion\":1,\"title\":\"" +
            "a".repeat(ReviewerShareCodec.MAX_PAYLOAD_CHARS) + "\"}"
        assertRejected(oversized, "too large")
    }

    private fun assertRejected(raw: String, expectedFragment: String) {
        try {
            ReviewerShareCodec.decodeAll(raw)
            fail("Expected IllegalArgumentException for: $raw")
        } catch (error: IllegalArgumentException) {
            assertTrue(
                "Message '${error.message}' should contain '$expectedFragment'",
                error.message.orEmpty().contains(expectedFragment, ignoreCase = true),
            )
        }
    }
}
