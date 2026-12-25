package io.tolgee.ee.component.gitIntegration

import java.security.MessageDigest

/** The id Git gives a file with this content, as `git hash-object` prints it. */
fun gitSha(content: String): String {
  val bytes = content.toByteArray()
  val digest = MessageDigest.getInstance("SHA-1").digest("blob ${bytes.size}\u0000".toByteArray() + bytes)
  return digest.joinToString("") { "%02x".format(it) }
}
