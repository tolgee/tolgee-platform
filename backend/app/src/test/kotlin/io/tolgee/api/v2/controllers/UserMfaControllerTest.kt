package io.tolgee.api.v2.controllers

import io.tolgee.dtos.request.UserMfaRecoveryRequestDto
import io.tolgee.dtos.request.UserTotpDisableRequestDto
import io.tolgee.dtos.request.UserTotpEnableRequestDto
import io.tolgee.dtos.response.TotpSetupDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.retry
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationType.MFA_DISABLED
import io.tolgee.model.notifications.NotificationType.MFA_ENABLED
import io.tolgee.security.authentication.JwtService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.NotificationTestUtil
import io.tolgee.testing.assertions.Assertions.assertThat
import org.apache.commons.codec.binary.Base32
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.result.MockMvcResultMatchers
import java.time.Duration
import java.util.Date

class UserMfaControllerTest : AuthorizedControllerTest() {
  companion object {
    private const val TOTP_KEY = "meowmeowmeowmeow"
    private val LONG_PASSWORD = "a".repeat(60)
  }

  private val totpKeyBytes: ByteArray = Base32().decode(TOTP_KEY)

  @Autowired
  private lateinit var notificationUtil: NotificationTestUtil

  private fun enableMfa() {
    userAccount!!.let {
      userAccountService.enableMfaTotp(
        userAccountService.get(it.id),
        totpKeyBytes,
        mfaService.generateStringCode(totpKeyBytes),
      )
    }
    // `enableMfaTotp` ends every session of the user, the test's own included
    loginAsUser(userAccount!!)
  }

  private fun enableMfaAtFixedTime() {
    setForcedDate(Date())
    enableMfa()
  }

  private fun persistedUser(): UserAccount = userAccountService.findActive(initialUsername)!!

  private fun loginAsUserWithLongPassword(): UserAccount =
    dbPopulator.createUserIfNotExists("long-password@test.com", LONG_PASSWORD).also { loginAsUser(it) }

  private fun withUnverifiedEmail(fn: () -> Unit) {
    val needsEmailVerification = tolgeeProperties.authentication.needsEmailVerification
    tolgeeProperties.authentication.needsEmailVerification = true
    val code =
      executeInNewTransaction {
        emailVerificationService.createForUser(userAccountService.get(userAccount!!.id))!!.code!!
      }
    try {
      fn()
    } finally {
      tolgeeProperties.authentication.needsEmailVerification = needsEmailVerification
      // UserAccount.emailVerification is the inverse side, so the row cannot be
      // deleted directly without a TransientPropertyValueException on commit.
      executeInNewTransaction { emailVerificationService.verify(userAccount!!.id, code) }
    }
  }

  @BeforeEach
  fun setUp() {
    notificationUtil.init()
  }

  @AfterEach
  fun tearDown() {
    clearForcedDate()
  }

