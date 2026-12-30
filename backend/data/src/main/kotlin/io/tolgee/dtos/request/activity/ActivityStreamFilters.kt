package io.tolgee.dtos.request.activity

import io.swagger.v3.oas.annotations.Parameter
import io.tolgee.activity.data.ActivityType

data class ActivityStreamFilters(
  @field:Parameter(description = "Only activity of these users")
  val filterAuthor: List<Long>? = null,
  @field:Parameter(description = "Leaves out activity of these users")
  val filterNotAuthor: List<Long>? = null,
  @field:Parameter(description = "Only activity of these types. Combined with `filterMentions` by OR")
  val filterType: List<ActivityType>? = null,
  @field:Parameter(description = "Comments which mention someone. Combined with `filterType` by OR")
  val filterMentions: Boolean? = null,
  @field:Parameter(description = "Only activity which touches at least one of these languages")
  val filterLanguage: List<Long>? = null,
  @field:Parameter(
    description = "Leaves out activity which touches only these languages. Activity without a language stays",
  )
  val filterNotLanguage: List<Long>? = null,
  @field:Parameter(description = "Start of the time range, inclusive, in epoch milliseconds")
  val filterFrom: Long? = null,
  @field:Parameter(description = "End of the time range, exclusive, in epoch milliseconds")
  val filterTo: Long? = null,
)
