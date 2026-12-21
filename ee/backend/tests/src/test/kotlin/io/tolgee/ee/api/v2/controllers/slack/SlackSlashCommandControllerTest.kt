package io.tolgee.ee.api.v2.controllers.slack

import com.slack.api.RequestConfigurator
import com.slack.api.Slack
import com.slack.api.methods.request.conversations.ConversationsInfoRequest
import com.slack.api.methods.response.conversations.ConversationsInfoResponse
import com.slack.api.model.Conversation
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.SlackTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.service.slackIntegration.SlackConfigReadService
import io.tolgee.ee.slack.MockedSlackClient
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.slackIntegration.SlackEventType
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import io.tolgee.util.I18n
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class SlackSlashCommandControllerTest : AuthorizedControllerTest() {
  @Autowired
  @MockitoBean
  lateinit var slackClient: Slack

  @Autowired
  lateinit var slackConfigReadService: SlackConfigReadService

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var i18n: I18n

  lateinit var testData: SlackTestData

  @BeforeAll
  fun setupProperties() {
    tolgeeProperties.slack.token = "token"
    tolgeeProperties.slack.signingSecret = "fakeSecret"
  }

  @BeforeEach
  fun setup() {
    testData = SlackTestData()
    testData.connectOutsideAdmin()
    testData.addOtherOrganizationProjectSubscribedInSlackWorkspace()
    enabledFeaturesProvider.forceEnabled = setOf(Feature.SLACK_INTEGRATION)
    testDataService.saveTestData(testData.root)
    val mockedSlackClient = MockedSlackClient.mockSlackClient(slackClient)
    whenever(
      mockedSlackClient.methodsClientMock.conversationsInfo(
        any<RequestConfigurator<ConversationsInfoRequest.ConversationsInfoRequestBuilder>>(),
      ),
    ).thenReturn(
      ConversationsInfoResponse().also {
        it.isOk = true
        it.channel = Conversation()
      },
    )
  }

  @AfterEach
  fun cleanup() {
    tolgeeProperties.authentication.adminAccess.allowedIps = listOf()
    tolgeeProperties.slack.token = "token"
    enabledFeaturesProvider.forceEnabled = null
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `keeps the subscription when unsubscribe has a language tag glued to the project id`() {
    performSlashCommand("unsubscribe ${testData.projectBuilder.self.id}fr").andIsOk

    slackConfigReadService
      .find(testData.projectBuilder.self.id, testData.slackConfig.channelId)
      .assert
      .isNotNull()
  }

  @Test
  fun `unsubscribes when Slack percent-encodes the body differently than Java`() {
    performSlashCommand("unsubscribe ${testData.projectBuilder.self.id}").andIsOk

    slackConfigReadService
      .find(testData.projectBuilder.self.id, testData.slackConfig.channelId)
      .assert
      .isNull()
  }

  @Test
  fun `an admin has no reach into projects of others when the admin access is restricted`() {
    val command = "unsubscribe ${testData.projectBuilder.self.id}"
    tolgeeProperties.authentication.adminAccess.allowedIps = listOf("203.0.113.7")
    performSlashCommand(command, slackUserId = "slackOutsideAdminId").andIsOk
    findSlackConfig().assert.isNotNull()

    tolgeeProperties.authentication.adminAccess.allowedIps = listOf()
    performSlashCommand(command, slackUserId = "slackOutsideAdminId").andIsOk
    findSlackConfig().assert.isNull()
  }

  @Test
  fun `subscribes a project in a workspace of its own organization`() {
    tolgeeProperties.slack.token = null

    performSlashCommand("subscribe ${testData.projectBuilder.self.id}", channelId = "newChannel").andIsOk

    executeInNewTransaction {
      val config = slackConfigReadService.find(testData.projectBuilder.self.id, "newChannel")!!
      config.organizationSlackWorkspace!!
        .id.assert
        .isEqualTo(testData.slackWorkspace.id)
    }
  }

  @Test
  fun `does not subscribe a project in a workspace of another organization`() {
    tolgeeProperties.slack.token = null
    val projectId = testData.otherOrganizationProject.id

    performSlashCommand("subscribe $projectId", channelId = "newChannel")
      .andIsOk.andGetContentAsString.assert
      .contains(i18n.translate("slack.common.message.slack-project-not-found-error").format(projectId))

    slackConfigReadService.find(projectId, "newChannel").assert.isNull()
  }

  @Test
  fun `does not change a subscription of a project in a workspace of another organization`() {
    tolgeeProperties.slack.token = null
    val projectId = testData.otherOrganizationProject.id
    val channelId = testData.otherOrganizationProjectSlackConfig.channelId

    performSlashCommand("subscribe $projectId --on new_key", channelId = channelId)
      .andIsOk.andGetContentAsString.assert
      .contains(i18n.translate("slack.common.message.slack-project-not-found-error").format(projectId))

    slackConfigReadService
      .find(projectId, channelId)!!
      .events.assert
      .containsExactly(SlackEventType.ALL)
  }

  @Test
  fun `unsubscribes a project subscribed in a workspace of another organization`() {
    tolgeeProperties.slack.token = null
    val projectId = testData.otherOrganizationProject.id
    val channelId = testData.otherOrganizationProjectSlackConfig.channelId

    performSlashCommand("unsubscribe $projectId", channelId = channelId).andIsOk

    slackConfigReadService.find(projectId, channelId).assert.isNull()
  }

  @Test
  fun `subscribes a project of any organization when the instance uses a single Slack workspace`() {
    tolgeeProperties.slack.token = "token"
    val projectId = testData.otherOrganizationProject.id

    performSlashCommand("subscribe $projectId", channelId = "newChannel").andIsOk

    slackConfigReadService.find(projectId, "newChannel").assert.isNotNull()
  }

  private fun findSlackConfig() =
    slackConfigReadService.find(testData.projectBuilder.self.id, testData.slackConfig.channelId)

  private fun performSlashCommand(
    text: String,
    slackUserId: String = "slackUserId",
    channelId: String = testData.slackConfig.channelId,
  ): ResultActions {
    val fields =
      mapOf(
        "team_id" to "slackTeamId",
        "channel_id" to channelId,
        "command" to "/tolgee",
        "channel_name" to "test",
        "user_id" to slackUserId,
        "user_name" to "user*",
        "text" to text,
        "team_domain" to "team",
      )
    val body =
      fields.entries
        .joinToString("&") { (name, value) ->
          "$name=${URLEncoder.encode(value, StandardCharsets.UTF_8)}"
        }.replace("*", "%2A") // Slack encodes `*`, Java's URLEncoder does not
    val timestamp = Instant.now().epochSecond.toString()
    return perform(
      MockMvcRequestBuilders
        .post("/v2/public/slack")
        .header("X-Slack-Signature", sign(body, timestamp))
        .header("X-Slack-Request-Timestamp", timestamp)
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .content(body),
    )
  }

  private fun sign(
    body: String,
    timestamp: String,
  ): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(tolgeeProperties.slack.signingSecret!!.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
    val hash = mac.doFinal("v0:$timestamp:$body".toByteArray(StandardCharsets.UTF_8))
    return "v0=" + hash.joinToString("") { "%02x".format(it.toInt() and 0xff) }
  }
}
