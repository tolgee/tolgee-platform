package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.development.testDataBuilder.data.McpLinguistTestData
import io.tolgee.mcp.McpConstants
import io.tolgee.mcp.McpEndpoint
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class McpLinguistToolsTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  private val args = mapOf("keyName" to "greeting", "languageTag" to "en")

  private companion object {
    val EE_TOOLS =
      setOf(
        "create_suggestion",
        "list_keys_with_suggestions",
        "list_suggestions",
        "accept_suggestion",
        "decline_suggestion",
        "list_branches",
      )
  }

  @BeforeEach
  fun setup() {
    mcpEndpointPath = McpConstants.LINGUIST_ENDPOINT_PATH
    data = createTestDataWithPak(base = McpLinguistTestData())
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)
  }

  @Test
  fun `linguist endpoint offers translation tools and no key-structure tools`() {
    val names = toolNames(client)

    assertThat(names).containsAll(McpEndpoint.LINGUIST_ONLY_TOOLS - EE_TOOLS)
    assertThat(names).containsAll(McpEndpoint.LINGUIST_SHARED_TOOLS - EE_TOOLS)
    assertThat(names).doesNotContain(
      "create_keys",
      "update_key",
      "delete_keys",
      "restore_key",
      "tag_keys",
      "untag_keys",
      "upload_image",
      "get_image_upload_url",
      "add_key_screenshots",
      "remove_key_screenshots",
      "store_big_meta",
      "create_branch",
      "delete_branch",
      "create_language",
      "create_project",
      "set_key_disabled_languages",
    )
  }

  @Test
  fun `a client that has not logged in can list the linguist tools`() {
    assertThat(toolNames(createMcpClientWithoutAuth())).contains("set_translation_state")
  }

  @Test
  fun `developer endpoint does not offer the linguist-only tools`() {
    mcpEndpointPath = McpConstants.DEVELOPER_ENDPOINT_PATH
    val developer = createMcpClientWithPak(data.apiKey.encodedKey!!)

    assertThat(toolNames(developer)).doesNotContainAnyElementsOf(McpEndpoint.LINGUIST_ONLY_TOOLS)
    assertThat(toolNames(developer)).contains("create_keys")
  }

  @Test
  fun `set_translation_state marks a translation reviewed and back`() {
    val reviewed = callToolAndGetJson(client, "set_translation_state", args + ("state" to "REVIEWED"))
    assertThat(reviewed["state"].asString()).isEqualTo("REVIEWED")

    val back = callToolAndGetJson(client, "set_translation_state", args + ("state" to "TRANSLATED"))
    assertThat(back["state"].asString()).isEqualTo("TRANSLATED")
  }

  @Test
  fun `set_translation_state is refused without the state-edit scope`() {
    val limited = clientWithScopes(Scope.TRANSLATIONS_VIEW, Scope.KEYS_VIEW, Scope.TRANSLATIONS_EDIT)

    assertToolFails(limited, "set_translation_state", args + ("state" to "REVIEWED"))
  }

  @Test
  fun `set_translation_outdated sets the flag that get_translations returns`() {
    val flagged = callToolAndGetJson(client, "set_translation_outdated", args + ("outdated" to true))
    assertThat(flagged["outdated"].asBoolean()).isTrue()

    val translations = callToolAndGetJson(client, "get_translations", mapOf("keyName" to "greeting"))["translations"]
    assertThat(translations[0]["outdated"].asBoolean()).isTrue()

    val cleared = callToolAndGetJson(client, "set_translation_outdated", args + ("outdated" to false))
    assertThat(cleared["outdated"].asBoolean()).isFalse()
  }

  @Test
  fun `set_translation_outdated is refused without the state-edit scope`() {
    val limited = clientWithScopes(Scope.TRANSLATIONS_VIEW, Scope.KEYS_VIEW, Scope.TRANSLATIONS_EDIT)

    assertToolFails(limited, "set_translation_outdated", args + ("outdated" to true))
  }

  @Test
  fun `translation comments can be added, listed and resolved`() {
    val added = callToolAndGetJson(client, "add_translation_comment", args + ("text" to "Tone is too formal"))
    assertThat(added["resolved"].asBoolean()).isFalse()

    val listed = callToolAndGetJson(client, "list_translation_comments", args)
    assertThat(listed["totalItems"].asLong()).isEqualTo(1)
    assertThat(listed["items"][0]["text"].asString()).isEqualTo("Tone is too formal")

    val resolved =
      callToolAndGetJson(
        client,
        "set_translation_comment_resolved",
        args + ("commentId" to added["id"].asLong()) + ("resolved" to true),
      )
    assertThat(resolved["resolved"].asBoolean()).isTrue()
  }

  @Test
  fun `comment tools are refused without their scopes`() {
    val commentId =
      callToolAndGetJson(
        client,
        "add_translation_comment",
        args + ("text" to "Check this"),
      )["id"].asLong()
    val limited = clientWithScopes(Scope.TRANSLATIONS_VIEW, Scope.KEYS_VIEW)

    assertToolFails(limited, "add_translation_comment", args + ("text" to "No right"))
    assertToolFails(
      limited,
      "set_translation_comment_resolved",
      mapOf("keyName" to "greeting", "languageTag" to "en", "commentId" to commentId, "resolved" to true),
    )
  }

  @Test
  fun `list_translation_comments is refused without a view scope`() {
    val limited = clientWithScopes(Scope.KEYS_VIEW)

    assertToolFails(limited, "list_translation_comments", args)
  }

  private fun clientWithScopes(vararg scopes: Scope): McpSyncClient {
    val limited =
      createTestDataWithPak(scopes.toSet(), pakKey = "limited_pak", base = McpLinguistTestData("limited", "limited"))
    return createMcpClientWithPak(limited.apiKey.encodedKey!!)
  }

  private fun toolNames(client: McpSyncClient) = client.listTools().tools().map { it.name() }
}
