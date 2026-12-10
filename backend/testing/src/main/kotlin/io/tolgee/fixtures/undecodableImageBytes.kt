package io.tolgee.fixtures

/** No image magic header, so `ImageIO.read` returns null. A truncated known header makes a reader throw instead. */
val undecodableImageBytes: ByteArray = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
