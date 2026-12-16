package io.tolgee.mcp.tools.spec

import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.OrganizationDto
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.mcp.ToolEndpointSpec
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.Scope
import io.tolgee.security.oauth2.OAuth2Scopes
import io.tolgee.security.oauth2.OAuth2TokenCredentials
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class OrganizationRouteTest : McpToolEndpointSpecTestBase() {
  private val organization = OrganizationDto(ORGANIZATION_ID, "Org", null, "org", null)

  @BeforeEach
  fun user() {
    val userDto = mock<UserAccountDto>()
    whenever(userDto.id).thenReturn(USER_ID)
    whenever(authenticationFacade.authenticatedUser).thenReturn(userDto)
  }

  @Test
  fun `an organization the user cannot see is not found`() {
    whenever(organizationService.findDto(ORGANIZATION_ID)).thenReturn(organization)
    whenever(organizationRoleService.canUserViewStrictOrPublic(USER_ID, ORGANIZATION_ID)).thenReturn(false)

    assertNotFound(manageSpec)
  }

  @Test
  fun `a missing organization is not found`() {
    whenever(organizationRoleService.canUserViewStrictOrPublic(USER_ID, ORGANIZATION_ID)).thenReturn(true)

    assertNotFound(manageSpec)
  }

  @Test
  fun `a visible organization with the scopes held runs the block with the holder set`() {
    visibleOrganization(OrganizationRoleType.MAINTAINER)
    var ran = false

    sut.executeInOrganization(manageSpec, ORGANIZATION_ID) { ran = true }

    assertThat(ran).isTrue()
    verify(organizationHolder).organization = organization
  }

  @Test
  fun `missing scopes are refused`() {
    visibleOrganization(OrganizationRoleType.MEMBER)

    assertThatThrownBy { sut.executeInOrganization(manageSpec, ORGANIZATION_ID) { error("ran") } }
      .isInstanceOf(PermissionException::class.java)
  }

  @Test
  fun `a project API key on an organization route throws PAK_ACCESS_NOT_ALLOWED`() {
    visibleOrganization(OrganizationRoleType.OWNER)
    whenever(authenticationFacade.isApiAuthentication).thenReturn(true)
    whenever(authenticationFacade.isProjectApiKeyAuth).thenReturn(true)

    assertThatThrownBy {
      sut.executeInOrganization(spec(isOrganizationRoute = true), ORGANIZATION_ID) { error("ran") }
    }.isInstanceOf(PermissionException::class.java)
      .satisfies({ ex ->
        assertThat((ex as PermissionException).tolgeeMessage).isEqualTo(Message.PAK_ACCESS_NOT_ALLOWED)
      })
  }

  @Test
  fun `the feature check sees the organization`() {
    visibleOrganization(OrganizationRoleType.MEMBER)
    val features = arrayOf(Feature.GLOSSARY)

    sut.executeInOrganization(spec(isOrganizationRoute = true, requiredFeatures = features), ORGANIZATION_ID) {}

    verify(organizationFeatureGuard).checkFeaturesEnabled(eq(ORGANIZATION_ID), eq(features))
  }

  @Test
  fun `an OAuth token with the scope and coverage passes`() {
    visibleOrganization(OrganizationRoleType.MAINTAINER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = null)

    sut.executeInOrganization(manageSpec, ORGANIZATION_ID) {}
  }

  @Test
  fun `an OAuth token without the scope is refused`() {
    visibleOrganization(OrganizationRoleType.MAINTAINER)
    oauthToken(setOf(Scope.KEYS_VIEW), projectIds = null)

    assertOAuthRefused(manageSpec)
  }

  @Test
  fun `a project-bound OAuth token is refused on a route requiring no scopes`() {
    visibleOrganization(OrganizationRoleType.MEMBER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE), projectIds = setOf(PROJECT_ID))

    assertOAuthRefused(readSpec)
  }

  @Test
  fun `an OAuth token holding none of the scopes the tool accepts is refused on a route requiring no scopes`() {
    visibleOrganization(OrganizationRoleType.OWNER)
    oauthToken(setOf(Scope.KEYS_VIEW, Scope.ORGANIZATION_PROJECTS_CREATE), projectIds = null)

    assertOAuthRefused(readSpec)
  }

  @Test
  fun `an OAuth token holding one of the scopes the tool accepts passes even when its user's role lacks it`() {
    visibleOrganization(OrganizationRoleType.MEMBER)
    oauthToken(setOf(Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE), projectIds = null)

    sut.executeInOrganization(readSpec, ORGANIZATION_ID) {}
  }

  @Test
  fun `an OAuth token is refused on a route requiring no scopes when the tool accepts none`() {
    visibleOrganization(OrganizationRoleType.OWNER)
    oauthToken(OAuth2Scopes.ORGANIZATION, projectIds = null)

    assertOAuthRefused(spec(isOrganizationRoute = true))
  }

  @Test
  fun `an organization route spec passed to executeAs throws`() {
    assertThatThrownBy { sut.executeAs(manageSpec) { error("ran") } }
      .isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("executeInOrganization")
  }

  @Test
  fun `executeInOrganization with a spec that is no organization route and requires no scopes throws`() {
    assertThatThrownBy { sut.executeInOrganization(spec(), ORGANIZATION_ID) { error("ran") } }
      .isInstanceOf(IllegalStateException::class.java)
  }

  @Test
  fun `an empty holder after the organization step throws`() {
    whenever(organizationService.findDto(ORGANIZATION_ID)).thenReturn(organization)
    whenever(organizationRoleService.canUserViewStrictOrPublic(USER_ID, ORGANIZATION_ID)).thenReturn(true)

    assertThatThrownBy { sut.executeInOrganization(spec(isOrganizationRoute = true), ORGANIZATION_ID) { error("ran") } }
      .isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("no organization was resolved")
  }

  private val readSpec
    get() =
      spec(isOrganizationRoute = true).copy(
        oauthAnyOfOrgScopes = setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE, Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE),
      )

  private val manageSpec
    get() = spec(isOrganizationRoute = true, requiredOrgScopes = arrayOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE))

  private fun visibleOrganization(role: OrganizationRoleType) {
    whenever(organizationService.findDto(ORGANIZATION_ID)).thenReturn(organization)
    whenever(organizationRoleService.canUserViewStrictOrPublic(USER_ID, ORGANIZATION_ID)).thenReturn(true)
    whenever(organizationHolder.organizationOrNull).thenReturn(organization)
    whenever(organizationRoleService.getOrganizationScopes(USER_ID, ORGANIZATION_ID))
      .thenReturn(role.availableScopes.toSet())
  }

  private fun oauthToken(
    scopes: Set<Scope>,
    projectIds: Set<Long>?,
  ) {
    whenever(authenticationFacade.isOAuthTokenAuth).thenReturn(true)
    whenever(authenticationFacade.scopedCredential).thenReturn(OAuth2TokenCredentials(scopes, projectIds))
  }

  private fun assertNotFound(spec: ToolEndpointSpec) {
    assertThatThrownBy { sut.executeInOrganization(spec, ORGANIZATION_ID) { error("ran") } }
      .isInstanceOf(NotFoundException::class.java)
    verify(organizationHolder, never()).organization = any()
  }

  private fun assertOAuthRefused(spec: ToolEndpointSpec) {
    assertThatThrownBy { sut.executeInOrganization(spec, ORGANIZATION_ID) { error("ran") } }
      .isInstanceOf(PermissionException::class.java)
      .extracting { (it as PermissionException).tolgeeMessage }
      .isEqualTo(Message.OAUTH_ACCESS_NOT_ALLOWED)
  }

  companion object {
    private const val USER_ID = 7L
    private const val ORGANIZATION_ID = 42L
    private const val PROJECT_ID = 5L
  }
}
