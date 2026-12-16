package io.tolgee.ee.data.branching

import io.tolgee.model.key.Key

data class KeySignature(
  val namespace: String?,
  val name: String,
)

val Key.signature get() = KeySignature(namespace?.name, name)
