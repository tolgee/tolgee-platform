package io.tolgee.ee.service.document

import io.tolgee.dtos.LlmResponseSchema
import io.tolgee.formats.MessagePatternUtil
import tools.jackson.core.JacksonException
import tools.jackson.core.JsonToken
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

/** Built-in prompt for translating many paragraphs of a document in one LLM request. */
object DocumentAiTranslationPrompt {
  const val CONTEXT_SIZE = 5
  const val MAX_ITEMS = 60

  const val MAX_SOURCE_CHARS = 12_000

  // shortcut: estimates output tokens from source characters, count real tokens if chunks still hit max_tokens
  fun maxSourceChars(providerMaxTokens: Long): Int = minOf(MAX_SOURCE_CHARS.toLong(), providerMaxTokens * 2).toInt()

  data class Item(
    val id: String,
    val text: String,
  )

  data class ContextParagraph(
    val text: String,
    val translation: String?,
  )

  data class Input(
    val documentName: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val projectDescription: String?,
    val languageNote: String?,
    val glossary: List<Map<String, Any?>>,
    val before: List<ContextParagraph>,
    val after: List<ContextParagraph>,
    val items: List<Item>,
    val documentSummary: String? = null,
    val terms: List<Map<String, Any>> = listOf(),
  )

  val SCHEMA =
    LlmResponseSchema(
      name = "document_translation",
      schema =
        mapOf(
          "type" to "object",
          "properties" to
            mapOf(
              "translations" to
                mapOf(
                  "type" to "array",
                  "items" to
                    mapOf(
                      "type" to "object",
                      "properties" to mapOf("id" to mapOf("type" to "string"), "text" to mapOf("type" to "string")),
                      "required" to listOf("id", "text"),
                      "additionalProperties" to false,
                    ),
                ),
            ),
          "required" to listOf("translations"),
          "additionalProperties" to false,
        ),
    )

  val MARKUP = Regex("""<(/?)([a-z]+\d+)>|\{\s*([a-z]+\d+)\s*}""")

  fun split(
    items: List<Item>,
    maxItems: Int = MAX_ITEMS,
    maxChars: Int = MAX_SOURCE_CHARS,
  ): List<List<Item>> {
    val result = mutableListOf<MutableList<Item>>()
    var chars = 0
    items.forEach { item ->
      val current = result.lastOrNull()
      if (current == null || current.size >= maxItems || chars + item.text.length > maxChars) {
        result += mutableListOf(item)
        chars = item.text.length
        return@forEach
      }
      current += item
      chars += item.text.length
    }
    return result
  }

  /** Keys of up to [size] paragraphs before the first and after the last key of the chunk. */
  fun contextAround(
    orderedKeyIds: List<Long>,
    chunkKeyIds: Collection<Long>,
    size: Int = CONTEXT_SIZE,
  ): Pair<List<Long>, List<Long>> {
    val indexes = chunkKeyIds.map { orderedKeyIds.indexOf(it) }.filter { it >= 0 }
    if (indexes.isEmpty()) return emptyList<Long>() to emptyList()
    val first = indexes.min()
    val last = indexes.max()
    val before = orderedKeyIds.subList(maxOf(0, first - size), first)
    val after = orderedKeyIds.subList(last + 1, minOf(orderedKeyIds.size, last + 1 + size))
    return before to after
  }

  /** With [allowMissingTags], formatting tags may be dropped; placeholders still have to match. */
  fun isValid(
    source: String,
    translation: String,
    allowMissingTags: Boolean = false,
  ): Boolean {
    if (translation.isBlank()) return false
    val sourceMarkup = markup(source)
    val translationMarkup = markup(translation)
    if (!markupMatches(sourceMarkup, translationMarkup, allowMissingTags)) return false
    if (!isNested(translationMarkup)) return false
    val arguments = argumentCount(translation) ?: return false
    return arguments == argumentCount(source)
  }

  private fun argumentCount(text: String): Int? =
    runCatching { MessagePatternUtil.buildMessageNode(text).contents.count { it is MessagePatternUtil.ArgNode } }
      .getOrNull()

  private fun markup(text: String): List<String> =
    MARKUP
      .findAll(text)
      .map { match ->
        val code = match.groupValues[3]
        if (code.isEmpty()) return@map match.value
        "{$code}"
      }.toList()

