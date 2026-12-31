package io.tolgee.ee.api.v2.controllers

import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PermissionGrantLimitTestData
import io.tolgee.dtos.request.project.ProjectInviteUserDto
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.ResultActions

class AdvancedPermissionGrantLimitTest : AuthorizedControllerTest() {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  private lateinit var testData: PermissionGrantLimitTestData

  private val english get() = testData.englishLanguage.id
  private val german get() = testData.german.id

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GRANULAR_PERMISSIONS)
    testData = PermissionGrantLimitTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  fun `cannot set admin scope without having it`() {
    userAccount = testData.membersEditor
    setScopes("scopes=admin").andIsForbidden
    permissionService
      .find(testData.project.id, testData.target.id)!!
      .type.assert
      .isEqualTo(ProjectPermissionType.VIEW)
  }

  @Test
  fun `cannot set a scope the caller does not have`() {
    userAccount = testData.membersEditor
    setScopes("scopes=members.view&scopes=keys.view").andIsForbidden
  }

  @Test
  fun `can set scopes implied by own scopes`() {
    userAccount = testData.membersEditor
    setScopes("scopes=members.view").andIsOk
  }

  @Test
  fun `project manager can set admin scope`() {
    userAccount = testData.user
    setScopes("scopes=admin").andIsOk
  }

  @Test
  fun `cannot invite with admin scope without having it`() {
    userAccount = testData.membersEditor
    invite("admin").andIsForbidden
  }

  @Test
  fun `can invite with own scopes`() {
    userAccount = testData.membersEditor
    invite("members.edit").andIsOk
  }

  @Test
  fun `can grant languages the caller is limited to`() {
    userAccount = testData.englishMembersEditor
    setScopes("scopes=translations.view&viewLanguages=$english").andIsOk
    setScopes("scopes=translations.edit&viewLanguages=$english&translateLanguages=$english").andIsOk
  }

  @Test
  fun `cannot grant a language the caller cannot view`() {
    userAccount = testData.englishMembersEditor
    setScopes(
      "scopes=translations.view&viewLanguages=$german",
    ).andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
  }

  @Test
  fun `cannot grant all languages when limited to some`() {
    userAccount = testData.englishMembersEditor
    setScopes("scopes=translations.view").andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
    setScopes(
      "scopes=translations.edit&viewLanguages=$english",
    ).andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
  }

  @Test
  fun `cannot widen view languages through suggest languages`() {
    userAccount = testData.englishMembersEditor
    setScopes(
      "scopes=translations.view&viewLanguages=$english&suggestLanguages=$german",
    ).andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
  }

  @Test
  fun `each language limit of the caller caps the granted languages`() {
    userAccount = testData.englishReviewer
    val scopes =
      "scopes=translations.edit&scopes=translations.state-edit" +
        "&scopes=translations.suggest&scopes=translation-suggestions.manage"
    val limits = listOf("translateLanguages", "stateChangeLanguages", "suggestLanguages", "suggestManageLanguages")
    setScopes("$scopes&${limits.joinToString("&") { "$it=$english" }}").andIsOk

    limits.forEach { limit ->
      val others = (limits - limit).joinToString("&") { "$it=$english" }
      setScopes("$scopes&$others&$limit=$german").andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
      setScopes("$scopes&$others").andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
    }
  }

  private fun setScopes(query: String): ResultActions =
    performAuthPut(
      "/v2/projects/${testData.project.id}/users/${testData.target.id}/set-permissions?$query",
      null,
    )

  private fun invite(vararg scopes: String): ResultActions =
    performAuthPut(
      "/v2/projects/${testData.project.id}/invite",
      ProjectInviteUserDto(scopes = scopes.toSet(), name = "Invited"),
    )
}
