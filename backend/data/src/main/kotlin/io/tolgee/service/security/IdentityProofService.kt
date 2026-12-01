package io.tolgee.service.security

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator
import io.tolgee.api.isMfaEnabled
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.UserAccount
import io.tolgee.service.security.passkey.PasskeyService
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service

class IdentityProof(
  val password: String?,
  val otp: String?,
  val passkey: PasskeyAssertionDto?,
)

@Service
class IdentityProofService(
  private val passkeyService: PasskeyService,
  private val mfaService: MfaService,
  private val userAccountService: UserAccountService,
  private val passwordEncoder: PasswordEncoder,
  private val totpGenerator: TimeBasedOneTimePasswordGenerator,
) {
  fun requireStepUpProof(
    user: UserAccount,
    proof: IdentityProof,
  ) {
    val passkey = proof.passkey
    if (passkey != null) {
      passkeyService.verifyAssertion(user, passkey)
      return
    }

    if (user.isMfaEnabled) {
      mfaService.checkMfa(user, proof.otp)
      return
    }

    val password = proof.password
    if (password.isNullOrBlank() || !passwordEncoder.matches(password, user.password)) {
      throw AuthenticationException(Message.WRONG_CURRENT_PASSWORD)
    }
  }

  fun requireProofForNewLoginCredential(
    user: UserAccount,
    proof: IdentityProof,
  ) {
    val passkey = proof.passkey
    if (passkey != null) {
      requirePasskeyAssertion(user, passkey)
      return
    }
    mfaService.requireCredentials(user, proof.password.orEmpty())
    requireTotpCode(user, proof.otp)
  }

  private fun requirePasskeyAssertion(
    user: UserAccount,
    passkey: PasskeyAssertionDto,
  ) {
    try {
      passkeyService.verifyAssertion(user, passkey)
    } catch (e: AuthenticationException) {
      throw PermissionException(e.tolgeeMessage ?: Message.INVALID_PASSKEY)
    }
  }

  private fun requireTotpCode(
    user: UserAccount,
    otp: String?,
  ) {
    if (!user.isMfaEnabled) {
      return
    }

    if (otp.isNullOrEmpty()) {
      throw PermissionException(Message.MFA_ENABLED)
    }

    if (otp.length != totpGenerator.passwordLength) {
      throw PermissionException(Message.INVALID_OTP_CODE)
    }

    try {
      userAccountService.consumeTotpCode(user, otp)
    } catch (e: AuthenticationException) {
      throw PermissionException(Message.INVALID_OTP_CODE)
    }
  }
}
