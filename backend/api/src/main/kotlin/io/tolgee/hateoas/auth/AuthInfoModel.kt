package io.tolgee.hateoas.auth

import io.swagger.v3.oas.annotations.media.Schema
import org.springframework.hateoas.RepresentationModel

class AuthInfoModel(
  val isReadOnly: Boolean,
  @Schema(
    description =
      "Whether the user is a server admin or supporter who can't use these privileges from their current IP address",
  )
  val isAdminAccessBlocked: Boolean,
  @Schema(description = "Custom explanation configured on the server, present only when the admin access is blocked")
  val adminAccessBlockedMessage: String?,
) : RepresentationModel<AuthInfoModel>()
