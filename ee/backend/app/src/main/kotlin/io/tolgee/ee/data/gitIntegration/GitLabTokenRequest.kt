package io.tolgee.ee.data.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

class GitLabTokenRequest {
  @Schema(
    description = "The address of a self-managed GitLab. Null for GitLab.com.",
    example = "https://gitlab.example.com",
  )
  @field:Size(max = 255)
  var url: String? = null

  @Schema(description = "A personal, project or group access token with the `api` scope.")
  @field:NotBlank
  @field:Size(max = 1000)
  var token: String = ""
}
