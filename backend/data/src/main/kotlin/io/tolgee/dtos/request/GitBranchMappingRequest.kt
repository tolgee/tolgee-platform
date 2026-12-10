package io.tolgee.dtos.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** What can be changed on a branch of a connected repository. */
open class GitBranchMappingSettingsRequest {
  @Schema(description = "The Git branch the pull requests of the Tolgee branch go to")
  @field:NotBlank
  @field:Size(max = 255)
  var gitBranch: String = ""
}

class GitBranchMappingRequest : GitBranchMappingSettingsRequest() {
  @Schema(description = "Id of the Tolgee branch to push. The default branch comes with the repository.")
  var tolgeeBranchId: Long = 0
}
