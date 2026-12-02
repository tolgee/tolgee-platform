package io.tolgee.ee.component.gitIntegration

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.security.KeyPair
import java.security.PrivateKey
import java.security.Signature

class RsaPrivateKeyReaderTest {
  private val keyPair = RsaKeyTestUtil.generate()

  @Test
  fun `reads a PKCS8 key`() {
    assertSignsFor(RsaPrivateKeyReader.read(RsaKeyTestUtil.pkcs8Pem(keyPair)), keyPair)
  }

  @Test
  fun `reads a PKCS1 key, the form GitHub hands out`() {
    assertSignsFor(RsaPrivateKeyReader.read(RsaKeyTestUtil.pkcs1Pem(keyPair)), keyPair)
  }

  @Test
  fun `reads a key pasted on one line with escaped newlines`() {
    val oneLine = RsaKeyTestUtil.pkcs1Pem(keyPair).replace("\n", "\\n")
    assertSignsFor(RsaPrivateKeyReader.read(oneLine), keyPair)
  }

  @Test
  fun `refuses text that is not a key and does not repeat it`() {
    listOf("not a key", "-----BEGIN RSA PRIVATE KEY-----\nAAAA\n-----END RSA PRIVATE KEY-----").forEach { text ->
      assertThatThrownBy { RsaPrivateKeyReader.read(text) }
        .isInstanceOf(IllegalArgumentException::class.java)
        .hasMessageNotContaining("AAAA")
        .hasMessageNotContaining("not a key")
    }
  }

  private fun assertSignsFor(
    privateKey: PrivateKey,
    keyPair: KeyPair,
  ) {
    val data = "data".toByteArray()
    val signature =
      Signature
        .getInstance("SHA256withRSA")
        .apply { initSign(privateKey) }
        .apply { update(data) }
        .sign()
    val verifier = Signature.getInstance("SHA256withRSA").apply { initVerify(keyPair.public) }.apply { update(data) }
    assertThat(verifier.verify(signature)).isTrue()
  }
}
