package io.tolgee.dtos.security

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty

class LoginRequest {
  @field:NotBlank
  var username: String = ""

  @field:NotEmpty
  var password: String = ""

  @Schema(description = "TOTP code or recovery code, required when MFA is enabled and no passkey assertion is sent")
  var otp: String? = null

  @field:Valid
  @Schema(description = "Passkey assertion usable as the second factor instead of otp")
  var passkey: PasskeyAssertionDto? = null
}
