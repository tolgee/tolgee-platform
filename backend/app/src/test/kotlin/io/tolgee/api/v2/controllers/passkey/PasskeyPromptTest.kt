package io.tolgee.api.v2.controllers.passkey

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserPreferences
import io.tolgee.repository.UserPreferencesRepository
import io.tolgee.testing.assert
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.Duration
import java.util.Date

class PasskeyPromptTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var userPreferencesRepository: UserPreferencesRepository

  @BeforeEach
  fun ageAndSignInPromptUser() {
    executeInNewTransaction {
      PasskeysTestData.ageStoredPromptUsers(entityManager, Date())
    }
    loginAs(testData.promptUser)
  }

  @Test
  fun `prompt is due on both triggers for an old enough user without a passkey`() {
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `prompt is due for an old enough user with TOTP`() {
    loginAs(testData.promptTotpUser)

    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `prompt is not due for a freshly created user until the account is 7 days old`() {
    loginAs(user)
    assertPrompt(signIn = false, stepUp = false)

    setForcedDate(daysFromNow(6))
    assertPrompt(signIn = false, stepUp = false)

    setForcedDate(daysFromNow(8))
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `prompt is not due for a user with a passkey`() {
    register(PasskeyTestAuthenticator())

    assertPrompt(signIn = false, stepUp = false)
  }

  @Test
  fun `quick start user has an open quick start guide and a due prompt`() {
    loginAs(testData.promptQuickStartUser)

    performAuthGet("/v2/preferred-organization").andIsOk.andAssertThatJson {
      node("quickStart.open").isEqualTo(true)
      node("quickStart.finished").isEqualTo(false)
    }
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `prompt is not due for a managed user`() {
    setForcedDate(daysFromNow(8))

    loginAs(testData.managedUser)

    assertPrompt(signIn = false, stepUp = false)
  }

  @Test
  fun `prompt is not due for a user without a password`() {
    setForcedDate(daysFromNow(8))

    loginAs(testData.thirdPartyUser)

    assertPrompt(signIn = false, stepUp = false)
  }

  @Test
  fun `skipped sign-in prompt is due again after 3 days`() {
    skip("SIGN_IN")
    assertPrompt(signIn = false, stepUp = true)

    setForcedDate(daysFromNow(2))
    assertPrompt(signIn = false, stepUp = true)

    setForcedDate(daysFromNow(4))
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `skipped step-up prompt is due again after 3 days`() {
    skip("STEP_UP")
    assertPrompt(signIn = true, stepUp = false)

    setForcedDate(daysFromNow(2))
    assertPrompt(signIn = true, stepUp = false)

    setForcedDate(daysFromNow(4))
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `each skip keeps the prompt away longer, 3 days, then 14, then 90 for good`() {
    var day = 0L
    listOf(3L, 14L, 90L, 90L).forEach { daysAway ->
      setForcedDate(daysFromNow(day))
      skip("SIGN_IN")

      setForcedDate(daysFromNow(day + daysAway - 1))
      assertPrompt(signIn = false, stepUp = true)

      day += daysAway + 1
      setForcedDate(daysFromNow(day))
      assertPrompt(signIn = true, stepUp = true)
    }
  }

  @Test
  fun `skipping a prompt that is still skipped changes nothing`() {
    skip("SIGN_IN")
    setForcedDate(daysFromNow(1))
    skip("SIGN_IN")

    promptUserPreferences().let {
      it?.passkeyPromptSignInSkippedAt.assert.isBefore(daysFromNow(1))
      it?.passkeyPromptSignInSkipCount.assert.isEqualTo(1)
    }
    setForcedDate(daysFromNow(4))
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `a skip stored without a count is due again after 3 days`() {
    executeInNewTransaction {
      val preferences = userPreferencesService.findOrCreate(testData.promptUser.id)
      preferences.passkeyPromptSignInSkippedAt = Date()
      userPreferencesRepository.save(preferences)
    }
    assertPrompt(signIn = false, stepUp = true)

    setForcedDate(daysFromNow(2))
    assertPrompt(signIn = false, stepUp = true)

    setForcedDate(daysFromNow(4))
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `triggers are skipped independently`() {
    skip("SIGN_IN")
    setForcedDate(daysFromNow(2))
    skip("STEP_UP")
    assertPrompt(signIn = false, stepUp = false)

    setForcedDate(daysFromNow(4))
    assertPrompt(signIn = true, stepUp = false)

    setForcedDate(daysFromNow(6))
    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `skipping stores the time and the count of the skipped trigger only`() {
    val now = daysFromNow(1)
    setForcedDate(now)

    skip("STEP_UP")

    promptUserPreferences().let {
      it?.passkeyPromptStepUpSkippedAt.assert.hasSameTimeAs(now)
      it?.passkeyPromptStepUpSkipCount.assert.isEqualTo(1)
      it?.passkeyPromptSignInSkippedAt.assert.isNull()
      it?.passkeyPromptSignInSkipCount.assert.isEqualTo(0)
    }
  }

  @Test
  fun `skipping keeps the other preferences of the user`() {
    performAuthPut("/v2/user-preferences/set-language/de", null).andIsOk

    skip("SIGN_IN")

    promptUserPreferences()?.language.assert.isEqualTo("de")
    assertPrompt(signIn = false, stepUp = true)
  }

  @Test
  fun `skipped prompt cannot be reset through the client storage of user preferences`() {
    skip("SIGN_IN")

    listOf("passkeyPromptSignInSkippedAt", "passkey_prompt_sign_in_skipped_at").forEach { field ->
      performAuthPut("/v2/user-preferences/storage/$field", "0").andIsOk
    }

    assertPrompt(signIn = false, stepUp = true)
  }

  @Test
  fun `skipping works with a non-super token`() {
    useNonSuperToken()

    skip("SIGN_IN")

    assertPrompt(signIn = false, stepUp = true)
  }

  @Test
  fun `skipping does not skip the prompt of another user`() {
    loginAs(testData.promptTotpUser)
    skip("SIGN_IN")

    loginAs(testData.promptUser)

    assertPrompt(signIn = true, stepUp = true)
  }

  @Test
  fun `admin impersonating a user cannot skip the prompt`() {
    user = testData.promptUser
    impersonateUserAsAdmin()

    performAuthPut(SKIP_URL, mapOf("trigger" to "SIGN_IN"))
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)

    promptUserPreferences()?.passkeyPromptSignInSkippedAt.assert.isNull()
  }

  @Test
  fun `unknown trigger is refused`() {
    performAuthPut(SKIP_URL, mapOf("trigger" to "SIGN_UP")).andIsBadRequest

    assertNothingSkipped()
  }

  @Test
  fun `missing trigger is refused`() {
    performAuthPut(SKIP_URL, mapOf<String, Any?>()).andIsBadRequest

    assertNothingSkipped()
  }

  private fun skip(trigger: String) {
    performAuthPut(SKIP_URL, mapOf("trigger" to trigger)).andIsOk
  }

  private fun assertPrompt(
    signIn: Boolean,
    stepUp: Boolean,
  ) {
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("passkeyPrompt").isEqualTo(mapOf("signIn" to signIn, "stepUp" to stepUp))
    }
  }

  private fun assertNothingSkipped() {
    promptUserPreferences().let {
      it?.passkeyPromptSignInSkippedAt.assert.isNull()
      it?.passkeyPromptStepUpSkippedAt.assert.isNull()
      (it?.passkeyPromptSignInSkipCount ?: 0).assert.isEqualTo(0)
      (it?.passkeyPromptStepUpSkipCount ?: 0).assert.isEqualTo(0)
    }
  }

  private fun promptUserPreferences(): UserPreferences? =
    userPreferencesRepository.findById(testData.promptUser.id).orElse(null)

  private fun daysFromNow(days: Long) = Date(testStart.time + Duration.ofDays(days).toMillis())

  private val testStart = Date()

  companion object {
    private const val SKIP_URL = "/v2/user/passkeys/prompt-skipped"
  }
}
