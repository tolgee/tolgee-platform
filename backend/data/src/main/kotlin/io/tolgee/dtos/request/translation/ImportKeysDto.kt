package io.tolgee.dtos.request.translation

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.dtos.RelatedKeyDto
import jakarta.validation.Valid
import org.springframework.validation.annotation.Validated

@Validated
data class ImportKeysDto(
  @field:Valid
  val keys: List<ImportKeysItemDto> = listOf(),
  @Schema(
    description =
      "Groups of keys that appear together, each group listing its keys in the order they appear " +
        "(e.g. one group per screen). Stored as key context together with the keys, so the translations of the " +
        "other keys in a group are available to machine translation. Keys in different groups are not related.",
  )
  val relatedKeysInOrder: List<List<RelatedKeyDto>>? = null,
)
