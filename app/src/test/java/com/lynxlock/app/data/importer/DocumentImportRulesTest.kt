package com.lynxlock.app.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentImportRulesTest {

    @Test
    fun rejectsLegacyOfficeFormatsByMimeOrExtension() {
        val byMime = DocumentImportRules.classify(DocumentImportRules.MIME_LEGACY_DOC, "notes.doc") as SourceClassification.Rejected
        assertEquals(ImportErrorCode.LEGACY_OFFICE_FORMAT, byMime.code)
        assertTrue(byMime.message.contains(".docx"))

        val byExtension = DocumentImportRules.classify("application/octet-stream", "old-slides.PPT") as SourceClassification.Rejected
        assertEquals(ImportErrorCode.LEGACY_OFFICE_FORMAT, byExtension.code)
        assertTrue(byExtension.message.contains(".pptx"))
    }

    @Test
    fun acceptsSupportedMimeTypesAndRejectsOthers() {
        assertEquals(
            SourceKind.PDF,
            (DocumentImportRules.classify(DocumentImportRules.MIME_PDF, "reviewer.pdf") as SourceClassification.Supported).kind,
        )
        assertEquals(
            SourceKind.DOCX,
            (DocumentImportRules.classify(DocumentImportRules.MIME_DOCX, null) as SourceClassification.Supported).kind,
        )
        assertEquals(
            SourceKind.PPTX,
            (DocumentImportRules.classify(DocumentImportRules.MIME_PPTX, null) as SourceClassification.Supported).kind,
        )
        assertEquals(
            SourceKind.IMAGE,
            (DocumentImportRules.classify(DocumentImportRules.MIME_WEBP, "scan.webp") as SourceClassification.Supported).kind,
        )
        assertEquals(
            SourceKind.TEXT,
            (DocumentImportRules.classify("text/plain", "notes.txt") as SourceClassification.Supported).kind,
        )
        assertEquals(
            SourceKind.TEXT,
            (DocumentImportRules.classify(DocumentImportRules.MIME_MARKDOWN, "notes.md") as SourceClassification.Supported).kind,
        )
        val zipFile = DocumentImportRules.classify("application/zip", "notes.zip") as SourceClassification.Rejected
        assertEquals(ImportErrorCode.UNSUPPORTED_MIME_TYPE, zipFile.code)
    }

    @Test
    fun enforcesSizeGuardrailsPerFileKind() {
        assertEquals(
            ImportErrorCode.FILE_TOO_LARGE,
            DocumentImportRules.checkSize(SourceKind.PDF, DocumentImportRules.MAX_DOCUMENT_BYTES + 1)?.code,
        )
        assertNull(DocumentImportRules.checkSize(SourceKind.DOCX, DocumentImportRules.MAX_DOCUMENT_BYTES))

        assertEquals(
            ImportErrorCode.FILE_TOO_LARGE,
            DocumentImportRules.checkSize(SourceKind.IMAGE, DocumentImportRules.MAX_IMAGE_BYTES + 1)?.code,
        )
        assertNull(DocumentImportRules.checkSize(SourceKind.IMAGE, DocumentImportRules.MAX_IMAGE_BYTES))
    }

    @Test
    fun returnsEmptyExtractedTextAsInvalidInput() {
        val result = DocumentImportRules.buildDocument(
            rawText = "Page 1 of 3\n\nPage 2 of 3\n",
            pageCount = 3,
            usedOcr = true,
            suggestedTitle = "Scanned notes",
        )
        assertTrue(result is LynxResult.InvalidInput)
        val invalid = result as LynxResult.InvalidInput
        assertEquals(ImportErrorCode.EMPTY_EXTRACTED_TEXT, invalid.code)
    }

    @Test
    fun buildsCleanedDocumentWithSuggestedTitle() {
        val result = DocumentImportRules.buildDocument(
            rawText = "Page 1 of 2\nMitosis - Cell division producing two identical cells.\nPage 2 of 2\n",
            pageCount = 2,
            usedOcr = false,
            suggestedTitle = DocumentImportRules.suggestedTitle("Biology Midterm.pdf"),
        )
        val ok = result as LynxResult.Ok
        assertEquals("Biology Midterm", ok.value.suggestedTitle)
        assertEquals("Mitosis - Cell division producing two identical cells.", ok.value.text)
        assertEquals(2, ok.value.pageCount)
        assertEquals("Imported reviewer", DocumentImportRules.suggestedTitle(null))
    }
}
