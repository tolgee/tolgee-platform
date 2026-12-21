package io.tolgee.unit

import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.fixtures.undecodableImageBytes
import io.tolgee.util.ImageConverter
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.imageio.ImageIO

class ImageConverterValidationTest {
  @Test
  fun `throws FILE_NOT_IMAGE when the image stream throws IOException`() {
    val throwing =
      object : InputStream() {
        override fun read(): Int = throw IOException("boom")
      }
    val converter = ImageConverter(throwing)
    assertThrows<ValidationException> { converter.originalDimension }
  }

  @Test
  fun `throws FILE_NOT_IMAGE when reading fails with an unchecked exception`() {
    val throwing =
      object : InputStream() {
        override fun read(): Int = throw ArithmeticException("/ by zero")
      }
    val converter = ImageConverter(throwing)
    assertThrows<ValidationException> { converter.originalDimension }
  }

  @Test
  fun `degenerate aspect does not produce a zero dimension`() {
    val converter = ImageConverter(ByteArrayInputStream(pngBytes(50_000, 1)))
    assertDoesNotThrow { converter.getThumbnail() }
  }

  private fun pngBytes(
    width: Int,
    height: Int,
  ): ByteArray {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val outputStream = ByteArrayOutputStream()
    ImageIO.write(image, "png", outputStream)
    return outputStream.toByteArray()
  }
}
