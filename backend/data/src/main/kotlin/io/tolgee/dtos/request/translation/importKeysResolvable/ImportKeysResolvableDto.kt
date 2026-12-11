package io.tolgee.dtos.request.translation.importKeysResolvable

import jakarta.validation.Valid
import org.springframework.validation.annotation.Validated

@Validated
data class ImportKeysResolvableDto(
  @field:Valid
  val keys: List<ImportKeysResolvableItemDto> = listOf(),
)
