package io.tolgee.service.security.passkey

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.CredentialDescriptorJson
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.dtos.security.passkey.PublicKeyCredentialRequestOptionsJson
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.UserAccount
import io.tolgee.model.passkey.UserPasskey
import io.tolgee.model.passkey.WebauthnChallenge
import io.tolgee.model.passkey.WebauthnChallengeType
import io.tolgee.repository.passkey.UserPasskeyRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PasskeyAuthenticationService(
  private val userPasskeyRepository: UserPasskeyRepository,
  private val challengeService: WebauthnChallengeService,
  private val verifier: WebauthnVerifier,
  private val relyingPartyProvider: PasskeyRelyingPartyProvider,
  private val currentDateProvider: CurrentDateProvider,
) {
  @Transactional
  fun createAuthenticationOptions(user: UserAccount): PasskeyAuthenticationOptionsModel {
    val relyingParty = relyingPartyProvider.get()
    val allowCredentials = userPasskeyRepository.findAllByUserAccountId(user.id).map { it.toCredentialDescriptor() }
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
          timeout = WebauthnChallengeService.LIFETIME_MILLIS,
          allowCredentials = allowCredentials,
          userVerification = WebauthnVerifier.USER_VERIFICATION,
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
}
