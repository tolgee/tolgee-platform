package io.tolgee.ee.service.document

import io.tolgee.dtos.LlmResponseSchema
import tools.jackson.core.JacksonException
import tools.jackson.core.JsonToken
import tools.jackson.databind.ObjectMapper

/** What one document version is about, extracted once and given to every chunk of its AI translation. */
data class DocumentAiContext(
  val version: Int = 0,
  val languages: List<String> = listOf(),
  val jobId: Long = 0,
  val summary: String? = null,
  val terms: List<Term> = listOf(),
) {
  data class Term(
    val term: String = "",
    val doNotTranslate: Boolean = false,
    val translations: Map<String, String> = mapOf(),
  )
}

/** Built-in prompt extracting a summary and the key terms of a whole document. */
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

  fun plainText(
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

  /** Tolerant: keeps the complete terms of a truncated response, null when there is nothing usable. */
  fun parse(
    response: String,
    languageTags: List<String>,
    objectMapper: ObjectMapper,
  ): DocumentAiContext? {
    val summary = stringField(response, "summary", objectMapper)?.trim()?.takeIf { it.isNotEmpty() }
    val terms =
      DocumentAiTranslationPrompt.arrayItems(response, "terms", objectMapper).mapNotNull { node ->
        val term =
          node
            .get("term")
            ?.takeIf { it.isString }
            ?.asString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val translations =
          node
            .get("translations")
            ?.takeIf { it.isArray }
            ?.mapNotNull { translation ->
              val language =
                translation.get("language")?.takeIf { it.isString }?.asString()?.takeIf {
                  it in
                    languageTags
                }
              val text =
                translation
                  .get("text")
                  ?.takeIf { it.isString }
                  ?.asString()
                  ?.takeIf { it.isNotBlank() }
              if (language == null || text == null) return@mapNotNull null
              language to text
            }?.toMap()
        if (term == null) return@mapNotNull null
        val doNotTranslate = node.get("doNotTranslate")?.let { it.isBoolean && it.booleanValue() } == true
        DocumentAiContext.Term(term, doNotTranslate, translations ?: mapOf())
      }
    if (summary == null && terms.isEmpty()) return null
    return DocumentAiContext(summary = summary, terms = terms)
  }

  /** The terms for the chunk prompt in [targetTag], without the ones the project glossary already covers. */
  fun termsFor(
    context: DocumentAiContext,
    targetTag: String,
    glossarySources: Set<String>,
  ): List<Map<String, Any>> =
    context.terms
      .filter { it.term.lowercase() !in glossarySources }
      .mapNotNull { term ->
        if (term.doNotTranslate) return@mapNotNull mapOf("term" to term.term, "doNotTranslate" to true)
        term.translations[targetTag]?.let { mapOf("term" to term.term, "translation" to it) }
      }

  private fun stringField(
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
        parser.nextToken()?.takeIf { it == JsonToken.VALUE_STRING }?.let { parser.string }
      }
    } catch (_: JacksonException) {
      null
    }
  }
}
