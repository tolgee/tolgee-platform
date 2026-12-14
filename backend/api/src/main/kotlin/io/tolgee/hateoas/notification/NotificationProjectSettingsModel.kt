package io.tolgee.hateoas.notification

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.notification.ProjectNotificationSettings

data class NotificationProjectSettingsModel(
  val projectId: Long,
  val projectName: String,
  val availableLanguages: List<NotificationLanguageModel>,
  @Schema(description = "Groups the person's permission allows in this project")
  val availableGroups: List<NotificationTypeGroup>,
  @Schema(description = "Chosen languages; null means all available languages")
  val languageIds: List<Long>?,
  val muted: Boolean,
  @Schema(description = "Only the switches that differ from the global settings")
  val overrides: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>?,
) {
  companion object {
    fun of(settings: ProjectNotificationSettings) =
      NotificationProjectSettingsModel(
        projectId = settings.projectId,
        projectName = settings.projectName,
        availableLanguages =
          settings.availableLanguages.map { NotificationLanguageModel(it.id, it.tag, it.name, it.flagEmoji) },
        availableGroups = settings.availableGroups,
        languageIds = settings.stored?.languageIds,
        muted = settings.stored?.muted ?: false,
        overrides =
          settings.stored?.overrides?.entries?.associate { (group, channels) ->
            NotificationTypeGroup.valueOf(group) to channels.mapKeys { NotificationChannel.valueOf(it.key) }
          },
      )
  }
}

data class NotificationLanguageModel(
  val id: Long,
  val tag: String,
  val name: String,
  val flagEmoji: String?,
)
