package io.tolgee.service.security.passkey

import com.webauthn4j.WebAuthnManager
import com.webauthn4j.converter.AttestedCredentialDataConverter
import com.webauthn4j.converter.util.ObjectConverter
import com.webauthn4j.credential.CredentialRecordImpl
import com.webauthn4j.data.AuthenticationParameters
import com.webauthn4j.data.AuthenticationRequest
import com.webauthn4j.data.AuthenticatorTransport
import com.webauthn4j.data.PublicKeyCredentialParameters
import com.webauthn4j.data.PublicKeyCredentialType
import com.webauthn4j.data.RegistrationParameters
import com.webauthn4j.data.RegistrationRequest
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData
import com.webauthn4j.data.attestation.statement.AttestationStatement
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier
import com.webauthn4j.data.client.CollectedClientData
import com.webauthn4j.data.client.Origin
import com.webauthn4j.data.client.challenge.DefaultChallenge
import com.webauthn4j.data.extension.authenticator.AuthenticationExtensionsAuthenticatorOutputs
import com.webauthn4j.data.extension.authenticator.RegistrationExtensionAuthenticatorOutput
import com.webauthn4j.data.extension.client.AuthenticationExtensionsClientOutputs
import com.webauthn4j.data.extension.client.RegistrationExtensionClientOutput
import com.webauthn4j.server.ServerProperty
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.AuthenticatorSelectionJson
import io.tolgee.dtos.security.passkey.CredentialDescriptorJson
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.dtos.security.passkey.PasskeyAssertionResponseDto
import io.tolgee.dtos.security.passkey.PasskeyAttestationResponseDto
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
import io.tolgee.service.security.MfaMethod
import io.tolgee.service.security.MfaTransition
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
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

data class PasskeyRegistrationResult(
  val passkey: UserPasskey,
  val mfaTransition: MfaTransition,
)

private typealias RegistrationAuthenticatorExtensions =
  AuthenticationExtensionsAuthenticatorOutputs<RegistrationExtensionAuthenticatorOutput>

