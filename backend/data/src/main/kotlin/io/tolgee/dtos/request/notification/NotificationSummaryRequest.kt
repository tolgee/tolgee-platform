package io.tolgee.dtos.request.notification

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.notifications.SummaryFrequency

class NotificationSummaryRequest(
  @Schema(example = "DAILY", description = "How often the summary email is sent. OFF turns it off.")
  var frequency: SummaryFrequency,
)
