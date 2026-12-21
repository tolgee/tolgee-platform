package io.tolgee.controllers.internal.e2eData

import io.tolgee.component.CurrentDateProvider
import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.model.enums.UserDisabledBy
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.UserAccountRepository
import io.tolgee.security.authentication.JwtService
import io.tolgee.service.security.MfaService
import io.tolgee.service.security.UserAccountService
import jakarta.persistence.EntityManager
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam

@InternalController(["internal/e2e-data/passkeys"])
class PasskeysE2eDataController(
  private val mfaService: MfaService,
  private val userAccountRepository: UserAccountRepository,
  private val jwtService: JwtService,
  private val userAccountService: UserAccountService,
  private val entityManager: EntityManager,
  private val currentDateProvider: CurrentDateProvider,
) : AbstractE2eDataController() {
  @GetMapping(value = ["/non-super-token"])
  @Transactional
  fun getNonSuperToken(
    @RequestParam username: String,
  ): Map<String, String> {
    val user = userAccountRepository.findActive(username)!!
    return mapOf("accessToken" to jwtService.emitToken(user.id, type = UserSessionType.TEST, isSuper = false))
  }

  @GetMapping(value = ["/disable-user"])
  @Transactional
  fun disableUser(
    @RequestParam username: String,
  ) {
    val user = userAccountRepository.findActive(username)!!
    userAccountService.disable(user.id, UserDisabledBy.ADMIN)
  }

  @GetMapping(value = ["/get-totp"])
  @Transactional
  fun getTotp(): Map<String, String> {
    // Reset OTP replay protection, so E2E tests can use MFA tokens with higher cadence than once every 30s
    PasskeysTestData.TOTP_USERNAMES.forEach { username ->
      userAccountRepository.findActive(username)!!.totpLastUsedTimeStep = null
    }
    return mapOf("otp" to mfaService.generateStringCode(PasskeysTestData.TOTP_KEY))
  }

  override fun afterTestDataStored(data: TestDataBuilder) {
    PasskeysTestData.ageStoredPromptUsers(entityManager, currentDateProvider.date)
  }

  override val testData: TestDataBuilder
    get() = PasskeysTestData().root
}
