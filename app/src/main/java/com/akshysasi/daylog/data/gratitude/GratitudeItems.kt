package com.akshysasi.daylog.data.gratitude

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException

/**
 * Structured gratitude items stored inside the existing responseText column
 * as a JSON array of strings. The fixed "I am grateful for" prefix is a UI
 * concern and is never stored. Legacy plain-text responses decode as a
 * single item so no existing entry is lost or altered.
 */
object GratitudeItems {
    const val DAILY_PROMPT_ID = "daily3"
    const val DAILY_PROMPT_TEXT = "What are you grateful for today?"
    const val PREFIX = "I am grateful for"

    private val gson = Gson()

    fun encode(items: List<String>): String {
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }
        return gson.toJson(cleaned)
    }

    fun decode(stored: String?): List<String> {
        val text = stored?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        if (text.startsWith("[")) {
            try {
                val root = JsonParser.parseString(text)
                if (root.isJsonArray) {
                    return root.asJsonArray.mapNotNull { element ->
                        if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
                            element.asString.trim().takeIf { it.isNotEmpty() }
                        } else {
                            null
                        }
                    }
                }
            } catch (error: JsonSyntaxException) {
                // Fall through to legacy plain-text handling below.
            }
        }
        return listOf(text)
    }

    /** Display lines with the fixed prefix, e.g. "• I am grateful for …". */
    fun displayLines(stored: String?): List<String> =
        decode(stored).map { "• $PREFIX $it" }
}
