package io.tolgee.api.v2.controllers.notification

import io.tolgee.development.testDataBuilder.data.TaskTestData
import io.tolgee.dtos.request.notification.NotificationSettingsRequest
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.notification.NotificationService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.NotificationTestUtil
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class NotificationSettingsControllerTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var notificationService: NotificationService

  @Autowired
  lateinit var notificationTestUtil: NotificationTestUtil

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
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `gets default notification settings`() {
    performAuthGet("/v2/notification-settings").andAssertThatJson {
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
  fun `project settings are saved, read and reset`() {
    val projectPath = "/v2/notification-settings/projects/${testData.project.id}"
    performAuthPut(
      projectPath,
      content =
        mapOf(
          "muted" to false,
          "languageIds" to listOf(testData.englishLanguage.id),
          "overrides" to mapOf("NEW_KEYS" to mapOf("EMAIL" to true)),
        ),
    ).andIsOk

    performAuthGet("/v2/notification-settings/projects").andAssertThatJson {
      node("[0].projectId").isEqualTo(testData.project.id)
      node("[0].muted").isEqualTo(false)
      node("[0].languageIds").isArray.containsExactly(testData.englishLanguage.id)
      node("[0].overrides.NEW_KEYS.EMAIL").isEqualTo(true)
      node("[0].availableLanguages[0].tag").isEqualTo("en")
      node("[0].defaults.NEW_KEYS.EMAIL").isEqualTo(true)
      node("[0].defaults.COMMENTS.EMAIL").isEqualTo(true)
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
