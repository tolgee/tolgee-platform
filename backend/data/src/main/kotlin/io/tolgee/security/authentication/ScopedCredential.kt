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

package io.tolgee.security.authentication

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.model.enums.Scope

/** A credential that narrows its user down to its own scopes. */
interface ScopedCredential {
  val scopes: Set<Scope>

  /** The projects this credential can reach. Null means every project the user can reach, not none. */
  val projectIds: Set<Long>?

  /** Null when the credential is not narrowed to exactly one project — all of them, none, or several. */
  val singleProjectId: Long?

  /**
   * Narrows the projects this credential reaches to one organization; null narrows nothing. Which organizations the
   * credential reaches itself is decided by [coversOrganization].
   */
  val organizationId: Long?

  val projectMismatchMessage: Message

  fun coversProject(project: ProjectDto): Boolean

  fun coversOrganization(organizationId: Long): Boolean
}
