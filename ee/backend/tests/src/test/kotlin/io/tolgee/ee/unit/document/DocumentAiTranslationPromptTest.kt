package io.tolgee.ee.unit.document

import io.tolgee.ee.service.document.DocumentAiTranslationPrompt
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.ContextParagraph
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.Item
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper

class DocumentAiTranslationPromptTest {
  private val objectMapper = JsonMapper.builder().build()

  @Test
  fun `splits items by count and source length`() {
    val items = (1..7).map { Item("$it", "x".repeat(40)) }
    DocumentAiTranslationPrompt
      .split(items, maxItems = 3, maxChars = 100)
      .map { batch -> batch.map { it.id } }
      .assert
      .isEqualTo(listOf(listOf("1", "2"), listOf("3", "4"), listOf("5", "6"), listOf("7")))
  }

  @Test
  fun `an item longer than the budget gets a request of its own`() {
    val items = listOf(Item("1", "short"), Item("2", "x".repeat(500)), Item("3", "short"))
    DocumentAiTranslationPrompt
      .split(items, maxItems = 60, maxChars = 100)
      .map { batch -> batch.map { it.id } }
      .assert
      .isEqualTo(listOf(listOf("1"), listOf("2"), listOf("3")))
  }

  @Test
  fun `context window takes the paragraphs around the chunk`() {
    val ordered = (1L..20L).toList()
    val (before, after) = DocumentAiTranslationPrompt.contextAround(ordered, listOf(8L, 9L, 11L), size = 5)
    before.assert.isEqualTo(listOf(3L, 4L, 5L, 6L, 7L))
    after.assert.isEqualTo(listOf(12L, 13L, 14L, 15L, 16L))
  }

  @Test
  fun `context window is cut at the document edges`() {
    val ordered = (1L..6L).toList()
    val (before, after) = DocumentAiTranslationPrompt.contextAround(ordered, listOf(1L, 2L), size = 5)
    before.assert.isEmpty()
    after.assert.isEqualTo(listOf(3L, 4L, 5L, 6L))
  }

  @Test
  fun `keeps tags and placeholders`() {
    DocumentAiTranslationPrompt
      .isValid("The <b1>parties</b1> agree{c1}.", "Strany se <b1>dohodly</b1>{c1}.")
      .assert
      .isTrue()
  }

  @Test
  fun `tags may move and reorder`() {
    DocumentAiTranslationPrompt
      .isValid("<b1>A</b1> and <t2>B</t2>", "<t2>B</t2> a <b1>A</b1>")
      .assert
      .isTrue()
  }

  @Test
  fun `rejects missing, renamed, extra or broken tags`() {
    val source = "The <b1>parties</b1> agree{c1}."
    listOf(
      "Strany se dohodly{c1}.",
      "Strany se <b2>dohodly</b2>{c1}.",
      "Strany se <b1>dohodly</b1>{c1}{c1}.",
      "Strany se <b1>dohodly{c1}.",
      "Strany se </b1>dohodly<b1>{c1}.",
      "Strany se <b1>dohodly</b1>.",
      "Strany se <b1>dohodly</b1>{c1} <b3>x</b3>.",
    ).forEach {
      DocumentAiTranslationPrompt
        .isValid(source, it)
        .assert
        .describedAs(it)
        .isFalse()
    }
  }

  @Test
  fun `rejects invalid ICU and accepts escaped braces`() {
    DocumentAiTranslationPrompt.isValid("Use '{'x'}'.", "Použij '{'x'}'.").assert.isTrue()
    DocumentAiTranslationPrompt.isValid("Use '{'x'}'.", "Použij {x.").assert.isFalse()
    DocumentAiTranslationPrompt.isValid("Text.", " ").assert.isFalse()
    DocumentAiTranslationPrompt.isValid("Text.", "Text {name}.").assert.isFalse()
  }

  @Test
  fun `parses translations by id and ignores unknown or malformed entries`() {
    val response =
      """
      ```json
      {"translations": [{"id": "1", "text": "Jedna"}, {"id": "2"}, {"id": "9", "text": "Navíc"}, "x"]}
      ```
      """.trimIndent()
    DocumentAiTranslationPrompt
      .parse(response, setOf("1", "2"), objectMapper)
      .assert
      .isEqualTo(mapOf("1" to "Jedna"))
  }

