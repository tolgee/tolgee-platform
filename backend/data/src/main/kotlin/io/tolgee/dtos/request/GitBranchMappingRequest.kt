package io.tolgee.dtos.request

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.gitIntegration.GitPushMethod
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** What can be changed on a branch of a connected repository. */
open class GitBranchMappingSettingsRequest {
  @Schema(description = "The Git branch the pull requests of the Tolgee branch go to")
  @field:NotBlank
  @field:Size(max = 255)
  var gitBranch: String = ""

  @Schema(
    description =
      "How the branch is pushed. Without it the method stays as it is, or is a pull request for a new branch. " +
        "A branch that is switched to commits gives up its open pull request and waits for a first push by hand.",
  )
  var pushMethod: GitPushMethod? = null
}

class GitBranchMappingRequest : GitBranchMappingSettingsRequest() {
  @Schema(description = "Id of the Tolgee branch to push. The default branch comes with the repository.")
  var tolgeeBranchId: Long = 0
}
