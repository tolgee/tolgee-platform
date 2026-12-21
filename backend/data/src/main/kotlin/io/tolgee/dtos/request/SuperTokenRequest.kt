package io.tolgee.dtos.request

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import jakarta.validation.Valid

data class SuperTokenRequest(
  @Schema(description = "Has to be provided when TOTP enabled")
  var otp: String? = null,
  @Schema(description = "Has to be provided when TOTP not enabled")
  var password: String? = null,
  @field:Valid
  @Schema(description = "Passkey assertion, accepted instead of otp or password when the user has a passkey")
  var passkey: PasskeyAssertionDto? = null,
)
