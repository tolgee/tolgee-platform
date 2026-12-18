package io.tolgee.ee.data.branching

import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.key.Key

data class KeySignature(
  val namespace: String?,
  val name: String,
)

val Key.signature get() = KeySignature(namespace?.name, name)

val KeySnapshot.signature get() = KeySignature(namespace, name)
