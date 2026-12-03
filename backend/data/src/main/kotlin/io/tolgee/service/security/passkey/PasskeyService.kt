package io.tolgee.service.security.passkey

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.queryResults.UserAccountView
import io.tolgee.dtos.security.passkey.AuthenticatorSelectionJson
import io.tolgee.dtos.security.passkey.CredentialDescriptorJson
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyPromptTrigger
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRegistrationRequestDto
import io.tolgee.dtos.security.passkey.PubKeyCredParamJson
import io.tolgee.dtos.security.passkey.PublicKeyCredentialCreationOptionsJson
import io.tolgee.dtos.security.passkey.PublicKeyCredentialRequestOptionsJson
import io.tolgee.dtos.security.passkey.RelyingPartyJson
import io.tolgee.dtos.security.passkey.UserEntityJson
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.passkey.UserPasskey
import io.tolgee.model.passkey.WebauthnChallenge
import io.tolgee.model.passkey.WebauthnChallengeType
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.service.security.IdentityProof
import io.tolgee.service.security.IdentityProofService
import io.tolgee.service.security.UserAccountService
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.context.annotation.Lazy
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.Duration

@Service
class PasskeyService(
  private val userPasskeyRepository: UserPasskeyRepository,
  private val challengeService: WebauthnChallengeService,
  private val verifier: WebauthnVerifier,
  private val relyingPartyProvider: PasskeyRelyingPartyProvider,
  private val currentDateProvider: CurrentDateProvider,
  private val tolgeeProperties: TolgeeProperties,
  private val entityManager: EntityManager,
  private val userAccountService: UserAccountService,
  @Lazy
  private val identityProofService: IdentityProofService,
) {
  private val secureRandom = SecureRandom()

  fun findAll(user: UserAccount): List<UserPasskey> = userPasskeyRepository.findAllByUserAccountId(user.id)

  fun hasPasskeys(userAccountId: Long): Boolean = userPasskeyRepository.countByUserAccountId(userAccountId) > 0

  /**
   * The proof is checked before anything is created: the registration challenge is what later authorizes
   * [register], so it must only ever exist for a caller who has just proven their identity.
   */
  @Transactional
  fun createRegistrationOptions(
    user: UserAccount,
    proof: PasskeyRegistrationOptionsRequestDto,
  ): PasskeyRegistrationOptionsModel {
    requireCanManagePasskeys(user)
    val relyingParty = relyingPartyProvider.get()
    requireBelowPasskeyLimit(user)
    identityProofService.requireProofForNewLoginCredential(
      user,
      IdentityProof(password = proof.password, otp = proof.otp, passkey = proof.passkey),
    )
    val userHandle = lockUser(user).getOrCreateUserHandle()
    val challenge = challengeService.create(user, WebauthnChallengeType.REGISTRATION)
    return PasskeyRegistrationOptionsModel(
      challengeId = challenge.id,
      options =
        PublicKeyCredentialCreationOptionsJson(
          challenge = challenge.challenge.toBase64Url(),
          rp = RelyingPartyJson(id = relyingParty.id, name = tolgeeProperties.appName),
          user =
            UserEntityJson(
              id = userHandle.toBase64Url(),
              name = user.username,
              displayName = user.name.ifBlank { user.username },
            ),
          pubKeyCredParams =
            WebauthnVerifier.SUPPORTED_ALGORITHMS.map { PubKeyCredParamJson(type = PUBLIC_KEY_TYPE, alg = it.value) },
          timeout = CHALLENGE_TIMEOUT_MS,
          excludeCredentials = credentialDescriptors(user),
          authenticatorSelection =
            AuthenticatorSelectionJson(
              residentKey = RESIDENT_KEY_REQUIRED,
              requireResidentKey = true,
              userVerification = USER_VERIFICATION,
            ),
          attestation = "none",
        ),
    )
  }

  @Transactional
  fun register(
    user: UserAccount,
    dto: PasskeyRegistrationRequestDto,
  ): UserPasskey {
    requireCanManagePasskeys(user)
    val relyingParty = relyingPartyProvider.get()
    val challenge =
      challengeService.consume(user, dto.challengeId, WebauthnChallengeType.REGISTRATION)
        ?: throw BadRequestException(Message.PASSKEY_CHALLENGE_EXPIRED)
    lockUser(user)
    requireBelowPasskeyLimit(user)
    val credential = dto.credential ?: throw BadRequestException(Message.INVALID_PASSKEY)
    val response = credential.response ?: throw BadRequestException(Message.INVALID_PASSKEY)

    val verified = verifier.verifyRegistration(relyingParty, challenge, response)
    val credentialId = verified.credentialData.credentialId
    if (!credentialId.contentEquals(credential.id.fromBase64UrlOrNull())) {
      throw BadRequestException(Message.INVALID_PASSKEY)
    }
    if (userPasskeyRepository.existsByCredentialId(credentialId)) {
      throw BadRequestException(Message.PASSKEY_ALREADY_REGISTERED)
    }

    val passkey = saveNewPasskey(buildPasskey(user, verified, response.transports, dto.name))
    userAccountService.notifySelf(user, NotificationType.PASSKEY_ADDED)
    return passkey
  }

  private fun saveNewPasskey(passkey: UserPasskey): UserPasskey {
    try {
      return userPasskeyRepository.saveAndFlush(passkey)
    } catch (e: DataIntegrityViolationException) {
      throw BadRequestException(Message.PASSKEY_ALREADY_REGISTERED)
    }
  }

  private fun buildPasskey(
    user: UserAccount,
    verified: VerifiedRegistration,
    transports: List<String?>?,
    requestedName: String?,
  ): UserPasskey {
    val existingCount = userPasskeyRepository.countByUserAccountId(user.id)
    return UserPasskey().apply {
      userAccount = user
      credentialId = verified.credentialData.credentialId
      attestedCredentialData = verifier.serialize(verified.credentialData)
      signCount = verified.authenticatorData.signCount
      uvInitialized = verified.authenticatorData.isFlagUV
      backupEligible = verified.authenticatorData.isFlagBE
      backupState = verified.authenticatorData.isFlagBS
      this.transports = transports.orEmpty().filterNotNull()
      aaguid =
        verified.credentialData.aaguid.value
          ?.toString()
      name = requestedName?.trim()?.takeIf { it.isNotEmpty() } ?: defaultName(existingCount)
    }
  }

  @Transactional
  fun rename(
    user: UserAccount,
    id: Long,
    name: String,
  ): UserPasskey {
    val passkey = userPasskeyRepository.findByIdAndUserAccountId(id, user.id) ?: throw NotFoundException()
    passkey.name = name.trim()
    return userPasskeyRepository.save(passkey)
  }

  @Transactional
  fun delete(
    user: UserAccount,
    id: Long,
  ) {
    val passkey = userPasskeyRepository.findByIdAndUserAccountId(id, user.id) ?: throw NotFoundException()
    userPasskeyRepository.delete(passkey)
    if (!hasPasskeys(user.id)) {
      userAccountService.clearPasskeysReviewRequired(user.id)
    }
  }

  @Transactional
  fun deleteAllForUser(userAccountId: Long) {
    userPasskeyRepository.deleteAllByUserAccountId(userAccountId)
    challengeService.deleteAllForUser(userAccountId)
    userAccountService.clearPasskeysReviewRequired(userAccountId)
  }

  @Transactional
  fun confirmReview(user: UserAccount) {
    userAccountService.clearPasskeysReviewRequired(user.id)
  }

  @Transactional
  fun skipPrompt(
    user: UserAccount,
    trigger: PasskeyPromptTrigger,
  ) {
    userAccountService.setPasskeyPromptSkipped(user.id, trigger, currentDateProvider.date)
  }

  fun isPromptDue(
    user: UserAccountView,
    trigger: PasskeyPromptTrigger,
  ): Boolean {
    val now = currentDateProvider.date.toInstant()
    val createdAt = user.createdAt ?: return false
    if (user.accountType == UserAccount.AccountType.MANAGED || !user.hasPassword || user.hasPasskeys) {
      return false
    }
    if (createdAt.toInstant().plus(PROMPT_MIN_ACCOUNT_AGE).isAfter(now)) {
      return false
    }
    val skippedAt =
      when (trigger) {
        PasskeyPromptTrigger.SIGN_IN -> user.passkeyPromptSignInSkippedAt
        PasskeyPromptTrigger.STEP_UP -> user.passkeyPromptStepUpSkippedAt
      } ?: return true
    return !skippedAt.toInstant().plus(PROMPT_SKIP_DURATION).isAfter(now)
  }

  @Transactional
  fun createAuthenticationOptions(user: UserAccount): PasskeyAuthenticationOptionsModel {
    val relyingParty = relyingPartyProvider.get()
    val allowCredentials = credentialDescriptors(user)
    if (allowCredentials.isEmpty()) {
      throw BadRequestException(Message.NO_PASSKEYS_REGISTERED)
    }
    val challenge = challengeService.create(user, WebauthnChallengeType.AUTHENTICATION)
    return authenticationOptions(relyingParty, challenge, allowCredentials)
  }

  @Transactional
  fun createLoginOptions(): PasskeyAuthenticationOptionsModel {
    val relyingParty = relyingPartyProvider.get()
    val challenge = challengeService.create(null, WebauthnChallengeType.LOGIN)
    return authenticationOptions(relyingParty, challenge, emptyList())
  }

  private fun authenticationOptions(
    relyingParty: PasskeyRelyingParty,
    challenge: WebauthnChallenge,
    allowCredentials: List<CredentialDescriptorJson>,
  ): PasskeyAuthenticationOptionsModel =
    PasskeyAuthenticationOptionsModel(
      challengeId = challenge.id,
      options =
        PublicKeyCredentialRequestOptionsJson(
          challenge = challenge.challenge.toBase64Url(),
          rpId = relyingParty.id,
          timeout = CHALLENGE_TIMEOUT_MS,
          allowCredentials = allowCredentials,
          userVerification = USER_VERIFICATION,
        ),
    )

  @Transactional
  fun verifyAssertion(
    user: UserAccount,
    assertion: PasskeyAssertionDto,
  ) {
    val relyingParty = findRelyingPartyForAssertion()
    val challenge =
      challengeService.consume(user, assertion.challengeId, WebauthnChallengeType.AUTHENTICATION)
        ?: throw AuthenticationException(Message.PASSKEY_CHALLENGE_EXPIRED)
    val parsed = verifier.parseAssertion(assertion)
    val passkey =
      userPasskeyRepository.findByCredentialIdAndUserAccountId(parsed.credentialId, user.id)
        ?: throw AuthenticationException(Message.PASSKEY_NOT_FOUND)
    if (parsed.userHandle != null && !parsed.userHandle.contentEquals(user.webauthnUserHandle)) {
      throw AuthenticationException(Message.INVALID_PASSKEY)
    }
    verifyAndRecordUse(relyingParty, challenge, passkey, parsed)
  }

  @Transactional
  fun verifyLoginAssertion(assertion: PasskeyAssertionDto): UserAccount {
    val relyingParty = findRelyingPartyForAssertion()
    val challenge =
      challengeService.consume(null, assertion.challengeId, WebauthnChallengeType.LOGIN)
        ?: throw AuthenticationException(Message.PASSKEY_CHALLENGE_EXPIRED)
    val parsed = verifier.parseAssertion(assertion)
    val passkey =
      userPasskeyRepository.findByCredentialIdOfActiveUser(parsed.credentialId)
        ?: throw AuthenticationException(Message.PASSKEY_NOT_FOUND)
    val user = passkey.userAccount
    val storedUserHandle = user.webauthnUserHandle ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    if (parsed.userHandle == null || !parsed.userHandle.contentEquals(storedUserHandle)) {
      throw AuthenticationException(Message.INVALID_PASSKEY)
    }
    verifyAndRecordUse(relyingParty, challenge, passkey, parsed)
    return user
  }

  private fun findRelyingPartyForAssertion(): PasskeyRelyingParty =
    relyingPartyProvider.find() ?: throw AuthenticationException(Message.PASSKEYS_NOT_AVAILABLE)

  private fun verifyAndRecordUse(
    relyingParty: PasskeyRelyingParty,
    challenge: ByteArray,
    passkey: UserPasskey,
    parsed: ParsedAssertion,
  ) {
    val verified = verifier.verifyAssertion(relyingParty, challenge, passkey, parsed)
    passkey.signCount = verified.signCount
    passkey.backupState = verified.backupState ?: passkey.backupState
    passkey.uvInitialized = verified.uvInitialized ?: passkey.uvInitialized
    passkey.lastUsedAt = currentDateProvider.date
    userPasskeyRepository.save(passkey)
  }

  private fun requireCanManagePasskeys(user: UserAccount) {
    if (user.accountType == UserAccount.AccountType.MANAGED || user.password.isNullOrEmpty()) {
      throw BadRequestException(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
    }
  }

  private fun requireBelowPasskeyLimit(user: UserAccount) {
    if (userPasskeyRepository.countByUserAccountId(user.id) >= MAX_PASSKEYS_PER_USER) {
      throw BadRequestException(Message.TOO_MANY_PASSKEYS)
    }
  }

  private fun lockUser(user: UserAccount): UserAccount {
    val lockedUser = entityManager.find(UserAccount::class.java, user.id) ?: throw NotFoundException()
    entityManager.refresh(lockedUser, LockModeType.PESSIMISTIC_WRITE)
    return lockedUser
  }

  private fun UserAccount.getOrCreateUserHandle(): ByteArray {
    webauthnUserHandle?.let { return it }
    val handle = ByteArray(USER_HANDLE_BYTES).also { secureRandom.nextBytes(it) }
    webauthnUserHandle = handle
    return handle
  }

  private fun credentialDescriptors(user: UserAccount): List<CredentialDescriptorJson> =
    findAll(user).map {
      CredentialDescriptorJson(type = PUBLIC_KEY_TYPE, id = it.credentialId.toBase64Url(), transports = it.transports)
    }

  private fun defaultName(existingCount: Long): String {
    if (existingCount == 0L) return DEFAULT_NAME
    return "$DEFAULT_NAME ${existingCount + 1}"
  }

  companion object {
    private const val CHALLENGE_TIMEOUT_MS = WebauthnChallengeService.LIFETIME_MINUTES * 60_000L
    private const val USER_HANDLE_BYTES = 64
    private const val PUBLIC_KEY_TYPE = "public-key"
    private const val USER_VERIFICATION = "required"
    private const val RESIDENT_KEY_REQUIRED = "required"
    private const val DEFAULT_NAME = "Passkey"
    const val MAX_PASSKEYS_PER_USER = 20
    val PROMPT_MIN_ACCOUNT_AGE: Duration = Duration.ofDays(7)
    val PROMPT_SKIP_DURATION: Duration = Duration.ofDays(90)
  }
}
