package com.lynxlock.app.data.importer

import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Extracts paragraph text from word/document.xml without Apache POI. */
internal class DocxTextExtractor(
    private val parserFactory: XmlParserFactory = AndroidXmlParserFactory,
    private val maxXmlEntryBytes: Long = MAX_XML_ENTRY_BYTES,
) {
    fun extract(input: InputStream): String {
        val zip = ZipInputStream(BufferedInputStream(input))
        try {
            while (true) {
                val entry = try {
                    zip.nextEntry
                } catch (error: FileTooLargeException) {
                    throw error
                } catch (error: IOException) {
                    throw ArchiveFormatException("Could not read the DOCX archive.", error)
                } ?: break
                if (!entry.isDirectory && entry.name == DOCUMENT_ENTRY) {
                    val limited = LimitedInputStream(zip, maxXmlEntryBytes)
                    return try {
                        XmlTextScanner.readText(limited, parserFactory)
                    } catch (error: FileTooLargeException) {
                        throw ArchiveFormatException("The document contains too much text to import safely.", error)
                    } catch (error: Exception) {
                        throw ArchiveFormatException("The document XML is not valid.", error)
                    }
                }
                zip.closeEntry()
            }
        } finally {
            runCatching { zip.close() }
        }
        throw ArchiveFormatException("The DOCX file has no word/document.xml entry.")
    }

    companion object {
        const val DOCUMENT_ENTRY = "word/document.xml"
        const val MAX_XML_ENTRY_BYTES = 16L * 1024 * 1024
    }
}
