package io.tolgee.hateoas.notification

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.notifications.SummaryFrequency
import org.springframework.hateoas.RepresentationModel
import java.io.Serializable

data class NotificationSettingModel(
  var accountSecurity: NotificationSettingGroupModel,
  var tasks: NotificationSettingGroupModel,
  var newKeys: NotificationSettingGroupModel,
  var translationsToCheck: NotificationSettingGroupModel,
  var suggestions: NotificationSettingGroupModel,
  var mentions: NotificationSettingGroupModel,
  var comments: NotificationSettingGroupModel,
  var gitIntegration: NotificationSettingGroupModel,
  var summaryFrequency: SummaryFrequency = SummaryFrequency.DEFAULT,
  @Schema(description = "True when any switch, project setting or the summary frequency differs from the defaults")
  var customized: Boolean = false,
) : RepresentationModel<NotificationSettingModel>(),
  Serializable
