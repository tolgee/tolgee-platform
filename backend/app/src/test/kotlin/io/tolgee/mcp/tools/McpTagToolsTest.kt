package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.activity.TagActivitySnapshot
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import tools.jackson.databind.JsonNode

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
  fun `get_key, list_keys and search_keys return the tags of a key`() {
    createKeys("tagged.key", "plain.key")
    tag("tagged.key", "zeta", "alpha")

    val key = callToolAndGetJson(client, "get_key", mapOf("projectId" to data.projectId, "keyName" to "tagged.key"))
    assertThat(key["tags"].strings()).containsExactly("alpha", "zeta")

    val listed = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId))
    assertThat(tagsOf(listed, "tagged.key")).containsExactly("alpha", "zeta")
    assertThat(tagsOf(listed, "plain.key")).isEmpty()

    val found =
      callToolAndGetJson(client, "search_keys", mapOf("projectId" to data.projectId, "query" to "tagged.key"))
    assertThat(tagsOf(found, "tagged.key")).containsExactly("alpha", "zeta")
  }

  @Test
  fun `list_keys and search_keys filter by tag`() {
    createKeys("tagged.key", "plain.key")
    tag("tagged.key", "outdated")

    val listed =
      callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId, "filterTag" to "outdated"))
    assertThat(keyNamesOf(listed)).containsExactly("tagged.key")

    val found =
      callToolAndGetJson(
        client,
        "search_keys",
        mapOf("projectId" to data.projectId, "query" to "key", "filterTag" to "outdated"),
      )
    assertThat(keyNamesOf(found)).containsExactly("tagged.key")

    listOf("missing", "OUTDATED", "outdate%").forEach {
      val none = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId, "filterTag" to it))
      assertThat(keyNamesOf(none)).describedAs(it).isEmpty()
    }
  }

  @Test
  fun `untag_keys removes only the given tags and drops a tag left unused`() {
    createKeys("tagged.key", "other.key")
    tag("tagged.key", "outdated", "keep")
    tag("other.key", "keep")

    val json =
      callToolAndGetJson(
        client,
        "untag_keys",
        mapOf(
          "projectId" to data.projectId,
          "keyNames" to listOf("tagged.key"),
          "tags" to listOf("outdated", "not-on-this-key"),
        ),
      )
    assertThat(json["untagged"].asBoolean()).isTrue()
    assertThat(json["keyCount"].asInt()).isEqualTo(1)

    val listed = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId))
    assertThat(tagsOf(listed, "tagged.key")).containsExactly("keep")
    assertThat(tagsOf(listed, "other.key")).containsExactly("keep")

    val projectTags = tagService.getProjectTags(data.projectId, null, PageRequest.of(0, 100, Sort.by("name")))
    assertThat(projectTags.content.map { it.name }).containsExactly("keep")
  }

  @Test
  fun `untag_keys fails for an unknown key and changes nothing`() {
    createKeys("tagged.key")
    tag("tagged.key", "outdated")

    expectToolFailure {
      callTool(
        client,
        "untag_keys",
        mapOf(
          "projectId" to data.projectId,
          "keyNames" to listOf("tagged.key", "missing.key"),
          "tags" to listOf("outdated"),
        ),
      )
    }

    val listed = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId))
    assertThat(tagsOf(listed, "tagged.key")).containsExactly("outdated")
  }

  @Test
  fun `create_keys trims tags, skips blank ones and refuses a too long one`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "tagged.key", "tags" to listOf(" spaced ", " "))),
      ),
    )
    val key = callToolAndGetJson(client, "get_key", mapOf("projectId" to data.projectId, "keyName" to "tagged.key"))
    assertThat(key["tags"].strings()).containsExactly("spaced")

    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "other.key", "tags" to listOf("x".repeat(101)))),
      ),
      expectedError = "tag_too_log",
    )
  }

  @Test
  fun `tag_keys and untag_keys store activity`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "first"), mapOf("name" to "second", "tags" to listOf("old"))),
      ),
    )
    val before = activity().size

    fun call(
      tool: String,
      vararg tags: String,
    ) = callTool(
      client,
      tool,
      mapOf("projectId" to data.projectId, "keyNames" to listOf("first", "second"), "tags" to tags.toList()),
    )
    call("tag_keys", "old", "new")
    call("tag_keys", "old", "new")
    call("untag_keys", "old", "missing")

    assertThat(activity().drop(before).joinToString("\n")).isEqualTo(
      """
      KEY_TAGS_EDIT by user
        ADD KeyMeta(first): tags [] -> [new, old] | data {} | relations [key=Key(first)] | Branch(main)
        MOD KeyMeta(second): tags [old] -> [new, old] | data {} | relations [key=Key(second)] | Branch(main)
        described by Key(first): {name=first} | relations []
        described by Key(second): {name=second} | relations []
      KEY_TAGS_EDIT by user
        MOD KeyMeta(first): tags [new, old] -> [new] | data {} | relations [key=Key(first)] | Branch(main)
        MOD KeyMeta(second): tags [new, old] -> [new] | data {} | relations [key=Key(second)] | Branch(main)
        described by Key(first): {name=first} | relations []
        described by Key(second): {name=second} | relations []
      """.trimIndent(),
    )
  }

  private fun createKeys(vararg names: String) {
    callTool(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to names.map { mapOf("name" to it) }),
    )
  }

  private fun tag(
    keyName: String,
    vararg tags: String,
  ) {
    callTool(
      client,
      "tag_keys",
      mapOf("projectId" to data.projectId, "keyNames" to listOf(keyName), "tags" to tags.toList()),
    )
  }

  private fun JsonNode.elements(): List<JsonNode> = (0 until size()).map { this[it] }

  private fun JsonNode.strings(): List<String> = elements().map { it.asString() }

  private fun keyNamesOf(json: JsonNode): List<String> = json["items"].elements().map { it["keyName"].asString() }

  private fun tagsOf(
    json: JsonNode,
    keyName: String,
  ): List<String> = json["items"].elements().single { it["keyName"].asString() == keyName }["tags"].strings()

  private fun activity() = executeInNewTransaction { TagActivitySnapshot(entityManager, data.projectId).get() }
}
