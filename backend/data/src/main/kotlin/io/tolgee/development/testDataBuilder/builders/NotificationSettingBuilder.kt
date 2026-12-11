package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.EntityDataBuilder
import io.tolgee.model.notifications.NotificationSetting

class NotificationSettingBuilder(
  val userAccountBuilder: UserAccountBuilder,
) : EntityDataBuilder<NotificationSetting, NotificationSettingBuilder> {
  override var self: NotificationSetting =
    NotificationSetting().apply {
      this.user = userAccountBuilder.self
    }
}
