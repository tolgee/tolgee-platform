package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema

class GitAvailableRepositoryModel(
  @Schema(description = "Id of the repository at the Git provider")
  val id: Long,
  @Schema(example = "tolgee/tolgee-platform")
  val fullName: String,
  val defaultBranch: String,
)
