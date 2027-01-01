package io.tolgee.dtos.request.branching

import io.swagger.v3.oas.annotations.media.Schema

data class ApplyBranchMergeRequest(
  @Schema(
    description =
      "Delete the source branch after the merge. When omitted, the branch is deleted unless the merge " +
        "was selective (filters or excluded changes), in which case it is kept so the held-back changes stay " +
        "pending. The origin of an update, default and protected branches and branches with child branches are " +
        "never deleted.",
    requiredMode = Schema.RequiredMode.NOT_REQUIRED,
  )
  val deleteBranch: Boolean? = null,
  @Schema(
    description =
      "Version of the preview to apply. When given and the preview was refreshed or somebody has changed its " +
        "filters, exclusions or resolutions since, the request is rejected.",
    requiredMode = Schema.RequiredMode.NOT_REQUIRED,
  )
  val previewVersion: Long? = null,
)
