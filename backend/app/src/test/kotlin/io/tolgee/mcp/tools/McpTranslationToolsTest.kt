package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema
import io.tolgee.AbstractMcpTest
import io.tolgee.model.enums.TranslationState
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class McpTranslationToolsTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)

    // Create a key with a translation for testing
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "greeting", "translations" to mapOf("en" to "Hello"))),
      ),
    )
  }

  @Test
  fun `get_translations auto-resolves projectId from PAK`() {
    val json =
      callToolAndGetJson(
        client,
        "get_translations",
        mapOf("keyName" to "greeting"),
      )
    assertThat(json["keyName"].asString()).isEqualTo("greeting")
    assertThat(json["translations"].isArray).isTrue()
  }

  @Test
  fun `get_translations returns translations`() {
    val json =
      callToolAndGetJson(
        client,
        "get_translations",
        mapOf("projectId" to data.projectId, "keyName" to "greeting"),
      )
    assertThat(json).isNotNull()
    assertThat(json.has("keyName")).isTrue()
    assertThat(json["keyName"].asString()).isEqualTo("greeting")
    assertThat(json.has("translations")).isTrue()
    val translations = json["translations"]
    assertThat(translations.isArray).isTrue()
    val enTranslation =
      (0 until translations.size())
        .map { translations[it] }
        .find { it["languageTag"].asString() == "en" }
    assertThat(enTranslation).isNotNull()
    assertThat(enTranslation!!["text"].asString()).isEqualTo("Hello")
  }

  @Test
  fun `set_translation updates translation text`() {
    callTool(
      client,
      "set_translation",
      mapOf(
        "projectId" to data.projectId,
        "keyName" to "greeting",
        "translations" to mapOf("en" to "Hi there"),
      ),
    )

    val key = keyService.find(data.projectId, "greeting", null)!!
    val en = languageService.findByTag("en", data.projectId)!!
    val translation = translationService.find(key, en).orElse(null)
    assertThat(translation).isNotNull()
    assertThat(translation.text).isEqualTo("Hi there")
  }

  @Test
  fun `get_translations with language filter`() {
    // Create a second language and translation
    callTool(
      client,
      "create_language",
      mapOf("projectId" to data.projectId, "name" to "German", "tag" to "de"),
    )
    callTool(
      client,
      "set_translation",
      mapOf(
        "projectId" to data.projectId,
        "keyName" to "greeting",
        "translations" to mapOf("de" to "Hallo"),
      ),
    )

    // Request only German translations
    val json =
      callToolAndGetJson(
        client,
        "get_translations",
        mapOf("projectId" to data.projectId, "keyName" to "greeting", "languages" to listOf("de")),
      )
    assertThat(json).isNotNull()
    assertThat(json.has("translations")).isTrue()
    val translations = json["translations"]
    val languageTags = (0 until translations.size()).map { translations[it]["languageTag"].asString() }
    assertThat(languageTags).contains("de")
    assertThat(languageTags).doesNotContain("en")
  }

  @Test
  fun `set_translation_state sets the state and counts keys without a translation`() {
    callTool(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to listOf(mapOf("name" to "untranslated"))),
    )

    val json =
      callToolAndGetJson(
        client,
        "set_translation_state",
        mapOf(
          "projectId" to data.projectId,
          "keys" to listOf(mapOf("name" to "greeting"), mapOf("name" to "untranslated")),
          "languages" to listOf("en"),
          "state" to "REVIEWED",
        ),
      )

    assertThat(json["set"].asInt()).isEqualTo(1)
    assertThat(json["skippedWithoutTranslation"].asInt()).isEqualTo(1)
    val key = keyService.find(data.projectId, "greeting", null)!!
    val en = languageService.findByTag("en", data.projectId)!!
    assertThat(translationService.find(key, en).get().state).isEqualTo(TranslationState.REVIEWED)
  }

  @Test
  fun `set_translation_state refuses more than 1000 keys`() {
    val result =
      callTool(
        client,
        "set_translation_state",
        mapOf(
          "projectId" to data.projectId,
          "keys" to (0..1000).map { mapOf("name" to "key$it") },
          "languages" to listOf("en"),
          "state" to "REVIEWED",
        ),
      )

    assertThat(result.isError).isTrue()
    assertThat((result.content().first() as McpSchema.TextContent).text()).contains("1000")
  }

  @Test
  fun `set_translation_state refuses an unknown language`() {
    assertToolFails(
      client,
      "set_translation_state",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "greeting")),
        "languages" to listOf("xx"),
        "state" to "REVIEWED",
      ),
      expectedError = "language_not_found",
    )
  }
}
