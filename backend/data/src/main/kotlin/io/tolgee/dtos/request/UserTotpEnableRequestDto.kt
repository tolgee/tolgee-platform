package io.tolgee.dtos.request

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@JsonIgnoreProperties(ignoreUnknown = true)
data class UserTotpEnableRequestDto(
  @field:NotBlank
  var setupToken: String = "",
  @field:NotBlank
  @field:Size(min = 6, max = 6)
  var otp: String = "",
  @field:NotBlank
  var password: String = "",
)
