package com.lynxlock.app.data.importer

/**
 * v1.5 extension point for an optional, user-triggered "Auto-Generate Q&A" formatter. v1 never
 * calls it; the local implementation returns the input text unchanged.
 */
interface AiQaFormatter {
    suspend fun format(rawText: String): String
}

object LocalOnlyQaFormatter : AiQaFormatter {
    override suspend fun format(rawText: String): String = rawText
}
