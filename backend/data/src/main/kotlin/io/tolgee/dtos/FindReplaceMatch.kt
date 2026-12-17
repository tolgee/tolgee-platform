package io.tolgee.dtos

data class FindReplaceMatch(
  val keyId: Long,
  val keyName: String,
  val keyNamespace: String?,
  val text: String?,
)
