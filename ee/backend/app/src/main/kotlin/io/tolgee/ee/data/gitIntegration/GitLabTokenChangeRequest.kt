package io.tolgee.ee.data.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

class GitLabTokenChangeRequest {
  @Schema(description = "A personal, project or group access token with the `api` scope.")
  @field:NotBlank
  @field:Size(max = 1000)
  var token: String = ""
}
