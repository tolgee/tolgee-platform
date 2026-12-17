package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.EntityDataBuilder
import io.tolgee.model.Language
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationProjectSetting

class NotificationProjectSettingBuilder(
  projectBuilder: ProjectBuilder,
  user: UserAccount,
) : EntityDataBuilder<NotificationProjectSetting, NotificationProjectSettingBuilder> {
  override var self: NotificationProjectSetting = NotificationProjectSetting(user, projectBuilder.self)

  /** Stored as `languageIds` on save, because the ids do not exist before. */
  var languages: List<Language>? = null
}
