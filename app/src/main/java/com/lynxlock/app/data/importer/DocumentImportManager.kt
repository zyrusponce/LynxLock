package com.lynxlock.app.data.importer

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

/**
 * Offline document-to-text importer. Reads a SAF Uri, picks a format extractor, cleans the text,
 * and returns [ExtractedDocument] ready for the editable text box in ImportReviewerScreen.
 * All work runs on [ioDispatcher]; [progress] reports the current step.
 */
class DocumentImportManager(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val docxExtractor = DocxTextExtractor()
    private val pptxExtractor = PptxTextExtractor()
    private val imageOcrExtractor = ImageOcrExtractor()
    private val pdfExtractor by lazy { PdfTextExtractor(appContext, imageOcrExtractor) }

    private val _progress = MutableStateFlow<ImportProgress>(ImportProgress.Idle)
    val progress: StateFlow<ImportProgress> = _progress.asStateFlow()

    suspend fun extractText(uri: Uri, mimeType: String?): LynxResult<ExtractedDocument> =
        withContext(ioDispatcher) {
            try {
                _progress.value = ImportProgress.ReadingFile()
                val info = readSourceInfo(uri)
                val resolvedMime = mimeType?.takeIf { it.isNotBlank() }
                    ?: runCatching { resolver.getType(uri) }.getOrNull()
                val kind = when (val classification = DocumentImportRules.classify(resolvedMime, info.displayName)) {
                    is SourceClassification.Rejected ->
                        return@withContext LynxResult.InvalidInput(classification.code, classification.message)
                    is SourceClassification.Supported -> classification.kind
                }
                val size = info.sizeBytes ?: readStatSize(uri)
                DocumentImportRules.checkSize(kind, size)?.let { rejected ->
                    return@withContext LynxResult.InvalidInput(rejected.code, rejected.message)
                }
                if (info.displayName != null) {
                    _progress.value = ImportProgress.ReadingFile(info.displayName)
                }
                val title = DocumentImportRules.suggestedTitle(info.displayName)
                val extracted = when (kind) {
                    SourceKind.DOCX -> RawExtraction(
                        text = openStream(uri).use { input ->
                            docxExtractor.extract(LimitedInputStream(input, DocumentImportRules.MAX_DOCUMENT_BYTES))
                        },
                        pageCount = 1,
                        usedOcr = false,
                    )

                    SourceKind.PPTX -> RawExtraction(
                        text = openStream(uri).use { input ->
                            pptxExtractor.extract(LimitedInputStream(input, DocumentImportRules.MAX_DOCUMENT_BYTES))
                        },
                        pageCount = 1,
                        usedOcr = false,
                    )

                    SourceKind.TEXT -> RawExtraction(
                        text = openStream(uri).use { input ->
                            LimitedInputStream(input, DocumentImportRules.MAX_DOCUMENT_BYTES)
                                .bufferedReader(Charsets.UTF_8)
                                .readText()
                        },
                        pageCount = 1,
                        usedOcr = false,
                    )

                    SourceKind.IMAGE -> {
                        _progress.value = ImportProgress.ScanningPage(1, 1)
                        val text = openStream(uri).use { input -> imageOcrExtractor.extract(input) }
                        RawExtraction(text = text, pageCount = 1, usedOcr = true)
                    }

                    SourceKind.PDF -> {
                        val pdf = pdfExtractor.extract(uri) { page, total ->
                            _progress.value = ImportProgress.ScanningPage(page, total)
                        }
                        RawExtraction(text = pdf.text, pageCount = pdf.pageCount, usedOcr = pdf.usedOcr)
                    }
                }
                _progress.value = ImportProgress.CleaningText
                DocumentImportRules.buildDocument(
                    rawText = extracted.text,
                    pageCount = extracted.pageCount,
                    usedOcr = extracted.usedOcr,
                    suggestedTitle = title,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: FileTooLargeException) {
                LynxResult.InvalidInput(
                    ImportErrorCode.FILE_TOO_LARGE,
                    "This file is too large to import. Use files under 20 MB, or under 10 MB for images.",
                )
            } catch (error: ArchiveFormatException) {
                LynxResult.InvalidInput(
                    ImportErrorCode.CORRUPTED_ARCHIVE,
                    "This Office file is damaged or too large to read safely. Save it again from the original app and retry.",
                )
            } catch (error: OcrUnavailableException) {
                LynxResult.Failure(
                    ImportErrorCode.OCR_MODEL_UNAVAILABLE,
                    error.message ?: ImageOcrExtractor.OCR_MODEL_MESSAGE,
                )
            } catch (error: Exception) {
                LynxResult.Failure(
                    ImportErrorCode.EXTRACTION_FAILED,
                    "Could not read text from this file. Try another file, or paste the text manually.",
                )
            } finally {
                _progress.value = ImportProgress.Idle
            }
        }

    private fun openStream(uri: Uri): InputStream =
        resolver.openInputStream(uri) ?: throw IOException("Cannot open the selected file.")

    private fun readSourceInfo(uri: Uri): SourceInfo {
        var displayName: String? = null
        var sizeBytes: Long? = null
        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                        displayName = cursor.getString(nameIndex)
                    }
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        sizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }
        }
        return SourceInfo(displayName, sizeBytes)
    }

    private fun readStatSize(uri: Uri): Long? = runCatching {
        resolver.openFileDescriptor(uri, "r")?.use { descriptor ->
            descriptor.statSize.takeIf { it >= 0L }
        }
    }.getOrNull()

    private data class SourceInfo(
        val displayName: String?,
        val sizeBytes: Long?,
    )

    private data class RawExtraction(
        val text: String,
        val pageCount: Int,
        val usedOcr: Boolean,
    )
}
