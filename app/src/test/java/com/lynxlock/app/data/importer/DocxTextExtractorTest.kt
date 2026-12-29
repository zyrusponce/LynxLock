package com.lynxlock.app.data.importer

import com.lynxlock.app.data.parser.VerbatimReviewerParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxTextExtractorTest {

    private val extractor = DocxTextExtractor(parserFactory = XmlParserFactory { KXmlParser() })

    @Test
    fun extractsRunsAndParagraphBreaksFromDocumentXml() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:r><w:t>INNER JOIN</w:t></w:r>
                  <w:r><w:t xml:space="preserve"> - Returns only matching rows.</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:t>LEFT JOIN: Returns every left row.</w:t></w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val text = extractor.extract(ByteArrayInputStream(zipOf("word/document.xml" to xml)))

        assertEquals(
            "INNER JOIN - Returns only matching rows.\nLEFT JOIN: Returns every left row.\n",
            text,
        )
        val items = VerbatimReviewerParser.parse(ExtractedTextCleaner.clean(text))
        assertEquals(2, items.size)
        assertEquals("INNER JOIN", items[0].prompt)
        assertEquals("Returns only matching rows.", items[0].exactAnswer)
    }

    @Test
    fun rejectsArchiveWithoutDocumentXml() {
        val bytes = zipOf("word/styles.xml" to "<styles/>")
        assertThrows(ArchiveFormatException::class.java) {
            extractor.extract(ByteArrayInputStream(bytes))
        }
    }

    @Test
    fun rejectsOversizedDocumentXmlEntry() {
        val xml = "<w:document><w:body><w:p><w:r><w:t>${"x".repeat(500)}</w:t></w:r></w:p></w:body></w:document>"
        val tinyLimitExtractor = DocxTextExtractor(
            parserFactory = XmlParserFactory { KXmlParser() },
            maxXmlEntryBytes = 64,
        )
        assertThrows(ArchiveFormatException::class.java) {
            tinyLimitExtractor.extract(ByteArrayInputStream(zipOf("word/document.xml" to xml)))
        }
    }

    companion object {
        fun zipOf(vararg entries: Pair<String, String>): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                entries.forEach { (name, content) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            return out.toByteArray()
        }
    }
}
