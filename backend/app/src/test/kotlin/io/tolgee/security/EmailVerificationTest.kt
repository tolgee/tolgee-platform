package io.tolgee.security

import io.tolgee.dtos.request.UserUpdateRequestDto
import io.tolgee.dtos.request.auth.SignUpDto
import io.tolgee.exceptions.NotFoundException
import io.tolgee.fixtures.EmailTestUtil
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.testing.AbstractControllerTest
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Duration

class EmailVerificationTest : AbstractControllerTest() {
  @Autowired
  private lateinit var emailTestUtil: EmailTestUtil

  private var defaultFrontendUrl: String? = null

  @BeforeEach
  fun setup() {
    defaultFrontendUrl = tolgeeProperties.frontEndUrl
    resetProperties()
    tolgeeProperties.authentication.needsEmailVerification = true
    emailTestUtil.initMocks()
  }

  @AfterEach
  fun cleanup() {
    resetProperties()
    clearForcedDate()
  }

  private fun resetProperties() {
    tolgeeProperties.authentication.needsEmailVerification = false
    tolgeeProperties.frontEndUrl = defaultFrontendUrl
    tolgeeProperties.smtp.from = "aaa@aaa.aa"
  }

  @Test
  fun loginWhenNotVerified() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    emailVerificationService.createForUser(createUser)

