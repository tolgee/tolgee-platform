package io.tolgee.hateoas.activity

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.activity.data.ActivityType

data class ActivityStreamBoundsModel(
  @Schema(description = "Time of the first activity the viewer can see, in epoch milliseconds")
  val since: Long?,
  @Schema(description = "Activity types which occur in the project at least once and which the viewer can see")
  val presentTypes: List<ActivityType>,
)
