package io.tolgee.api.v2.controllers

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PermissionGrantLimitTestData
import io.tolgee.dtos.request.project.ProjectInviteUserDto
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.Language
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.ResultActions

class PermissionGrantLimitTest : AuthorizedControllerTest() {
  private lateinit var testData: PermissionGrantLimitTestData

  @BeforeEach
  fun setup() {
    testData = PermissionGrantLimitTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `cannot set a role exceeding own scopes`() {
    userAccount = testData.viewingMembersEditor
    setRole(ProjectPermissionType.MANAGE).andIsForbidden
    targetPermissionType().assert.isEqualTo(ProjectPermissionType.VIEW)
  }

  @Test
  fun `can set a role within own scopes`() {
    userAccount = testData.viewingMembersEditor
    setRole(ProjectPermissionType.NONE).andIsOk
    setRole(ProjectPermissionType.VIEW).andIsOk
  }

  @Test
  fun `project manager can set any role`() {
    userAccount = testData.user
    ProjectPermissionType.entries.forEach { setRole(it).andIsOk }
  }

  @Test
  fun `cannot set a role for all languages when limited to some`() {
    userAccount = testData.englishMembersEditor
    setRole(ProjectPermissionType.TRANSLATE).andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
  }

  @Test
  fun `can set a role for own languages`() {
    userAccount = testData.englishReviewer
    val english = testData.englishLanguage.id
    performAuthPut("$targetUrl/set-permissions/TRANSLATE?translateLanguages=$english&suggestLanguages=$english", null)
      .andIsOk
  }

  @Test
  fun `can invite only for own languages`() {
    userAccount = testData.englishReviewer
    inviteTranslator(testData.englishLanguage).andIsOk
    inviteTranslator(testData.german).andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
  }

  @Test
  fun `cannot invite with a role exceeding own scopes`() {
    userAccount = testData.viewingMembersEditor
    invite(ProjectPermissionType.MANAGE).andIsForbidden
  }

  @Test
  fun `can invite with a role within own scopes`() {
    userAccount = testData.viewingMembersEditor
    invite(ProjectPermissionType.VIEW).andIsOk
  }

  @Test
  fun `cannot reset a member to an organization base permission exceeding own scopes`() {
    userAccount = testData.viewingMembersEditor
    resetToOrganizationBase().andIsForbidden
    targetPermissionType().assert.isEqualTo(ProjectPermissionType.VIEW)
  }

  @Test
  fun `can remove a direct permission when the reset grants nothing`() {
    userAccount = testData.viewingMembersEditor
    listOf(testData.englishMembersEditor, testData.user).forEach { member ->
      permissionService.find(testData.project.id, member.id).assert.isNotNull()
      performAuthPut("$projectUrl/users/${member.id}/set-by-organization", null).andIsOk
      permissionService.find(testData.project.id, member.id).assert.isNull()
    }
  }

  @Test
  fun `invitation code is listed only when the invitation is within own scopes`() {
    userAccount = testData.viewingMembersEditor
    performAuthGet("$projectUrl/invitations")
      .andIsOk
      .andGetContentAsString
      .assert
      .contains(testData.viewInvitation.code)
      .doesNotContain(testData.manageInvitation.code)
  }

  @Test
  fun `invitation code is not listed when the invitation is for other languages`() {
    userAccount = testData.englishReviewer
    performAuthGet("$projectUrl/invitations")
      .andIsOk
      .andGetContentAsString
      .assert
      .contains(testData.viewInvitation.code)
      .doesNotContain(testData.germanInvitation.code)
  }

  private fun setRole(type: ProjectPermissionType): ResultActions =
    performAuthPut("$targetUrl/set-permissions/$type", null)

  private fun resetToOrganizationBase(): ResultActions = performAuthPut("$targetUrl/set-by-organization", null)

  private fun invite(type: ProjectPermissionType): ResultActions =
    performAuthPut("$projectUrl/invite", ProjectInviteUserDto(type = type, name = "Invited"))

  private fun inviteTranslator(language: Language): ResultActions =
    performAuthPut(
      "$projectUrl/invite",
      ProjectInviteUserDto(
        type = ProjectPermissionType.TRANSLATE,
        translateLanguages = setOf(language.id),
        suggestLanguages = setOf(language.id),
        name = "Invited",
      ),
    )

  private fun targetPermissionType() = permissionService.find(testData.project.id, testData.target.id)?.type

  private val projectUrl get() = "/v2/projects/${testData.project.id}"

  private val targetUrl get() = "$projectUrl/users/${testData.target.id}"
}
