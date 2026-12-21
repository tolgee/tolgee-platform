package io.tolgee.security

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.ProjectApiKeyAccountEndpointsTestData
import io.tolgee.dtos.request.notification.NotificationSettingsRequest
import io.tolgee.dtos.request.notification.NotificationsMarkSeenRequest
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.testing.AbstractControllerTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders

class ProjectApiKeyAccountEndpointsTest : AbstractControllerTest() {
  private lateinit var testData: ProjectApiKeyAccountEndpointsTestData

  @BeforeEach
  fun setup() {
    testData = ProjectApiKeyAccountEndpointsTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `project API key is refused by the notification endpoints`() {
    val key = projectApiKey()

    performGet("/v2/notification?ak=$key").andIsForbidden.andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performGet("/v2/notification-settings?ak=$key").andIsForbidden.andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performPut("/v2/notification-settings?ak=$key", settingsRequest())
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performPut("/v2/notifications-mark-seen?ak=$key", NotificationsMarkSeenRequest())
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
  }

  @Test
  fun `project API key is refused by the work notification endpoints`() {
    val key = projectApiKey()
    val projectId = testData.project.id

    performGet("/v2/notification/1?ak=$key").andIsForbidden.andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performPut("/v2/notifications/1/close?ak=$key", null)
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performDelete("/v2/notification-settings?ak=$key", null)
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performPut("/v2/notification-settings/summary?ak=$key", mapOf<String, Any>())
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performGet("/v2/notification-settings/projects?ak=$key")
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performPut("/v2/notification-settings/projects/$projectId?ak=$key", mapOf<String, Any>())
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
    performDelete("/v2/notification-settings/projects/$projectId?ak=$key", null)
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
  }

  @Test
  fun `project API key is refused by the user tasks endpoint`() {
    performGet("/v2/user-tasks?ak=${projectApiKey()}")
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
  }

  @Test
  fun `project API key is refused by organization endpoints`() {
    val organizationId = testData.userAccountBuilder.defaultOrganizationBuilder.self.id
    performGet("/v2/organizations/$organizationId/machine-translation-credit-balance?ak=${projectApiKey()}")
      .andIsForbidden
      .andHasErrorMessage(Message.PAK_ACCESS_NOT_ALLOWED)
  }

  @Test
  fun `project API key reads the user info`() {
    performGet("/v2/user?ak=${projectApiKey()}").andIsOk
  }

  @Test
  fun `personal access token reaches the notification and user tasks endpoints`() {
    val headers = HttpHeaders().apply { add("X-API-Key", "tgpat_${testData.pat.token}") }

    performGet("/v2/notification", headers).andIsOk
    performGet("/v2/notification-settings", headers).andIsOk
    performPut("/v2/notification-settings", settingsRequest(), headers).andIsOk
    performPut("/v2/notifications-mark-seen", NotificationsMarkSeenRequest(), headers).andIsOk
    performGet("/v2/user-tasks", headers).andIsOk
  }

  private fun settingsRequest() =
    NotificationSettingsRequest(NotificationTypeGroup.TASKS, NotificationChannel.EMAIL, false)

  private fun projectApiKey(): String = "tgpak_" + testData.apiKey.encodedKey
}
