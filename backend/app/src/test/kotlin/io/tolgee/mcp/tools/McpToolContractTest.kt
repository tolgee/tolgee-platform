package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema
import io.tolgee.AbstractMcpTest
import io.tolgee.mcp.McpConstants
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tools.jackson.databind.JsonNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class McpToolContractTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)
  }

  @Test
  fun `a missing key fails the same way in every tool, with a code and the name`() {
    listOf(
      "get_key" to mapOf("keyName" to "missing"),
      "get_translations" to mapOf("keyName" to "missing"),
      "set_translation" to mapOf("keyName" to "missing", "translations" to mapOf("en" to "Hi")),
      "delete_keys" to mapOf("keyNames" to listOf("missing")),
      "tag_keys" to mapOf("keyNames" to listOf("missing"), "tags" to listOf("a")),
      "machine_translate" to mapOf("keyNames" to listOf("missing"), "targetLanguageTags" to listOf("en")),
      "get_key_screenshots" to mapOf("keyName" to "missing"),
      "set_translation_state" to mapOf("keyName" to "missing", "languageTag" to "en", "state" to "REVIEWED"),
    ).forEach { (tool, arguments) ->
      val error = callToolAndGetError(client, tool, arguments)
      assertThat(error["code"].asString()).describedAs(tool).isEqualTo("key_not_found")
      assertThat(error["params"][0].asString()).describedAs(tool).isEqualTo("missing")
    }
  }

  @Test
  fun `an error without parameters carries only the code`() {
    val result =
      callTool(
        client,
        "create_project",
        mapOf(
          "name" to "x",
          "organizationId" to 1,
          "languages" to listOf<Any>(),
        ),
      )

    assertThat(result.isError).isTrue()
    assertThat((result.content().first() as McpSchema.TextContent).text())
      .isEqualTo("""{"code":"pak_access_not_allowed"}""")
  }

  @Test
  fun `an unknown argument is refused by name, also inside a list item, and nothing is created`() {
    val topLevel = callToolAndGetError(client, "get_key", mapOf("keyName" to "a", "namepsace" to "ns"))
    assertThat(topLevel["code"].asString()).isEqualTo("request_validation_error")
    assertThat(topLevel["params"][0].asString()).contains("namepsace")

    val nested =
      callToolAndGetError(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "a", "descripton" to "x"))))
    assertThat(nested["params"][0].asString()).contains("descripton")
    assertThat(callToolAndGetJson(client, "list_keys")["totalItems"].asInt()).isEqualTo(0)
  }

  @Test
  fun `a missing or mistyped argument fails with the same code`() {
    listOf(mapOf<String, Any?>(), mapOf("keyName" to 5)).forEach {
      val error = callToolAndGetError(client, "get_key", it)
      assertThat(error["code"].asString()).isEqualTo("request_validation_error")
      assertThat(error["params"][0].asString()).contains("keyName")
    }
  }

  @Test
  fun `free-form objects take any property`() {
    assertToolSucceeds(
      client,
      "create_keys",
      mapOf(
        "keys" to
          listOf(mapOf("name" to "a", "custom" to mapOf("anything" to 1), "translations" to mapOf("en" to "A"))),
      ),
    )
  }

  @Test
  fun `argument names of older versions still work`() {
    enableNamespaces(data.projectId)
    assertToolSucceeds(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "a", "namespace" to "ns"))))

    val updated =
      callToolAndGetJson(
        client,
        "update_key",
        mapOf("keyName" to "a", "keyNamespace" to "ns", "newName" to "b"),
      )

    assertThat(updated["keyName"].asString()).isEqualTo("b")
    assertThat(updated["namespace"].asString()).isEqualTo("ns")
  }

  @Test
  fun `update_key keeps the name when no new name is given`() {
    assertToolSucceeds(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "a"))))

    val updated = callToolAndGetJson(client, "update_key", mapOf("keyName" to "a", "newDescription" to "d"))

    assertThat(updated["keyName"].asString()).isEqualTo("a")
    assertThat(callToolAndGetJson(client, "get_key", mapOf("keyName" to "a"))["description"].asString())
      .isEqualTo("d")
  }

  @Test
  fun `closed sets are in the schema and a wrong value is answered with the allowed ones`() {
    val tools = client.listTools().tools().associateBy { it.name() }
    val state = (tools["set_translation_state"]!!.inputSchema()["properties"] as Map<*, *>)["state"] as Map<*, *>
    assertThat(state["enum"]).isEqualTo(listOf("TRANSLATED", "REVIEWED"))
    tools.values.forEach {
      assertThat(it.inputSchema()["additionalProperties"]).describedAs(it.name()).isEqualTo(false)
    }

    assertToolSucceeds(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "a"))))
    val error =
      callToolAndGetError(
        client,
        "set_translation_state",
        mapOf("keyName" to "a", "languageTag" to "en", "state" to "DONE"),
      )
    assertThat(error["code"].asString()).isEqualTo("request_validation_error")
    assertThat(error["params"][0].asString()).contains("state", "TRANSLATED", "REVIEWED")
  }

  @Test
  fun `an unknown language is an error, not an empty answer`() {
    assertToolSucceeds(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "a"))))

    assertToolFails(client, "search_keys", mapOf("query" to "a", "languageTag" to "xx"), "language_not_found")
    assertToolFails(
      client,
      "get_translations",
      mapOf("keyName" to "a", "languages" to listOf("xx")),
      "language_not_found",
    )
  }

  @Test
  fun `create_keys refuses a translation in an unknown language instead of dropping it`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf("keys" to listOf(mapOf("name" to "a", "translations" to mapOf("en" to "Hello", "xx" to "Hi")))),
      "language_not_found",
    )

    assertThat(callToolAndGetJson(client, "list_keys")["totalItems"].asInt()).isZero()
  }

  @Test
  fun `get_translations lists the languages the key is not translated in`() {
    assertToolSucceeds(client, "create_language", mapOf("name" to "German", "tag" to "de"))
    assertToolSucceeds(
      client,
      "create_keys",
      mapOf("keys" to listOf(mapOf("name" to "a", "translations" to mapOf("en" to "Hello")))),
    )

    val translations = callToolAndGetJson(client, "get_translations", mapOf("keyName" to "a"))["translations"]

    assertThat(translations.values().map { it["languageTag"].asString() }).containsExactly("de", "en")
    assertThat(translations[0]["text"].isNull).isTrue()
    assertThat(translations[0]["state"].asString()).isEqualTo("UNTRANSLATED")
    assertThat(translations[1]["text"].asString()).isEqualTo("Hello")
  }

  @Test
  fun `percent and underscore in a search are literal`() {
    assertToolSucceeds(
      client,
      "create_keys",
      mapOf(
        "keys" to
          listOf(
            mapOf("name" to "pay", "tags" to listOf("pay")),
            mapOf("name" to "p_y", "tags" to listOf("p_y", "100%")),
          ),
      ),
    )

    fun tags(search: String) =
      callToolAndGetJson(client, "list_tags", mapOf("search" to search))["items"].values().map { it["name"].asString() }

    assertThat(tags("p_y")).containsExactly("p_y")
    assertThat(tags("%")).containsExactly("100%")
    assertThat(tags("pa")).containsExactly("pay")
  }

  @Test
  fun `namespaces are paged`() {
    enableNamespaces(data.projectId)
    createKeys(mapOf("name" to "a", "namespace" to "pay"), mapOf("name" to "b", "namespace" to "p_y"))

    val namespaces = callToolAndGetJson(client, "list_namespaces")

    assertThat(namespaces["items"].values().map { it["name"].asString() }).containsExactlyInAnyOrder("p_y", "pay")
    assertThat(namespaces["totalItems"].asInt()).isEqualTo(2)
  }

  @Test
  fun `percent and underscore are literal in the screenshot search`() {
    createKeys(
      mapOf(
        "name" to "a",
        "screenshots" to listOf(mapOf("uploadedImageId" to uploadImage(client), "description" to "50% off")),
      ),
    )

    fun screenshots(search: String) =
      callToolAndGetJson(client, "list_screenshots", mapOf("search" to search))["totalItems"].asInt()
    assertThat(screenshots("%")).isEqualTo(1)
    assertThat(screenshots("5_%")).isEqualTo(0)
  }

  @Test
  fun `a screenshot comes with URLs that serve the image`() {
    createKeyWithScreenshotAndKeyWithout()

    val screenshot = callToolAndGetJson(client, "list_screenshots")["items"][0]
    listOf("url", "thumbnailUrl").forEach {
      val response =
        HttpClient
          .newHttpClient()
          .send(
            HttpRequest.newBuilder(URI.create(screenshot[it].asString())).build(),
            HttpResponse.BodyHandlers.ofByteArray(),
          )
      assertThat(response.statusCode()).describedAs(it).isEqualTo(200)
      assertThat(response.body().size).describedAs(it).isGreaterThan(0)
    }
    assertThat(callToolAndGetJson(client, "get_key_screenshots", mapOf("keyName" to "with"))["screenshots"][0]["url"])
      .isNotNull
  }

  @Test
  fun `list_keys finds the keys of a screenshot`() {
    createKeyWithScreenshotAndKeyWithout()
    val screenshot = callToolAndGetJson(client, "list_screenshots")["items"][0]

    val keys =
      callToolAndGetJson(client, "list_keys", mapOf("filterScreenshotId" to screenshot["screenshotId"].asLong()))
    assertThat(keys["items"].values().map { it["keyName"].asString() }).containsExactly("with")
  }

  private fun createKeyWithScreenshotAndKeyWithout() {
    createKeys(
      mapOf("name" to "with", "screenshots" to listOf(mapOf("uploadedImageId" to uploadImage(client)))),
      mapOf("name" to "without"),
    )
  }

  private fun createKeys(vararg keys: Map<String, Any?>) {
    assertToolSucceeds(client, "create_keys", mapOf("keys" to keys.toList()))
  }

  @Test
  fun `get_project tells what the project and the credential allow`() {
    val project = callToolAndGetJson(client, "get_project")

    assertThat(project["id"].asLong()).isEqualTo(data.projectId)
    assertThat(project["baseLanguageTag"].asString()).isEqualTo("en")
    assertThat(project["languages"].values().map { it["tag"].asString() }).containsExactly("en")
    assertThat(project["useNamespaces"].asBoolean()).isFalse()
    assertThat(project["suggestionsMode"].asString()).isEqualTo("DISABLED")
    assertThat(project["enabledFeatures"].isArray).isTrue()
    assertThat(project["scopes"].values().map { it.asString() }).contains("keys.create", "translations.view")
  }

  @Test
  fun `the linguist endpoint offers the project and screenshot read tools`() {
    val linguist = createMcpClientWithPak(data.apiKey.encodedKey!!, McpConstants.LINGUIST_ENDPOINT_PATH)

    val names = linguist.listTools().tools().map { it.name() }

    assertThat(names).contains("get_project", "get_key_screenshots", "list_screenshots")
    assertThat(names).doesNotContain("delete_screenshots", "add_key_screenshots")
  }

  @Test
  fun `only tools that remove data for good are destructive`() {
    val tools = client.listTools().tools()

    assertThat(tools.filter { it.annotations().destructiveHint() }.map { it.name() })
      .containsExactlyInAnyOrder(
        "remove_key_screenshots",
        "delete_screenshots",
        "delete_branch",
        "merge_branch",
        "delete_glossary",
        "delete_glossary_terms",
      )
    tools.filter { it.annotations().readOnlyHint() }.forEach {
      assertThat(it.annotations().idempotentHint()).describedAs(it.name()).isTrue()
    }
    val idempotentWrites =
      tools.filter { !it.annotations().readOnlyHint() && it.annotations().idempotentHint() }.map { it.name() }
    assertThat(idempotentWrites).contains("set_translation", "update_key", "tag_keys", "set_key_disabled_languages")
    assertThat(idempotentWrites).doesNotContain("create_keys", "delete_keys", "machine_translate")
  }

  @Test
  fun `every tool declares the object it returns`() {
    listOf(McpConstants.DEVELOPER_ENDPOINT_PATH, McpConstants.LINGUIST_ENDPOINT_PATH).forEach { endpoint ->
      val tools = createMcpClientWithPak(data.apiKey.encodedKey!!, endpoint).listTools().tools()

      tools.forEach {
        assertThat(it.outputSchema()?.get("type")).describedAs("$endpoint ${it.name()}").isEqualTo("object")
      }
    }
  }

  @Test
  fun `a successful call returns its result as structured content and as the same JSON text`() {
    val result = callTool(client, "list_keys")

    val text = (result.content().first() as McpSchema.TextContent).text()
    assertThat(text).isEqualTo("""{"items":[],"page":0,"totalPages":0,"totalItems":0}""")
    assertThat(objectMapper.valueToTree<JsonNode>(result.structuredContent())).isEqualTo(objectMapper.readTree(text))
  }

  @Test
  fun `structured content keeps null fields and nested objects`() {
    val usageContext = listOf(mapOf("component" to "Checkout", "description" to "Pay button"))
    assertToolSucceeds(
      client,
      "create_keys",
      mapOf("keys" to listOf(mapOf("name" to "a", "usageContext" to usageContext))),
    )

    val structured =
      objectMapper.valueToTree<JsonNode>(
        callTool(client, "get_key", mapOf("keyName" to "a")).structuredContent(),
      )

    assertThat(structured.has("namespace")).isTrue()
    assertThat(structured["namespace"].isNull).isTrue()
    assertThat(structured["usageContext"][0]["component"].asString()).isEqualTo("Checkout")
  }

  @Test
  fun `no tool description contains an em dash`() {
    client.listTools().tools().forEach {
      assertThat(objectMapper.writeValueAsString(it)).describedAs(it.name()).doesNotContain("—")
    }
  }

  @Test
  fun `language statistics name what is counted in keys and what in words`() {
    assertToolSucceeds(
      client,
      "create_keys",
      mapOf(
        "keys" to
          listOf(
            mapOf("name" to "a", "translations" to mapOf("en" to "one two three")),
            mapOf("name" to "b"),
            mapOf("name" to "c"),
          ),
      ),
    )

    val english = callToolAndGetJson(client, "get_project_language_statistics")["items"][0]

    assertThat(english["translatedKeys"].asInt()).isEqualTo(1)
    assertThat(english["untranslatedKeys"].asInt()).isEqualTo(2)
    assertThat(english["translatedKeysPercentage"].asDouble()).isEqualTo(33.33)
    assertThat(english.has("translatedWordsPercentage")).isTrue()
    assertThat(english.has("translatedPercentage")).isFalse()
  }
}
