package io.tolgee.dtos.request.branching

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.branching.BranchMergeFilters
import jakarta.validation.Valid

data class RefreshBranchMergeRequest(
  @Schema(
    description = "New filters of the merge. The current ones stay when omitted.",
    requiredMode = Schema.RequiredMode.NOT_REQUIRED,
  )
  @field:Valid
  val filters: BranchMergeFilters? = null,
)
