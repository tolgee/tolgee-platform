package io.tolgee.dtos.request.notification

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.notifications.SummaryUnsubscribeReason
import jakarta.validation.constraints.Size

class SummaryUnsubscribeRequest(
  @Schema(description = "Why the person stops the summary email. Optional.")
  var reason: SummaryUnsubscribeReason? = null,
  @field:Size(max = 500)
  @Schema(
    description = "The person's own words about why. Optional. The page sends it only with the reason OTHER.",
  )
  var otherText: String? = null,
)
