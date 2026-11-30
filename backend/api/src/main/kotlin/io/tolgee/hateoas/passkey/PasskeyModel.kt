package io.tolgee.hateoas.passkey

import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation
import java.util.Date

@Relation(collectionRelation = "passkeys", itemRelation = "passkey")
data class PasskeyModel(
  val id: Long,
  val name: String,
  val createdAt: Date?,
  val lastUsedAt: Date?,
  val backedUp: Boolean,
) : RepresentationModel<PasskeyModel>()
