package io.tolgee.dtos.security.passkey

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyAttestationResponseDto(
  @field:NotBlank
  @get:JsonProperty("clientDataJSON")
  @param:JsonProperty("clientDataJSON")
  @Schema(description = "Base64url encoded clientDataJSON")
  val clientDataJSON: String = "",
  @field:NotBlank
  @Schema(description = "Base64url encoded attestation object")
  val attestationObject: String = "",
  @Schema(description = "Result of AuthenticatorAttestationResponse.getTransports()")
  val transports: List<String>? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyRegistrationCredentialDto(
  @field:NotBlank
  @Schema(description = "Base64url encoded credential id")
  val id: String = "",
  val rawId: String? = null,
  val type: String? = null,
  @field:NotNull
  @field:Valid
  val response: PasskeyAttestationResponseDto? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyAssertionResponseDto(
  @field:NotBlank
  @get:JsonProperty("clientDataJSON")
  @param:JsonProperty("clientDataJSON")
  @Schema(description = "Base64url encoded clientDataJSON")
  val clientDataJSON: String = "",
  @field:NotBlank
  @Schema(description = "Base64url encoded authenticator data")
  val authenticatorData: String = "",
  @field:NotBlank
  @Schema(description = "Base64url encoded signature")
  val signature: String = "",
  @Schema(description = "Base64url encoded user handle")
  val userHandle: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyAssertionCredentialDto(
  @field:NotBlank
  @Schema(description = "Base64url encoded credential id")
  val id: String = "",
  val rawId: String? = null,
  val type: String? = null,
  @field:NotNull
  @field:Valid
  val response: PasskeyAssertionResponseDto? = null,
)

data class PasskeyAssertionDto(
  @field:NotBlank
  @Schema(description = "The challengeId returned together with the authentication options")
  val challengeId: String = "",
  @field:NotNull
  @field:Valid
  @Schema(description = "The PublicKeyCredential returned by navigator.credentials.get(), serialized with toJSON()")
  val credential: PasskeyAssertionCredentialDto? = null,
)

data class PasskeyRegistrationRequestDto(
  @field:NotBlank
  @Schema(description = "The challengeId returned together with the registration options")
  val challengeId: String = "",
  @field:NotNull
  @field:Valid
  @Schema(description = "The PublicKeyCredential returned by navigator.credentials.create(), serialized with toJSON()")
  val credential: PasskeyRegistrationCredentialDto? = null,
  @field:Size(max = PASSKEY_NAME_MAX_LENGTH)
  val name: String? = null,
)

data class PasskeyRenameRequestDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_NAME_MAX_LENGTH)
  val name: String = "",
)

data class PasskeyLoginOptionsRequestDto(
  @field:NotBlank
  val username: String = "",
  @field:NotBlank
  val password: String = "",
)

const val PASSKEY_NAME_MAX_LENGTH = 100
