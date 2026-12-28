package com.lynxlock.app.data.parser

/** One recall pair exactly as the student wrote it. No rewording or paraphrasing. */
data class ParsedRecallItem(
    val prompt: String,
    val exactAnswer: String,
)

/**
 * Deterministic, on-device verbatim parser.
 *
 * Supported input, in priority order:
 * 1. One pair per line with `Term - Definition` (hyphen, en dash, em dash), `Term: Definition`,
 *    or `Term<TAB>Definition`.
 * 2. Blank-line separated blocks: first line is the term, the rest is the definition.
 * 3. Alternating lines: term line followed by definition line.
 *
 * Continuation lines are appended to the previous definition so no words are dropped.
 */
object VerbatimReviewerParser {

    private val delimiterRegex = Regex("""^(.+?)(?:\t|\s[-–—]\s|:\s)(.+)$""")
    private val blankLineRegex = Regex("""\n\s*\n+""")

    fun parse(raw: String): List<ParsedRecallItem> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val delimited = parseDelimited(lines)
        if (delimited.isNotEmpty()) return delimited

        val blocks = blankLineRegex.split(normalized)
            .map { block -> block.split('\n').map { it.trim() }.filter { it.isNotEmpty() } }
            .filter { it.isNotEmpty() }

        if (blocks.size >= 2 && blocks.all { it.size >= 2 }) {
            return blocks.map { block ->
                ParsedRecallItem(block.first(), block.drop(1).joinToString(" "))
            }
        }
        if (blocks.size == 1 && blocks.first().size == 2) {
            val block = blocks.first()
            return listOf(ParsedRecallItem(block[0], block[1]))
        }
        return parseAlternatingLines(lines)
    }

    fun chunk(items: List<ParsedRecallItem>, chunkSize: Int): List<List<ParsedRecallItem>> {
        if (items.isEmpty()) return emptyList()
        return items.chunked(chunkSize.coerceAtLeast(1))
    }

    private fun parseDelimited(lines: List<String>): List<ParsedRecallItem> {
        val pairs = mutableListOf<Pair<String, String>>()
        val leading = mutableListOf<String>()
        for (line in lines) {
            val match = delimiterRegex.matchEntire(line)
            if (match != null) {
                var term = match.groupValues[1].trim()
                val definition = match.groupValues[2].trim()
                if (term.isNotEmpty() && definition.isNotEmpty()) {
                    if (pairs.isEmpty() && leading.isNotEmpty()) {
                        term = (leading + term).joinToString(" ")
                        leading.clear()
                    }
                    pairs += term to definition
                    continue
                }
            }
            if (pairs.isNotEmpty()) {
                val last = pairs.removeAt(pairs.lastIndex)
                pairs += last.first to "${last.second} $line"
            } else {
                leading += line
            }
        }
        return pairs.map { (term, definition) -> ParsedRecallItem(term, definition) }
    }

    private fun parseAlternatingLines(lines: List<String>): List<ParsedRecallItem> {
        val pairs = mutableListOf<Pair<String, String>>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val next = lines.getOrNull(index + 1)
            if (next != null) {
                pairs += line to next
                index += 2
            } else {
                if (pairs.isNotEmpty()) {
                    val last = pairs.removeAt(pairs.lastIndex)
                    pairs += last.first to "${last.second} $line"
                }
                index++
            }
        }
        return pairs.map { (term, definition) -> ParsedRecallItem(term, definition) }
    }
}
