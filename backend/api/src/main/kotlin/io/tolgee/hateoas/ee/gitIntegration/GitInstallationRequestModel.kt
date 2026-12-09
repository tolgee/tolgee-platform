package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema

class GitInstallationRequestModel(
  @Schema(description = "True for 7 days after the request, or until repositories of a new GitHub account show up")
  val waiting: Boolean,
)
