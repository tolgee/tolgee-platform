package io.tolgee.controllers.resetPassword

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.dtos.request.UserUpdatePasswordRequestDto
import io.tolgee.dtos.request.auth.ResetPassword
import io.tolgee.dtos.request.auth.ResetPasswordRequest
import io.tolgee.fixtures.EmailTestUtil
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.testing.AbstractControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import java.time.Duration
import java.util.Base64

@AutoConfigureMockMvc
class ResetPasswordControllerTest : AbstractControllerTest() {
  private var defaultFrontendUrl: String? = null

  @BeforeEach
  fun setup() {
    defaultFrontendUrl = tolgeeProperties.frontEndUrl
    emailTestUtil.initMocks()
    testData = BaseTestData()
    saveTestData()
  }

  @AfterEach
  fun tearDown() {
    tolgeeProperties.frontEndUrl = defaultFrontendUrl
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  private lateinit var testData: BaseTestData

  @Autowired
  private lateinit var emailTestUtil: EmailTestUtil

  @Test
  fun `email contains correct callback url with frontend url provided`() {
    executePasswordChangeRequest()
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      emailTestUtil.firstMessageContent.assert.contains("https://dummy-url.com/reset_password/")
      // We don't want double slashes
      emailTestUtil.firstMessageContent.assert.doesNotContain("reset_password//")
    }
  }

  @Test
  fun `email contains correct callback url without frontend url provided`() {
    tolgeeProperties.frontEndUrl = null
    executePasswordChangeRequest()
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      emailTestUtil.firstMessageContent.assert.contains("https://hello.com/aa/")
      // We don't want double slashes
      emailTestUtil.firstMessageContent.assert.doesNotContain("aa//")
    }
  }

  @Test
  fun `reset code is accepted within its lifetime`() {
    val code = requestResetCode()
    moveCurrentDate(Duration.ofMinutes(59))
    performPasswordSet(code).andIsOk
  }

  @Test
  fun `reset code is rejected after its lifetime`() {
    val code = requestResetCode()
    moveCurrentDate(Duration.ofMinutes(61))
    performGet("/api/public/reset_password_validate/${testData.user.username}/$code")
      .andIsBadRequest
      .andHasErrorMessage(Message.RESET_PASSWORD_CODE_EXPIRED)
    performPasswordSet(code).andIsBadRequest.andHasErrorMessage(Message.RESET_PASSWORD_CODE_EXPIRED)
  }

  @Test
  fun `reset code is rejected at the end of its lifetime`() {
    setForcedDate()
    val code = requestResetCode()
    moveCurrentDate(Duration.ofMinutes(60))
    performPasswordSet(code).andIsBadRequest.andHasErrorMessage(Message.RESET_PASSWORD_CODE_EXPIRED)
  }

  @Test
  fun `a different code after the lifetime of the reset code gets the generic answer`() {
    requestResetCode()
    moveCurrentDate(Duration.ofMinutes(61))
    performGet("/api/public/reset_password_validate/${testData.user.username}/differentCode")
      .andIsBadRequest
      .andHasErrorMessage(Message.BAD_CREDENTIALS)
    performPasswordSet("differentCode").andIsBadRequest.andHasErrorMessage(Message.BAD_CREDENTIALS)
  }

  @Test
  fun `reset code is rejected after the password was changed`() {
    val code = requestResetCode()
    userAccountService.updatePassword(
      userAccountService.get(testData.user.id),
      UserUpdatePasswordRequestDto(currentPassword = "admin", password = "changedPassword"),
    )
    performPasswordSet(code).andIsBadRequest.andHasErrorMessage(Message.BAD_CREDENTIALS)
  }

  @Test
  fun `reset code without a recorded expiry is rejected`() {
    val code = requestResetCode()
    val user = userAccountService.get(testData.user.id)
    user.resetPasswordCodeExpiry = null
    userAccountService.save(user)
    performPasswordSet(code).andIsBadRequest.andHasErrorMessage(Message.RESET_PASSWORD_CODE_EXPIRED)
  }

  @Test
  fun `reset code is rejected after it was used`() {
    val code = requestResetCode()
    performPasswordSet(code).andIsOk
    performPasswordSet(code).andIsBadRequest.andHasErrorMessage(Message.BAD_CREDENTIALS)
  }

  @Test
  fun `reset email goes to the stored address when a look-alike address is requested`() {
    executePasswordChangeRequest(email = LOOK_ALIKE_EMAIL)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      emailTestUtil.assertEmailTo.isEqualTo("victim@example.com")
    }
    getDecodedLinkPayload().substringAfter(",").assert.isEqualTo("victim@example.com")
  }

  @Test
  fun `SSO managed account email goes to the stored address when a look-alike address is requested`() {
    makeAccountManaged()
    executePasswordChangeRequest(email = LOOK_ALIKE_EMAIL)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      emailTestUtil.firstMessageContent.assert.contains("single sign-on")
      emailTestUtil.assertEmailTo.isEqualTo("victim@example.com")
    }
  }

  private fun makeAccountManaged() {
    val user = userAccountService.get(testData.user.id)
    user.accountType = UserAccount.AccountType.MANAGED
    userAccountService.save(user)
  }

  private fun requestResetCode(): String {
    executePasswordChangeRequest()
    return getDecodedLinkPayload().substringBefore(",")
  }

  private fun getDecodedLinkPayload(): String {
    lateinit var encoded: String
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      encoded = Regex("reset_password/([A-Za-z0-9+/=]+)").find(emailTestUtil.firstMessageContent)!!.groupValues[1]
    }
    return String(Base64.getDecoder().decode(encoded))
  }

  private fun performPasswordSet(code: String) =
    performPost(
      "/api/public/reset_password_set",
      ResetPassword(email = testData.user.username, code = code, password = "newPassword"),
    )

  private fun executePasswordChangeRequest(email: String = testData.user.username) {
    val dto =
      ResetPasswordRequest(
        email = email,
        callbackUrl = "https://hello.com/aa/",
      )
    performPost("/api/public/reset_password_request", dto).andIsOk
  }

  private fun saveTestData() {
    testData.user.username = "victim@example.com"
    testDataService.saveTestData(testData.root)
  }

  companion object {
    // PostgreSQL lower() turns U+0130 into a plain "i", so this matches victim@example.com
    private const val LOOK_ALIKE_EMAIL = "v\u0130ctim@example.com"
  }
}
