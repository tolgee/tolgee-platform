/**
 * Copyright (C) 2026 Tolgee s.r.o. and contributors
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

package io.tolgee.security.oauth2

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.ScopedCredential

data class OAuth2TokenCredentials(
  override val scopes: Set<Scope>,
  override val projectIds: Set<Long>?,
  override val organizationId: Long? = null,
) : ScopedCredential {
  override val singleProjectId: Long?
    get() = projectIds?.singleOrNull()

  override val projectMismatchMessage: Message
    get() = Message.USER_HAS_NO_PROJECT_ACCESS

  override fun coversProject(project: ProjectDto): Boolean {
    return (projectIds == null || project.id in projectIds) &&
      (organizationId == null || project.organizationOwnerId == organizationId)
  }

  override fun coversOrganization(
    organizationId: Long,
    projectOrganizationId: (projectId: Long) -> Long?,
  ): Boolean {
    this.organizationId?.let { return it == organizationId }
    val projectIds = projectIds ?: return true
    return projectIds.any { projectOrganizationId(it) == organizationId }
  }
}
