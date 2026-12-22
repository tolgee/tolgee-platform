package io.tolgee.ee.service.document

import io.tolgee.dtos.LlmResponseSchema
import io.tolgee.ee.service.prompt.LlmJsonExtractor
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

data class DocumentAiContext(
  val version: Int = 0,
  val summary: String? = null,
  /** Never changed once a language has its entry: every chunk of a run sees the same terminology. */
  val termsByLanguage: Map<String, List<Term>> = mapOf(),
  val failedJobId: Long? = null,
) {
  data class Term(
    val term: String = "",
    val doNotTranslate: Boolean = false,
    val translation: String? = null,
  )

  fun withMissingLanguagesFrom(extracted: DocumentAiContext) =
    copy(summary = summary ?: extracted.summary, termsByLanguage = extracted.termsByLanguage + termsByLanguage)
}

object DocumentAiContextPrompt {
  // shortcut: input capped at 50k characters sampled across the document, raise it or summarize in parts
  // when long documents miss terms
  const val MAX_INPUT_CHARS = 50_000

  private val STRING = mapOf("type" to "string")

  val SCHEMA =
    LlmResponseSchema(
      name = "document_context",
      schema =
        mapOf(
          "type" to "object",
          "properties" to
            mapOf(
              "summary" to STRING,
              "terms" to
                mapOf(
                  "type" to "array",
                  "items" to
                    mapOf(
                      "type" to "object",
                      "properties" to
                        mapOf(
                          "term" to STRING,
                          "doNotTranslate" to mapOf("type" to "boolean"),
                          "translations" to
                            mapOf(
                              "type" to "array",
                              "items" to
                                mapOf(
                                  "type" to "object",
                                  "properties" to mapOf("language" to STRING, "text" to STRING),
                                  "required" to listOf("language", "text"),
                                  "additionalProperties" to false,
                                ),
                            ),
                        ),
                      "required" to listOf("term", "doNotTranslate", "translations"),
                      "additionalProperties" to false,
                    ),
                ),
            ),
          "required" to listOf("summary", "terms"),
          "additionalProperties" to false,
        ),
    )

  fun sampledPlainText(
    paragraphs: List<String>,
    maxChars: Int = MAX_INPUT_CHARS,
  ): String {
    val plain = paragraphs.map { it.replace(DocumentAiTranslationPrompt.MARKUP, "").trim() }.filter { it.isNotEmpty() }
    val total = plain.sumOf { it.length + 1 }
    val step = (total + maxChars - 1) / maxChars
    return plain.filterIndexed { index, _ -> index % step == 0 }.joinToString("\n").take(maxChars)
  }

  fun render(
    documentName: String,
    sourceLanguage: String,
    targetLanguages: List<String>,
    text: String,
  ): String =
    """
    You prepare the translation of the document "$documentName" from $sourceLanguage to ${targetLanguages.joinToString()}.
    The document is split into parts that different translators translate separately. Give them what they need to stay consistent.

    Return JSON:
    - "summary": 2 to 4 sentences on what the document is, its domain, audience and tone.
    - "terms": up to 30 terms that recur or are specific to the domain: product and company names, defined terms like "Confidential Information", legal or technical terms. For each: "term" exactly as in the document, "doNotTranslate": true for names and brands that stay as they are, and "translations": the recommended translation for each target language as {"language": "<language tag>", "text": "<translation>"}, empty when doNotTranslate is true.

    The document (paragraphs, possibly a sample of a longer document):
    $text
    """.trimIndent()

  fun parse(
    response: String,
    languageTags: List<String>,
    objectMapper: ObjectMapper,
  ): DocumentAiContext? {
    val summary = LlmJsonExtractor.stringField(response, "summary", objectMapper)?.trim()?.takeIf { it.isNotEmpty() }
    val terms = LlmJsonExtractor.arrayItems(response, "terms", objectMapper).mapNotNull { parseTerm(it, languageTags) }
    if (summary == null && terms.isEmpty()) return null
    val termsByLanguage =
      languageTags.associateWith { tag ->
        terms.mapNotNull { term ->
          if (term.doNotTranslate) return@mapNotNull DocumentAiContext.Term(term.term, doNotTranslate = true)
          term.translations[tag]?.let { DocumentAiContext.Term(term.term, translation = it) }
        }
      }
    return DocumentAiContext(summary = summary, termsByLanguage = termsByLanguage)
  }

  private fun parseTerm(
    node: JsonNode,
    languageTags: List<String>,
  ): ParsedTerm? {
    val term = node.stringField("term")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val doNotTranslate = node.get("doNotTranslate")?.let { it.isBoolean && it.booleanValue() } == true
    val translations =
      node
        .get("translations")
        ?.takeIf { it.isArray }
        ?.mapNotNull { translation ->
          val language = translation.stringField("language")?.takeIf { it in languageTags } ?: return@mapNotNull null
          val text = translation.stringField("text")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          language to text
        }?.toMap()
    return ParsedTerm(term, doNotTranslate, translations.orEmpty())
  }

  private class ParsedTerm(
    val term: String,
    val doNotTranslate: Boolean,
    val translations: Map<String, String>,
  )

  private fun JsonNode.stringField(field: String): String? = get(field)?.takeIf { it.isString }?.asString()

  fun termsFor(
    context: DocumentAiContext,
    targetTag: String,
    glossarySources: Set<String>,
  ): List<Map<String, Any>> =
    context.termsByLanguage[targetTag]
      .orEmpty()
      .filter { it.term.lowercase() !in glossarySources }
      .map { term ->
        if (term.doNotTranslate) return@map mapOf("term" to term.term, "doNotTranslate" to true)
        mapOf("term" to term.term, "translation" to term.translation.orEmpty())
      }
}
