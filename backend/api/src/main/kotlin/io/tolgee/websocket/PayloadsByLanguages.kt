package io.tolgee.websocket

import tools.jackson.core.JsonPointer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

class PayloadsByLanguages(
  private val original: ByteArray,
  private val objectMapper: ObjectMapper,
) {
  private val event by lazy { objectMapper.readTree(original) }
  private val payloadByTags = ConcurrentHashMap<Set<String>, Optional<ByteArray>>()

  fun payloadFor(tags: Set<String>): ByteArray? =
    payloadByTags.computeIfAbsent(tags) { Optional.ofNullable(buildPayload(it)) }.orElse(null)

  private fun buildPayload(tags: Set<String>): ByteArray? {
    val data = event.get("data") ?: return null
    if (data.isNull) return original
    val viewableData = viewableData(data, tags) ?: return null
    if (viewableData === data) return original
    return objectMapper.writeValueAsBytes((event as ObjectNode).copyWith("data", viewableData))
  }

  private fun viewableData(
    data: JsonNode,
    tags: Set<String>,
  ): JsonNode? {
    if (data is ArrayNode) return viewableItems(data, tags)
    return viewableTranslationChanges(data, tags)
  }

  private fun viewableItems(
    items: ArrayNode,
    tags: Set<String>,
  ): ArrayNode? {
    val viewable = items.sameOrFiltered { it.path("languageTag").stringValue(null) in tags }
    return viewable.takeIf { !it.isEmpty }
  }

  private fun viewableTranslationChanges(
    data: JsonNode,
    tags: Set<String>,
  ): JsonNode? {
    val translations = data.get("translations") as? ArrayNode ?: return null
    val viewable = translations.sameOrFiltered { it.at(TRANSLATION_LANGUAGE_TAG).stringValue(null) in tags }
    if (viewable === translations) return data
    if (viewable.isEmpty && data.path("keys").isEmpty) return null
    return (data as ObjectNode).copyWith("translations", viewable)
  }

  private fun ArrayNode.sameOrFiltered(predicate: (JsonNode) -> Boolean): ArrayNode {
    val items = filter(predicate)
    if (items.size == size()) return this
    return objectMapper.createArrayNode().addAll(items)
  }

  private fun ObjectNode.copyWith(
    name: String,
    value: JsonNode,
  ): ObjectNode {
    val copy = objectMapper.createObjectNode().setAll(this)
    copy.set(name, value)
    return copy
  }

  private companion object {
    val TRANSLATION_LANGUAGE_TAG: JsonPointer = JsonPointer.compile("/relations/language/data/tag")
  }
}
