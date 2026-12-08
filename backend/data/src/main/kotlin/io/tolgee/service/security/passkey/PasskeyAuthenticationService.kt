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
import io.tolgee.service.security.UserCredentialsService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PasskeyAuthenticationService(
  private val userPasskeyRepository: UserPasskeyRepository,
  private val challengeService: WebauthnChallengeService,
  private val verifier: WebauthnVerifier,
  private val relyingPartyProvider: PasskeyRelyingPartyProvider,
  private val currentDateProvider: CurrentDateProvider,
  private val userCredentialsService: UserCredentialsService,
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
      userPasskeyRepository.lockByCredentialIdAndUserAccountId(parsed.credentialId, user.id)
        ?: throw AuthenticationException(Message.PASSKEY_NOT_FOUND)
    if (parsed.userHandle != null && !parsed.userHandle.contentEquals(user.webauthnUserHandle)) {
      throw AuthenticationException(Message.INVALID_PASSKEY)
    }
    recordUse(passkey, verifier.verifyAssertion(relyingParty, challenge, passkey, parsed))
  }

  /**
   * The account state is checked only after the assertion is verified, so it is not revealed to somebody who
   * does not hold the passkey.
   */
  @Transactional
  fun verifyLoginAssertion(assertion: PasskeyAssertionDto): UserAccount {
    val relyingParty = findRelyingPartyForAssertion()
    val challenge =
      challengeService.consume(null, assertion.challengeId, WebauthnChallengeType.LOGIN)
        ?: throw AuthenticationException(Message.PASSKEY_CHALLENGE_EXPIRED)
    val parsed = verifier.parseAssertion(assertion)
    val passkey =
      userPasskeyRepository.lockByCredentialIdOfActiveUser(parsed.credentialId)
        ?: throw AuthenticationException(Message.PASSKEY_NOT_FOUND)
    val user = passkey.userAccount
    val storedUserHandle = user.webauthnUserHandle ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    if (parsed.userHandle == null || !parsed.userHandle.contentEquals(storedUserHandle)) {
      throw AuthenticationException(Message.INVALID_PASSKEY)
    }
    val verified = verifier.verifyAssertion(relyingParty, challenge, passkey, parsed)
    userCredentialsService.checkCanSignInWithoutPassword(user)
    recordUse(passkey, verified)
    return user
  }

  private fun findRelyingPartyForAssertion(): PasskeyRelyingParty =
    relyingPartyProvider.find() ?: throw AuthenticationException(Message.PASSKEYS_NOT_AVAILABLE)

  private fun recordUse(
    passkey: UserPasskey,
    verified: VerifiedAssertion,
  ) {
    passkey.signCount = verified.signCount
    passkey.backupState = verified.backupState ?: passkey.backupState
    passkey.uvInitialized = verified.uvInitialized ?: passkey.uvInitialized
    passkey.lastUsedAt = currentDateProvider.date
    userPasskeyRepository.save(passkey)
  }
}
