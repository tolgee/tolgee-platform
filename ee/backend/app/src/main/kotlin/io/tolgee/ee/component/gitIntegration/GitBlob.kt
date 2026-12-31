package io.tolgee.ee.component.gitIntegration

import java.security.MessageDigest

/** A file in an answer that holds many. [text] is null for a file the provider does not send as text. */
class GitBlob(
  private val text: String?,
  private val sha: String,
) {
  /**
   * Null when the text is not exactly what Git stores: a provider converts the encoding of a file
   * or cuts a long one without saying so.
   */
  fun exactText(): String? = text?.takeIf { shaOf(it.toByteArray()) == sha }

  private fun shaOf(content: ByteArray): String {
    val header = "blob ${content.size}\u0000".toByteArray()
    return MessageDigest.getInstance("SHA-1").digest(header + content).toHexString()
  }
}
