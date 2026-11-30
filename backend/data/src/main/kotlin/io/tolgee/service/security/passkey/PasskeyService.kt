package io.tolgee.service.security.passkey

import com.webauthn4j.WebAuthnManager
import com.webauthn4j.converter.AttestedCredentialDataConverter
import com.webauthn4j.converter.util.ObjectConverter
import com.webauthn4j.credential.CredentialRecordImpl
import com.webauthn4j.data.AuthenticationParameters
import com.webauthn4j.data.AuthenticationRequest
import com.webauthn4j.data.PublicKeyCredentialParameters
import com.webauthn4j.data.PublicKeyCredentialType
import com.webauthn4j.data.RegistrationParameters
import com.webauthn4j.data.RegistrationRequest
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier
import com.webauthn4j.data.client.Origin
import com.webauthn4j.data.client.challenge.DefaultChallenge
import com.webauthn4j.server.ServerProperty
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.AuthenticatorSelectionJson
import io.tolgee.dtos.security.passkey.CredentialDescriptorJson
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsModel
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
import io.tolgee.model.passkey.UserPasskey
import io.tolgee.model.passkey.WebauthnChallenge
import io.tolgee.model.passkey.WebauthnChallengeType
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.repository.passkey.WebauthnChallengeRepository
import io.tolgee.service.security.UserAccountService
import io.tolgee.util.Logging
import io.tolgee.util.addMinutes
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

data class PasskeyRegistrationResult(
  val passkey: UserPasskey,
  val recoveryCodes: List<String>?,
)

