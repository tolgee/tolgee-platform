package io.tolgee.ee.data.gitIntegration

import jakarta.validation.constraints.NotBlank

class GitHubReturnRequest {
  @field:NotBlank
  var code: String = ""

  @field:NotBlank
  var state: String = ""
}
