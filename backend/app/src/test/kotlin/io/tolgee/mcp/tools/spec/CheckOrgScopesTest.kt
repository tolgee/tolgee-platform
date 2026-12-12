package io.tolgee.mcp.tools.spec

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.OrganizationDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.exceptions.PermissionException
import io.tolgee.mcp.ToolEndpointSpec
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.Scope
import io.tolgee.security.oauth2.OAuth2TokenCredentials
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CheckOrgScopesTest : McpToolEndpointSpecTestBase() {
  @Test
  fun `no required scopes skips check`() {
    sut.executeAs(spec(requiredOrgScopes = null)) {}

    verify(organizationRoleService, never()).getOrganizationScopes(any(), any())
  }

  @Test
  fun `no org in holder skips check`() {
    whenever(organizationHolder.organizationOrNull).thenReturn(null)

    sut.executeAs(spec(requiredOrgScopes = arrayOf(Scope.ORGANIZATION_SETTINGS_MANAGE))) {}

    verify(organizationRoleService, never()).getOrganizationScopes(any(), any())
  }

  @Test
  fun `user holding the required scopes passes`() {
    val orgDto = mock<OrganizationDto>()
    whenever(orgDto.id).thenReturn(42L)
    whenever(organizationHolder.organizationOrNull).thenReturn(orgDto)

    val userDto = mock<UserAccountDto>()
    whenever(userDto.id).thenReturn(7L)
    whenever(authenticationFacade.authenticatedUser).thenReturn(userDto)

    whenever(organizationRoleService.getOrganizationScopes(7L, 42L))
      .thenReturn(OrganizationRoleType.OWNER.availableScopes.toSet())

    sut.executeAs(spec(requiredOrgScopes = arrayOf(Scope.ORGANIZATION_SETTINGS_MANAGE))) {}
  }

  @Test
  fun `an OAuth token for all projects holding the scope passes when the user holds it too`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null)

    sut.executeAs(glossarySpec) {}
  }

  @Test
  fun `an OAuth token without the scope is refused`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.KEYS_VIEW), projectIds = null)

    assertOAuthRefused(glossarySpec)
  }

  @Test
  fun `an OAuth token bound to a project of another organization is refused`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = setOf(PROJECT_ID))
    projectOwnedBy(ORGANIZATION_ID + 1)

    assertOAuthRefused(glossarySpec)
  }

  @Test
  fun `an OAuth token bound to a project of this organization passes`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = setOf(PROJECT_ID))
    projectOwnedBy(ORGANIZATION_ID)

    sut.executeAs(glossarySpec) {}
  }

  @Test
  fun `an OAuth token bound to this organization passes`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null, organizationId = ORGANIZATION_ID)

    sut.executeAs(glossarySpec) {}
  }

  @Test
  fun `an all-projects OAuth token bound to another organization is refused`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null, organizationId = ORGANIZATION_ID + 1)

    assertOAuthRefused(glossarySpec)
  }

  @Test
  fun `an OAuth token bound to another organization is refused even when it names a project of this one`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(
      setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE),
      projectIds = setOf(PROJECT_ID),
      organizationId = ORGANIZATION_ID + 1,
    )
    projectOwnedBy(ORGANIZATION_ID)

    assertOAuthRefused(glossarySpec)
  }

  @Test
  fun `an OAuth token holding a scope its user lacks is refused`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.MEMBER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null)

    assertThatThrownBy { sut.executeAs(glossarySpec) {} }.isInstanceOf(PermissionException::class.java)
    verify(organizationRoleService).getOrganizationScopes(USER_ID, ORGANIZATION_ID)
  }

  @Test
  fun `an OAuth token is refused when no organization is in the holder`() {
    whenever(organizationHolder.organizationOrNull).thenReturn(null)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null)

    assertOAuthRefused(glossarySpec)
  }

  @Test
  fun `an OAuth token cannot satisfy an organization scope that OAuth does not offer`() {
    organizationInHolder()
    userScopes(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null)

    assertOAuthRefused(spec(requiredOrgScopes = arrayOf(Scope.ORGANIZATION_SETTINGS_MANAGE)))
  }

  @Test
  fun `user lacking a required scope throws PermissionException`() {
    val orgDto = mock<OrganizationDto>()
    whenever(orgDto.id).thenReturn(42L)
    whenever(organizationHolder.organizationOrNull).thenReturn(orgDto)

    val userDto = mock<UserAccountDto>()
    whenever(userDto.id).thenReturn(7L)
    whenever(authenticationFacade.authenticatedUser).thenReturn(userDto)

    whenever(organizationRoleService.getOrganizationScopes(7L, 42L))
      .thenReturn(OrganizationRoleType.MEMBER.availableScopes.toSet())

    assertThatThrownBy {
      sut.executeAs(spec(requiredOrgScopes = arrayOf(Scope.ORGANIZATION_SETTINGS_MANAGE))) {}
    }.isInstanceOf(PermissionException::class.java)
  }

  private val glossarySpec get() = spec(requiredOrgScopes = arrayOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE))

  private fun organizationInHolder() {
    val orgDto = mock<OrganizationDto>()
    whenever(orgDto.id).thenReturn(ORGANIZATION_ID)
    whenever(organizationHolder.organizationOrNull).thenReturn(orgDto)
  }

  private fun userScopes(role: OrganizationRoleType) {
    val userDto = mock<UserAccountDto>()
    whenever(userDto.id).thenReturn(USER_ID)
    whenever(authenticationFacade.authenticatedUser).thenReturn(userDto)
    whenever(organizationRoleService.getOrganizationScopes(USER_ID, ORGANIZATION_ID))
      .thenReturn(role.availableScopes.toSet())
  }

  private fun oauthToken(
    scopes: Set<Scope>,
    projectIds: Set<Long>?,
    organizationId: Long? = null,
  ) {
    whenever(authenticationFacade.isOAuthTokenAuth).thenReturn(true)
    whenever(
      authenticationFacade.scopedCredential,
    ).thenReturn(OAuth2TokenCredentials(scopes, projectIds, organizationId))
  }

  private fun projectOwnedBy(organizationId: Long) {
    val projectDto = mock<ProjectDto>()
    whenever(projectDto.organizationOwnerId).thenReturn(organizationId)
    whenever(projectService.findDto(PROJECT_ID)).thenReturn(projectDto)
  }

  private fun assertOAuthRefused(spec: ToolEndpointSpec) {
    assertThatThrownBy { sut.executeAs(spec) {} }
      .isInstanceOf(PermissionException::class.java)
      .extracting { (it as PermissionException).tolgeeMessage }
      .isEqualTo(Message.OAUTH_ACCESS_NOT_ALLOWED)
    verify(organizationRoleService, never()).getOrganizationScopes(any(), any())
  }

  companion object {
    private const val USER_ID = 7L
    private const val ORGANIZATION_ID = 42L
    private const val PROJECT_ID = 5L
  }
}
