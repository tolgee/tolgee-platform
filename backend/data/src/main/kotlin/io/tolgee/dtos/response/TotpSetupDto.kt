package io.tolgee.dtos.response

data class TotpSetupDto(
  val totpKey: String,
  val setupToken: String,
)
