package io.tolgee.api

interface IMfa {
  val totpKey: ByteArray?
  val hasPasskeys: Boolean
}

val IMfa.isTotpEnabled: Boolean
  get() = this.totpKey?.isNotEmpty() ?: false

val IMfa.isMfaEnabled: Boolean
  get() = isTotpEnabled || hasPasskeys
