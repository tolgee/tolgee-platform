package io.tolgee.development.testDataBuilder.data

import io.tolgee.activity.data.ActivityType
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import java.util.Date

class SummaryDefaultTestData : BaseTestData("summary_default_owner", "summary_default") {
  val translator = activePerson("translator", ActivityType.SET_TRANSLATIONS)
  val reviewer = activePerson("reviewer", ActivityType.SET_TRANSLATION_STATE)
  val decider = activePerson("decider", ActivityType.DECLINE_SUGGESTION)
  val importer = activePerson("importer", ActivityType.IMPORT)
  val stale = activePerson("stale", ActivityType.CREATE_KEY)
  val commenter = activePerson("commenter", ActivityType.TRANSLATION_COMMENT_ADD)
  val chosenDaily =
    activePerson("chosen_daily", ActivityType.SET_TRANSLATIONS).also {
      it.self.summaryFrequency = SummaryFrequency.DAILY
    }
  val deleted = activePerson("deleted", ActivityType.SET_TRANSLATIONS).also { it.self.deletedAt = Date() }
  val newKeysEmailOff =
    activePerson("new_keys_email_off", ActivityType.CREATE_KEY).also {
      it.addNotificationSetting {
        user = it.self
        group = NotificationTypeGroup.NEW_KEYS
        channel = NotificationChannel.EMAIL
        enabled = false
      }
    }

  private fun activePerson(
    name: String,
    activityType: ActivityType,
  ): UserAccountBuilder {
    val person = root.addUserAccount { username = "summary_default_$name" }
    projectBuilder
      .addActivityRevision { type = activityType }
      .also { it.authorIdProvider = { person.self.id } }
    return person
  }
}
