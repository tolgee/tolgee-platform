package io.tolgee.controllers.internal.e2eData

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.SensitiveOperationProtectionTestData
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.UserAccountRepository
import io.tolgee.security.authentication.JwtService
import io.tolgee.service.security.MfaService
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import java.util.Date

@InternalController(["internal/e2e-data/sensitive-operation-protection"])
class SensitiveOperationProtectionE2eDataController(
  private val tolgeeProperties: TolgeeProperties,
  private val currentDateProvider: CurrentDateProvider,
  private val mfaService: MfaService,
  private val jwtService: JwtService,
  private val userAccountRepository: UserAccountRepository,
) : AbstractE2eDataController() {
  private val authenticationProperties get() = tolgeeProperties.authentication

  @GetMapping(value = ["/generate"])
  @Transactional
  fun generateBasicTestData(): Map<String, Any> {
    val data = SensitiveOperationProtectionTestData()
    testDataService.saveTestData(data.root)

    val baseline = currentDateProvider.date
    currentDateProvider.forcedDate = Date(baseline.time - authenticationProperties.jwtSuperExpiration - 10_000)
    val expiredToken = jwtService.emitToken(data.franta.id, type = UserSessionType.TEST, isSuper = true)
    currentDateProvider.forcedDate = null

    return mapOf(
      "frantasProjectId" to data.frantasProject.id,
      "pepasProjectId" to data.pepasProject.id,
      "frantaExpiredSuperJwt" to expiredToken,
      "pepaExpiredSuperJwt" to jwtService.emitToken(data.pepa.id, type = UserSessionType.TEST, isSuper = false),
    )
  }

  @GetMapping(value = ["/get-totp"])
  @Transactional
  fun getTotp(): Map<String, String> {
    // Reset OTP replay protection, so E2E tests can use MFA tokens with higher cadence than once every 30s
    userAccountRepository.findActive(SensitiveOperationProtectionTestData.TOTP_USERNAME)!!.also {
      it.totpLastUsedTimeStep = null
    }
    return mapOf("otp" to mfaService.generateStringCode(SensitiveOperationProtectionTestData.TOTP_KEY))
  }

  override val testData: TestDataBuilder
    get() = SensitiveOperationProtectionTestData().root
}
