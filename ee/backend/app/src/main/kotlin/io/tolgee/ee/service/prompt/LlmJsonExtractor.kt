package io.tolgee.ee.service.prompt

import io.tolgee.util.updateStringsInJson
import tools.jackson.core.JacksonException
import tools.jackson.core.JsonToken
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue

object LlmJsonExtractor {
  fun extract(
    content: String,
    objectMapper: ObjectMapper,
  ): JsonNode? {
    // attempting different strategies to find a json in the response
    val attemptFns =
      listOf<(String) -> String>(
        { it },
        { getJsonLike(it) },
        { getJsonLike(it.substringAfter("```").substringBefore("```")) },
      )
    for (attemptFn in attemptFns) {
      val result = parseJsonSafely(attemptFn(content), objectMapper)
      if (result != null) {
        return result
      }
    }
    return null
  }

  /** The complete items of the array in [field], also from a truncated response or one wrapped in prose. */
  fun arrayItems(
    response: String,
    field: String,
    objectMapper: ObjectMapper,
  ): List<JsonNode> {
    val start = response.indexOf('[', response.indexOf("\"$field\"").coerceAtLeast(0))
    if (start < 0) return emptyList()
    val result = mutableListOf<JsonNode>()
    try {
      objectMapper.createParser(response.substring(start)).use { parser ->
        parser.nextToken()
        while (true) {
          val token = parser.nextToken()
          if (token == null || token == JsonToken.END_ARRAY) break
          updateStringsInJson(parser.readValueAsTree<JsonNode>(), ::removeNul)?.let { result.add(it) }
        }
      }
    } catch (_: JacksonException) {
    }
    return result
  }

  fun stringField(
    response: String,
    field: String,
    objectMapper: ObjectMapper,
  ): String? {
    val name = response.indexOf("\"$field\"")
    if (name < 0) return null
    val colon = response.indexOf(':', name)
    if (colon < 0) return null
    return try {
      objectMapper.createParser(response.substring(colon + 1)).use { parser ->
        parser.nextToken()?.takeIf { it == JsonToken.VALUE_STRING }?.let { removeNul(parser.string) }
      }
    } catch (_: JacksonException) {
      null
    }
  }

  private fun getJsonLike(content: String): String {
    return "{${content.substringAfter("{").substringBeforeLast("}")}}"
  }

  private fun parseJsonSafely(
    content: String,
    objectMapper: ObjectMapper,
  ): JsonNode? {
    return try {
      val result = objectMapper.readValue<JsonNode>(content)
      updateStringsInJson(result, ::removeNul)
    } catch (_: JacksonException) {
      null
    }
  }

  // gpt-4.1 sometimes includes NUL, which is an invalid utf-8 character breaking DB saving
  private fun removeNul(text: String) = text.replace("\u0000", "")
}
