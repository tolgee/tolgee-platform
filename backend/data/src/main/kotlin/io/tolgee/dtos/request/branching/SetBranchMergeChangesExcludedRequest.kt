package io.tolgee.dtos.request.branching

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.enums.BranchKeyMergeChangeType
import jakarta.validation.constraints.NotNull

data class SetBranchMergeChangesExcludedRequest(
  @Schema(
    description =
      "Changes to mark. Null means every change the current filters show, narrowed by `type` when given. " +
        "Changes hidden by the filters keep their state.",
  )
  val changeIds: List<Long>? = null,
  val type: BranchKeyMergeChangeType? = null,
  @field:NotNull
  val excluded: Boolean?,
)
