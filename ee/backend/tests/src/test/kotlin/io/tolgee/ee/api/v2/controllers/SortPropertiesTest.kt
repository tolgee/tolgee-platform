package io.tolgee.ee.api.v2.controllers

import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.SuggestionsTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.testing.AuthorizedControllerTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import org.springframework.beans.factory.annotation.Autowired

class SortPropertiesTest : AuthorizedControllerTest() {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  private lateinit var testData: SuggestionsTestData

  private val projectPath get() = "/v2/projects/${testData.relatedProject.self.id}"
  private val organization get() = "/v2/organizations/${testData.relatedProject.self.organizationOwner.id}"
  private val comments get() = "$projectPath/translations/${testData.czechTranslations[0].self.id}/comments"
  private val suggestions
    get() = "$projectPath/languages/${testData.czechLanguage.id}/key/${testData.keys[0].self.id}/suggestion"

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = Feature.entries.toSet()
    testData = SuggestionsTestData(SuggestionsMode.ENABLED, public = true)
    testData.relatedProject.self.useBranching = true
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  fun `organization members cannot be sorted by a property that is not offered`() {
    assertRefused(testData.orgMember.self, "$organization/users", "createdAt")
  }

  @Test
  fun `comments cannot be sorted by a property that is not offered`() {
    assertRefused(testData.communityUser.self, comments, "author.createdAt")
  }

  @Test
  fun `suggestions cannot be sorted by a property that is not offered`() {
    assertRefused(testData.communityUser.self, suggestions, "author.createdAt")
  }

  @Test
  fun `other lists refuse properties they do not offer`() {
    val user = testData.user
    assertRefused(user, "$projectPath/users", "createdAt")
    assertRefused(user, "$projectPath/tasks/possible-assignees", "created_at")
    assertRefused(user, "$projectPath/tasks", "author.createdAt")
    assertRefused(user, "$projectPath/batch-jobs", "author.createdAt")
    assertRefused(user, "$projectPath/api-keys", "userAccount.createdAt")
    assertRefused(user, "$projectPath/branches", "author.createdAt")
    assertRefused(user, "/v2/api-keys", "project.createdAt")
    assertRefused(user, "/v2/pats", "userAccount.createdAt")
    assertRefused(user, "/v2/user/connected-apps", "updatedAt")
    assertRefused(testData.serverAdmin.self, "/v2/administration/users", "updatedAt")
  }

  @TestFactory
  fun `every allowed property works`(): List<DynamicTest> =
    allowedProperties.flatMap { (path, properties) ->
      properties.split(" ").map { property ->
        DynamicTest.dynamicTest("$path by $property") {
          loginAsUser(testData.serverAdmin.self)
          performAuthGet("${resolve(path)}?sort=$property,desc").andIsOk
        }
      }
    }

  private fun resolve(path: String) =
    path
      .replace("{project}", projectPath)
      .replace("{organization}", organization)
      .replace("{comments}", comments)
      .replace("{suggestions}", suggestions)

  private fun assertRefused(
    user: UserAccount,
    path: String,
    property: String,
  ) {
    loginAsUser(user)
    performAuthGet(path).andIsOk
    performAuthGet("$path?sort=$property").andIsBadRequest.andHasErrorMessage(Message.UNKNOWN_SORT_PROPERTY)
  }

  private val allowedProperties =
    mapOf(
      "{comments}" to "id createdAt updatedAt state text",
      "{suggestions}" to "id createdAt updatedAt state",
      "{organization}/users" to "id name username",
      "{organization}/projects" to "id name slug createdAt",
      "{organization}/projects-with-stats" to "id name slug createdAt",
      "{organization}/languages" to "base name tag",
      "{organization}/base-languages" to "name tag",
      "{organization}/glossaries" to "id name baseLanguageTag",
      "{organization}/glossaries-with-stats" to "id name baseLanguageTag",
      "{organization}/translation-memories" to "id name type sourceLanguageTag",
      "{organization}/translation-memories-with-stats" to "id name type sourceLanguageTag",
      "{project}/users" to "id name username",
      "{project}/activity" to "id timestamp type",
      "{project}/api-keys" to "id description createdAt updatedAt expiresAt lastUsedAt",
      "{project}/languages" to "id name tag originalName",
      "{project}/namespaces" to "id name",
      "{project}/tags" to "id name",
      "{project}/labels" to "id name",
      "{project}/keys" to "id name createdAt",
      "{project}/batch-jobs" to "id status type createdAt updatedAt totalItems",
      "{project}/my-batch-jobs" to "id status type createdAt updatedAt totalItems",
      "{project}/content-delivery-configs" to "id name slug lastPublished",
      "{project}/content-storages" to "id name",
      "{project}/webhook-configs" to "id url enabled lastExecuted firstFailed",
      "{project}/prompts" to "id name type",
      "{project}/branches" to "id name createdAt",
      "{project}/branches/merge" to "id mergedAt",
      "{project}/tasks" to "id number name type state createdAt dueDate closedAt",
      "{project}/tasks/possible-assignees" to "id name",
      "/v2/user-tasks" to "id number name type state createdAt dueDate closedAt",
      "/v2/user/sessions" to "id type createdAt lastUsedAt expiresAt",
      "/v2/user/connected-apps" to "id createdAt",
      "/v2/api-keys" to "id description createdAt updatedAt expiresAt lastUsedAt",
      "/v2/pats" to "id description createdAt updatedAt expiresAt lastUsedAt",
      "/v2/projects" to "id name slug createdAt",
      "/v2/projects/with-stats" to "id name slug createdAt",
      "/v2/organizations" to "id name slug",
      "/v2/notification" to "id createdAt updatedAt",
      "/v2/administration/organizations" to "id name slug",
      "/v2/administration/users" to "id name username createdAt",
    )
}
