package io.tolgee.ee.component.gitIntegration

import java.io.ByteArrayOutputStream
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/**
 * Reads an RSA private key in PEM form. GitHub hands out PKCS#1 keys ("BEGIN RSA PRIVATE KEY"),
 * which the JDK cannot read, so those are wrapped into PKCS#8 first.
 */
object RsaPrivateKeyReader {
  private const val PKCS1_LABEL = "BEGIN RSA PRIVATE KEY"
  private const val SEQUENCE = 0x30
  private const val OCTET_STRING = 0x04
  private val VERSION_ZERO = bytes(0x02, 0x01, 0x00)
  private val RSA_ALGORITHM =
    bytes(0x30, 0x0D, 0x06, 0x09, 0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x01, 0x01, 0x05, 0x00)

  fun read(pem: String): PrivateKey {
    try {
      val der = decode(pem)
      val pkcs8 = toPkcs8(pem, der)
      return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(pkcs8))
    } catch (e: GeneralSecurityException) {
      throw invalid()
    } catch (e: IllegalArgumentException) {
      throw invalid()
    }
  }

  private fun toPkcs8(
    pem: String,
    der: ByteArray,
  ): ByteArray {
    if (PKCS1_LABEL !in pem) return der
    return tagged(SEQUENCE, VERSION_ZERO + RSA_ALGORITHM + tagged(OCTET_STRING, der))
  }

  private fun decode(pem: String): ByteArray {
    val body =
      pem
        .replace("\\n", "\n")
        .lines()
        .filterNot { it.startsWith("-----") }
        .joinToString("") { it.trim() }
    if (body.isEmpty()) throw invalid()
    return Base64.getDecoder().decode(body)
  }

  private fun tagged(
    tag: Int,
    content: ByteArray,
  ): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(tag)
    out.write(derLength(content.size))
    out.write(content)
    return out.toByteArray()
  }

  private fun derLength(length: Int): ByteArray {
    if (length < 0x80) return bytes(length)
    val significant =
      generateSequence(length) { it shr 8 }
        .takeWhile { it > 0 }
        .map { it and 0xFF }
        .toList()
        .reversed()
    return bytes(0x80 or significant.size) + significant.map { it.toByte() }.toByteArray()
  }

  private fun bytes(vararg values: Int) = values.map { it.toByte() }.toByteArray()

  // The cause is dropped on purpose: its message can quote the key material.
  private fun invalid() = IllegalArgumentException("The private key is not a valid RSA key in PEM format")
}
