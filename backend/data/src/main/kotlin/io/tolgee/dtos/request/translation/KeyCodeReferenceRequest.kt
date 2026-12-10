package io.tolgee.dtos.request.translation

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.key.KeyCodeReference
import jakarta.validation.constraints.Size

class KeyCodeReferenceRequest(
  @field:Size(max = KeyCodeReference.PATH_MAX_LENGTH)
  @Schema(description = "Path to the file where the key is used", example = "src/components/Header.tsx")
  val path: String = "",
  @Schema(description = "Line number in the file where the key is used", example = "42")
  val line: Long? = null,
)