private data class VerifiedRegistration(
  val authenticatorData: AuthenticatorData<RegistrationExtensionAuthenticatorOutput>,
  val credentialData: AttestedCredentialData,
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
    val userHandle = getOrCreateUserHandle(lockUser(user))
    val challenge = createChallenge(user, WebauthnChallengeType.REGISTRATION)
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

    val verified = verifyRegistration(relyingParty, challenge, response)
    val credentialId = verified.credentialData.credentialId
    if (!credentialId.contentEquals(credential.id.fromBase64UrlOrNull())) {
      throw BadRequestException(Message.INVALID_PASSKEY)
    }
    if (userPasskeyRepository.existsByCredentialId(credentialId)) {
      throw BadRequestException(Message.PASSKEY_ALREADY_REGISTERED)
    }

    val lockedUser = lockUser(user)
    val passkey = userPasskeyRepository.save(buildPasskey(lockedUser, verified, response.transports, dto.name))
    val mfaTransition =
      userAccountService.applyMfaMethodAdded(lockedUser, MfaMethod.PASSKEY) { hasPasskeys = true }
    return PasskeyRegistrationResult(passkey, mfaTransition)
  }

  private fun verifyRegistration(
    relyingParty: PasskeyRelyingParty,
    challenge: ByteArray,
    response: PasskeyAttestationResponseDto,
  ): VerifiedRegistration =
    verifying({ BadRequestException(Message.INVALID_PASSKEY) }) {
      val registrationData =
        webAuthnManager.verify(
          RegistrationRequest(
            response.attestationObject.fromBase64Url(),
            response.clientDataJSON.fromBase64Url(),
            response.transports?.toSet(),
          ),
          registrationParameters(serverProperty(relyingParty, challenge)),
        )
      val authenticatorData = registrationData.attestationObject!!.authenticatorData
      VerifiedRegistration(authenticatorData, authenticatorData.attestedCredentialData!!)
    }

  private fun buildPasskey(
    user: UserAccount,
    verified: VerifiedRegistration,
    transports: List<String>?,
    requestedName: String?,
  ): UserPasskey {
    val existingCount = userPasskeyRepository.countByUserAccountId(user.id)
    return UserPasskey().apply {
      userAccount = user
      credentialId = verified.credentialData.credentialId
      attestedCredentialData = attestedCredentialDataConverter.convert(verified.credentialData)
      signCount = verified.authenticatorData.signCount
      uvInitialized = verified.authenticatorData.isFlagUV
      backupEligible = verified.authenticatorData.isFlagBE
      backupState = verified.authenticatorData.isFlagBS
      this.transports =
        transports
          .orEmpty()
          .filter { it.length <= MAX_TRANSPORT_LENGTH }
          .take(MAX_TRANSPORTS)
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
    val lockedUser = lockUser(user)
    val passkey = userPasskeyRepository.findByIdAndUserAccountId(id, lockedUser.id) ?: throw NotFoundException()
    userPasskeyRepository.delete(passkey)
    userPasskeyRepository.flush()
    val remaining = userPasskeyRepository.countByUserAccountId(lockedUser.id)
    userAccountService.applyMfaMethodRemoved(lockedUser) { hasPasskeys = remaining > 0 }
  }

  @Transactional
  fun deleteAllForUser(user: UserAccount) {
    userPasskeyRepository.deleteAllByUserAccountId(user.id)
    challengeRepository.deleteAllByUserAccountId(user.id)
    user.hasPasskeys = false
    user.webauthnUserHandle = null
    userAccountService.save(user)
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
    if (userHandle != null && !userHandle.contentEquals(user.webauthnUserHandle)) {
      throw AuthenticationException(Message.INVALID_PASSKEY)
    }

    val credentialRecord = credentialRecord(passkey)
    verifying({ AuthenticationException(Message.INVALID_PASSKEY) }) {
      webAuthnManager.verify(
        authenticationRequest(credentialId, userHandle, response),
        authenticationParameters(serverProperty(relyingParty, challenge), credentialRecord, credentialId),
      )
    }

    passkey.signCount = credentialRecord.counter
    passkey.backupState = credentialRecord.isBackedUp ?: passkey.backupState
    passkey.uvInitialized = credentialRecord.isUvInitialized ?: passkey.uvInitialized
    passkey.lastUsedAt = currentDateProvider.date
    userPasskeyRepository.save(passkey)
  }

  private fun credentialRecord(passkey: UserPasskey): CredentialRecordImpl {
    val attestationStatement: AttestationStatement? = null
    val authenticatorExtensions: RegistrationAuthenticatorExtensions? = null
    val clientData: CollectedClientData? = null
    val clientExtensions: AuthenticationExtensionsClientOutputs<RegistrationExtensionClientOutput>? = null
    val transports: Set<AuthenticatorTransport>? = null
    return CredentialRecordImpl(
      attestationStatement,
      passkey.uvInitialized,
      passkey.backupEligible,
      passkey.backupState,
      passkey.signCount,
      attestedCredentialDataConverter.convert(passkey.attestedCredentialData),
      authenticatorExtensions,
      clientData,
      clientExtensions,
      transports,
    )
  }

  private fun authenticationRequest(
    credentialId: ByteArray,
    userHandle: ByteArray?,
    response: PasskeyAssertionResponseDto,
  ): AuthenticationRequest =
    AuthenticationRequest(
      credentialId,
      userHandle,
      response.authenticatorData.fromBase64Url(),
      response.clientDataJSON.fromBase64Url(),
      response.signature.fromBase64Url(),
    )

  private fun authenticationParameters(
    serverProperty: ServerProperty,
    credentialRecord: CredentialRecordImpl,
    allowedCredentialId: ByteArray,
  ): AuthenticationParameters =
    AuthenticationParameters(
      serverProperty,
      credentialRecord,
      listOf(allowedCredentialId),
      USER_VERIFICATION_REQUIRED,
      USER_PRESENCE_REQUIRED,
    )

  private fun registrationParameters(serverProperty: ServerProperty): RegistrationParameters =
    RegistrationParameters(
      serverProperty,
      SUPPORTED_ALGORITHMS.map { PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, it) },
      USER_VERIFICATION_REQUIRED,
      USER_PRESENCE_REQUIRED,
    )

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

  /**
   * Runs in its own transaction: if the caller's transaction rolled the deletion back after a failed verification,
   * the challenge would become replayable.
   */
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

  private fun getOrCreateUserHandle(lockedUser: UserAccount): ByteArray {
    lockedUser.webauthnUserHandle?.let { return it }
    val handle = ByteArray(USER_HANDLE_BYTES).also { secureRandom.nextBytes(it) }
    lockedUser.webauthnUserHandle = handle
    userAccountService.save(lockedUser)
    return handle
  }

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
    private const val USER_HANDLE_BYTES = 64
    private const val USER_VERIFICATION_REQUIRED = false
    private const val USER_PRESENCE_REQUIRED = true
    private const val PUBLIC_KEY_TYPE = "public-key"
    private const val USER_VERIFICATION = "preferred"
    private const val DEFAULT_NAME = "Passkey"
    private const val MAX_TRANSPORTS = 10
    private const val MAX_TRANSPORT_LENGTH = 32
    private val SUPPORTED_ALGORITHMS = listOf(COSEAlgorithmIdentifier.ES256, COSEAlgorithmIdentifier.RS256)
  }
}
