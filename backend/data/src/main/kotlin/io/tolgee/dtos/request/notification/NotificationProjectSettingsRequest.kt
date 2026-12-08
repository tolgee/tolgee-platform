package io.tolgee.dtos.request.notification

import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup

data class NotificationProjectSettingsRequest(
  val muted: Boolean = false,
  /** Null means all languages the person can edit. */
  val languageIds: List<Long>? = null,
  val overrides: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>? = null,
)
