package io.tolgee.hateoas.notification

import io.tolgee.hateoas.userAccount.SimpleUserAccountModel
import java.io.Serializable

data class LinkedCommentModel(
  val id: Long,
  val text: String,
  val keyId: Long,
  val keyName: String,
  val keyNamespace: String?,
  val languageTag: String,
  val mentionedUsers: List<SimpleUserAccountModel>,
) : Serializable
