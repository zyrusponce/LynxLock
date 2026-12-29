package com.lynxlock.app.data.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class PdfExtraction(
    val text: String,
    val pageCount: Int,
    val usedOcr: Boolean,
)

/**
 * Extracts embedded PDF text page by page with PDFBox. Pages with no embedded text are rendered
 * with PdfRenderer (capped size) and sent through on-device ML Kit OCR instead.
 */
internal class PdfTextExtractor(
    private val context: Context,
    private val imageOcrExtractor: ImageOcrExtractor,
    private val maxRenderEdgePx: Int = ImageOcrExtractor.DEFAULT_MAX_EDGE_PX,
) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun extract(uri: Uri, onPage: (Int, Int) -> Unit = { _, _ -> }): PdfExtraction {
        PDFBoxResourceLoader.init(context.applicationContext)
        val stream = resolver.openInputStream(uri) ?: throw IOException("Cannot open PDF.")
        val document = stream.use { input ->
            PDDocument.load(LimitedInputStream(input, DocumentImportRules.MAX_DOCUMENT_BYTES))
        }
        document.use { doc ->
            val total = doc.numberOfPages
            if (total <= 0) return PdfExtraction("", 0, false)
            val pages = mutableListOf<String>()
            var usedOcr = false
            var descriptor: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                for (index in 0 until total) {
                    currentCoroutineContext().ensureActive()
                    onPage(index + 1, total)
                    val embedded = extractPageText(doc, index)
                    if (embedded.isNotBlank()) {
                        pages += embedded
                        continue
                    }
                    val activeRenderer = renderer ?: run {
                        val opened = resolver.openFileDescriptor(uri, "r")
                            ?: throw IOException("Cannot open PDF for rendering.")
                        descriptor = opened
                        PdfRenderer(opened).also { renderer = it }
                    }
                    val ocrText = if (index < activeRenderer.pageCount) {
                        renderRendererPage(activeRenderer, index)
                    } else {
                        ""
                    }
                    if (ocrText.isNotBlank()) {
                        usedOcr = true
                        pages += ocrText.trim()
                    }
                }
            } finally {
                runCatching { renderer?.close() }
                runCatching { descriptor?.close() }
            }
            return PdfExtraction(pages.joinToString("\n\n"), total, usedOcr)
        }
    }

    private fun extractPageText(doc: PDDocument, index: Int): String {
        val stripper = PDFTextStripper()
        stripper.startPage = index + 1
        stripper.endPage = index + 1
        return runCatching { stripper.getText(doc).trim() }.getOrDefault("")
    }

    private suspend fun renderRendererPage(renderer: PdfRenderer, index: Int): String {
        val page = renderer.openPage(index)
        try {
            val pageWidth = page.width
            val pageHeight = page.height
            if (pageWidth <= 0 || pageHeight <= 0) return ""
            val scale = min(1f, maxRenderEdgePx.toFloat() / max(pageWidth, pageHeight).toFloat())
            val width = max(1, (pageWidth * scale).roundToInt())
            val height = max(1, (pageHeight * scale).roundToInt())
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return imageOcrExtractor.recognize(bitmap)
            } finally {
                bitmap.recycle()
            }
        } finally {
            page.close()
        }
    }
}
