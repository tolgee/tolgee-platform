package io.tolgee.unit.notification

import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationChannel.EMAIL
import io.tolgee.model.notifications.NotificationChannel.IN_APP
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.NotificationTypeGroup.ACCOUNT_SECURITY
import io.tolgee.model.notifications.NotificationTypeGroup.COMMENTS
import io.tolgee.model.notifications.NotificationTypeGroup.NEW_KEYS
import io.tolgee.model.notifications.NotificationTypeGroup.TASKS
import io.tolgee.service.notification.ProjectNotificationRule
import io.tolgee.service.notification.SettingsSnapshot
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class NotificationSettingsRuleTest {
  private val user = 1L

  private class Case(
    val name: String,
    val group: NotificationTypeGroup,
    val channel: NotificationChannel,
    val expected: Boolean,
    val globalOff: Boolean = false,
    val project: ProjectNotificationRule? = null,
    val hasProjectEdit: Boolean = false,
  )

  private val cases =
    listOf(
      Case("no settings: in-app is on", NEW_KEYS, IN_APP, true),
      Case("global off", NEW_KEYS, IN_APP, false, globalOff = true),
      Case(
        "global off beats a project override",
        NEW_KEYS,
        IN_APP,
        false,
        globalOff = true,
        project = overrides(NEW_KEYS, IN_APP, true),
      ),
      Case("project mute", NEW_KEYS, IN_APP, false, project = ProjectNotificationRule(muted = true)),
      Case("project mute also stops tasks", TASKS, IN_APP, false, project = ProjectNotificationRule(muted = true)),
      Case("project override off", NEW_KEYS, IN_APP, false, project = overrides(NEW_KEYS, IN_APP, false)),
      Case("project override on adds work email", NEW_KEYS, EMAIL, true, project = overrides(NEW_KEYS, EMAIL, true)),
      Case("work email without project.edit is off", NEW_KEYS, EMAIL, false),
      Case("work email with project.edit is on", NEW_KEYS, EMAIL, true, hasProjectEdit = true),
      Case("comment email is on for everybody", COMMENTS, EMAIL, true),
      Case(
        "account security ignores project mute",
        ACCOUNT_SECURITY,
        EMAIL,
        true,
        project = ProjectNotificationRule(muted = true),
      ),
      Case("account security keeps its global switch", ACCOUNT_SECURITY, IN_APP, false, globalOff = true),
    )

  @Test
  fun `the rule gives the expected value for each case`() {
    cases.forEach { case ->
      val snapshot =
        SettingsSnapshot(
          globalOff = setOfNotNull(Triple(user, case.group, case.channel).takeIf { case.globalOff }),
          projectRuleByUser = listOfNotNull(case.project?.let { user to it }).toMap(),
        )

      assertThat(snapshot.isEnabled(user, case.group, case.channel, case.hasProjectEdit))
        .withFailMessage("case '${case.name}'")
        .isEqualTo(case.expected)
    }
  }

  @Test
  fun `project languages narrow the default languages`() {
    val snapshot =
      SettingsSnapshot(emptySet(), mapOf(user to ProjectNotificationRule(languageIds = listOf(2L, 9L))))

    assertThat(snapshot.notificationLanguageIds(user, setOf(1L, 2L, 3L))).containsExactly(2L)
    assertThat(snapshot.notificationLanguageIds(2L, setOf(1L, 2L, 3L))).containsExactlyInAnyOrder(1L, 2L, 3L)
  }

  private fun overrides(
    group: NotificationTypeGroup,
    channel: NotificationChannel,
    value: Boolean,
  ) = ProjectNotificationRule(overrides = mapOf(group.name to mapOf(channel.name to value)))
}
