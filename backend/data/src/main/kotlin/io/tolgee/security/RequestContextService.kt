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
import io.tolgee.dtos.cacheable.OrganizationDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.exceptions.InvalidPathException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.ProjectNotFoundException
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import org.springframework.web.servlet.HandlerMapping

@Service
class RequestContextService(
  private val authenticationFacade: AuthenticationFacade,
  @Lazy
  private val projectService: ProjectService,
  @Lazy
  private val organizationService: OrganizationService,
) {
  /**
   * Detects and returns the target project for the current request.
   * Resolves the "implicit project" from the Project API Key if necessary.
   * **Must be called on relevant endpoints, or invalid data may be returned!**
   *
   * @throws ProjectNotSelectedException The request uses implicit project but didn't use a PAK.
   * @throws ProjectNotFoundException The targeted project does not exist (a guest is asked to sign in instead).
   */
  fun getTargetProject(request: HttpServletRequest): ProjectDto {
    val matchedPath = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) as String
    if (matchedPath.contains(IS_EXPLICIT_RE)) {
      return getTargetProjectExplicit(request)
    }

    return getTargetProjectImplicit()
  }

  private fun getTargetProjectExplicit(request: HttpServletRequest): ProjectDto {
    val pathVariablesMap = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) as Map<*, *>
    val idAsString = pathVariablesMap.values.first() as String
    val id = idAsString.toLongOrNull() ?: throw InvalidPathException("Invalid format of project id: $idAsString")
    return projectService.findDto(id) ?: rejectMissingProject(id)
  }

  private fun getTargetProjectImplicit(): ProjectDto {
    val projectId =
      authenticationFacade.implicitProjectId ?: run {
        authenticationFacade.requireNotGuest()
        throw ProjectNotSelectedException()
      }
    return projectService.findDto(projectId) ?: rejectMissingProject(projectId)
  }

  private fun rejectMissingProject(id: Long): Nothing {
    authenticationFacade.requireNotGuest()
    throw ProjectNotFoundException(id)
  }

  /**
   * Detects and returns the target organization for the current request.
   * **Must be called on relevant endpoints, or invalid data may be returned!**
   *
   * @throws NotFoundException The targeted organization does not exist.
   */
  fun getTargetOrganization(request: HttpServletRequest): OrganizationDto {
    val pathVariablesMap = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) as Map<*, *>
    val idOrSlug =
      pathVariablesMap.values.firstOrNull() as String?
        ?: error("No organization in the path of ${request.requestURI}; such a route has to be `@IsGlobalRoute`")
    if (idOrSlug.contains(IS_SLUG_RE)) {
      return organizationService.findDto(idOrSlug) ?: throw NotFoundException(Message.ORGANIZATION_NOT_FOUND)
    }
    val id = idOrSlug.toLongOrNull() ?: throw InvalidPathException("Invalid format of organization id: $idOrSlug")
    return organizationService.findDto(id) ?: throw NotFoundException(Message.ORGANIZATION_NOT_FOUND)
  }

  companion object {
    val IS_EXPLICIT_RE = "^/(?:api/(?:project|repository)|v2/projects)/\\{".toRegex()
    val IS_SLUG_RE = "[a-z]".toRegex()
  }
}
