package io.tolgee.api.v2.controllers.notification

import com.posthog.server.PostHog
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.fixtures.assertPostHogEventReported
import io.tolgee.fixtures.postHogEventsCapturedSoFar
import io.tolgee.model.enums.AllTokensInvalidatedTrigger
import io.tolgee.model.enums.UserDisabledBy
import io.tolgee.model.enums.UserSessionType
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.security.authentication.JwtService
import io.tolgee.service.notification.summary.SummaryUnsubscribeService
import io.tolgee.testing.AbstractControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Duration

class SummaryUnsubscribeControllerTest : AbstractControllerTest() {
  @Autowired
  lateinit var summaryUnsubscribeService: SummaryUnsubscribeService

  @Autowired
  lateinit var jwtService: JwtService

  @Autowired
  lateinit var postHog: PostHog

  lateinit var testData: WorkNotificationsTestData

  @BeforeEach
  fun setUp() {
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a valid link turns the summary off and reports the reason`() {
    performPost(url(token()), mapOf("reason" to "OTHER", "otherText" to "Too late in the week")).andIsOk

    frequency().assert.isEqualTo(SummaryFrequency.OFF)
    assertPostHogEventReported(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE") {
      it["from"].assert.isEqualTo("DAILY")
      it["to"].assert.isEqualTo("OFF")
      it["setBy"].assert.isEqualTo("UNSUBSCRIBE_LINK")
      it["reason"].assert.isEqualTo("OTHER")
      it["otherText"].assert.isEqualTo("Too late in the week")
    }
  }

  @Test
  fun `the one-click post of a mail client turns the summary off`() {
    perform(
      post(url(token()))
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .content("List-Unsubscribe=One-Click"),
    ).andIsOk

    frequency().assert.isEqualTo(SummaryFrequency.OFF)
    assertPostHogEventReported(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE") {
      it["setBy"].assert.isEqualTo("UNSUBSCRIBE_LINK")
      it.containsKey("reason").assert.isFalse()
    }
  }

  @Test
  fun `the multipart one-click post of a mail client turns the summary off`() {
    perform(
      post(url(token()))
        .contentType("multipart/form-data; boundary=b")
        .content("--b\r\nContent-Disposition: form-data; name=\"List-Unsubscribe\"\r\n\r\nOne-Click\r\n--b--\r\n"),
    ).andIsOk

    frequency().assert.isEqualTo(SummaryFrequency.OFF)
  }

  @Test
  fun `the event belongs to the owner of the link, not to the person signed in`() {
    perform(
      post(url(token()))
        .header("Authorization", "Bearer " + jwtService.emitToken(testData.tom.self.id, UserSessionType.TEST)),
    ).andIsOk

    assertPostHogEventReported(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE")
    lastFrequencyChangeDistinctId().assert.isEqualTo(
      testData.eva.self.id
        .toString(),
    )
  }

  @Test
  fun `a second unsubscribe changes nothing and reports nothing`() {
    perform(post(url(token()))).andIsOk
    assertPostHogEventReported(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE")
    val reported = postHogEventsCapturedSoFar(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE")

    perform(post(url(token()))).andIsOk

    frequency().assert.isEqualTo(SummaryFrequency.OFF)
    postHogEventsCapturedSoFar(postHog, "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE").assert.isEqualTo(reported)
  }

  @Test
  fun `a post with no body turns the summary off`() {
    perform(post(url(token()))).andIsOk

    frequency().assert.isEqualTo(SummaryFrequency.OFF)
  }

  @Test
  fun `a ticket of another type is refused`() {
    val imageTicket = jwtService.emitTicket(testData.eva.self.id, JwtService.TicketType.IMG_ACCESS)

    performPost(url(imageTicket), emptyMap<String, String>())
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_JWT_TOKEN)

    frequency().assert.isEqualTo(SummaryFrequency.DAILY)
  }

  @Test
  fun `a link older than 30 days is refused`() {
    val token = token()
    setForcedDate()
    moveCurrentDate(Duration.ofDays(31))

    performPost(url(token), emptyMap<String, String>())
      .andIsUnauthorized
      .andHasErrorMessage(Message.EXPIRED_JWT_TOKEN)

    frequency().assert.isEqualTo(SummaryFrequency.DAILY)
  }

  @Test
  fun `a password change ends the link`() {
    val token = token()
    setForcedDate()
    moveCurrentDate(Duration.ofSeconds(2))
    userAccountService.invalidateTokens(
      userAccountService.get(testData.eva.self.id),
      AllTokensInvalidatedTrigger.PASSWORD_CHANGE,
    )

    performPost(url(token), emptyMap<String, String>())
      .andIsUnauthorized
      .andHasErrorMessage(Message.EXPIRED_JWT_TOKEN)

    frequency().assert.isEqualTo(SummaryFrequency.DAILY)
  }

  @Test
  fun `the link of a disabled account is refused`() {
    val token = token()
    userAccountService.disable(testData.eva.self.id, UserDisabledBy.ADMIN)

    performPost(url(token), emptyMap<String, String>())
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_JWT_TOKEN)
  }

  @Test
  fun `the link cannot be used to sign in`() {
    performGet("/v2/user", HttpHeaders().apply { setBearerAuth(token()) }).andIsUnauthorized
  }

  @Test
  fun `an unknown reason is refused`() {
    performPost(url(token()), mapOf("reason" to "BORED")).andIsBadRequest

    frequency().assert.isEqualTo(SummaryFrequency.DAILY)
  }

  @Test
  fun `a text longer than 500 characters is refused`() {
    performPost(url(token()), mapOf("reason" to "OTHER", "otherText" to "a".repeat(501))).andIsBadRequest

    frequency().assert.isEqualTo(SummaryFrequency.DAILY)
  }

  @Test
  fun `opening the link in a browser shows the page and changes nothing`() {
    val token = token()

    performGet(url(token))
      .andExpect(status().isFound)
      .andExpect(redirectedUrl("https://dummy-url.com/unsubscribe/summary?token=$token"))

    frequency().assert.isEqualTo(SummaryFrequency.DAILY)
  }

  private fun token() = summaryUnsubscribeService.createToken(testData.eva.self.id)

  private fun url(token: String) = "/api/public/notifications/summary-unsubscribe?token=$token"

  private fun frequency() = userAccountService.get(testData.eva.self.id).summaryFrequency

  private fun lastFrequencyChangeDistinctId() =
    Mockito
      .mockingDetails(postHog)
      .invocations
      .last { it.method.name == "capture" && it.arguments[1] == "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE" }
      .arguments[0]
}