@Service
class PasskeyService(
  private val userPasskeyRepository: UserPasskeyRepository,
  private val challengeRepository: WebauthnChallengeRepository,
  private val relyingPartyProvider: PasskeyRelyingPartyProvider,
  private val currentDateProvider: CurrentDateProvider,
  private val tolgeeProperties: TolgeeProperties,
  private val entityManager: EntityManager,
  private val transactionManager: PlatformTransactionManager,
  @Lazy
  private val userAccountService: UserAccountService,
) : Logging {
  private val objectConverter = ObjectConverter()
  private val webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager(objectConverter)
  private val attestedCredentialDataConverter = AttestedCredentialDataConverter(objectConverter)
  private val secureRandom = SecureRandom()

  val isAvailable: Boolean
    get() = relyingPartyProvider.isAvailable

  fun findAll(user: UserAccount): List<UserPasskey> = userPasskeyRepository.findAllByUserAccountId(user.id)

  @Transactional
  fun createRegistrationOptions(user: UserAccount): PasskeyRegistrationOptionsModel {
    requireCanManagePasskeys(user)
    val relyingParty = relyingPartyProvider.get()
    val challenge = createChallenge(user, WebauthnChallengeType.REGISTRATION)
    return PasskeyRegistrationOptionsModel(
      challengeId = challenge.id,
      options =
        PublicKeyCredentialCreationOptionsJson(
          challenge = challenge.challenge.toBase64Url(),
          rp = RelyingPartyJson(id = relyingParty.id, name = tolgeeProperties.appName),
          user =
            UserEntityJson(
              id = userHandle(user).toBase64Url(),
              name = user.username,
              displayName = user.name.ifBlank { user.username },
            ),
          pubKeyCredParams = SUPPORTED_ALGORITHMS.map { PubKeyCredParamJson(type = PUBLIC_KEY_TYPE, alg = it.value) },
          timeout = CHALLENGE_LIFETIME_MINUTES * 60_000L,
          excludeCredentials = credentialDescriptors(user),
          authenticatorSelection =
            AuthenticatorSelectionJson(
              residentKey = "preferred",
              requireResidentKey = false,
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
  ): PasskeyRegistrationResult {
    requireCanManagePasskeys(user)
    val relyingParty = relyingPartyProvider.get()
    val challenge =
      consumeChallenge(user, dto.challengeId, WebauthnChallengeType.REGISTRATION)
        ?: throw BadRequestException(Message.PASSKEY_CHALLENGE_EXPIRED)
    val credential = dto.credential ?: throw BadRequestException(Message.INVALID_PASSKEY)
    val response = credential.response ?: throw BadRequestException(Message.INVALID_PASSKEY)

    val attestedCredentialData =
      verifying({ BadRequestException(Message.INVALID_PASSKEY) }) {
        val registrationData =
          webAuthnManager.verify(
            RegistrationRequest(
              response.attestationObject.fromBase64Url(),
              response.clientDataJSON.fromBase64Url(),
              null,
              response.transports?.toSet(),
            ),
            RegistrationParameters(
              serverProperty(relyingParty, challenge),
              SUPPORTED_ALGORITHMS.map { PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, it) },
              false,
              true,
            ),
          )
        val authenticatorData = registrationData.attestationObject!!.authenticatorData
        authenticatorData to authenticatorData.attestedCredentialData!!
      }
    val (authenticatorData, credentialData) = attestedCredentialData

    if (!credentialData.credentialId.contentEquals(credential.id.fromBase64UrlOrNull())) {
      throw BadRequestException(Message.INVALID_PASSKEY)
    }

    if (userPasskeyRepository.existsByCredentialId(credentialData.credentialId)) {
      throw BadRequestException(Message.PASSKEY_ALREADY_REGISTERED)
    }

    val lockedUser = lockUser(user)
    val existingCount = userPasskeyRepository.countByUserAccountId(lockedUser.id)
    val passkey =
      UserPasskey().apply {
        userAccount = lockedUser
        credentialId = credentialData.credentialId
        this.attestedCredentialData = attestedCredentialDataConverter.convert(credentialData)
        signCount = authenticatorData.signCount
        uvInitialized = authenticatorData.isFlagUV
        backupEligible = authenticatorData.isFlagBE
        backupState = authenticatorData.isFlagBS
        transports =
          response.transports
            .orEmpty()
            .filter { it.length <= MAX_TRANSPORT_LENGTH }
            .take(MAX_TRANSPORTS)
        aaguid = credentialData.aaguid.value?.toString()
        name = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: defaultName(existingCount)
      }
    userPasskeyRepository.save(passkey)
    val recoveryCodes = userAccountService.onPasskeyAdded(lockedUser)
    return PasskeyRegistrationResult(passkey, recoveryCodes)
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
    val lockedUser = lockUser(user)
    val passkey = userPasskeyRepository.findByIdAndUserAccountId(id, lockedUser.id) ?: throw NotFoundException()
    userPasskeyRepository.delete(passkey)
    userPasskeyRepository.flush()
    userAccountService.onPasskeyRemoved(lockedUser, userPasskeyRepository.countByUserAccountId(lockedUser.id))
  }

  @Transactional
  fun deleteAllForUser(userAccountId: Long) {
    userPasskeyRepository.deleteAllByUserAccountId(userAccountId)
    challengeRepository.deleteAllByUserAccountId(userAccountId)
  }

  @Transactional
  fun createAuthenticationOptions(user: UserAccount): PasskeyAuthenticationOptionsModel {
    val relyingParty = relyingPartyProvider.get()
    val allowCredentials = credentialDescriptors(user)
    if (allowCredentials.isEmpty()) {
      throw BadRequestException(Message.NO_PASSKEYS_REGISTERED)
    }
    val challenge = createChallenge(user, WebauthnChallengeType.AUTHENTICATION)
    return PasskeyAuthenticationOptionsModel(
      challengeId = challenge.id,
      options =
        PublicKeyCredentialRequestOptionsJson(
          challenge = challenge.challenge.toBase64Url(),
          rpId = relyingParty.id,
          timeout = CHALLENGE_LIFETIME_MINUTES * 60_000L,
          allowCredentials = allowCredentials,
          userVerification = USER_VERIFICATION,
        ),
    )
  }

  /**
   * Throws [AuthenticationException] unless [assertion] is a valid, fresh passkey assertion of one of [user]'s
   * passkeys. The challenge is consumed in its own transaction, so it stays used even when verification fails.
   */
  @Transactional
  fun verifyAssertion(
    user: UserAccount,
    assertion: PasskeyAssertionDto,
  ) {
    val relyingParty =
      relyingPartyProvider.find() ?: throw AuthenticationException(Message.PASSKEYS_NOT_AVAILABLE)
    val challenge =
      consumeChallenge(user, assertion.challengeId, WebauthnChallengeType.AUTHENTICATION)
        ?: throw AuthenticationException(Message.PASSKEY_CHALLENGE_EXPIRED)
    val credential = assertion.credential ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val response = credential.response ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val credentialId = credential.id.fromBase64UrlOrNull() ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val passkey =
      userPasskeyRepository.findByCredentialIdAndUserAccountId(credentialId, user.id)
        ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val userHandle = response.userHandle?.takeIf { it.isNotEmpty() }?.fromBase64UrlOrNull()
    if (userHandle != null && !userHandle.contentEquals(userHandle(user))) {
      throw AuthenticationException(Message.INVALID_PASSKEY)
    }

    val credentialRecord =
      CredentialRecordImpl(
        null,
        passkey.uvInitialized,
        passkey.backupEligible,
        passkey.backupState,
        passkey.signCount,
        attestedCredentialDataConverter.convert(passkey.attestedCredentialData),
        null,
        null,
        null,
        null,
      )

    verifying({ AuthenticationException(Message.INVALID_PASSKEY) }) {
      webAuthnManager.verify(
        AuthenticationRequest(
          credentialId,
          userHandle,
          response.authenticatorData.fromBase64Url(),
          response.clientDataJSON.fromBase64Url(),
          null,
          response.signature.fromBase64Url(),
        ),
        AuthenticationParameters(
          serverProperty(relyingParty, challenge),
          credentialRecord,
          listOf(credentialId),
          false,
          true,
        ),
      )
    }

    passkey.signCount = credentialRecord.counter
    passkey.backupState = credentialRecord.isBackedUp ?: passkey.backupState
    passkey.uvInitialized = credentialRecord.isUvInitialized ?: passkey.uvInitialized
    passkey.lastUsedAt = currentDateProvider.date
    userPasskeyRepository.save(passkey)
  }

  private fun requireCanManagePasskeys(user: UserAccount) {
    if (user.accountType == UserAccount.AccountType.MANAGED || user.password.isNullOrEmpty()) {
      throw BadRequestException(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
    }
  }

  private fun lockUser(user: UserAccount): UserAccount {
    val managed = entityManager.find(UserAccount::class.java, user.id) ?: throw NotFoundException()
    entityManager.refresh(managed, LockModeType.PESSIMISTIC_WRITE)
    return managed
  }

  private fun credentialDescriptors(user: UserAccount): List<CredentialDescriptorJson> =
    findAll(user).map {
      CredentialDescriptorJson(type = PUBLIC_KEY_TYPE, id = it.credentialId.toBase64Url(), transports = it.transports)
    }

  private fun createChallenge(
    user: UserAccount,
    type: WebauthnChallengeType,
  ): WebauthnChallenge {
    val now = currentDateProvider.date
    challengeRepository.deleteExpired(now)
    val challenge =
      WebauthnChallenge().apply {
        id = UUID.randomUUID().toString()
        userAccount = entityManager.getReference(UserAccount::class.java, user.id)
        challenge = ByteArray(CHALLENGE_BYTES).also { secureRandom.nextBytes(it) }
        this.type = type
        expiresAt = now.addMinutes(CHALLENGE_LIFETIME_MINUTES)
      }
    return challengeRepository.save(challenge)
  }

  private fun consumeChallenge(
    user: UserAccount,
    challengeId: String,
    type: WebauthnChallengeType,
  ): ByteArray? {
    return executeInNewTransaction(transactionManager) {
      val challenge = challengeRepository.find(challengeId, user.id, type) ?: return@executeInNewTransaction null
      if (challengeRepository.deleteByIdReturningCount(challenge.id) != 1) {
        return@executeInNewTransaction null
      }
      if (!challenge.expiresAt.after(currentDateProvider.date)) {
        return@executeInNewTransaction null
      }
      challenge.challenge
    }
  }

  private fun serverProperty(
    relyingParty: PasskeyRelyingParty,
    challenge: ByteArray,
  ): ServerProperty =
    ServerProperty
      .builder()
      .origin(Origin(relyingParty.origin))
      .rpId(relyingParty.id)
      .challenge(DefaultChallenge(challenge))
      .build()

  private fun <T> verifying(
    exception: () -> Exception,
    fn: () -> T,
  ): T {
    try {
      return fn()
    } catch (e: RuntimeException) {
      logger.debug("Passkey verification failed", e)
      throw exception()
    }
  }

  private fun userHandle(user: UserAccount): ByteArray = ByteBuffer.allocate(Long.SIZE_BYTES).putLong(user.id).array()

  private fun defaultName(existingCount: Long): String {
    if (existingCount == 0L) return DEFAULT_NAME
    return "$DEFAULT_NAME ${existingCount + 1}"
  }

  private fun ByteArray.toBase64Url(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

  private fun String.fromBase64Url(): ByteArray = Base64.getUrlDecoder().decode(this)

  private fun String.fromBase64UrlOrNull(): ByteArray? = runCatching { fromBase64Url() }.getOrNull()

  companion object {
    const val CHALLENGE_LIFETIME_MINUTES = 5
    private const val CHALLENGE_BYTES = 32
    private const val PUBLIC_KEY_TYPE = "public-key"
    private const val USER_VERIFICATION = "preferred"
    private const val DEFAULT_NAME = "Passkey"
    private const val MAX_TRANSPORTS = 10
    private const val MAX_TRANSPORT_LENGTH = 32
    private val SUPPORTED_ALGORITHMS = listOf(COSEAlgorithmIdentifier.ES256, COSEAlgorithmIdentifier.RS256)
  }
}
