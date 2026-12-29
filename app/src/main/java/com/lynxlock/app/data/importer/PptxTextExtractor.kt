package com.lynxlock.app.data.importer

import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Extracts slide text in numeric slide order from ppt/slides/slideN.xml entries. */
internal class PptxTextExtractor(
    private val parserFactory: XmlParserFactory = AndroidXmlParserFactory,
    private val maxSlideXmlBytes: Long = MAX_SLIDE_XML_BYTES,
    private val maxTotalSlideXmlBytes: Long = MAX_TOTAL_SLIDE_XML_BYTES,
) {
    fun extract(input: InputStream): String {
        val slides = sortedMapOf<Int, ByteArray>()
        var totalBytes = 0L
        val zip = ZipInputStream(BufferedInputStream(input))
        try {
            while (true) {
                val entry = try {
                    zip.nextEntry
                } catch (error: FileTooLargeException) {
                    throw error
                } catch (error: IOException) {
                    throw ArchiveFormatException("Could not read the PPTX archive.", error)
                } ?: break
                val slideNumber = slideNumber(entry.name)
                if (slideNumber != null && !entry.isDirectory) {
                    val bytes = readBounded(zip, maxSlideXmlBytes)
                    totalBytes += bytes.size
                    if (totalBytes > maxTotalSlideXmlBytes) {
                        throw ArchiveFormatException("The presentation contains too much slide text to import safely.")
                    }
                    slides[slideNumber] = bytes
                }
                zip.closeEntry()
            }
        } finally {
            runCatching { zip.close() }
        }
        if (slides.isEmpty()) throw ArchiveFormatException("The PPTX file has no slides.")
        return slides.values.mapIndexed { position, bytes ->
            try {
                XmlTextScanner.readText(ByteArrayInputStream(bytes), parserFactory).trim()
            } catch (error: Exception) {
                throw ArchiveFormatException("Slide ${position + 1} is not valid XML.", error)
            }
        }.filter { it.isNotEmpty() }.joinToString("\n\n")
    }

    private fun readBounded(input: InputStream, limit: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var count = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            count += read
            if (count > limit) throw ArchiveFormatException("A slide is too large to import safely.")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun slideNumber(name: String): Int? =
        SLIDE_ENTRY_REGEX.matchEntire(name)?.groupValues?.getOrNull(1)?.toIntOrNull()

    companion object {
        private val SLIDE_ENTRY_REGEX = Regex("""^ppt/slides/slide(\d+)\.xml$""")
        const val MAX_SLIDE_XML_BYTES = 4L * 1024 * 1024
        const val MAX_TOTAL_SLIDE_XML_BYTES = 32L * 1024 * 1024
    }
}
