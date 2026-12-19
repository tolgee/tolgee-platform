package io.tolgee.dtos.request.notification

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup

data class NotificationProjectSettingsRequest(
  val muted: Boolean = false,
  @Schema(description = "Chosen languages; null means all available languages")
  val languageIds: List<Long>? = null,
  val overrides: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>? = null,
)
