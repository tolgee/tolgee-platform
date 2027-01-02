package io.tolgee.mcp

import io.tolgee.AbstractMcpTest
import io.tolgee.testing.WithoutEeTest
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@WithoutEeTest
class McpWithoutEeTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData

  private val eePresent: Boolean by lazy {
    try {
      Class.forName("io.tolgee.ee.service.branching.BranchServiceImpl")
      true
    } catch (_: ClassNotFoundException) {
      false
    }
  }

  private val coreTools =
    setOf(
      "list_projects",
      "create_project",
      "get_project_language_statistics",
      "list_keys",
      "search_keys",
      "create_keys",
      "get_key",
      "update_key",
      "delete_keys",
      "list_languages",
      "create_language",
      "get_translations",
      "set_translation",
      "list_tags",
      "tag_keys",
      "untag_keys",
      "list_namespaces",
      "get_batch_job_status",
      "machine_translate",
      "store_big_meta",
      "get_image_upload_url",
      "upload_image",
      "add_key_screenshots",
      "get_key_screenshots",
      "remove_key_screenshots",
      "list_screenshots",
      "delete_screenshots",
      "set_key_disabled_languages",
      "restore_key",
    )

  private val eeTools =
    setOf(
      "list_branches",
      "create_branch",
      "delete_branch",
      "preview_branch_merge",
      "resolve_branch_merge_conflicts",
      "merge_branch",
      "list_keys_with_suggestions",
      "list_suggestions",
      "accept_suggestion",
      "decline_suggestion",
      "get_project_description",
      "set_project_description",
      "list_language_descriptions",
      "set_language_description",
      "list_glossaries",
      "get_glossary",
      "create_glossary",
      "update_glossary",
      "delete_glossary",
      "list_glossary_terms",
      "create_glossary_term",
      "update_glossary_term",
      "delete_glossary_terms",
      "set_glossary_term_translation",
      "list_glossary_activity",
      "list_glossary_activity_modified_entities",
      "list_project_glossaries",
      "get_glossary_highlights",
    )

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
  }

  @Test
  fun `core tools are always available`() {
    val client = createMcpClientWithPak(data.apiKey.encodedKey!!)
    val toolNames =
      client
        .listTools()
        .tools()
        .map { it.name() }
        .toSet()
    assertThat(toolNames).containsAll(coreTools)
  }

  @Test
  fun `ee tools are only available with EE module`() {
    val client = createMcpClientWithPak(data.apiKey.encodedKey!!)
    val toolNames =
      client
        .listTools()
        .tools()
        .map { it.name() }
        .toSet()
    if (eePresent) {
      assertThat(toolNames).containsAll(eeTools)
    } else {
      assertThat(toolNames).doesNotContainAnyElementsOf(eeTools)
    }
  }
}
