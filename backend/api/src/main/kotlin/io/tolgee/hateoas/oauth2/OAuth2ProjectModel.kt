package io.tolgee.hateoas.oauth2

import io.tolgee.model.enums.OrganizationRoleType

data class OAuth2ProjectModel(
  val id: Long,
  val name: String,
  val organizationId: Long,
  val organizationName: String,
  val organizationRole: OrganizationRoleType?,
)
