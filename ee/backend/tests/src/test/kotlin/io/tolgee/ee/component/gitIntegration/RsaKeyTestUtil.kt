package io.tolgee.ee.component.gitIntegration

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.util.Base64

object RsaKeyTestUtil {
  // A 2048-bit PKCS#8 key starts with a fixed 26-byte wrapper around the PKCS#1 key.
  private const val PKCS8_WRAPPER_LENGTH = 26

  fun generate(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

  fun pkcs8Pem(keyPair: KeyPair) = pem("PRIVATE KEY", keyPair.private.encoded)

  fun pkcs1Pem(keyPair: KeyPair): String {
    val encoded = keyPair.private.encoded
    return pem("RSA PRIVATE KEY", encoded.copyOfRange(PKCS8_WRAPPER_LENGTH, encoded.size))
  }

  private fun pem(
    label: String,
    der: ByteArray,
  ): String {
    val body = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(der)
    return "-----BEGIN $label-----\n$body\n-----END $label-----\n"
  }
}
