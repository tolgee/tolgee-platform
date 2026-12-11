package io.tolgee.unit.notification

import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationChannel.EMAIL
import io.tolgee.model.notifications.NotificationChannel.IN_APP
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.NotificationTypeGroup.ACCOUNT_SECURITY
import io.tolgee.model.notifications.NotificationTypeGroup.COMMENTS
import io.tolgee.model.notifications.NotificationTypeGroup.MENTIONS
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
    val global: Boolean? = null,
    val project: ProjectNotificationRule? = null,
  )

  private val cases =
    listOf(
      Case("no settings: in-app is on", NEW_KEYS, IN_APP, true),
      Case("global off", NEW_KEYS, IN_APP, false, global = false),
      Case(
        "global off beats a project override",
        NEW_KEYS,
        IN_APP,
        false,
        global = false,
        project = overrides(NEW_KEYS, IN_APP, true),
      ),
      Case("project mute", NEW_KEYS, IN_APP, false, project = ProjectNotificationRule(muted = true)),
      Case("project mute also stops tasks", TASKS, IN_APP, false, project = ProjectNotificationRule(muted = true)),
      Case("project override off", NEW_KEYS, IN_APP, false, project = overrides(NEW_KEYS, IN_APP, false)),
      Case("work email is off by default", NEW_KEYS, EMAIL, false),
      Case("comment email is off by default", COMMENTS, EMAIL, false),
      Case("mention email is on by default", MENTIONS, EMAIL, true),
      Case("a project inherits the global work email", NEW_KEYS, EMAIL, true, global = true),
      Case(
        "a project can turn on a summary email that is off globally",
        NEW_KEYS,
        EMAIL,
        true,
        project = overrides(NEW_KEYS, EMAIL, true),
      ),
      Case(
        "a project can turn off a summary email that is on globally",
        COMMENTS,
        EMAIL,
        false,
        global = true,
        project = overrides(COMMENTS, EMAIL, false),
      ),
      Case(
        "project mute beats a summary email override",
        NEW_KEYS,
        EMAIL,
        false,
        project = ProjectNotificationRule(muted = true, overrides = mapOf(NEW_KEYS.name to mapOf(EMAIL.name to true))),
      ),
      Case(
        "global off beats a project override of an instant email",
        MENTIONS,
        EMAIL,
        false,
        global = false,
        project = overrides(MENTIONS, EMAIL, true),
      ),
      Case(
        "account security ignores project mute",
        ACCOUNT_SECURITY,
        EMAIL,
        true,
        project = ProjectNotificationRule(muted = true),
      ),
      Case("account security keeps its global switch", ACCOUNT_SECURITY, IN_APP, false, global = false),
    )

  @Test
  fun `the rule gives the expected value for each case`() {
    cases.forEach { case ->
      val snapshot =
        SettingsSnapshot(
          globalValues = listOfNotNull(case.global?.let { Triple(user, case.group, case.channel) to it }).toMap(),
          projectRuleByUser = listOfNotNull(case.project?.let { user to it }).toMap(),
        )

      assertThat(snapshot.isEnabled(user, case.group, case.channel))
        .withFailMessage("case '${case.name}'")
        .isEqualTo(case.expected)
    }
  }

  @Test
  fun `project languages narrow the default languages`() {
    val snapshot =
      SettingsSnapshot(emptyMap(), mapOf(user to ProjectNotificationRule(languageIds = listOf(2L, 9L))))

    assertThat(snapshot.notificationLanguageIds(user, setOf(1L, 2L, 3L))).containsExactly(2L)
    assertThat(snapshot.notificationLanguageIds(2L, setOf(1L, 2L, 3L))).containsExactlyInAnyOrder(1L, 2L, 3L)
  }

  private fun overrides(
    group: NotificationTypeGroup,
    channel: NotificationChannel,
    value: Boolean,
  ) = ProjectNotificationRule(overrides = mapOf(group.name to mapOf(channel.name to value)))
}
