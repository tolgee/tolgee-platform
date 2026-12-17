package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort

class McpTagToolsTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)
  }

  @Test
  fun `tag_keys refuses a blank tag name`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "taggable.key")),
      ),
    )

    assertToolFails(
      client,
      "tag_keys",
      mapOf(
        "projectId" to data.projectId,
        "keyNames" to listOf("taggable.key"),
        "tags" to listOf(" "),
      ),
      expectedError = "must not be blank",
    )
  }

  @Test
  fun `list_tags auto-resolves projectId from PAK`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "auto.key")),
      ),
    )
    callTool(
      client,
      "tag_keys",
      mapOf("projectId" to data.projectId, "keyNames" to listOf("auto.key"), "tags" to listOf("auto-tag")),
    )

    val json = callToolAndGetJson(client, "list_tags")
    assertThat(json["items"].isArray).isTrue()
    val tagNames = (0 until json["items"].size()).map { json["items"][it]["name"].asString() }
    assertThat(tagNames).contains("auto-tag")
  }

  @Test
  fun `tag_keys tags keys`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "taggable.key")),
      ),
    )

    val json =
      callToolAndGetJson(
        client,
        "tag_keys",
        mapOf("projectId" to data.projectId, "keyNames" to listOf("taggable.key"), "tags" to listOf("my-tag")),
      )
    assertThat(json["tagged"].asBoolean()).isTrue()
    assertThat(json["keyCount"].asInt()).isEqualTo(1)

    val tags =
      tagService.getProjectTags(
        data.projectId,
        null,
        PageRequest.of(0, 100, Sort.by("name")),
      )
    assertThat(tags.content.map { it.name }).contains("my-tag")
  }

  @Test
  fun `list_tags returns project tags`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "tagged.key")),
      ),
    )
    callTool(
      client,
      "tag_keys",
      mapOf("projectId" to data.projectId, "keyNames" to listOf("tagged.key"), "tags" to listOf("my-tag")),
    )

    val json = callToolAndGetJson(client, "list_tags", mapOf("projectId" to data.projectId))
    assertThat(json["items"].isArray).isTrue()
    val tagNames = (0 until json["items"].size()).map { json["items"][it]["name"].asString() }
    assertThat(tagNames).contains("my-tag")

    val dbTags =
      tagService.getProjectTags(
        data.projectId,
        null,
        PageRequest.of(0, 100, Sort.by("name")),
      )
    assertThat(dbTags.content.map { it.name }).contains("my-tag")
  }

  @Test
  fun `list_tags with search filter`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "multi.tag.key")),
      ),
    )
    callTool(
      client,
      "tag_keys",
      mapOf(
        "projectId" to data.projectId,
        "keyNames" to listOf("multi.tag.key"),
        "tags" to listOf("alpha-tag", "beta-tag"),
      ),
    )

    val json =
      callToolAndGetJson(
        client,
        "list_tags",
        mapOf("projectId" to data.projectId, "search" to "alpha"),
      )
    assertThat(json["items"].isArray).isTrue()
    val tagNames = (0 until json["items"].size()).map { json["items"][it]["name"].asString() }
    assertThat(tagNames).contains("alpha-tag")
    assertThat(tagNames).doesNotContain("beta-tag")

    val dbTags =
      tagService.getProjectTags(
        data.projectId,
        null,
        PageRequest.of(0, 100, Sort.by("name")),
      )
    assertThat(dbTags.content.map { it.name }).contains("alpha-tag", "beta-tag")
  }

  @Test
  fun `untag_keys removes only the named tags`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "untag.key", "tags" to listOf("keep", "drop"))),
      ),
    )

    val result =
      callTool(
        client,
        "untag_keys",
        mapOf(
          "projectId" to data.projectId,
          "keys" to listOf(mapOf("name" to "untag.key")),
          "tags" to listOf("drop", "never-had"),
        ),
      )

    assertThat(result.isError).isFalse()
    val json = callToolAndGetJson(client, "get_key", mapOf("projectId" to data.projectId, "keyName" to "untag.key"))
    assertThat(json["tags"].toList().map { it.asString() }).containsExactly("keep")
  }

  @Test
  fun `untag_keys reports keys that do not exist`() {
    val result =
      callTool(
        client,
        "untag_keys",
        mapOf(
          "projectId" to data.projectId,
          "keys" to listOf(mapOf("name" to "missing.key")),
          "tags" to listOf("drop"),
        ),
      )

    assertThat(result.isError).isTrue()
  }

  @Test
  fun `list_keys and search_keys show tags`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "shown.key", "tags" to listOf("visible"))),
      ),
    )

    val listed = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId))
    assertThat(
      listed["items"]
        .toList()
        .first {
          it["keyName"].asString() == "shown.key"
        }["tags"]
        .toList()
        .map { it.asString() },
    ).containsExactly("visible")
    val found = callToolAndGetJson(client, "search_keys", mapOf("projectId" to data.projectId, "query" to "shown"))
    assertThat(
      found["items"]
        .toList()
        .first {
          it["keyName"].asString() == "shown.key"
        }["tags"]
        .toList()
        .map { it.asString() },
    ).containsExactly("visible")
  }
}
