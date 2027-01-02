package io.tolgee.dtos.response

data class TotpSetupResponse(
  val totpKey: String,
  val setupToken: String,
)
