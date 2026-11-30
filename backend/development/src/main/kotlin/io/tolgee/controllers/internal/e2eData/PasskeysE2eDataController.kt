package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.repository.UserAccountRepository
import io.tolgee.service.security.MfaService
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping

@InternalController(["internal/e2e-data/passkeys"])
class PasskeysE2eDataController(
  private val mfaService: MfaService,
  private val userAccountRepository: UserAccountRepository,
) : AbstractE2eDataController() {
  @GetMapping(value = ["/get-totp"])
  @Transactional
  fun getTotp(): Map<String, String> {
    // Reset OTP replay protection, so E2E tests can use MFA tokens with higher cadence than once every 30s
    userAccountRepository.findActive(PasskeysTestData.TOTP_USERNAME)!!.also {
      it.totpLastUsedTimeStep = null
    }
    return mapOf("otp" to mfaService.generateStringCode(PasskeysTestData.TOTP_KEY))
  }

  override val testData: TestDataBuilder
    get() = PasskeysTestData().root
}
