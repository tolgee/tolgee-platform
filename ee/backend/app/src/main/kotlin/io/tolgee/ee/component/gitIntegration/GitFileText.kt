package io.tolgee.ee.component.gitIntegration

import java.nio.ByteBuffer

object GitFileText {
  private const val BYTE_ORDER_MARK = "﻿"
  private val UTF_16_MARKS =
    mapOf(
      listOf(0xFF.toByte(), 0xFE.toByte()) to Charsets.UTF_16LE,
      listOf(0xFE.toByte(), 0xFF.toByte()) to Charsets.UTF_16BE,
    )

  /**
   * UTF-8, or UTF-16 for a file that starts with its byte order mark, as older `.strings` files do.
   * Throws [java.nio.charset.CharacterCodingException] for bytes that are neither.
   */
  fun decode(bytes: ByteArray): String {
    val utf16 = UTF_16_MARKS.entries.firstOrNull { (mark, _) -> bytes.take(mark.size) == mark }?.value
    val text = (utf16 ?: Charsets.UTF_8).newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    if (utf16 == null) return text
    return text.removePrefix(BYTE_ORDER_MARK)
  }
}
