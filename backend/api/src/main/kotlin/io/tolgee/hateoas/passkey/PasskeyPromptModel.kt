package io.tolgee.hateoas.passkey

import io.swagger.v3.oas.annotations.media.Schema

data class PasskeyPromptModel(
  @Schema(description = "Whether to offer adding a passkey after the user signed in with their password")
  val signIn: Boolean,
  @Schema(
    description = "Whether to offer adding a passkey after the user confirmed a sensitive operation without a passkey",
  )
  val stepUp: Boolean,
)
