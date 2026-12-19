package com.akshysasi.daylog.data.vocab

import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DictionaryLookupResult(
    val word: String,
    val pronunciation: String?,
    val definition: String,
    val example: String?
)

/**
 * Optional English lookup via the free Dictionary API
 * (https://api.dictionaryapi.dev/api/v2/entries/en/{word}, verified live).
 * Public reference content only - no journal data is sent. Manual entry is
 * always available when the network or the service is unavailable.
 */
object DictionaryApi {

    fun parseResponse(json: String): DictionaryLookupResult? {
        val root = try {
            JsonParser.parseString(json)
        } catch (error: JsonSyntaxException) {
            return null
        }
        if (!root.isJsonArray || root.asJsonArray.size() == 0) return null
        val entry = root.asJsonArray[0]
        if (!entry.isJsonObject) return null
        val obj = entry.asJsonObject

        val word = obj.get("word")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() } ?: return null

        var pronunciation: String? = null
        obj.getAsJsonArray("phonetics")?.forEach { phonetic ->
            if (pronunciation == null && phonetic.isJsonObject) {
                val text = phonetic.asJsonObject.get("text")?.takeIf { it.isJsonPrimitive }?.asString
                if (!text.isNullOrBlank()) pronunciation = text
            }
        }

        var definition: String? = null
        var example: String? = null
        val meanings = obj.getAsJsonArray("meanings") ?: return null
        for (meaning in meanings) {
            if (!meaning.isJsonObject) continue
            val definitions = meaning.asJsonObject.getAsJsonArray("definitions") ?: continue
            for (definitionElement in definitions) {
                if (!definitionElement.isJsonObject) continue
                val definitionObj = definitionElement.asJsonObject
                if (definition == null) {
                    definition = definitionObj.get("definition")?.takeIf { it.isJsonPrimitive }?.asString
                }
                if (example == null) {
                    example = definitionObj.get("example")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
                }
            }
        }
        val resolvedDefinition = definition?.takeIf { it.isNotBlank() } ?: return null
        return DictionaryLookupResult(word = word, pronunciation = pronunciation, definition = resolvedDefinition, example = example)
    }

    /** Blocking network call - invoke from a background dispatcher only. Returns null on any failure. */
    fun fetch(word: String): DictionaryLookupResult? {
        val cleaned = word.trim().lowercase()
        if (cleaned.isEmpty()) return null
        val connection = (URL("https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(cleaned, "UTF-8")) as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Daylog/0.6 Android")
        }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseResponse(body)
            }
        } catch (error: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