    val response = doAuthentication(initialUsername, initialPassword)
    assertThat(response.andReturn().response.status).isEqualTo(200)
  }

  @Test
  fun doesLoginWhenVerified() {
    dbPopulator.createUserIfNotExists(initialUsername)
    val result = doAuthentication(initialUsername, initialPassword)
    assertThat(result.andReturn().response.status).isEqualTo(200)
  }

  @Test
  fun verifiesEmail() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser)
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${emailVerification!!.code}"))
      .andExpect(status().isOk)
      .andReturn()

    assertThat(emailVerificationRepository.findById(emailVerification.id!!)).isEmpty
  }

  @Test
  @Transactional
  fun verifiesNewEmail() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser, newEmail = "this.is@new.email")
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${emailVerification!!.code}"))
      .andExpect(status().isOk)
      .andReturn()
    assertThat(emailVerificationRepository.findById(emailVerification.id!!)).isEmpty
    assertThat(userAccountService.findActive(createUser.username)!!.username).isEqualTo("this.is@new.email")
  }

  @Test
  @Transactional
  fun verifiesNewEmailLowercased() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser, newEmail = "This.Is@New.Email")
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${emailVerification!!.code}"))
      .andExpect(status().isOk)
      .andReturn()
    assertThat(emailVerificationRepository.findById(emailVerification.id!!)).isEmpty
    assertThat(userAccountService.findActive("this.is@new.email")!!.username).isEqualTo("this.is@new.email")
  }

  @Test
  fun doesNotVerifyWithWrongCode() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser)
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/wrong_code"))
      .andExpect(status().isBadRequest)
      .andReturn()

    assertThat(emailVerificationRepository.findById(emailVerification!!.id!!)).isPresent
  }

  @Test
  @Transactional
  fun doesNotVerifyWithWrongUser() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser)
    mvc
      .perform(get("/api/public/verify_email/${createUser.id + 1L}/${emailVerification!!.code}"))
      .andExpect(status().isNotFound)
      .andReturn()

    assertThat(emailVerificationRepository.findById(emailVerification.id!!)).isPresent
  }

  @Test
  @Transactional
  fun verifiesEmailWithinCodeLifetime() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser)
    moveCurrentDate(Duration.ofDays(6))
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${emailVerification!!.code}"))
      .andExpect(status().isOk)
  }

  @Test
  @Transactional
  fun doesNotVerifyAfterCodeLifetime() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser)
    moveCurrentDate(Duration.ofDays(8))
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${emailVerification!!.code}"))
      .andExpect(status().isBadRequest)

    assertThat(emailVerificationRepository.findById(emailVerification.id!!)).isPresent
  }

  @Test
  @Transactional
  fun resendRenewsCodeLifetime() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    emailVerificationService.createForUser(createUser)
    moveCurrentDate(Duration.ofDays(6))
    emailVerificationService.resendEmailVerification(createUser, MockHttpServletRequest())
    moveCurrentDate(Duration.ofDays(6))
    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${createUser.emailVerification!!.code}"))
      .andExpect(status().isOk)
  }

  @Test
  @Transactional
  fun submittingCurrentEmailAgainKeepsPendingEmailChange() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val code = emailVerificationService.createForUser(createUser, newEmail = "this.is@new.email")!!.code
    emailTestUtil.initMocks()

    userAccountService.update(
      createUser,
      UserUpdateRequestDto(name = createUser.name, email = createUser.username),
      MockHttpServletRequest(),
    )

    emailTestUtil.verifyTimesEmailSent(0)
    assertThat(createUser.emailVerification!!.code).isEqualTo(code)
    assertThat(createUser.emailVerification!!.newEmail).isEqualTo("this.is@new.email")
  }

  @Test
  @Transactional
  fun cancelledEmailChangeCannotBeVerified() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val emailVerification = emailVerificationService.createForUser(createUser, newEmail = "this.is@new.email")
    emailTestUtil.initMocks()

    emailVerificationService.cancelEmailChange(createUser, MockHttpServletRequest())

    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/${emailVerification!!.code}"))
      .andExpect(status().isBadRequest)
    assertThat(createUser.username).isEqualTo(initialUsername)
    assertThat(emailVerificationService.isVerified(createUser)).isTrue()
    emailTestUtil.verifyTimesEmailSent(0)
  }

  @Test
  @Transactional
  fun cancellingRepeatedEmailChangeKeepsAccountVerified() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    emailVerificationService.createForUser(createUser, newEmail = "this.is@new.email")
    emailVerificationService.createForUser(createUser, newEmail = "this.is@another.email")
    emailTestUtil.initMocks()

    emailVerificationService.cancelEmailChange(createUser, MockHttpServletRequest())

    assertThat(emailVerificationService.isVerified(createUser)).isTrue()
    emailTestUtil.verifyTimesEmailSent(0)
  }

  @Test
  @Transactional
  fun cancellingEmailChangeRestartsSignUpVerificationOfUnverifiedAccount() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    emailVerificationService.createForUser(createUser)
    val newEmailCode = emailVerificationService.createForUser(createUser, newEmail = "this.is@new.email")!!.code
    emailTestUtil.initMocks()

    emailVerificationService.cancelEmailChange(createUser, MockHttpServletRequest())

    mvc
      .perform(get("/api/public/verify_email/${createUser.id}/$newEmailCode"))
      .andExpect(status().isBadRequest)
    assertThat(emailVerificationService.isVerified(createUser)).isFalse()
    assertThat(createUser.emailVerification!!.newEmail).isNull()
    emailTestUtil.verifyEmailSent()
    emailTestUtil.assertEmailTo.isEqualTo(initialUsername)
  }

  @Test
  @Transactional
  fun cancellingEmailChangeUsesCallbackUrlWhenNoFrontendUrlProvided() {
    tolgeeProperties.frontEndUrl = null
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    emailVerificationService.createForUser(createUser, "dummyCallbackUrl")
    emailVerificationService.createForUser(createUser, "dummyCallbackUrl", "this.is@new.email")
    emailTestUtil.initMocks()

    emailVerificationService.cancelEmailChange(createUser, MockHttpServletRequest(), "dummyCallbackUrl")

    assertThat(createUser.emailVerification!!.newEmail).isNull()
    assertThat(getMessageContent()).contains("dummyCallbackUrl/login/verify_email/${createUser.id}/")
  }

  @Test
  @Transactional
  fun cancellingWithoutPendingEmailChangeKeepsSignUpVerification() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val code = emailVerificationService.createForUser(createUser)!!.code
    emailTestUtil.initMocks()

    emailVerificationService.cancelEmailChange(createUser, MockHttpServletRequest())

    emailTestUtil.verifyTimesEmailSent(0)
    assertThat(createUser.emailVerification!!.code).isEqualTo(code)
  }

  val signUpDto = SignUpDto("Test Name", "aaa@aaa.com", null, "testtest")

  protected fun perform(): MvcResult {
    return mvc
      .perform(
        post("/api/public/sign_up")
          .content(mapper.writeValueAsString(signUpDto))
          .accept(MediaType.ALL)
          .contentType(MediaType.APPLICATION_JSON),
      ).andReturn()
  }

  @Test
  fun signUpSavesVerification() {
    perform()
    val user = userAccountService.findActive(signUpDto.email) ?: throw NotFoundException()
    emailTestUtil.verifyEmailSent()

    assertThat(emailTestUtil.messageArgumentCaptor.firstValue.subject).isEqualTo("Tolgee e-mail verification")

    assertThat(getMessageContent()).contains("https://dummy-url.com/login/verify_email/${user.id}/")

    assertThat(userAccountService.findActive(user.id)).isNotNull
  }

  @Test
  fun `uses frontend url over provided callback url`() {
    signUpDto.callbackUrl = "dummyCallbackUrl"
    perform()
    val user = userAccountService.findActive(signUpDto.email) ?: throw NotFoundException()

    assertThat(getMessageContent()).contains("https://dummy-url.com/login/verify_email/${user.id}/")

    assertThat(userAccountService.findActive(user.id)).isNotNull
  }

  private fun getMessageContent(): String {
    emailTestUtil.verifyEmailSent()
    return emailTestUtil.messageContents.single()
  }

  @Test
  fun `uses callback url when no frontendUrl provided`() {
    signUpDto.callbackUrl = "dummyCallbackUrl"
    tolgeeProperties.frontEndUrl = null
    perform()

    val user = userAccountService.findActive(signUpDto.email) ?: throw NotFoundException()

    assertThat(getMessageContent()).contains("dummyCallbackUrl/login/verify_email/${user.id}/")
  }

  @Test
  @Transactional
  fun `resend preserves new email and sends to it`() {
    val user = dbPopulator.createUserIfNotExists(initialUsername)
    emailVerificationService.createForUser(user, newEmail = "new@email.com")

    // Clear the mock to only capture the resend
    emailTestUtil.initMocks()

    // Resend without explicit newEmail — should preserve the pending new email
    emailVerificationService.resendEmailVerification(
      user,
      org.springframework.mock.web
        .MockHttpServletRequest(),
    )

    // newEmail should still be set in the DB
    val verification = emailVerificationRepository.findById(user.emailVerification!!.id!!).get()
    assertThat(verification.newEmail).isEqualTo("new@email.com")

    // Email should be sent to the new address, not the old one
    emailTestUtil.verifyEmailSent()
    emailTestUtil.assertEmailTo.isEqualTo("new@email.com")
  }
}