  private fun markupMatches(
    source: List<String>,
    translation: List<String>,
    allowMissingTags: Boolean,
  ): Boolean {
    if (!allowMissingTags) return source.sorted() == translation.sorted()

    fun placeholders(markup: List<String>) = markup.filter { it.startsWith("{") }.sorted()
    if (placeholders(source) != placeholders(translation)) return false
    val unused = source.toMutableList()
    return translation.all { unused.remove(it) }
  }

  private fun isNested(markup: List<String>): Boolean {
    val open = ArrayDeque<String>()
    markup.forEach { token ->
      if (token.startsWith("</")) {
        if (open.removeLastOrNull() != token.removePrefix("</").removeSuffix(">")) return false
        return@forEach
      }
      if (token.startsWith("<")) open.addLast(token.removePrefix("<").removeSuffix(">"))
    }
    return open.isEmpty()
  }

  /** Reads the translations array item by item, so a truncated or wrapped response keeps its complete items. */
  fun parse(
    response: String,
    ids: Set<String>,
    objectMapper: ObjectMapper,
  ): Map<String, String> {
    val result = mutableMapOf<String, String>()
    arrayItems(response, "translations", objectMapper).forEach { node ->
      val id = node.get("id")?.takeIf { it.isValueNode }?.asString() ?: return@forEach
      val text = node.get("text")?.takeIf { it.isString }?.asString() ?: return@forEach
      if (id in ids) result[id] = text.replace("\u0000", "")
    }
    return result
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
          result.add(parser.readValueAsTree<JsonNode>())
        }
      }
    } catch (_: JacksonException) {
    }
    return result
  }

  fun render(
    input: Input,
    objectMapper: ObjectMapper,
  ): String {
    fun json(value: Any) = objectMapper.writeValueAsString(value)

    fun context(paragraphs: List<ContextParagraph>) =
      paragraphs.joinToString("\n") { json(mapOf("text" to it.text, "translation" to it.translation)) }

    return buildString {
      appendLine(
        "You are a professional translator. Translate paragraphs of the document \"${input.documentName}\" " +
          "from ${input.sourceLanguage} to ${input.targetLanguage}.",
      )
      appendLine(
        "The items are consecutive paragraphs of the document in reading order. Translate them as one text: " +
          "keep terminology, tone, defined terms and cross-references consistent across all of them.",
      )
      input.projectDescription?.takeIf { it.isNotBlank() }?.let { appendLine("\nAbout the project:\n$it") }
      input.languageNote?.takeIf { it.isNotBlank() }?.let { appendLine("\nNotes for ${input.targetLanguage}:\n$it") }
      input.documentSummary?.let { appendLine("\nDocument context:\n$it") }
      appendLine(
        """

        Rules:
        - Tags like <b1>…</b1> or <t2>…</t2> mark formatted text. Keep every tag of the item exactly once with the same name, around the words that carry that formatting in the translation. You may move tags to fit the target grammar. Never add, rename or drop tags.
        - Placeholders like {c1} are footnote references, tabs, breaks or images. Keep each one exactly once, unchanged.
        - The text is ICU MessageFormat: literal curly braces are quoted as '{' and '}', a literal apostrophe next to them is doubled (''). Keep this escaping; never write a bare { or } except in placeholders.
        - Do not translate proper names, numbers, references to sections or e-mail addresses differently from the source.
        - Return a translation for every item id exactly once, nothing else.
        """.trimIndent(),
      )
      if (input.glossary.isNotEmpty()) {
        appendLine("\nGlossary. Use these terms, adapting their form to the context:")
        input.glossary.forEach { appendLine(json(it)) }
      }
      if (input.terms.isNotEmpty()) {
        appendLine(
          "\nTerminology of this document. Translate these terms this way everywhere, the glossary wins on conflict:",
        )
        input.terms.forEach { appendLine(json(it)) }
      }
      if (input.before.isNotEmpty()) {
        appendLine("\nParagraphs before the items, for context only. Do not translate them:")
        appendLine(context(input.before))
      }
      appendLine("\nItems to translate:")
      input.items.forEach { appendLine(json(mapOf("id" to it.id, "text" to it.text))) }
      if (input.after.isNotEmpty()) {
        appendLine("\nParagraphs after the items, for context only. Do not translate them:")
        appendLine(context(input.after))
      }
      appendLine("\nReturn JSON: {\"translations\": [{\"id\": \"<item id>\", \"text\": \"<translation>\"}]}")
    }.trim()
  }
}
