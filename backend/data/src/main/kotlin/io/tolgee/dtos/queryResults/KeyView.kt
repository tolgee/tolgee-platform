package io.tolgee.dtos.queryResults

import io.tolgee.model.key.KeyUsageContextItem

data class KeyView(
  val id: Long,
  val name: String,
  val namespace: String?,
  val description: String?,
  val custom: Any?,
  val branch: String?,
  val maxCharLimit: Int? = null,
  val usageContext: List<KeyUsageContextItem>? = null,
)
