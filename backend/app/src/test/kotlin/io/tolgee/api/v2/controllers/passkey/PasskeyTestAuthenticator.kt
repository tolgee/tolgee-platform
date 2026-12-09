package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.converter.util.ObjectConverter
import com.webauthn4j.data.PublicKeyCredentialCreationOptions
import com.webauthn4j.data.PublicKeyCredentialRequestOptions
import com.webauthn4j.data.client.Origin
import com.webauthn4j.test.authenticator.webauthn.PackedAuthenticator
import com.webauthn4j.test.authenticator.webauthn.WebAuthnAuthenticatorAdaptor
import com.webauthn4j.test.client.ClientPlatform
import java.util.Base64

interface PasskeyAuthenticator {
  fun create(optionsJson: String): Map<String, Any?>

  fun get(optionsJson: String): Map<String, Any?>
}

class PasskeyTestAuthenticator(
  origin: String = DEFAULT_ORIGIN,
) : PasskeyAuthenticator {
  private val objectConverter = ObjectConverter()
  val authenticator = PackedAuthenticator()
  val clientPlatform = ClientPlatform(Origin(origin), WebAuthnAuthenticatorAdaptor(authenticator))

  override fun create(optionsJson: String): Map<String, Any?> {
    val options =
      objectConverter.jsonConverter.readValue(optionsJson, PublicKeyCredentialCreationOptions::class.java)!!
    val credential = clientPlatform.create(options)
    val id = credential.rawId.toBase64Url()
    return mapOf(
      "id" to id,
      "rawId" to id,
      "type" to "public-key",
      "authenticatorAttachment" to "platform",
      "clientExtensionResults" to emptyMap<String, Any>(),
      "response" to
        mapOf(
          "clientDataJSON" to credential.response!!.clientDataJSON.toBase64Url(),
          "attestationObject" to credential.response!!.attestationObject.toBase64Url(),
          "transports" to listOf("internal", "hybrid"),
        ),
    )
  }

  override fun get(optionsJson: String): Map<String, Any?> {
    val options =
      objectConverter.jsonConverter.readValue(optionsJson, PublicKeyCredentialRequestOptions::class.java)!!
    val credential = clientPlatform.get(options)
    val id = credential.rawId.toBase64Url()
    val response = credential.response!!
    return mapOf(
      "id" to id,
      "rawId" to id,
      "type" to "public-key",
      "clientExtensionResults" to emptyMap<String, Any>(),
      "response" to
        mapOf(
          "clientDataJSON" to response.clientDataJSON.toBase64Url(),
          "authenticatorData" to response.authenticatorData.toBase64Url(),
          "signature" to response.signature.toBase64Url(),
          "userHandle" to response.userHandle?.toBase64Url(),
        ),
    )
  }

  private fun ByteArray.toBase64Url(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

  companion object {
    const val DEFAULT_ORIGIN = "https://dummy-url.com"
    private const val AUTHENTICATOR_DATA_FLAGS_INDEX = 32
    private const val FLAG_UV = 0x04

    fun isUserVerifiedAssertion(credential: Any?): Boolean {
      val response = (credential as Map<*, *>)["response"] as Map<*, *>
      val authenticatorData = Base64.getUrlDecoder().decode(response["authenticatorData"] as String)
      return authenticatorData[AUTHENTICATOR_DATA_FLAGS_INDEX].toInt() and FLAG_UV != 0
    }
  }
}
