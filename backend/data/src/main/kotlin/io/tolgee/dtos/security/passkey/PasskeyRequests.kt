package io.tolgee.dtos.security.passkey

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyAttestationResponseDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_CLIENT_DATA_MAX_LENGTH)
  @get:JsonProperty("clientDataJSON")
  @param:JsonProperty("clientDataJSON")
  @Schema(description = "Base64url encoded clientDataJSON")
  val clientDataJSON: String = "",
  @field:NotBlank
  @field:Size(max = PASSKEY_ATTESTATION_OBJECT_MAX_LENGTH)
  @Schema(description = "Base64url encoded attestation object")
  val attestationObject: String = "",
  @field:Size(max = PASSKEY_TRANSPORTS_MAX_COUNT)
  @Schema(description = "Result of AuthenticatorAttestationResponse.getTransports()")
  val transports: List<String?>? = null,
) {
  @JsonIgnore
  @Schema(hidden = true)
  @AssertTrue
  fun isEveryTransportValid(): Boolean =
    transports.orEmpty().all { it != null && it.length <= PASSKEY_TRANSPORT_MAX_LENGTH }
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyRegistrationCredentialDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_CREDENTIAL_ID_MAX_LENGTH)
  @Schema(description = "Base64url encoded credential id")
  val id: String = "",
  @field:Size(max = PASSKEY_CREDENTIAL_ID_MAX_LENGTH)
  val rawId: String? = null,
  @field:Size(max = PASSKEY_CREDENTIAL_TYPE_MAX_LENGTH)
  val type: String? = null,
  @field:NotNull
  @field:Valid
  val response: PasskeyAttestationResponseDto? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyAssertionResponseDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_CLIENT_DATA_MAX_LENGTH)
  @get:JsonProperty("clientDataJSON")
  @param:JsonProperty("clientDataJSON")
  @Schema(description = "Base64url encoded clientDataJSON")
  val clientDataJSON: String = "",
  @field:NotBlank
  @field:Size(max = PASSKEY_AUTHENTICATOR_DATA_MAX_LENGTH)
  @Schema(description = "Base64url encoded authenticator data")
  val authenticatorData: String = "",
  @field:NotBlank
  @field:Size(max = PASSKEY_SIGNATURE_MAX_LENGTH)
  @Schema(description = "Base64url encoded signature")
  val signature: String = "",
  @field:Size(max = PASSKEY_USER_HANDLE_MAX_LENGTH)
  @Schema(description = "Base64url encoded user handle")
  val userHandle: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PasskeyAssertionCredentialDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_CREDENTIAL_ID_MAX_LENGTH)
  @Schema(description = "Base64url encoded credential id")
  val id: String = "",
  @field:Size(max = PASSKEY_CREDENTIAL_ID_MAX_LENGTH)
  val rawId: String? = null,
  @field:Size(max = PASSKEY_CREDENTIAL_TYPE_MAX_LENGTH)
  val type: String? = null,
  @field:NotNull
  @field:Valid
  val response: PasskeyAssertionResponseDto? = null,
)

data class PasskeyAssertionDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_CHALLENGE_ID_MAX_LENGTH)
  @Schema(description = "The challengeId returned together with the authentication options")
  val challengeId: String = "",
  @field:NotNull
  @field:Valid
  @Schema(description = "The PublicKeyCredential returned by navigator.credentials.get(), serialized with toJSON()")
  val credential: PasskeyAssertionCredentialDto? = null,
)

data class PasskeyRegistrationRequestDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_CHALLENGE_ID_MAX_LENGTH)
  @Schema(description = "The challengeId returned together with the registration options")
  val challengeId: String = "",
  @field:NotNull
  @field:Valid
  @Schema(description = "The PublicKeyCredential returned by navigator.credentials.create(), serialized with toJSON()")
  val credential: PasskeyRegistrationCredentialDto? = null,
  @field:Size(max = PASSKEY_NAME_MAX_LENGTH)
  val name: String? = null,
)

data class PasskeyRegistrationOptionsRequestDto(
  @field:Size(max = PASSKEY_PROOF_PASSWORD_MAX_LENGTH)
  @Schema(
    description = "Current password, required unless an assertion of one of the user's passkeys is sent as `passkey`",
  )
  val password: String? = null,
  @field:Size(max = PASSKEY_PROOF_OTP_MAX_LENGTH)
  @Schema(description = "TOTP code, required with the password when TOTP is enabled. Recovery codes are not accepted.")
  val otp: String? = null,
  @field:Valid
  val passkey: PasskeyAssertionDto? = null,
)

data class PasskeyRenameRequestDto(
  @field:NotBlank
  @field:Size(max = PASSKEY_NAME_MAX_LENGTH)
  val name: String = "",
)

enum class PasskeyPromptTrigger {
  SIGN_IN,
  STEP_UP,
}

data class PasskeyPromptSkippedRequestDto(
  @field:NotNull
  @Schema(description = "The occasion on which the user declined the offer to add a passkey")
  val trigger: PasskeyPromptTrigger? = null,
)

const val PASSKEY_NAME_MAX_LENGTH = 100
const val PASSKEY_CHALLENGE_ID_MAX_LENGTH = 36
const val PASSKEY_CREDENTIAL_ID_MAX_LENGTH = 1400
const val PASSKEY_CREDENTIAL_TYPE_MAX_LENGTH = 32
const val PASSKEY_USER_HANDLE_MAX_LENGTH = 200
const val PASSKEY_CLIENT_DATA_MAX_LENGTH = 8192
const val PASSKEY_AUTHENTICATOR_DATA_MAX_LENGTH = 4096
const val PASSKEY_SIGNATURE_MAX_LENGTH = 4096
const val PASSKEY_ATTESTATION_OBJECT_MAX_LENGTH = 88_000
const val PASSKEY_TRANSPORTS_MAX_COUNT = 10
const val PASSKEY_TRANSPORT_MAX_LENGTH = 32
const val PASSKEY_PROOF_PASSWORD_MAX_LENGTH = 1000
const val PASSKEY_PROOF_OTP_MAX_LENGTH = 50
