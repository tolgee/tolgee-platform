package io.tolgee.hateoas.notification

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.notification.ProjectNotificationSettings

data class NotificationProjectSettingsModel(
  val projectId: Long,
  val projectName: String,
  val availableLanguages: List<NotificationLanguageModel>,
  @Schema(description = "Chosen languages; null means all available languages")
  val languageIds: List<Long>?,
  val muted: Boolean,
  @Schema(description = "Only the switches that differ from the defaults")
  val overrides: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>?,
  @Schema(description = "What each switch is when the project and the global settings leave it alone")
  val defaults: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>,
) {
  companion object {
    fun of(settings: ProjectNotificationSettings) =
      NotificationProjectSettingsModel(
        projectId = settings.projectId,
        projectName = settings.projectName,
        availableLanguages =
          settings.availableLanguages.map { NotificationLanguageModel(it.id, it.tag, it.name, it.flagEmoji) },
        languageIds = settings.stored?.languageIds,
        muted = settings.stored?.muted ?: false,
        overrides =
          settings.stored?.overrides?.entries?.associate { (group, channels) ->
            NotificationTypeGroup.valueOf(group) to channels.mapKeys { NotificationChannel.valueOf(it.key) }
          },
        defaults = settings.defaults,
      )
  }
}

data class NotificationLanguageModel(
  val id: Long,
  val tag: String,
  val name: String,
  val flagEmoji: String?,
)
