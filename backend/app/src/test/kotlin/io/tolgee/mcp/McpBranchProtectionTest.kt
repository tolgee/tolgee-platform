package io.tolgee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.component.enabledFeaturesProvider.EnabledFeaturesProvider
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.model.ApiKey
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.bean.override.mockito.MockitoBean

/**
 * Key-modifying tools must respect branch protection like the REST endpoints.
 * See GHSA-j998-54vh-rwpg.
 */
class McpBranchProtectionTest : AbstractMcpTest() {
  @MockitoBean
  @Autowired
  lateinit var enabledFeaturesProvider: EnabledFeaturesProvider

  private lateinit var testData: BaseTestData

  @BeforeEach
  fun setup() {
    doReturn(arrayOf(Feature.BRANCHING)).whenever(enabledFeaturesProvider).get(anyOrNull())
    doReturn(true).whenever(enabledFeaturesProvider).isFeatureEnabled(anyOrNull(), any())
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  private fun clientWithScopes(
    vararg scopes: Scope,
    endpoint: String = McpConstants.DEVELOPER_ENDPOINT_PATH,
  ): McpSyncClient {
    testData = BaseTestData(userName = "branch_test_user", projectName = "branch_test_project")
    testData.projectBuilder.self.useBranching = true
    var apiKey: ApiKey? = null
    testData.projectBuilder.build {
      addApiKey {
        key = "branch_protection_test_pak"
        scopesEnum = scopes.toMutableSet()
        userAccount = testData.userAccountBuilder.self
        apiKey = this
      }
      addKey { name = "protected.key" }.build { addTranslation("en", "Hello") }
    }
    testData.projectBuilder.addBranch {
      name = "main"
      isDefault = true
      isProtected = true
    }
    testDataService.saveTestData(testData.root)
    return createMcpClientWithPak(apiKey!!.encodedKey!!, endpoint)
  }

  @Test
  fun `delete_keys denies deletion on a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_DELETE)

    assertToolFails(
      client,
      "delete_keys",
      mapOf("keyNames" to listOf("protected.key")),
      expectedError = "operation_not_permitted",
    )
  }

  @Test
  fun `delete_keys allows deletion on a protected branch with BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_DELETE, Scope.BRANCH_PROTECTED_MODIFY)

    assertToolSucceeds(client, "delete_keys", mapOf("keyNames" to listOf("protected.key")))
  }

  @Test
  fun `create_keys denies creating keys on a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_CREATE, Scope.TRANSLATIONS_EDIT)

    assertToolFails(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "new.key"))))
  }

  @Test
  fun `create_keys allows creating keys on a protected branch with BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_CREATE, Scope.TRANSLATIONS_EDIT, Scope.BRANCH_PROTECTED_MODIFY)

    assertToolSucceeds(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "new.key"))))
  }

  @Test
  fun `tag_keys and untag_keys deny changes on a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_EDIT)
    val arguments = mapOf("keyNames" to listOf("protected.key"), "tags" to listOf("my-tag"))

    assertToolFails(client, "tag_keys", arguments)
    assertToolFails(client, "untag_keys", arguments)
  }

  @Test
  fun `tag_keys and untag_keys allow changes on a protected branch with BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_EDIT, Scope.BRANCH_PROTECTED_MODIFY)
    val arguments = mapOf("keyNames" to listOf("protected.key"), "tags" to listOf("my-tag"))

    assertToolSucceeds(client, "tag_keys", arguments)
    assertToolSucceeds(client, "untag_keys", arguments)
  }

  @Test
  fun `machine_translate denies translating keys on a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val arguments = mapOf("keyNames" to listOf("protected.key"), "targetLanguageTags" to listOf("en"))

    assertToolFails(
      clientWithScopes(Scope.BATCH_MACHINE_TRANSLATE, Scope.TRANSLATIONS_EDIT),
      "machine_translate",
      arguments,
    )
    testDataService.cleanTestData(testData.root)

    val withProtectedModify =
      clientWithScopes(Scope.BATCH_MACHINE_TRANSLATE, Scope.TRANSLATIONS_EDIT, Scope.BRANCH_PROTECTED_MODIFY)
    val result = callTool(withProtectedModify, "machine_translate", arguments)
    assertThat(result.content().toString()).doesNotContain("operation_not_permitted")
  }

  @Test
  fun `key tools added later deny changes on a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val client =
      clientWithScopes(Scope.KEYS_EDIT, Scope.KEYS_CREATE, Scope.KEYS_DELETE, Scope.SCREENSHOTS_DELETE)

    assertToolFails(
      client,
      "set_key_disabled_languages",
      mapOf("keyName" to "protected.key", "languageTags" to listOf("en")),
    )
    assertToolFails(
      client,
      "update_key",
      mapOf("keyName" to "protected.key", "newName" to "protected.key", "maxCharLimit" to 10),
    )
    assertToolFails(
      client,
      "remove_key_screenshots",
      mapOf("keyName" to "protected.key", "screenshotIds" to listOf(1)),
    )
  }

  @Test
  fun `restore_key denies restoring into a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.KEYS_CREATE)
    executeInNewTransaction {
      keyService.softDeleteMultiple(keyService.getAll(testData.project.id).map { it.id })
    }

    assertToolFails(client, "restore_key", mapOf("keyName" to "protected.key"))
  }

  @Test
  fun `linguist state tools deny changes on a protected branch without BRANCH_PROTECTED_MODIFY`() {
    val client = clientWithScopes(Scope.TRANSLATIONS_STATE_EDIT, endpoint = McpConstants.LINGUIST_ENDPOINT_PATH)
    val translation = mapOf("keyName" to "protected.key", "languageTag" to "en")

    assertToolFails(
      client,
      "set_translation_state",
      translation + ("state" to "REVIEWED"),
      expectedError = "operation_not_permitted",
    )
    assertToolFails(
      client,
      "set_translation_outdated",
      translation + ("outdated" to true),
      expectedError = "operation_not_permitted",
    )
  }

  @Test
  fun `linguist state tools allow changes on a protected branch with BRANCH_PROTECTED_MODIFY`() {
    val client =
      clientWithScopes(
        Scope.TRANSLATIONS_STATE_EDIT,
        Scope.BRANCH_PROTECTED_MODIFY,
        endpoint = McpConstants.LINGUIST_ENDPOINT_PATH,
      )
    val translation = mapOf("keyName" to "protected.key", "languageTag" to "en")

    assertToolSucceeds(client, "set_translation_state", translation + ("state" to "REVIEWED"))
    assertToolSucceeds(client, "set_translation_outdated", translation + ("outdated" to true))
  }
}
