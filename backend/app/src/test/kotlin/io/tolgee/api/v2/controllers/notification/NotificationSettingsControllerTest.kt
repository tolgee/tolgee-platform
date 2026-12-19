package io.tolgee.api.v2.controllers.notification

import com.posthog.server.PostHog
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.TaskTestData
import io.tolgee.dtos.request.notification.NotificationSettingsRequest
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.assertPostHogEventReported
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.notification.NotificationService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.NotificationTestUtil
import io.tolgee.testing.assert
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Instant
import java.util.Date

class NotificationSettingsControllerTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var notificationService: NotificationService

  @Autowired
  lateinit var notificationTestUtil: NotificationTestUtil

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var postHog: PostHog

  lateinit var testData: TaskTestData

  @BeforeEach
  fun setUp() {
    notificationTestUtil.init()
    testData = TaskTestData()
    testDataService.saveTestData(testData.root)
    loginAsUser(testData.user.username)
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `changing a switch reports the old and the new value`() {
    performAuthPut(
      "/v2/notification-settings",
      mapOf("group" to "MENTIONS", "channel" to "EMAIL", "enabled" to false),
    ).andIsOk

    assertPostHogEventReported(postHog, "NOTIFICATION_SETTINGS_CHANGE") {
      it["group"].assert.isEqualTo("MENTIONS")
      it["channel"].assert.isEqualTo("EMAIL")
      it["from"].assert.isEqualTo(true)
      it["to"].assert.isEqualTo(false)
      it["setBy"].assert.isEqualTo("USER")
    }
  }

  @Test
  fun `changing the frequency reports the old and the new value`() {
    jdbcTemplate.update("update user_account set summary_frequency = 'WEEKLY' where id = ?", testData.user.id)

    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "OFF")).andIsOk

    assertPostHogEventReported(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE") {
      it["from"].assert.isEqualTo("WEEKLY")
      it["to"].assert.isEqualTo("OFF")
      it["setBy"].assert.isEqualTo("USER")
    }
  }

  @Test
  fun `customized follows each kind of change and ignores changes that were undone`() {
    fun customized(expected: Boolean) =
      performAuthGet("/v2/notification-settings").andAssertThatJson { node("customized").isEqualTo(expected) }

    customized(true)
    performAuthDelete("/v2/notification-settings").andIsOk
    customized(false)
    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "DAILY")).andIsOk
    customized(true)
    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "WEEKLY")).andIsOk
    customized(false)

    fun mentionEmail(enabled: Boolean) =
      NotificationSettingsRequest(NotificationTypeGroup.MENTIONS, NotificationChannel.EMAIL, enabled)
    performAuthPut("/v2/notification-settings", mentionEmail(false)).andIsOk
    customized(true)
    performAuthPut("/v2/notification-settings", mentionEmail(true)).andIsOk
    customized(false)

    val projectPath = "/v2/notification-settings/projects/${testData.project.id}"
    performAuthPut(projectPath, mapOf("muted" to true)).andIsOk
    customized(true)
    performAuthPut(projectPath, mapOf("muted" to false)).andIsOk
    customized(false)
  }

  @Test
  fun `reset restores the default switches and summary frequency and removes project settings`() {
    performAuthPut(
      "/v2/notification-settings",
      NotificationSettingsRequest(NotificationTypeGroup.MENTIONS, NotificationChannel.EMAIL, false),
    ).andIsOk
    performAuthPut("/v2/notification-settings/projects/${testData.project.id}", mapOf("muted" to true)).andIsOk
    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "DAILY")).andIsOk
    performAuthGet("/v2/notification-settings").andAssertThatJson { node("customized").isEqualTo(true) }

    performAuthDelete("/v2/notification-settings").andIsOk

    performAuthGet("/v2/notification-settings").andAssertThatJson {
      node("customized").isEqualTo(false)
      node("summaryFrequency").isEqualTo("WEEKLY")
      node("mentions.email").isEqualTo(true)
      node("newKeys.email").isEqualTo(true)
      node("translationsToCheck.email").isEqualTo(true)
      node("suggestions.email").isEqualTo(true)
      node("comments.email").isEqualTo(false)
    }
    performAuthGet("/v2/notification-settings/projects").andAssertThatJson {
      node("[0].muted").isEqualTo(false)
    }
  }

  @Test
  fun `the summary frequency moves the next summary, off clears it and deletes the counters`() {
    setForcedDate(Date.from(Instant.parse("2027-03-01T10:00:00Z")))
    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "WEEKLY")).andIsOk
    nextSummaryAt().assert.isEqualTo(Instant.parse("2027-03-08T08:00:00Z"))
    performAuthGet("/v2/notification-settings").andAssertThatJson {
      node("summaryFrequency").isEqualTo("WEEKLY")
    }
    jdbcTemplate.update(
      "insert into notification_summary_counter (user_id, project_id, type, number, since) values (?, ?, 'NEW_KEYS', 3, now())",
      testData.user.id,
      testData.project.id,
    )

    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "OFF")).andIsOk

    nextSummaryAt().assert.isNull()
    jdbcTemplate
      .queryForObject(
        "select count(*) from notification_summary_counter where user_id = ?",
        Int::class.java,
        testData.user.id,
      ).assert
      .isEqualTo(0)
    performAuthGet("/v2/notification-settings").andAssertThatJson {
      node("summaryFrequency").isEqualTo("OFF")
    }
  }

  @Test
  fun `never switches the summary emails off, and they stay off after picking a frequency`() {
    fun newKeysEmail(enabled: Boolean) =
      NotificationSettingsRequest(NotificationTypeGroup.NEW_KEYS, NotificationChannel.EMAIL, enabled)
    performAuthPut("/v2/notification-settings", newKeysEmail(true)).andIsBadRequest.andHasErrorMessage(
      Message.SUMMARY_EMAIL_IS_OFF,
    )
    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "HOURLY")).andIsOk
    performAuthPut("/v2/notification-settings", newKeysEmail(true)).andIsOk

    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "OFF")).andIsOk
    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "DAILY")).andIsOk

    performAuthGet("/v2/notification-settings").andAssertThatJson {
      node("newKeys.email").isEqualTo(false)
      node("mentions.email").isEqualTo(true)
    }
  }

  private fun nextSummaryAt(): Instant? =
    jdbcTemplate
      .queryForObject("select next_summary_at from user_account where id = ?", Timestamp::class.java, testData.user.id)
      ?.toInstant()

  @Test
  fun `gets default notification settings`() {
    performAuthGet("/v2/notification-settings").andAssertThatJson {
      node("summaryFrequency").isEqualTo("OFF")
      node("mentions.email").isEqualTo(true)
      node("newKeys.inApp").isEqualTo(true)
      node("newKeys.email").isEqualTo(false)
      node("comments.inApp").isEqualTo(true)
      node("comments.email").isEqualTo(false)
      node("accountSecurity") {
        node("inApp").isEqualTo(true)
        node("email").isEqualTo(true)
      }
      node("tasks") {
        node("inApp").isEqualTo(true)
        node("email").isEqualTo(true)
      }
    }
  }

  @Test
  fun `gets changed notification settings`() {
    disableChannel(NotificationChannel.IN_APP)
    disableChannel(NotificationChannel.EMAIL)

    performAuthGet("/v2/notification-settings").andAssertThatJson {
      node("accountSecurity") {
        node("inApp").isEqualTo(true)
        node("email").isEqualTo(true)
      }
      node("tasks") {
        node("inApp").isEqualTo(false)
        node("email").isEqualTo(false)
      }
    }
  }

  @Test
  fun `notification gets dispatched if enabled`() {
    val notification = dispatchNotification()

    assertThat(notificationTestUtil.newestInAppNotification().id).isEqualTo(notification.id)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      assertThat(
        notificationTestUtil.newestEmailNotification(),
      ).contains("projects/${testData.project.id}/task?number=${testData.translateTask.self.number}")
    }
  }

  @Test
  fun `notification does not get dispatched if disabled`() {
    disableChannel(NotificationChannel.IN_APP)
    disableChannel(NotificationChannel.EMAIL)

    dispatchNotification()

    notificationTestUtil.assertNoInAppNotifications()
    notificationTestUtil.assertNoEmailNotifications()
  }

  @Test
  fun `task notification respects project mute`() {
    performAuthPut(
      "/v2/notification-settings/projects/${testData.project.id}",
      content = mapOf("muted" to true),
    ).andIsOk

    dispatchNotification()

    notificationTestUtil.assertNoInAppNotifications()
    notificationTestUtil.assertNoEmailNotifications()
  }

  @Test
  fun `a project email override for the summary needs a frequency, and never clears it`() {
    val projectPath = "/v2/notification-settings/projects/${testData.project.id}"
    val emailOn = mapOf("overrides" to mapOf("NEW_KEYS" to mapOf("EMAIL" to true)), "muted" to true)
    performAuthPut(projectPath, emailOn).andIsBadRequest.andHasErrorMessage(Message.SUMMARY_EMAIL_IS_OFF)

    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "WEEKLY")).andIsOk
    performAuthPut(projectPath, emailOn).andIsOk
    performAuthGet("/v2/notification-settings/projects").andAssertThatJson {
      node("[0].overrides.NEW_KEYS.EMAIL").isEqualTo(true)
      node("[0].muted").isEqualTo(true)
    }

    performAuthPut("/v2/notification-settings/summary", mapOf("frequency" to "OFF")).andIsOk
    performAuthGet("/v2/notification-settings/projects").andAssertThatJson {
      node("[0].overrides").isNull()
      node("[0].muted").isEqualTo(true)
    }
  }

  @Test
  fun `project settings are saved, read and reset`() {
    val projectPath = "/v2/notification-settings/projects/${testData.project.id}"
    performAuthPut(
      projectPath,
      content =
        mapOf(
          "muted" to false,
          "languageIds" to listOf(testData.englishLanguage.id),
          "overrides" to mapOf("NEW_KEYS" to mapOf("EMAIL" to false)),
        ),
    ).andIsOk

    performAuthGet("/v2/notification-settings/projects").andAssertThatJson {
      node("[0].projectId").isEqualTo(testData.project.id)
      node("[0].muted").isEqualTo(false)
      node("[0].languageIds").isArray.containsExactly(testData.englishLanguage.id)
      node("[0].overrides.NEW_KEYS.EMAIL").isEqualTo(false)
      node("[0].availableLanguages[0].tag").isEqualTo("en")
      node("[0].defaults").isAbsent()
    }

    performAuthDelete(projectPath).andIsOk
    performAuthGet("/v2/notification-settings/projects").andAssertThatJson {
      node("[0].languageIds").isNull()
      node("[0].overrides").isNull()
    }
  }

  @Test
  fun `project settings cannot change account security or another project`() {
    performAuthPut(
      "/v2/notification-settings/projects/${testData.project.id}",
      content = mapOf("muted" to false, "overrides" to mapOf("ACCOUNT_SECURITY" to mapOf("EMAIL" to false))),
    ).andIsBadRequest
    performAuthPut("/v2/notification-settings/projects/999999999", content = mapOf("muted" to true)).andIsNotFound
  }

  private fun disableChannel(channel: NotificationChannel) {
    performAuthPut(
      "/v2/notification-settings",
      content = NotificationSettingsRequest(NotificationTypeGroup.TASKS, channel, false),
    ).andIsOk
  }

  private fun dispatchNotification(): Notification =
    Notification()
      .apply {
        type = NotificationType.TASK_ASSIGNED
        user = testData.user
        linkedTask = testData.translateTask.self
        project = testData.project
        originatingUser = testData.user
      }.also {
        notificationService.notify(it)
      }
}
