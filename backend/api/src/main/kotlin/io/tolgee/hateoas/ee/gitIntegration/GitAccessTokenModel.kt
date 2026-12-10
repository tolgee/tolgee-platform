package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema

class GitAccessTokenModel(
  val id: Long,
  @Schema(description = "The name the token has at the provider", example = "tolgee-bot")
  val name: String,
  @Schema(description = "When the token expires, in milliseconds since the epoch. Null when it does not expire.")
  val expiresAt: Long?,
  @Schema(description = "The address of the provider's instance", example = "https://gitlab.com")
  val url: String,
)
