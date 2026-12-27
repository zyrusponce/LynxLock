package com.lynxlock.app.data

import com.lynxlock.app.ui.model.CHUNK_SIZE_OPTIONS
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.StudyItem
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Export / import format shared through class group chats: a JSON array of reviewers. */
object ReviewerJson {

    fun encode(reviewers: List<Reviewer>): String {
        val array = JSONArray()
        reviewers.forEach { reviewer ->
            val items = JSONArray()
            reviewer.items.forEach { item ->
                items.put(
                    JSONObject()
                        .put("term", item.term)
                        .put("definition", item.definition)
                )
            }
            array.put(
                JSONObject()
                    .put("title", reviewer.title)
                    .put("chunkSize", reviewer.chunkSize)
                    .put("items", items)
            )
        }
        return array.toString(2)
    }

    /** Throws [IllegalArgumentException] with a user-facing message when the JSON is not a valid export. */
    fun decode(raw: String, idPrefix: String): List<Reviewer> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Paste a reviewer JSON export first.")
        }
        val array = try {
            JSONArray(trimmed)
        } catch (error: JSONException) {
            throw IllegalArgumentException("That text is not a valid LynxLock reviewer export.")
        }
        if (array.length() == 0) {
            throw IllegalArgumentException("The JSON does not contain any reviewers.")
        }

        data class Parsed(val title: String, val chunkSize: Int, val pairs: List<Pair<String, String>>)

        val parsed = ArrayList<Parsed>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw IllegalArgumentException("Reviewer ${i + 1} is not a JSON object.")
            val title = obj.optString("title").trim()
            if (title.isEmpty()) {
                throw IllegalArgumentException("Reviewer ${i + 1} has no title.")
            }
            val requestedChunkSize = obj.optInt("chunkSize", 7)
            val chunkSize = if (requestedChunkSize in CHUNK_SIZE_OPTIONS) requestedChunkSize else 7
            val itemsArray = obj.optJSONArray("items")
                ?: throw IllegalArgumentException("Reviewer \"$title\" has no items list.")
            val pairs = ArrayList<Pair<String, String>>()
            for (j in 0 until itemsArray.length()) {
                val itemObj = itemsArray.optJSONObject(j) ?: continue
                val term = itemObj.optString("term").trim()
                val definition = itemObj.optString("definition").trim()
                if (term.isNotEmpty() && definition.isNotEmpty()) {
                    pairs += term to definition
                }
            }
            if (pairs.isEmpty()) {
                throw IllegalArgumentException("Reviewer \"$title\" has no valid term and definition pairs.")
            }
            parsed += Parsed(title, chunkSize, pairs)
        }

        return parsed.mapIndexed { index, entry ->
            val reviewerId = "$idPrefix-${index + 1}"
            val items = entry.pairs.mapIndexed { itemIndex, (term, definition) ->
                StudyItem(
                    id = "$reviewerId-item-${itemIndex + 1}",
                    term = term,
                    definition = definition,
                )
            }
            Reviewer(
                id = reviewerId,
                title = entry.title,
                chunkSize = entry.chunkSize,
                items = items,
                chunks = ReviewerParser.chunkItems(reviewerId, items, entry.chunkSize),
            )
        }
    }
}
