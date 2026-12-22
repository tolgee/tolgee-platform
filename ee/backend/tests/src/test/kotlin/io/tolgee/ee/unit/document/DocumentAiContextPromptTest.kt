package io.tolgee.ee.unit.document

import io.tolgee.ee.service.document.DocumentAiContext
import io.tolgee.ee.service.document.DocumentAiContextPrompt
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.Item
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper

class DocumentAiContextPromptTest {
  private val objectMapper = JsonMapper.builder().build()

  private val response =
    """
    {"summary": "A mutual NDA between ACME and a supplier. Legal, formal tone.",
     "terms": [
       {"term": "Confidential Information", "doNotTranslate": false,
        "translations": [{"language": "cs", "text": "Důvěrné informace"}, {"language": "de", "text": "Vertrauliche Informationen"}]},
       {"term": "ACME Cloud", "doNotTranslate": true, "translations": []}
     ]}
    """.trimIndent()

  @Test
  fun `parses the summary and the terms with translations of the requested languages`() {
    val context = DocumentAiContextPrompt.parse(response, listOf("cs"), objectMapper)!!
    context.summary.assert.isEqualTo("A mutual NDA between ACME and a supplier. Legal, formal tone.")
    context.terms.assert.isEqualTo(
      listOf(
        DocumentAiContext.Term("Confidential Information", false, mapOf("cs" to "Důvěrné informace")),
        DocumentAiContext.Term("ACME Cloud", true, mapOf()),
      ),
    )
  }

  @Test
  fun `keeps the complete terms of a truncated response wrapped in prose`() {
    val truncated =
      "Here you go:\n```json\n" + response.substringBefore("{\"term\": \"ACME Cloud\"") + "{\"term\": \"ACM"
    val context = DocumentAiContextPrompt.parse(truncated, listOf("cs"), objectMapper)!!
    context.summary.assert.isNotNull()
    context.terms
      .map { it.term }
      .assert
      .isEqualTo(listOf("Confidential Information"))
  }

  @Test
  fun `garbage gives no context`() {
    DocumentAiContextPrompt.parse("I cannot help with that.", listOf("cs"), objectMapper).assert.isNull()
    DocumentAiContextPrompt.parse("{\"summary\": 42, \"terms\": \"x\"}", listOf("cs"), objectMapper).assert.isNull()
  }

  @Test
  fun `input is plain text sampled across the whole document`() {
    val paragraphs = (1..1000).map { "Paragraph <b1>$it</b1>{c1} text." }
    val text = DocumentAiContextPrompt.plainText(paragraphs, maxChars = 2_000)
    text.length.assert.isLessThanOrEqualTo(2_000)
    text.assert.doesNotContain("<b1>", "{c1}")
    text.assert.contains("Paragraph 1 text.")
    text.assert.contains("Paragraph 991 text.")
    DocumentAiContextPrompt.plainText(listOf("A <b1>b</b1>.", "C.")).assert.isEqualTo("A b.\nC.")
  }

  @Test
  fun `terms for a target language skip the ones the glossary covers`() {
    val context = DocumentAiContextPrompt.parse(response, listOf("cs", "de"), objectMapper)!!
    DocumentAiContextPrompt.termsFor(context, "de", setOf()).assert.isEqualTo(
      listOf(
        mapOf("term" to "Confidential Information", "translation" to "Vertrauliche Informationen"),
        mapOf("term" to "ACME Cloud", "doNotTranslate" to true),
      ),
    )
    DocumentAiContextPrompt
      .termsFor(context, "de", setOf("confidential information"))
      .map { it["term"] }
      .assert
      .isEqualTo(listOf("ACME Cloud"))
    DocumentAiContextPrompt
      .termsFor(context, "fr", setOf())
      .map { it["term"] }
      .assert
      .isEqualTo(listOf("ACME Cloud"))
  }

  @Test
  fun `extraction prompt carries the languages and the text`() {
    val prompt = DocumentAiContextPrompt.render("nda.docx", "English (en)", listOf("Czech (cs)"), "Body text.")
    prompt.assert.contains("nda.docx", "English (en)", "Czech (cs)", "Body text.")
  }

  @Test
  fun `chunk prompt carries the document summary and terminology`() {
    val prompt =
      DocumentAiTranslationPrompt.render(
        DocumentAiTranslationPrompt.Input(
          documentName = "nda.docx",
          sourceLanguage = "English (en)",
          targetLanguage = "Czech (cs)",
          projectDescription = null,
          languageNote = null,
          glossary = listOf(),
          before = listOf(),
          after = listOf(),
          items = listOf(Item("1", "The Confidential Information.")),
          documentSummary = "A mutual NDA.",
          terms = listOf(mapOf("term" to "Confidential Information", "translation" to "Důvěrné informace")),
        ),
        objectMapper,
      )
    prompt.assert.contains("A mutual NDA.", """{"term":"Confidential Information","translation":"Důvěrné informace"}""")
    prompt.indexOf("A mutual NDA.").assert.isLessThan(prompt.indexOf("Items to translate:"))
  }
}
