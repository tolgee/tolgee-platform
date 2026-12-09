package io.tolgee.dtos.security.passkey

import io.swagger.v3.oas.annotations.media.Schema

data class PasskeyRegistrationOptionsModel(
  @Schema(description = "Opaque id of the single-use challenge, send it back with the created credential")
  val challengeId: String,
  @Schema(
    description = "PublicKeyCredentialCreationOptionsJSON, pass to PublicKeyCredential.parseCreationOptionsFromJSON()",
  )
  val options: PublicKeyCredentialCreationOptionsJson,
)

data class PasskeyAuthenticationOptionsModel(
  @Schema(description = "Opaque id of the single-use challenge, send it back with the assertion")
  val challengeId: String,
  @Schema(
    description = "PublicKeyCredentialRequestOptionsJSON, pass to PublicKeyCredential.parseRequestOptionsFromJSON()",
  )
  val options: PublicKeyCredentialRequestOptionsJson,
)

data class PublicKeyCredentialCreationOptionsJson(
  val challenge: String,
  val rp: RelyingPartyJson,
  val user: UserEntityJson,
  val pubKeyCredParams: List<PubKeyCredParamJson>,
  val timeout: Long,
  val excludeCredentials: List<CredentialDescriptorJson>,
  val authenticatorSelection: AuthenticatorSelectionJson,
  val attestation: String,
)

data class PublicKeyCredentialRequestOptionsJson(
  val challenge: String,
  val rpId: String,
  val timeout: Long,
  val allowCredentials: List<CredentialDescriptorJson>,
  val userVerification: String,
)

data class RelyingPartyJson(
  val id: String,
  val name: String,
)

data class UserEntityJson(
  val id: String,
  val name: String,
  val displayName: String,
)

data class PubKeyCredParamJson(
  val type: String,
  val alg: Long,
)

data class CredentialDescriptorJson(
  val type: String,
  val id: String,
  val transports: List<String>,
)

data class AuthenticatorSelectionJson(
  val residentKey: String,
  val requireResidentKey: Boolean,
  val userVerification: String,
)
