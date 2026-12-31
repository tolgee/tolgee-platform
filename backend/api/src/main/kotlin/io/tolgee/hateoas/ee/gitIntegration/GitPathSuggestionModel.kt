package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema

class GitPathSuggestionModel(
  @Schema(example = "i18n/en.json")
  val path: String,
  val folder: Boolean,
  @Schema(description = "For a file: how many languages have a file of the same kind next to it")
  val languageCount: Int,
)
