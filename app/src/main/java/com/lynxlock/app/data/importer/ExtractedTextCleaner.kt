package com.lynxlock.app.data.importer

/**
 * Cleans layout noise from extracted text without changing wording: removes "Page X of Y"
 * markers, joins wrapped definition lines, and collapses blank lines. Terms and definitions are
 * never summarized, reordered, or dropped.
 */
object ExtractedTextCleaner {

    private val pageMarkerRegex = Regex("""^\s*page\s+\d+(\s*(of|/)\s*\d+)?\s*$""", RegexOption.IGNORE_CASE)
    private val pairDelimiterRegex = Regex("""^.+?(?:\t| - |: ).+$""")
    private val whitespaceRegex = Regex("""\s+""")
    private val terminalPunctuation = setOf('.', ':', ';', '!', '?')

    fun clean(raw: String): String {
        val normalized = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace("\u000C", "\n\n")

        val lines = normalized.split('\n')
            .map { it.trimEnd() }
            .filterNot { pageMarkerRegex.matches(it) }

        val repaired = mutableListOf<String>()
        for (line in lines) {
            val previous = repaired.lastOrNull()
            if (previous != null && isWrappedContinuation(previous, line)) {
                repaired[repaired.lastIndex] = "${previous.trimEnd()} ${line.trimStart()}"
            } else {
                repaired += line
            }
        }

        val collapsed = mutableListOf<String>()
        for (line in repaired) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (collapsed.isNotEmpty() && collapsed.last().isNotEmpty()) collapsed += ""
            } else {
                collapsed += trimmed
            }
        }
        while (collapsed.lastOrNull() == "") collapsed.removeAt(collapsed.lastIndex)
        return collapsed.joinToString("\n").trim()
    }

    private fun isWrappedContinuation(previous: String, next: String): Boolean {
        val prev = previous.trimEnd()
        val continuation = next.trimStart()
        if (prev.isEmpty() || continuation.isEmpty()) return false
        if (prev.last() in terminalPunctuation) return false
        if (!continuation.first().isLowerCase()) return false
        val wordCount = prev.split(whitespaceRegex).size
        return pairDelimiterRegex.matches(prev) || wordCount >= 7 || prev.endsWith(",")
    }
}
