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
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.dtos.security.passkey.PasskeyAssertionResponseDto
import io.tolgee.dtos.security.passkey.PasskeyAttestationResponseDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.passkey.UserPasskey
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.stereotype.Component

private typealias RegistrationAuthenticatorExtensions =
  AuthenticationExtensionsAuthenticatorOutputs<RegistrationExtensionAuthenticatorOutput>

class VerifiedRegistration(
  val authenticatorData: AuthenticatorData<RegistrationExtensionAuthenticatorOutput>,
  val credentialData: AttestedCredentialData,
)

class ParsedAssertion(
  val credentialId: ByteArray,
  val userHandle: ByteArray?,
  val response: PasskeyAssertionResponseDto,
)

class VerifiedAssertion(
  val signCount: Long,
  val backupState: Boolean?,
  val uvInitialized: Boolean?,
)

@Component
class WebauthnVerifier : Logging {
  private val objectConverter = ObjectConverter()
  private val webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager(objectConverter)
  private val attestedCredentialDataConverter = AttestedCredentialDataConverter(objectConverter)

  fun verifyRegistration(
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
            response.transports?.filterNotNull()?.toSet(),
          ),
          registrationParameters(serverProperty(relyingParty, challenge)),
        )
      val authenticatorData = registrationData.attestationObject!!.authenticatorData
      VerifiedRegistration(authenticatorData, authenticatorData.attestedCredentialData!!)
    }

  fun serialize(credentialData: AttestedCredentialData): ByteArray =
    attestedCredentialDataConverter.convert(credentialData)

  fun parseAssertion(assertion: PasskeyAssertionDto): ParsedAssertion {
    val credential = assertion.credential ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val response = credential.response ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val credentialId = credential.id.fromBase64UrlOrNull() ?: throw AuthenticationException(Message.INVALID_PASSKEY)
    val userHandle = response.userHandle?.takeIf { it.isNotEmpty() }?.fromBase64UrlOrNull()
    return ParsedAssertion(credentialId, userHandle, response)
  }

  fun verifyAssertion(
    relyingParty: PasskeyRelyingParty,
    challenge: ByteArray,
    passkey: UserPasskey,
    parsed: ParsedAssertion,
  ): VerifiedAssertion {
    val credentialRecord = credentialRecord(passkey)
    verifying({ AuthenticationException(Message.INVALID_PASSKEY) }) {
      webAuthnManager.verify(
        authenticationRequest(parsed),
        authenticationParameters(serverProperty(relyingParty, challenge), credentialRecord, parsed.credentialId),
      )
    }
    return VerifiedAssertion(
      signCount = credentialRecord.counter,
      backupState = credentialRecord.isBackedUp,
      uvInitialized = credentialRecord.isUvInitialized,
    )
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

  private fun authenticationRequest(parsed: ParsedAssertion): AuthenticationRequest =
    AuthenticationRequest(
      parsed.credentialId,
      parsed.userHandle,
      parsed.response.authenticatorData.fromBase64Url(),
      parsed.response.clientDataJSON.fromBase64Url(),
      parsed.response.signature.fromBase64Url(),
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

  companion object {
    val SUPPORTED_ALGORITHMS = listOf(COSEAlgorithmIdentifier.ES256, COSEAlgorithmIdentifier.RS256)
    const val USER_VERIFICATION = "required"
    private const val USER_VERIFICATION_REQUIRED = true
    private const val USER_PRESENCE_REQUIRED = true
  }
}
