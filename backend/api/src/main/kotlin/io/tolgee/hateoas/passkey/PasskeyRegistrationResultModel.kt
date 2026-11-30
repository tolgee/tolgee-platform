package io.tolgee.hateoas.passkey

import io.swagger.v3.oas.annotations.media.Schema

data class PasskeyRegistrationResultModel(
  val passkey: PasskeyModel,
  @Schema(
    description =
      "Recovery codes, returned only when this passkey turned multi-factor authentication on. " +
        "Show them to the user, they are not returned again.",
  )
  val recoveryCodes: List<String>?,
  @Schema(description = "Fresh super JWT. Replace the stored token with it, older sessions may have been revoked.")
  val accessToken: String,
)
