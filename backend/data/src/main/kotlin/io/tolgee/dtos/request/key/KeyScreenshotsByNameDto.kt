package io.tolgee.dtos.request.key

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank

data class KeyScreenshotsByNameDto(
  @field:NotBlank
  val keyName: String = "",
  val namespace: String? = null,
  @field:Valid
  val screenshots: List<KeyScreenshotDto> = listOf(),
)
