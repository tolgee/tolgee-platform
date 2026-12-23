/**
 * Copyright (C) 2023 Tolgee s.r.o. and contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.tolgee.security

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ApiKeyDto
import io.tolgee.dtos.cacheable.OrganizationDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.InvalidPathException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.servlet.HandlerMapping

class RequestContextServiceTest {
  companion object {
    const val TEST_PROJECT_ID = 1337L
    const val TEST_ORGANIZATION_ID = 418L
    const val TEST_ORGANIZATION_SLUG = "teapot-org"
  }

  private val authenticationFacade = Mockito.mock(AuthenticationFacade::class.java)

  private val projectService = Mockito.mock(ProjectService::class.java)

  private val organizationService = Mockito.mock(OrganizationService::class.java)

  private val projectDto = Mockito.mock(ProjectDto::class.java)

  private val organization = Mockito.mock(OrganizationDto::class.java)

  private val apiKey = Mockito.mock(ApiKeyDto::class.java)

  private val requestContextService = RequestContextService(authenticationFacade, projectService, organizationService)

  @BeforeEach
  fun setupMocks() {
    Mockito.`when`(projectService.findDto(Mockito.anyLong())).thenReturn(null)
    Mockito.`when`(projectService.findDto(TEST_PROJECT_ID)).thenReturn(projectDto)

    Mockito.`when`(organizationService.findDto(Mockito.anyLong())).thenReturn(null)
    Mockito.`when`(organizationService.findDto(TEST_ORGANIZATION_ID)).thenReturn(organization)

    Mockito.`when`(organizationService.findDto(Mockito.anyString())).thenReturn(null)
    Mockito.`when`(organizationService.findDto(TEST_ORGANIZATION_SLUG)).thenReturn(organization)

    Mockito.`when`(projectDto.id).thenReturn(TEST_PROJECT_ID)
    Mockito.`when`(projectDto.organizationOwnerId).thenReturn(TEST_ORGANIZATION_ID)
    Mockito.`when`(organization.id).thenReturn(TEST_ORGANIZATION_ID)
    Mockito.`when`(organization.slug).thenReturn(TEST_ORGANIZATION_SLUG)

    Mockito.`when`(apiKey.projectId).thenReturn(TEST_PROJECT_ID)
    // No implicit project by default (a mock's numeric getter would otherwise answer 0, not null); the setup* helpers
    // override this for the PAK / single-project-OAuth cases.
    Mockito.`when`(authenticationFacade.implicitProjectId).thenReturn(null)
  }

  @AfterEach
  fun resetMocks() {
    Mockito.reset(authenticationFacade, projectService, organizationService, organization)
  }

  private fun setupApiKey() {
    Mockito.`when`(authenticationFacade.isApiAuthentication).thenReturn(true)
    Mockito.`when`(authenticationFacade.isProjectApiKeyAuth).thenReturn(true)
    Mockito.`when`(authenticationFacade.implicitProjectId).thenReturn(TEST_PROJECT_ID)
  }

  private fun makeRequestWithIdVariable(
    pattern: String,
    id: String = "",
  ) = makeRequest(pattern, mapOf("id" to id)).apply { requestURI = pattern.replace("{id}", id) }

  private fun makeRequest(
    pattern: String,
    variables: Map<String, String>,
  ): MockHttpServletRequest {
    val req = MockHttpServletRequest("GET", pattern)
    req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, pattern)
    req.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, variables)
    return req
  }

  @Test
  fun `it correctly detects the current project`() {
    val reqCommon = makeRequestWithIdVariable("/v2/projects/{id}/keys", TEST_PROJECT_ID.toString())
    val reqOldApi = makeRequestWithIdVariable("/api/project/{id}/keys", TEST_PROJECT_ID.toString())
    val reqOldRepo = makeRequestWithIdVariable("/api/repository/{id}/keys", TEST_PROJECT_ID.toString())

    val project1 = requestContextService.getTargetProject(reqCommon)
    val project2 = requestContextService.getTargetProject(reqOldApi)
    val project3 = requestContextService.getTargetProject(reqOldRepo)

    assertThat(project1.id).isEqualTo(TEST_PROJECT_ID)
    assertThat(project2.id).isEqualTo(TEST_PROJECT_ID)
    assertThat(project3.id).isEqualTo(TEST_PROJECT_ID)
  }

  @Test
  fun `it reads the project id from the pattern's first variable, not the map's first entry`() {
    val req =
      makeRequest(
        "/v2/projects/{projectId}/users/{userId}/set-permissions/{permissionType}",
        mapOf("permissionType" to "EDIT", "userId" to "5", "projectId" to TEST_PROJECT_ID.toString()),
      )

    assertThat(requestContextService.getTargetProject(req).id).isEqualTo(TEST_PROJECT_ID)
  }

  @Test
  fun `it reads the project id from a variable with a regex`() {
    val req =
      makeRequest(
        "/v2/projects/{projectId:[0-9]+}/activity/revisions/{revisionId}",
        mapOf("revisionId" to "5", "projectId" to TEST_PROJECT_ID.toString()),
      )

    assertThat(requestContextService.getTargetProject(req).id).isEqualTo(TEST_PROJECT_ID)
  }

  @Test
  fun `it reads the organization from the pattern's first variable, not the map's first entry`() {
    val req =
      makeRequest(
        "/v2/organizations/{organizationId}/users/{userId}",
        mapOf("userId" to "5", "organizationId" to TEST_ORGANIZATION_ID.toString()),
      )

    assertThat(requestContextService.getTargetOrganization(req).id).isEqualTo(TEST_ORGANIZATION_ID)
  }

  @Test
  fun `it correctly detects the current project in implicit scenarios`() {
    setupApiKey()

    val reqCommon = makeRequestWithIdVariable("/v2/projects/keys")
    val reqOldApi = makeRequestWithIdVariable("/api/project/keys")
    val reqOldRepo = makeRequestWithIdVariable("/api/repository/keys")

    val project1 = requestContextService.getTargetProject(reqCommon)
    val project2 = requestContextService.getTargetProject(reqOldApi)
    val project3 = requestContextService.getTargetProject(reqOldRepo)

    assertThat(project1.id).isEqualTo(TEST_PROJECT_ID)
    assertThat(project2.id).isEqualTo(TEST_PROJECT_ID)
    assertThat(project3.id).isEqualTo(TEST_PROJECT_ID)
  }

  @Test
  fun `it throws not found when the explicit project does not exist`() {
    val req = makeRequestWithIdVariable("/v2/projects/{id}/keys", (TEST_PROJECT_ID + 1).toString())

    assertThrows<NotFoundException> { requestContextService.getTargetProject(req) }
  }

  @Test
  fun `it asks a guest to sign in when the explicit project does not exist`() {
    Mockito.`when`(authenticationFacade.requireNotGuest()).thenThrow(AuthenticationException(Message.UNAUTHENTICATED))
    val req = makeRequestWithIdVariable("/v2/projects/{id}/keys", (TEST_PROJECT_ID + 1).toString())

    assertThrows<AuthenticationException> { requestContextService.getTargetProject(req) }
  }

  @Test
  fun `it throws not found when the implicit project does not exist`() {
    setupApiKey()
    Mockito.`when`(authenticationFacade.implicitProjectId).thenReturn(TEST_PROJECT_ID + 1)

    assertThrows<NotFoundException> {
      requestContextService.getTargetProject(makeRequestWithIdVariable("/v2/projects/keys"))
    }
  }

  @Test
  fun `it throws not found when the organization does not exist`() {
    val reqId = makeRequestWithIdVariable("/v2/organizations/{id}/projects", (TEST_ORGANIZATION_ID + 1).toString())
    val reqSlug = makeRequestWithIdVariable("/v2/organizations/{id}/projects", "no-such-org")

    assertThrows<NotFoundException> { requestContextService.getTargetOrganization(reqId) }
    assertThrows<NotFoundException> { requestContextService.getTargetOrganization(reqSlug) }
  }

  @Test
  fun `it fails on a route that has no organization in the path`() {
    val req = MockHttpServletRequest("GET", "/v2/organizations/current")
    req.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, emptyMap<String, String>())

    assertThrows<IllegalStateException> { requestContextService.getTargetOrganization(req) }
  }

  @Test
  fun `it throws in implicit scenarios without an API key`() {
    val reqCommon = makeRequestWithIdVariable("/v2/projects/keys")
    val reqOldApi = makeRequestWithIdVariable("/api/project/keys")
    val reqOldRepo = makeRequestWithIdVariable("/api/repository/keys")

    assertThrows<ProjectNotSelectedException> { requestContextService.getTargetProject(reqCommon) }
    assertThrows<ProjectNotSelectedException> { requestContextService.getTargetProject(reqOldApi) }
    assertThrows<ProjectNotSelectedException> { requestContextService.getTargetProject(reqOldRepo) }
  }

  @Test
  fun `it correctly detects the current organization`() {
    val req = makeRequestWithIdVariable("/v2/organizations/{id}/projects", TEST_ORGANIZATION_ID.toString())
    val org = requestContextService.getTargetOrganization(req)

    assertThat(org.id).isEqualTo(TEST_ORGANIZATION_ID)
    assertThat(org.slug).isEqualTo(TEST_ORGANIZATION_SLUG)
  }

  @Test
  fun `it correctly detects the current organization when using slugs`() {
    val req = makeRequestWithIdVariable("/v2/organizations/{id}/projects", TEST_ORGANIZATION_SLUG)
    val org = requestContextService.getTargetOrganization(req)

    assertThat(org.id).isEqualTo(TEST_ORGANIZATION_ID)
    assertThat(org.slug).isEqualTo(TEST_ORGANIZATION_SLUG)
  }

  @Test
  fun `it throws invalid path when the path variable of project is not in proper format`() {
    val req = makeRequestWithIdVariable("/v2/projects/{id}")
    assertThrows<InvalidPathException> { requestContextService.getTargetProject(req) }
  }

  @Test
  fun `it throws invalid path when the path variable of organization is not in proper format`() {
    val req = makeRequestWithIdVariable("/v2/organizations/{id}")
    assertThrows<InvalidPathException> { requestContextService.getTargetOrganization(req) }
  }
}
