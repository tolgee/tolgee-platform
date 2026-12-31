package io.tolgee.ee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.ee.development.AiPromptCustomizationTestData
import io.tolgee.model.ApiKey
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class McpAiDescriptionToolsTest : AbstractMcpTest() {
  private lateinit var testData: AiPromptCustomizationTestData
  private lateinit var client: McpSyncClient

  @BeforeEach
  fun setup() {
    testData = AiPromptCustomizationTestData()
    testDataService.saveTestData(testData.root)
    client = createMcpClientWithPat(testData.ownerPat.token!!)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `get_project_description returns the description`() {
    val json = callToolAndGetJson(client, "get_project_description", projectArgument())

    assertThat(json["description"].asString()).isEqualTo("Project description")
  }

  @Test
  fun `set_project_description replaces the description`() {
    val json = callToolAndGetJson(client, "set_project_description", projectArgument("description" to "New"))

    assertThat(json["description"].asString()).isEqualTo("New")
    assertThat(projectService.get(testData.project.id).aiTranslatorPromptDescription).isEqualTo("New")
  }

  @Test
  fun `set_project_description clears the description when it is empty or left out`() {
    callToolAndGetJson(client, "set_project_description", projectArgument("description" to ""))
    assertThat(projectService.get(testData.project.id).aiTranslatorPromptDescription).isNull()

    callToolAndGetJson(client, "set_project_description", projectArgument("description" to "New"))
    callToolAndGetJson(client, "set_project_description", projectArgument())
    assertThat(projectService.get(testData.project.id).aiTranslatorPromptDescription).isNull()
  }

  @Test
  fun `set_project_description refuses a description over 2000 characters`() {
    assertToolFails(
      client,
      "set_project_description",
      projectArgument("description" to "a".repeat(2001)),
      expectedError = "description",
    )
    assertThat(projectService.get(testData.project.id).aiTranslatorPromptDescription).isEqualTo("Project description")
  }

  @Test
  fun `set_project_description needs the prompts edit scope`() {
    assertToolFails(
      clientWith(testData.translationsViewApiKey),
      "set_project_description",
      mapOf("description" to "New"),
    )
  }

  @Test
  fun `list_language_descriptions returns the languages except the base one`() {
    val items = callToolAndGetJson(client, "list_language_descriptions", projectArgument())["items"]

    val byTag = (0 until items.size()).associate { items[it]["languageTag"].asString() to items[it]["description"] }
    assertThat(byTag.keys).isEqualTo(setOf("cs", "fr"))
    assertThat(byTag["cs"]!!.asString()).isEqualTo("Czech description")
  }

  @Test
  fun `set_language_description replaces the description of the language with the tag`() {
    val json =
      callToolAndGetJson(
        client,
        "set_language_description",
        projectArgument("languageTag" to "fr", "description" to "New"),
      )

    assertThat(json["description"].asString()).isEqualTo("New")
    assertThat(languageService.getEntity(testData.french.id).aiTranslatorPromptDescription).isEqualTo("New")
    assertThat(languageService.getEntity(testData.czech.id).aiTranslatorPromptDescription)
      .isEqualTo("Czech description")
  }

  @Test
  fun `set_language_description clears the description when it is empty`() {
    callToolAndGetJson(client, "set_language_description", projectArgument("languageTag" to "fr", "description" to ""))

    assertThat(languageService.getEntity(testData.french.id).aiTranslatorPromptDescription).isNull()
  }

  @Test
  fun `set_language_description refuses a description over 2000 characters`() {
    assertToolFails(
      client,
      "set_language_description",
      projectArgument("languageTag" to "fr", "description" to "a".repeat(2001)),
      expectedError = "description",
    )
  }

  @Test
  fun `set_language_description refuses an unknown language tag`() {
    assertToolFails(
      client,
      "set_language_description",
      projectArgument("languageTag" to "xx", "description" to "New"),
      expectedError = "language_not_found",
    )
  }

  @Test
  fun `set_language_description needs the prompts edit scope`() {
    assertToolFails(
      clientWith(testData.projectEditApiKey),
      "set_language_description",
      mapOf("languageTag" to "fr", "description" to "New"),
    )
  }

  @Test
  fun `list_language_descriptions needs the prompts view scope`() {
    assertToolFails(clientWith(testData.projectEditApiKey), "list_language_descriptions")
    assertToolSucceeds(clientWith(testData.editApiKey), "list_language_descriptions")
  }

  private fun clientWith(apiKey: ApiKey) = createMcpClientWithPak(apiKey.encodedKey!!)

  private fun projectArgument(vararg others: Pair<String, Any?>) = mapOf("projectId" to testData.project.id, *others)
}
