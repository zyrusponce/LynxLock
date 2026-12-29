package com.lynxlock.app.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtractedTextCleanerTest {

    @Test
    fun removesPageMarkersAndCollapsesBlankLines() {
        val raw = "Page 1 of 12\r\nPrimary Key - Uniquely identifies each row.\r\n\r\n\r\n" +
            "Page 2 of 12\r\nForeign Key - References another table.\r\n\r\n"

        assertEquals(
            "Primary Key - Uniquely identifies each row.\n\nForeign Key - References another table.",
            ExtractedTextCleaner.clean(raw),
        )
    }

    @Test
    fun repairsWrappedDefinitionLinesWithoutChangingWords() {
        val raw = "INNER JOIN - Returns only the rows where the join condition matches in both tables\n" +
            "and keeps only matching columns.\n" +
            "LEFT JOIN - Returns every left row."

        assertEquals(
            "INNER JOIN - Returns only the rows where the join condition matches in both tables " +
                "and keeps only matching columns.\n" +
                "LEFT JOIN - Returns every left row.",
            ExtractedTextCleaner.clean(raw),
        )
    }

    @Test
    fun keepsAlternatingTermAndDefinitionLinesSeparate() {
        val raw = "Primary Key\nuniquely identifies each row.\nForeign Key\nreferences another table."

        assertEquals(raw, ExtractedTextCleaner.clean(raw))
    }

    @Test
    fun keepsPunctuationAndReturnsEmptyForPageMarkersOnly() {
        assertEquals("Term: Definition.", ExtractedTextCleaner.clean("  Term: Definition.  ").trim())
        assertTrue(ExtractedTextCleaner.clean("Page 1 of 3\n\nPage 2 of 3\n").isEmpty())
    }
}
