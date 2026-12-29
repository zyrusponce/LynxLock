package com.lynxlock.app.data.importer

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

internal class FileTooLargeException(val limitBytes: Long) : IOException("Input exceeds the allowed size.")

internal class ArchiveFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal class OcrUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Counts bytes as they are read and fails before an oversized stream can be buffered. */
internal class LimitedInputStream(
    source: InputStream,
    private val limitBytes: Long,
) : FilterInputStream(source) {

    private var bytesRead = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) account(1)
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) account(count)
        return count
    }

    private fun account(count: Int) {
        bytesRead += count
        if (bytesRead > limitBytes) throw FileTooLargeException(limitBytes)
    }
}
