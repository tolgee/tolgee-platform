package io.tolgee.api.v2.controllers

import io.tolgee.development.testDataBuilder.data.InvitationListCodeFieldTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.Invitation
import io.tolgee.model.enums.UserSessionType
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.ResultActions

class InvitationListCodeFieldTest : AuthorizedControllerTest() {
  private lateinit var testData: InvitationListCodeFieldTestData

  @BeforeEach
  fun setup() {
    testData = InvitationListCodeFieldTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `project invitation has code and accept link for a user who can edit members`() {
    userAccount = testData.organizationOwner
    performAuthGet(projectInvitationsUrl)
      .assertListsBothProjectInvitations()
      .assertHasCodeOf(testData.projectInvitation)
  }

  @Test
  fun `project invitation has code and accept link for a server admin`() {
    userAccount = testData.serverAdmin
    performAuthGet(projectInvitationsUrl)
      .assertListsBothProjectInvitations()
      .assertHasCodeOf(testData.projectInvitation)
  }

  @Test
  fun `agency invitation is listed without code and accept link`() {
    userAccount = testData.organizationOwner
    performAuthGet(projectInvitationsUrl)
      .assertListsBothProjectInvitations()
      .assertHasNoCodeOf(testData.agencyInvitation)
  }

  @Test
  fun `project invitations are listed without code and accept link for a user who can only view members`() {
    userAccount = testData.membersViewer
    performAuthGet(projectInvitationsUrl)
      .assertListsBothProjectInvitations()
      .assertHasNoCodeOf(testData.projectInvitation)
  }

  @Test
  fun `project invitations are listed without code and accept link for a supporter`() {
    userAccount = testData.supporter
    performAuthGet(projectInvitationsUrl)
      .assertListsBothProjectInvitations()
      .assertHasNoCodeOf(testData.projectInvitation)
  }

  @Test
  fun `project invitations are listed without code and accept link in a read-only session`() {
    performReadOnlyGetAsOrganizationOwner(projectInvitationsUrl)
      .assertListsBothProjectInvitations()
      .assertHasNoCodeOf(testData.projectInvitation)
  }

  @Test
  fun `organization invitation has code and accept link for an organization owner`() {
    userAccount = testData.organizationOwner
    performAuthGet(organizationInvitationsUrl)
      .assertListsOrganizationInvitation()
      .assertHasCodeOf(testData.organizationInvitation)
  }

  @Test
  fun `organization invitation has code and accept link for a server admin`() {
    userAccount = testData.serverAdmin
    performAuthGet(organizationInvitationsUrl)
      .assertListsOrganizationInvitation()
      .assertHasCodeOf(testData.organizationInvitation)
  }

  @Test
  fun `organization invitation is listed without code and accept link for a supporter`() {
    userAccount = testData.supporter
    performAuthGet(organizationInvitationsUrl)
      .assertListsOrganizationInvitation()
      .assertHasNoCodeOf(testData.organizationInvitation)
  }

  @Test
  fun `organization invitation is listed without code and accept link in a read-only session`() {
    performReadOnlyGetAsOrganizationOwner(organizationInvitationsUrl)
      .assertListsOrganizationInvitation()
      .assertHasNoCodeOf(testData.organizationInvitation)
  }

  private fun performReadOnlyGetAsOrganizationOwner(url: String): ResultActions {
    val token =
      jwtService.emitToken(
        testData.organizationOwner.id,
        type = UserSessionType.IMPERSONATION,
        actingAsUserAccountId = testData.supporter.id,
        isReadOnly = true,
        isSuper = true,
      )
    return performGet(url, HttpHeaders().apply { setBearerAuth(token) })
  }

  private fun ResultActions.assertListsBothProjectInvitations(): ResultActions {
    andIsOk.andAssertThatJson {
      node("_embedded.invitations").isArray.hasSize(2)
      node("_embedded.invitations[0]._links.delete").isPresent()
    }
    return this
  }

  private fun ResultActions.assertListsOrganizationInvitation(): ResultActions {
    andIsOk.andAssertThatJson {
      node("_embedded.organizationInvitations").isArray.hasSize(1)
      node("_embedded.organizationInvitations[0]._links.delete").isPresent()
    }
    return this
  }

  private fun ResultActions.assertHasCodeOf(invitation: Invitation) {
    andGetContentAsString.assert
      .contains("\"code\":\"${invitation.code}\"")
      .contains("/v2/invitations/${invitation.code}/accept")
  }

  private fun ResultActions.assertHasNoCodeOf(invitation: Invitation) {
    andGetContentAsString.assert.doesNotContain(invitation.code)
  }

  private val projectInvitationsUrl get() = "/v2/projects/${testData.project.id}/invitations"

  private val organizationInvitationsUrl get() = "/v2/organizations/${testData.organization.id}/invitations"
}
