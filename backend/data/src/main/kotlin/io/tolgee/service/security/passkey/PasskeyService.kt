package io.tolgee.service.security.passkey

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.AuthenticatorSelectionJson
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRegistrationRequestDto
import io.tolgee.dtos.security.passkey.PubKeyCredParamJson
import io.tolgee.dtos.security.passkey.PublicKeyCredentialCreationOptionsJson
import io.tolgee.dtos.security.passkey.RelyingPartyJson
import io.tolgee.dtos.security.passkey.UserEntityJson
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.passkey.UserPasskey
import io.tolgee.model.passkey.WebauthnChallengeType
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.service.security.IdentityProofService
import io.tolgee.service.security.UserAccountService
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom

@Service
class PasskeyService(
  private val userPasskeyRepository: UserPasskeyRepository,
  private val challengeService: WebauthnChallengeService,
  private val verifier: WebauthnVerifier,
  private val relyingPartyProvider: PasskeyRelyingPartyProvider,
  private val tolgeeProperties: TolgeeProperties,
  private val entityManager: EntityManager,
  private val userAccountService: UserAccountService,
  private val identityProofService: IdentityProofService,
) {
  private val secureRandom = SecureRandom()

  fun findAll(user: UserAccount): List<UserPasskey> = userPasskeyRepository.findAllByUserAccountId(user.id)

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
    identityProofService.requireProofForNewLoginCredential(user, proof.password, proof.otp)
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
            WebauthnVerifier.SUPPORTED_ALGORITHMS.map {
              PubKeyCredParamJson(
                type = PUBLIC_KEY_CREDENTIAL_TYPE,
                alg = it.value,
              )
            },
          timeout = WebauthnChallengeService.LIFETIME_MILLIS,
          excludeCredentials = findAll(user).map { it.toCredentialDescriptor() },
          authenticatorSelection =
            AuthenticatorSelectionJson(
              residentKey = RESIDENT_KEY_REQUIRED,
              requireResidentKey = true,
              userVerification = WebauthnVerifier.USER_VERIFICATION,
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
    requireCanManagePasskeys(lockUser(user))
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
    val passkey = userPasskeyRepository.findAndLockByIdAndUserAccountId(id, user.id) ?: throw NotFoundException()
    passkey.name = name.trim()
    return userPasskeyRepository.save(passkey)
  }

  @Transactional
  fun delete(
    user: UserAccount,
    id: Long,
  ) {
    lockUser(user)
    val passkey = userPasskeyRepository.findByIdAndUserAccountId(id, user.id) ?: throw NotFoundException()
    userPasskeyRepository.delete(passkey)
    if (!userPasskeyRepository.existsByUserAccountId(user.id)) {
      userAccountService.clearPasskeysReviewRequired(user.id)
    }
  }

  @Transactional
  fun deleteAllForUser(userAccountId: Long) {
    userPasskeyRepository.deleteAllByUserAccountId(userAccountId)
    challengeService.deleteAllForUser(userAccountId)
    userAccountService.clearPasskeysReviewRequired(userAccountId)
    userAccountService.setWebauthnUserHandle(userAccountId, null)
  }

  @Transactional
  fun confirmReview(user: UserAccount) {
    userAccountService.clearPasskeysReviewRequired(user.id)
  }

  private fun requireCanManagePasskeys(user: UserAccount) {
    if (!canManagePasskeys(user.accountType, hasPassword = !user.password.isNullOrEmpty())) {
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
    userAccountService.setWebauthnUserHandle(id, handle)
    return handle
  }

  private fun defaultName(existingCount: Long): String {
    if (existingCount == 0L) return DEFAULT_NAME
    return "$DEFAULT_NAME ${existingCount + 1}"
  }

  companion object {
    private const val USER_HANDLE_BYTES = 64
    private const val RESIDENT_KEY_REQUIRED = "required"
    private const val DEFAULT_NAME = "Passkey"
    const val MAX_PASSKEYS_PER_USER = 20

    fun canManagePasskeys(
      accountType: UserAccount.AccountType?,
      hasPassword: Boolean,
    ): Boolean = accountType != UserAccount.AccountType.MANAGED && hasPassword
  }
}
