package com.lynxlock.app.data.importer

import java.util.Locale

internal enum class SourceKind { PDF, DOCX, PPTX, IMAGE, TEXT }

internal sealed interface SourceClassification {
    data class Supported(val kind: SourceKind) : SourceClassification
    data class Rejected(val code: ImportErrorCode, val message: String) : SourceClassification
}

/** Pure validation and result rules shared by [DocumentImportManager] and unit tests. */
internal object DocumentImportRules {

    const val MAX_DOCUMENT_BYTES = 20L * 1024 * 1024
    const val MAX_IMAGE_BYTES = 10L * 1024 * 1024

    const val MIME_PDF = "application/pdf"
    const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    const val MIME_PPTX = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    const val MIME_TXT = "text/plain"
    const val MIME_MARKDOWN = "text/markdown"
    const val MIME_MARKDOWN_ALT = "text/x-markdown"
    const val MIME_JPEG = "image/jpeg"
    const val MIME_PNG = "image/png"
    const val MIME_WEBP = "image/webp"

    const val MIME_LEGACY_DOC = "application/msword"
    const val MIME_LEGACY_PPT = "application/vnd.ms-powerpoint"

    val SUPPORTED_MIME_TYPES: Set<String> = setOf(
        MIME_PDF,
        MIME_DOCX,
        MIME_PPTX,
        MIME_TXT,
        MIME_MARKDOWN,
        MIME_MARKDOWN_ALT,
        MIME_JPEG,
        MIME_PNG,
        MIME_WEBP,
    )

    private val LEGACY_MIME_TYPES = setOf(MIME_LEGACY_DOC, MIME_LEGACY_PPT)
    private val LEGACY_EXTENSIONS = setOf("doc", "ppt")

    fun classify(mimeType: String?, fileName: String?): SourceClassification {
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        val extension = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()

        if (normalizedMime in LEGACY_MIME_TYPES || extension in LEGACY_EXTENSIONS) {
            return SourceClassification.Rejected(
                ImportErrorCode.LEGACY_OFFICE_FORMAT,
                "Old Word (.doc) and PowerPoint (.ppt) files are not supported. Save the file as .docx, .pptx, or PDF, then import it again.",
            )
        }

        val kind = kindForMime(normalizedMime)
            ?: if (normalizedMime.isEmpty() || normalizedMime == "application/octet-stream") {
                kindForExtension(extension)
            } else {
                null
            }
        return if (kind != null) {
            SourceClassification.Supported(kind)
        } else {
            SourceClassification.Rejected(
                ImportErrorCode.UNSUPPORTED_MIME_TYPE,
                "This file type is not supported. Import a PDF, DOCX, PPTX, TXT, MD, JPG, PNG, or WebP file.",
            )
        }
    }

    fun checkSize(kind: SourceKind, sizeBytes: Long?): SourceClassification.Rejected? {
        if (sizeBytes == null || sizeBytes < 0L) return null
        val limit = if (kind == SourceKind.IMAGE) MAX_IMAGE_BYTES else MAX_DOCUMENT_BYTES
        if (sizeBytes <= limit) return null
        return SourceClassification.Rejected(
            ImportErrorCode.FILE_TOO_LARGE,
            "This file is larger than ${limit / (1024 * 1024)} MB. Use a smaller file or split it into parts.",
        )
    }

    fun suggestedTitle(fileName: String?): String {
        val base = fileName?.substringBeforeLast('.', fileName)?.trim().orEmpty()
        return base.ifEmpty { "Imported reviewer" }
    }

    fun buildDocument(
        rawText: String,
        pageCount: Int,
        usedOcr: Boolean,
        suggestedTitle: String,
    ): LynxResult<ExtractedDocument> {
        val cleaned = ExtractedTextCleaner.clean(rawText)
        if (cleaned.isBlank()) {
            return LynxResult.InvalidInput(
                ImportErrorCode.EMPTY_EXTRACTED_TEXT,
                "No readable text was found in this file. If it is a scan, make sure the pages are clear and well lit.",
            )
        }
        return LynxResult.Ok(
            ExtractedDocument(
                suggestedTitle = suggestedTitle,
                text = cleaned,
                pageCount = pageCount.coerceAtLeast(1),
                usedOcr = usedOcr,
            )
        )
    }

    private fun kindForMime(mime: String): SourceKind? = when (mime) {
        MIME_PDF -> SourceKind.PDF
        MIME_DOCX -> SourceKind.DOCX
        MIME_PPTX -> SourceKind.PPTX
        MIME_TXT, MIME_MARKDOWN, MIME_MARKDOWN_ALT -> SourceKind.TEXT
        MIME_JPEG, MIME_PNG, MIME_WEBP -> SourceKind.IMAGE
        else -> null
    }

    private fun kindForExtension(extension: String): SourceKind? = when (extension) {
        "pdf" -> SourceKind.PDF
        "docx" -> SourceKind.DOCX
        "pptx" -> SourceKind.PPTX
        "txt", "md", "markdown" -> SourceKind.TEXT
        "jpg", "jpeg", "png", "webp" -> SourceKind.IMAGE
        else -> null
    }
}
