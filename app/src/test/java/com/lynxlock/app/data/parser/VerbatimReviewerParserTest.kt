package com.lynxlock.app.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerbatimReviewerParserTest {

    @Test
    fun parsesAllDelimitedFormatsWithoutChangingWording() {
        val raw = listOf(
            "INNER JOIN - Returns only matching rows.",
            "LEFT JOIN – Returns all left rows.",
            "RIGHT JOIN — Returns all right rows.",
            "CROSS JOIN: Returns every pairing.",
            "GROUP BY\tGroups rows with the same values.",
        ).joinToString("\n")

        val items = VerbatimReviewerParser.parse(raw)

        assertEquals(5, items.size)
        assertEquals("INNER JOIN", items[0].prompt)
        assertEquals("Returns only matching rows.", items[0].exactAnswer)
        assertEquals("LEFT JOIN", items[1].prompt)
        assertEquals("Returns all left rows.", items[1].exactAnswer)
        assertEquals("RIGHT JOIN", items[2].prompt)
        assertEquals("Returns all right rows.", items[2].exactAnswer)
        assertEquals("CROSS JOIN", items[3].prompt)
        assertEquals("Returns every pairing.", items[3].exactAnswer)
        assertEquals("GROUP BY", items[4].prompt)
        assertEquals("Groups rows with the same values.", items[4].exactAnswer)
    }

    @Test
    fun fallsBackToAlternatingLinePairs() {
        val raw = "Primary Key\nUniquely identifies each row.\nForeign Key\nReferences another table."

        val items = VerbatimReviewerParser.parse(raw)

        assertEquals(2, items.size)
        assertEquals(ParsedRecallItem("Primary Key", "Uniquely identifies each row."), items[0])
        assertEquals(ParsedRecallItem("Foreign Key", "References another table."), items[1])
    }

    @Test
    fun fallsBackToBlankLineBlocks() {
        val raw = "Primary Key\nA column that uniquely identifies\n each row.\n\nForeign Key\nA column that references a primary key."

        val items = VerbatimReviewerParser.parse(raw)

        assertEquals(2, items.size)
        assertEquals("Primary Key", items[0].prompt)
        assertEquals("A column that uniquely identifies each row.", items[0].exactAnswer)
        assertEquals("Foreign Key", items[1].prompt)
    }

    @Test
    fun keepsContinuationLines() {
        val items = VerbatimReviewerParser.parse("Round Robin - Gives each process a fixed time quantum\nin circular order.")

        assertEquals(1, items.size)
        assertEquals("Gives each process a fixed time quantum in circular order.", items[0].exactAnswer)
    }

    @Test
    fun chunksDeterministically() {
        val items = (1..12).map { ParsedRecallItem("Term $it", "Answer $it") }

        assertEquals(listOf(5, 5, 2), VerbatimReviewerParser.chunk(items, 5).map { it.size })
        assertEquals(listOf(7, 5), VerbatimReviewerParser.chunk(items, 7).map { it.size })
        assertEquals(listOf(10, 2), VerbatimReviewerParser.chunk(items, 10).map { it.size })
        assertEquals(items, VerbatimReviewerParser.chunk(items, 5).flatten())
        assertTrue(VerbatimReviewerParser.parse("   \n\n  ").isEmpty())
    }
}
