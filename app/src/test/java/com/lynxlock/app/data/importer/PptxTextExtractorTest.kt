package com.lynxlock.app.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.ByteArrayInputStream

class PptxTextExtractorTest {

    private val extractor = PptxTextExtractor(parserFactory = XmlParserFactory { KXmlParser() })

    @Test
    fun extractsSlidesInNumericOrder() {
        val slide = { text: String ->
            """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                       xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree><p:sp><p:txBody>
                    <a:p><a:r><a:t>$text</a:t></a:r></a:p>
                    <a:p><a:r><a:t>Detail for $text</a:t></a:r></a:p>
                  </p:txBody></p:sp></p:spTree></p:cSld>
                </p:sld>
            """.trimIndent()
        }
        val bytes = DocxTextExtractorTest.zipOf(
            "ppt/slides/slide10.xml" to slide("Ten"),
            "ppt/slides/slide2.xml" to slide("Two"),
            "ppt/slides/slide1.xml" to slide("One"),
            "ppt/slides/_rels/slide1.xml.rels" to "<Relationships/>",
        )

        val text = extractor.extract(ByteArrayInputStream(bytes))

        assertEquals(
            "One\nDetail for One\n\nTwo\nDetail for Two\n\nTen\nDetail for Ten",
            text,
        )
    }

    @Test
    fun rejectsPresentationWithoutSlides() {
        val bytes = DocxTextExtractorTest.zipOf("ppt/presentation.xml" to "<p:presentation/>")
        assertThrows(ArchiveFormatException::class.java) {
            extractor.extract(ByteArrayInputStream(bytes))
        }
    }
}
