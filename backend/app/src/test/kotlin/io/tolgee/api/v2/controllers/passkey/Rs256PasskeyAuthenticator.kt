package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.converter.AttestationObjectConverter
import com.webauthn4j.converter.AuthenticatorDataConverter
import com.webauthn4j.converter.util.ObjectConverter
import com.webauthn4j.data.PublicKeyCredentialCreationOptions
import com.webauthn4j.data.PublicKeyCredentialRequestOptions
import com.webauthn4j.data.attestation.AttestationObject
import com.webauthn4j.data.attestation.authenticator.AAGUID
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData
import com.webauthn4j.data.attestation.authenticator.RSACOSEKey
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier
import com.webauthn4j.data.attestation.statement.NoneAttestationStatement
import com.webauthn4j.data.client.challenge.Challenge
import com.webauthn4j.data.extension.authenticator.AuthenticationExtensionAuthenticatorOutput
import com.webauthn4j.data.extension.authenticator.RegistrationExtensionAuthenticatorOutput
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import kotlin.experimental.or

/**
 * The webauthn4j-test emulator refuses RS256 in pubKeyCredParams (WebAuthnModelAuthenticator.isCapableOfHandling),
 * so the credential is built by hand, the way Windows Hello answers: an RSA key with a "none" attestation.
 */
class Rs256PasskeyAuthenticator(
  private val origin: String = PasskeyTestAuthenticator.DEFAULT_ORIGIN,
) : PasskeyAuthenticator {
  private val objectConverter = ObjectConverter()
  private val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(RSA_KEY_BITS) }.generateKeyPair()
  private val credentialId = ByteArray(CREDENTIAL_ID_BYTES).also { SecureRandom().nextBytes(it) }
  private var userHandle: ByteArray? = null
  private var signCount = 0L

  override fun create(optionsJson: String): Map<String, Any?> {
    val options =
      objectConverter.jsonConverter.readValue(optionsJson, PublicKeyCredentialCreationOptions::class.java)!!
    check(options.pubKeyCredParams.any { it.alg == COSEAlgorithmIdentifier.RS256 }) { "RS256 is not offered" }
    userHandle = options.user.id
    val authenticatorData =
      AuthenticatorData<RegistrationExtensionAuthenticatorOutput>(
        sha256(options.rp.id!!.toByteArray()),
        AuthenticatorData.BIT_UP or AuthenticatorData.BIT_UV or AuthenticatorData.BIT_AT,
        ++signCount,
        AttestedCredentialData(
          AAGUID.ZERO,
          credentialId,
          RSACOSEKey.create(keyPair.public as RSAPublicKey, COSEAlgorithmIdentifier.RS256),
        ),
      )
    val attestationObject = AttestationObject(authenticatorData, NoneAttestationStatement())
    return credential(
      "authenticatorAttachment" to "platform",
      "response" to
        mapOf(
          "clientDataJSON" to clientDataJson("webauthn.create", options.challenge).toBase64Url(),
          "attestationObject" to
            AttestationObjectConverter(objectConverter).convertToBytes(attestationObject).toBase64Url(),
          "transports" to listOf("internal"),
        ),
    )
  }

  override fun get(optionsJson: String): Map<String, Any?> {
    val options =
      objectConverter.jsonConverter.readValue(optionsJson, PublicKeyCredentialRequestOptions::class.java)!!
    val authenticatorData =
      AuthenticatorDataConverter(objectConverter).convert(
        AuthenticatorData<AuthenticationExtensionAuthenticatorOutput>(
          sha256(options.rpId!!.toByteArray()),
          AuthenticatorData.BIT_UP or AuthenticatorData.BIT_UV,
          ++signCount,
        ),
      )
    val clientDataJson = clientDataJson("webauthn.get", options.challenge)
    return credential(
      "response" to
        mapOf(
          "clientDataJSON" to clientDataJson.toBase64Url(),
          "authenticatorData" to authenticatorData.toBase64Url(),
          "signature" to sign(authenticatorData + sha256(clientDataJson)).toBase64Url(),
          "userHandle" to userHandle?.toBase64Url(),
        ),
    )
  }

  private fun credential(vararg fields: Pair<String, Any?>): Map<String, Any?> {
    val id = credentialId.toBase64Url()
    return mapOf(
      "id" to id,
      "rawId" to id,
      "type" to "public-key",
      "clientExtensionResults" to emptyMap<String, Any>(),
      *fields,
    )
  }

  private fun clientDataJson(
    type: String,
    challenge: Challenge,
  ): ByteArray =
    objectConverter.jsonConverter
      .writeValueAsString(
        mapOf(
          "type" to type,
          "challenge" to challenge.value.toBase64Url(),
          "origin" to origin,
          "crossOrigin" to false,
        ),
      ).toByteArray()

  private fun sign(data: ByteArray): ByteArray =
    Signature.getInstance("SHA256withRSA").run {
      initSign(keyPair.private)
      update(data)
      sign()
    }

  private fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

  private fun ByteArray.toBase64Url(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

  companion object {
    private const val RSA_KEY_BITS = 2048
    private const val CREDENTIAL_ID_BYTES = 32
  }
}