  @Test
  fun `it enables MFA`() {
    val setup = startTotpSetup()
    retry {
      performAuthPut("/v2/user/mfa/totp", totpEnableRequest(initialPassword, setup)).andIsOk
    }

    assertThat(persistedUser().totpKey).isEqualTo(setup.keyBytes)

    notificationUtil.newestInAppNotification().also {
      assertThat(it.type).isEqualTo(MFA_ENABLED)
      assertThat(it.user.id).isEqualTo(userAccount?.id)
      assertThat(it.originatingUser?.id).isEqualTo(userAccount?.id)
    }
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      assertThat(
        notificationUtil.newestEmailNotification(),
      ).contains("Multi-factor authentication has been enabled for your account")
    }
  }

  @Test
  fun `it disables MFA`() {
    enableMfa()
    val requestDto =
      UserTotpDisableRequestDto(
        password = initialPassword,
      )
    performAuthDelete("/v2/user/mfa/totp", requestDto).andIsOk
    assertThat(persistedUser().totpKey).isNull()

    notificationUtil.newestInAppNotification().also {
      assertThat(it.type).isEqualTo(MFA_DISABLED)
      assertThat(it.user.id).isEqualTo(userAccount?.id)
      assertThat(it.originatingUser?.id).isEqualTo(userAccount?.id)
    }
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      assertThat(
        notificationUtil.newestEmailNotification(),
      ).contains("Multi-factor authentication has been disabled for your account")
    }
  }

  @Test
  fun `it regenerates MFA recovery codes`() {
    enableMfa()
    val requestDto =
      UserMfaRecoveryRequestDto(
        password = initialPassword,
      )

    assertThat(persistedUser().mfaRecoveryCodes).isEmpty()

    performAuthPut("/v2/user/mfa/recovery", requestDto).andIsOk
    assertThat(persistedUser().mfaRecoveryCodes).isNotEmpty
  }

  @Test
  fun `it generates a different secret for every setup`() {
    assertThat(startTotpSetup().totpKey).matches("[a-z2-7]{32}").isNotEqualTo(startTotpSetup().totpKey)
  }

  @Test
  fun `it refuses a secret chosen by the client`() {
    val request =
      mapOf(
        "totpKey" to TOTP_KEY,
        "otp" to mfaService.generateStringCode(totpKeyBytes),
        "password" to initialPassword,
      )
    performAuthPut("/v2/user/mfa/totp", request).andIsBadRequest
    assertThat(persistedUser().totpKey).isNull()
  }

  @Test
  fun `it refuses a setup token of another user`() {
    val setupOfAnotherUser = startTotpSetup()
    loginAsUserWithLongPassword()
    val request = totpEnableRequest(LONG_PASSWORD, setupOfAnotherUser)
    performAuthPut("/v2/user/mfa/totp", request).andIsBadRequest.andAssertThatJson {
      node("code").isEqualTo("invalid_jwt_token")
    }
  }

  @Test
  fun `it refuses a ticket of another type as a setup token`() {
    val otherTicket =
      jwtService.emitTicket(
        userAccount!!.id,
        JwtService.TicketType.IMG_ACCESS,
        data = mapOf("totpKey" to TOTP_KEY),
      )
    val request =
      UserTotpEnableRequestDto(
        setupToken = otherTicket,
        otp = mfaService.generateStringCode(totpKeyBytes),
        password = initialPassword,
      )
    performAuthPut("/v2/user/mfa/totp", request).andIsBadRequest.andAssertThatJson {
      node("code").isEqualTo("invalid_jwt_token")
    }
    assertThat(persistedUser().totpKey).isNull()
  }

  @Test
  fun `it refuses an expired setup token`() {
    val setup = startTotpSetup()
    setForcedDate(Date(Date().time + Duration.ofHours(2).toMillis()))
    performAuthPut("/v2/user/mfa/totp", totpEnableRequest(initialPassword, setup)).andIsBadRequest.andAssertThatJson {
      node("code").isEqualTo("totp_setup_expired")
    }
    assertThat(persistedUser().totpKey).isNull()
  }

  @Test
  fun `it refuses to set up TOTP when MFA is enabled`() {
    enableMfa()
    performAuthPost("/v2/user/mfa/totp/setup", null).andIsBadRequest.andAssertThatJson {
      node("code").isEqualTo("mfa_enabled")
    }
  }

  @Test
  fun `it refuses to enable MFA for an unverified email`() {
    val requestDto = totpEnableRequest(initialPassword)

    withUnverifiedEmail {
      performAuthPut("/v2/user/mfa/totp", requestDto).andIsForbidden.andAssertThatJson {
        node("code").isEqualTo("email_not_verified")
      }
    }
    assertThat(persistedUser().totpKey).isNull()
  }

  @Test
  fun `it refuses to regenerate MFA recovery codes for an unverified email`() {
    enableMfa()
    val requestDto = UserMfaRecoveryRequestDto(password = initialPassword)

    withUnverifiedEmail {
      performAuthPut("/v2/user/mfa/recovery", requestDto).andIsForbidden.andAssertThatJson {
        node("code").isEqualTo("email_not_verified")
      }
    }
    assertThat(persistedUser().mfaRecoveryCodes).isEmpty()
  }

  @Test
  fun `it disables MFA for an unverified email`() {
    enableMfa()
    val requestDto = UserTotpDisableRequestDto(password = initialPassword)

    withUnverifiedEmail {
      performAuthDelete("/v2/user/mfa/totp", requestDto).andIsOk
    }
    assertThat(persistedUser().totpKey).isNull()
  }

  @Test
  fun `it enables MFA with a password longer than 50 characters`() {
    val user = loginAsUserWithLongPassword()
    val setup = startTotpSetup()
    retry {
      performAuthPut("/v2/user/mfa/totp", totpEnableRequest(LONG_PASSWORD, setup)).andIsOk
    }
    assertThat(userAccountService.get(user.id).totpKey).isEqualTo(setup.keyBytes)
  }

  @Test
  fun `it disables MFA with a password longer than 50 characters`() {
    val user = loginAsUserWithLongPassword()
    enableMfa()
    performAuthDelete("/v2/user/mfa/totp", UserTotpDisableRequestDto(password = LONG_PASSWORD)).andIsOk
    assertThat(userAccountService.get(user.id).totpKey).isNull()
  }

  @Test
  fun `it regenerates MFA recovery codes with a password longer than 50 characters`() {
    val user = loginAsUserWithLongPassword()
    enableMfa()
    performAuthPut("/v2/user/mfa/recovery", UserMfaRecoveryRequestDto(password = LONG_PASSWORD)).andIsOk
    assertThat(userAccountService.get(user.id).mfaRecoveryCodes).isNotEmpty
  }

  @Test
  fun `it requires valid TOTP code for activation`() {
    retry {
      val requestDto =
        totpEnableRequest(initialPassword) { (mfaService.generateCode(it) + 1).toString().padStart(6, '0') }

      val res =
        performAuthPut("/v2/user/mfa/totp", requestDto)
          .andIsBadRequest
          .andReturn()

      assertThat(res).error().isCustomValidation.hasMessage("invalid_otp_code")
      assertThat(persistedUser().totpKey).isNull()
    }
  }

  @Test
  fun `it requires valid password`() {
    val enableRequestDto = totpEnableRequest("pwease let me innn!!!! >:(")

    val disableRequestDto =
      UserTotpDisableRequestDto(
        password = "pwease let me innn!!!! >:(",
      )

    val recoveryRequestDto =
      UserMfaRecoveryRequestDto(
        password = "pwease let me innn!!!! >:(",
      )

    performAuthPut("/v2/user/mfa/totp", enableRequestDto).andIsForbidden
    assertThat(persistedUser().totpKey).isNull()

    enableMfa()

    performAuthDelete("/v2/user/mfa/totp", disableRequestDto).andIsForbidden
    assertThat(persistedUser().totpKey).isNotNull

    performAuthPut("/v2/user/mfa/recovery", recoveryRequestDto).andIsForbidden
    assertThat(persistedUser().mfaRecoveryCodes).isEmpty()
  }

  @Test
  fun `it invalidates tokens generated prior a mfa status change`() {
    retry {
      loginAsAdminIfNotLogged()
      Thread.sleep(1000)

      val enableRequestDto = totpEnableRequest(initialPassword)

      performAuthPut("/v2/user/mfa/totp", enableRequestDto).andIsOk
      refreshUser()
      performAuthGet("/v2/user").andExpect(MockMvcResultMatchers.status().isUnauthorized)

      logout()
      loginAsAdminIfNotLogged()
      Thread.sleep(1000)

      val disableRequestDto =
        UserTotpDisableRequestDto(
          password = initialPassword,
        )
      performAuthDelete("/v2/user/mfa/totp", disableRequestDto).andIsOk
      refreshUser()
      performAuthGet("/v2/user").andExpect(MockMvcResultMatchers.status().isUnauthorized)
    }
  }

  @Test
  fun `it accepts TOTP codes from adjacent time steps`() {
    // Code from previous time step should be accepted
    val previousCode = mfaService.generateStringCode(totpKeyBytes, -1)
    assertThat(mfaService.validateTotpCode(totpKeyBytes, previousCode)).isTrue()

    // Code from next time step should be accepted
    val nextCode = mfaService.generateStringCode(totpKeyBytes, 1)
    assertThat(mfaService.validateTotpCode(totpKeyBytes, nextCode)).isTrue()

    // Code from 2 steps away (past) should be rejected
    val tooOldCode = mfaService.generateStringCode(totpKeyBytes, -2)
    assertThat(mfaService.validateTotpCode(totpKeyBytes, tooOldCode)).isFalse()

    // Code from 2 steps away (future) should be rejected
    val tooNewCode = mfaService.generateStringCode(totpKeyBytes, 2)
    assertThat(mfaService.validateTotpCode(totpKeyBytes, tooNewCode)).isFalse()
  }

  @Test
  fun `it rejects replay of the enable-time TOTP code`() {
    enableMfaAtFixedTime()
    val user = persistedUser()
    // Verify the seed value, not just that it was written — a regression that seeds the
    // wrong step (e.g. always the past-drift candidate) would otherwise slip through.
    assertThat(user.totpLastUsedTimeStep).isEqualTo(mfaService.currentTimeStep())

    val enableTimeCode = mfaService.generateStringCode(totpKeyBytes)
    assertThatThrownBy { userAccountService.consumeTotpCode(user, enableTimeCode) }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it rejects replay of a successful TOTP code within the same window`() {
    enableMfaAtFixedTime()
    // Move one full step forward so the code we generate below is strictly newer than the
    // counter seeded during enable.
    moveCurrentDate(Duration.ofSeconds(30))

    val code = mfaService.generateStringCode(totpKeyBytes)
    userAccountService.consumeTotpCode(persistedUser(), code) // first use — succeeds

    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), code) }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it rejects replay of a past-drift TOTP code`() {
    enableMfaAtFixedTime()
    // Advance past the step used to seed the counter during enable so the -1 candidate
    // becomes a valid future-relative-to-stored step.
    moveCurrentDate(Duration.ofSeconds(60))

    val pastDriftCode = mfaService.generateStringCode(totpKeyBytes, -1)
    userAccountService.consumeTotpCode(persistedUser(), pastDriftCode) // accepted

    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), pastDriftCode) }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it burns the current and past windows when future-drift code is accepted`() {
    enableMfaAtFixedTime()
    moveCurrentDate(Duration.ofSeconds(60))

    val futureDriftCode = mfaService.generateStringCode(totpKeyBytes, 1)
    userAccountService.consumeTotpCode(persistedUser(), futureDriftCode) // accepted

    val currentCode = mfaService.generateStringCode(totpKeyBytes, 0)
    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), currentCode) }
      .isInstanceOf(AuthenticationException::class.java)

    val pastCode = mfaService.generateStringCode(totpKeyBytes, -1)
    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), pastCode) }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it accepts a new code from the next time step`() {
    enableMfaAtFixedTime()
    moveCurrentDate(Duration.ofSeconds(30))

    val firstCode = mfaService.generateStringCode(totpKeyBytes)
    userAccountService.consumeTotpCode(persistedUser(), firstCode)
    val firstStep = persistedUser().totpLastUsedTimeStep!!

    moveCurrentDate(Duration.ofSeconds(30))
    val nextCode = mfaService.generateStringCode(totpKeyBytes)
    userAccountService.consumeTotpCode(persistedUser(), nextCode)

    // The stored counter must have strictly advanced to the new window's step.
    val nextStep = persistedUser().totpLastUsedTimeStep!!
    assertThat(nextStep).isGreaterThan(firstStep)
    assertThat(nextStep).isEqualTo(mfaService.currentTimeStep())
  }

  @Test
  fun `it resets the counter on disable and re-enable`() {
    enableMfaAtFixedTime()
    // Advance the counter far into the future via a normal authentication.
    moveCurrentDate(Duration.ofSeconds(300))
    userAccountService.consumeTotpCode(persistedUser(), mfaService.generateStringCode(totpKeyBytes))
    val advancedStep = persistedUser().totpLastUsedTimeStep!!

    userAccountService.disableMfaTotp(persistedUser())
    assertThat(persistedUser().totpLastUsedTimeStep).isNull()

    // Re-enable at the SAME wall-clock time. The enable flow must reset + reseed the
    // counter; a subsequent authentication at a later window must succeed.
    enableMfa()
    val seededStep = persistedUser().totpLastUsedTimeStep!!
    assertThat(seededStep).isEqualTo(mfaService.currentTimeStep())

    moveCurrentDate(Duration.ofSeconds(30))
    userAccountService.consumeTotpCode(persistedUser(), mfaService.generateStringCode(totpKeyBytes))
    val postReEnableStep = persistedUser().totpLastUsedTimeStep!!
    assertThat(postReEnableStep).isGreaterThan(seededStep)
    // The post-re-enable flow works regardless of how high the previous counter was.
    assertThat(advancedStep).isLessThan(postReEnableStep + 1L) // sanity: values are comparable
  }

  @Test
  fun `it burns the TOTP window when a recovery code is consumed`() {
    enableMfaAtFixedTime()
    // Provision a known recovery code directly on the user (bypasses the password-protected
    // regeneration endpoint — the unit under test is the replay guard, not the generator).
    val recoveryCode = "aaaa-bbbb-cccc-dddd"
    userAccountService.setMfaRecoveryCodes(persistedUser(), listOf(recoveryCode))

    moveCurrentDate(Duration.ofSeconds(30))
    val burnTimeStep = mfaService.currentTimeStep()
    userAccountService.consumeMfaRecoveryCode(persistedUser(), recoveryCode)

    // The counter must be bumped to exactly `currentTimeStep + 1`, burning the entire ±1
    // window from the recovery-consumption moment.
    assertThat(persistedUser().totpLastUsedTimeStep).isEqualTo(burnTimeStep + 1L)

    // A TOTP code generated at the recovery-consumption time must now be rejected.
    val totpAtRecoveryTime = mfaService.generateStringCode(totpKeyBytes)
    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), totpAtRecoveryTime) }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it rejects TOTP consumption for a user without a TOTP key`() {
    loginAsAdminIfNotLogged()
    // Deliberately do NOT call enableMfa — the persisted user has a null `totpKey`.
    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), "123456") }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it rejects malformed TOTP codes on the authenticated path`() {
    enableMfaAtFixedTime()

    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), "abcdef") }
      .isInstanceOf(AuthenticationException::class.java)
    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), "12345") }
      .isInstanceOf(AuthenticationException::class.java)
    assertThatThrownBy { userAccountService.consumeTotpCode(persistedUser(), "1234567") }
      .isInstanceOf(AuthenticationException::class.java)
  }

  @Test
  fun `it rejects TOTP replay on the login endpoint`() {
    enableMfaAtFixedTime()
    moveCurrentDate(Duration.ofSeconds(30))

    val code = mfaService.generateStringCode(totpKeyBytes)
    val body = mapOf("username" to initialUsername, "password" to initialPassword, "otp" to code)

    performPost("/api/public/generatetoken", body).andIsOk
    performPost("/api/public/generatetoken", body)
      .andExpect(MockMvcResultMatchers.status().isUnauthorized)
  }

  @Test
  fun `it rejects TOTP replay on the super-token endpoint`() {
    enableMfaAtFixedTime()
    moveCurrentDate(Duration.ofSeconds(30))
    // `enableMfa` cleared the JWT-valid-from marker, so refresh the test's auth token.
    loginAsUser(persistedUser())

    val code = mfaService.generateStringCode(totpKeyBytes)
    val body = mapOf("otp" to code)

    performAuthPost("/v2/user/generate-super-token", body).andIsOk
    performAuthPost("/v2/user/generate-super-token", body)
      .andExpect(MockMvcResultMatchers.status().isUnauthorized)
  }

  private fun totpEnableRequest(
    password: String,
    setup: TotpSetupDto = startTotpSetup(),
    otp: (ByteArray) -> String = { mfaService.generateStringCode(it) },
  ) = UserTotpEnableRequestDto(setupToken = setup.setupToken, otp = otp(setup.keyBytes), password = password)

  private fun startTotpSetup(): TotpSetupDto =
    performAuthPost("/v2/user/mfa/totp/setup", null).andIsOk.andReturn().mapResponseTo()

  private val TotpSetupDto.keyBytes: ByteArray
    get() = Base32().decode(totpKey)
}
