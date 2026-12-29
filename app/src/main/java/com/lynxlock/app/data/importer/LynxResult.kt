package com.lynxlock.app.data.importer

/** Result of an offline document import. Error messages are safe to show to the user. */
sealed interface LynxResult<out T> {
    data class Ok<T>(val value: T) : LynxResult<T>
    data class InvalidInput(val code: ImportErrorCode, val message: String) : LynxResult<Nothing>
    data class Failure(val code: ImportErrorCode, val message: String) : LynxResult<Nothing>
}

enum class ImportErrorCode {
    UNSUPPORTED_MIME_TYPE,
    LEGACY_OFFICE_FORMAT,
    FILE_TOO_LARGE,
    EMPTY_EXTRACTED_TEXT,
    CORRUPTED_ARCHIVE,
    OCR_MODEL_UNAVAILABLE,
    EXTRACTION_FAILED,
}

data class ExtractedDocument(
    val suggestedTitle: String,
    val text: String,
    val pageCount: Int,
    val usedOcr: Boolean,
)

sealed interface ImportProgress {
    data object Idle : ImportProgress
    data class ReadingFile(val fileName: String? = null) : ImportProgress
    data class ScanningPage(val page: Int, val totalPages: Int) : ImportProgress
    data object CleaningText : ImportProgress
}
