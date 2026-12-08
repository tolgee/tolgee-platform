package io.tolgee.dtos.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SetTimeZoneRequest(
  @field:NotBlank
  @field:Size(max = 64)
  @Schema(description = "IANA time zone name", example = "Europe/Prague")
  val timeZone: String = "",
  @Schema(description = "When true, the time zone is stored only if the user has none yet")
  val onlyIfEmpty: Boolean = false,
)
