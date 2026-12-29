package com.lynxlock.app.data.importer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Runs on-device Latin OCR on images and on PDF pages that have no embedded text. */
internal class ImageOcrExtractor(
    private val maxEdgePx: Int = DEFAULT_MAX_EDGE_PX,
) {

    suspend fun extract(
        input: InputStream,
        maxBytes: Long = DocumentImportRules.MAX_IMAGE_BYTES,
    ): String {
        val bytes = LimitedInputStream(input, maxBytes).use { it.readBytes() }
        val bitmap = try {
            decodeScaled(bytes)
        } catch (error: OutOfMemoryError) {
            throw IOException("Image is too large to decode.", error)
        } ?: throw IOException("Could not decode the image.")
        try {
            return recognize(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun recognize(bitmap: Bitmap): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = try {
                recognizer.process(image).await()
            } catch (error: MlKitException) {
                if (error.errorCode == MlKitException.UNAVAILABLE) {
                    throw OcrUnavailableException(OCR_MODEL_MESSAGE, error)
                }
                throw error
            }
            return result.text
        } finally {
            runCatching { recognizer.close() }
        }
    }

    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val longestEdge = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (longestEdge / (sampleSize * 2) >= maxEdgePx) sampleSize *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val decodedLongest = max(decoded.width, decoded.height)
        if (decodedLongest <= maxEdgePx) return decoded

        val scale = maxEdgePx.toFloat() / decodedLongest
        val width = max(1, (decoded.width * scale).roundToInt())
        val height = max(1, (decoded.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(decoded, width, height, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    companion object {
        const val DEFAULT_MAX_EDGE_PX = 1600
        const val OCR_MODEL_MESSAGE =
            "The on-device text reader is not ready yet. Connect to the internet once so Android can download it, then try again."
    }
}