  @Test
  fun `salvages translations from truncated, wrapped or loosely shaped responses`() {
    listOf(
      """{"translations": [{"id": "1", "text": "Jedna"}, {"id": "2", "text": "Dva"}, {"id": "3", "te""",
      """Here you go: {"translations": [{"id": 1, "text": "Jedna"}, {"id": "2", "text": "Dva", "note": "x"}]} Done.""",
      "```json\n[{\"id\": \"1\", \"text\": \"Jedna\"}, {\"id\": \"2\", \"text\": \"Dva\"}]\n```",
      """{"translations": [{"id": "1", "text": "Jedna"}, {"id": "2", "text": "Dva\u0000"}]}""",
    ).forEach { response ->
      DocumentAiTranslationPrompt
        .parse(response, setOf("1", "2", "3"), objectMapper)
        .assert
        .describedAs(response)
        .isEqualTo(mapOf("1" to "Jedna", "2" to "Dva"))
    }
  }

  @Test
  fun `parses texts with brackets, braces and escapes`() {
    val response = """{"translations": [{"id": "1", "text": "Viz [1] a '{'x'}' \"citace\" {c1}"}]}"""
    DocumentAiTranslationPrompt
      .parse(response, setOf("1"), objectMapper)
      .assert
      .isEqualTo(mapOf("1" to "Viz [1] a '{'x'}' \"citace\" {c1}"))
  }

  @Test
  fun `with missing tags allowed, accepts dropped formatting tags but not lost placeholders or extra tags`() {
    val source = "<t1>W</t1>HAT<t2>''</t2>S IN THE <t3>B</t3>OX{c1}"
    DocumentAiTranslationPrompt.isValid(source, "WAS IST IN DER BOX{c1}").assert.isFalse()
    listOf("WAS IST IN DER BOX{c1}", "<t1>W</t1>AS IST IN DER <t3>B</t3>OX{c1}").forEach {
      DocumentAiTranslationPrompt
        .isValid(source, it, allowMissingTags = true)
        .assert
        .describedAs(it)
        .isTrue()
    }
    listOf(
      "WAS IST IN DER BOX",
      "<b9>WAS</b9> IST IN DER BOX{c1}",
      "<t1>W</t1>AS <t1>I</t1>ST{c1}",
      "<t1>WAS IST IN DER BOX{c1}",
    ).forEach {
      DocumentAiTranslationPrompt
        .isValid(source, it, allowMissingTags = true)
        .assert
        .describedAs(it)
        .isFalse()
    }
  }

  @Test
  fun `with missing tags allowed, still rejects a dropped hyperlink`() {
    val source = "See <a1>the terms</a1> and <b2>this</b2>."
    DocumentAiTranslationPrompt
      .isValid(
        source,
        "Viz <a1>podmínky</a1> a toto.",
        allowMissingTags = true,
      ).assert
      .isTrue()
    DocumentAiTranslationPrompt
      .isValid(
        source,
        "Viz podmínky a <b2>toto</b2>.",
        allowMissingTags = true,
      ).assert
      .isFalse()
  }

  @Test
  fun `unparseable response gives no translations`() {
    DocumentAiTranslationPrompt.parse("sorry", setOf("1"), objectMapper).assert.isEmpty()
  }

  @Test
  fun `prompt carries document, languages, descriptions, glossary, context and items`() {
    val prompt =
      DocumentAiTranslationPrompt.render(
        DocumentAiTranslationPrompt.Input(
          documentName = "nda.docx",
          sourceLanguage = "English (en)",
          targetLanguage = "Czech (cs)",
          projectDescription = "Legal documents of ACME.",
          languageNote = "Use formal Czech.",
          glossary = listOf(mapOf("source" to "Discloser", "target" to "Poskytovatel")),
          before = listOf(ContextParagraph("Previous paragraph.", "Předchozí odstavec.")),
          after = listOf(ContextParagraph("Next paragraph.", null)),
          items = listOf(Item("1", "The <b1>parties</b1> agree.")),
        ),
        objectMapper,
      )
    prompt.assert.contains("nda.docx", "English (en)", "Czech (cs)", "Legal documents of ACME.", "Use formal Czech.")
    prompt.assert.contains("Poskytovatel", "Předchozí odstavec.", "Next paragraph.")
    prompt.assert.contains("""{"id":"1","text":"The <b1>parties</b1> agree."}""")
    prompt.indexOf("Previous paragraph.").assert.isLessThan(prompt.indexOf("The <b1>parties</b1> agree."))
  }
}
