package io.tolgee.unit

import io.tolgee.constants.Message
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.testing.assert
import io.tolgee.util.ImageConverter
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.awt.Color
import java.awt.Dimension
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

class ImageConverterTest {
  @Test
  fun `shrinks a huge image in a heap smaller than its pixels`(
    @TempDir tempDir: File,
  ) {
    val source = File(tempDir, "source.png").apply { writeBytes(solidPng(8000, 12000)) }
    val target = File(tempDir, "target.png")

    val process =
      ProcessBuilder(
        File(System.getProperty("java.home"), "bin/java").path,
        "-Xmx160m",
        "-Djava.awt.headless=true",
        ShrinkImage::class.java.name,
        source.path,
        target.path,
      ).redirectErrorStream(true).apply { environment()["CLASSPATH"] = System.getProperty("java.class.path") }.start()
    val output = process.inputStream.bufferedReader().readText()

    assertThat(process.waitFor()).describedAs(output).isEqualTo(0)
    val stored = ImageIO.read(target)
    Dimension(stored.width, stored.height).assert.isEqualTo(Dimension(1414, 2121))
  }

  object ShrinkImage {
    @JvmStatic
    fun main(args: Array<String>) {
      val shrunk = File(args[0]).inputStream().use { ImageConverter(it).getImage() }
      File(args[1]).writeBytes(shrunk.toByteArray())
    }
  }

  @Test
  fun `blends thin lines instead of dropping them when shrinking a big image`() {
    val source = BufferedImage(4000, 3500, BufferedImage.TYPE_BYTE_GRAY)
    for (y in 0 until source.height step 2) {
      source.raster.setSamples(0, y, source.width, 1, 0, IntArray(source.width) { 255 })
    }
    val png = ByteArrayOutputStream().also { ImageIO.write(source, "png", it) }.toByteArray()

    val stored = ImageIO.read(ImageConverter(png.inputStream()).getImage().toByteArray().inputStream())

    val rows = (0 until stored.height).map { Color(stored.getRGB(stored.width / 2, it)).red }
    assertThat(rows.average()).isBetween(80.0, 200.0)
  }

  @Test
  fun `keeps the vertical position of content in a big image`() {
    val source = BufferedImage(4000, 8000, BufferedImage.TYPE_BYTE_GRAY)
    source.createGraphics().apply {
      color = Color.WHITE
      fillRect(0, 6000, 4000, 2000)
      dispose()
    }
    val png = ByteArrayOutputStream().also { ImageIO.write(source, "png", it) }.toByteArray()

    val stored = ImageIO.read(ImageConverter(png.inputStream()).getImage().toByteArray().inputStream())

    val firstWhite = (0 until stored.height).first { Color(stored.getRGB(10, it)).red > 127 }
    assertThat(firstWhite.toDouble() / stored.height).isBetween(0.748, 0.752)
    Color(stored.getRGB(10, stored.height - 1)).red.assert.isGreaterThan(250)
  }

  @Test
  fun `leaves the missing part of a truncated big image blank`() {
    val source = BufferedImage(4000, 1000, BufferedImage.TYPE_BYTE_GRAY)
    source.createGraphics().apply {
      color = Color.WHITE
      fillRect(0, 0, 4000, 1000)
      dispose()
    }
    val gif = nonInterlacedGif(source)
    val declaredSize = byteArrayOf(0xA0.toByte(), 0x0F, 0xE8.toByte(), 0x03)
    (0 until 2000)
      .filter { gif.copyOfRange(it, it + 4).contentEquals(declaredSize) }
      .forEach { ByteBuffer.wrap(gif).order(ByteOrder.LITTLE_ENDIAN).putShort(it + 2, 8000) }

    val stored = ImageIO.read(ImageConverter(gif.inputStream()).getImage().toByteArray().inputStream())

    Color(stored.getRGB(10, stored.height / 16)).red.assert.isEqualTo(255)
    Color(stored.getRGB(10, stored.height * 7 / 16)).red.assert.isEqualTo(0)
  }

  @Test
  fun `rejects an image with too many pixels before decoding it`() {
    val converter = ImageConverter(solidPng(20_000, 20_000, rows = 1).inputStream())
    val exception = assertThrows<BadRequestException> { converter.originalDimension }
    exception.code.assert.isEqualTo("image_too_large")
  }

  @Test
  fun `close releases the input of a processor that never decoded`() {
    val converter = ImageConverter(solidPng(10, 10).inputStream())
    converter.originalDimension
    converter.close()
    assertThrows<Exception> { converter.getImage() }
  }

  @Test
  fun `rejects an image with one side over the limit even when the pixel count is small`() {
    val converter = ImageConverter(solidPng(100_000, 1).inputStream())
    val exception = assertThrows<BadRequestException> { converter.originalDimension }
    exception.code.assert.isEqualTo("image_too_large")
  }

  @Test
  fun `rejects an image in a format other than PNG, JPEG and GIF`() {
    listOf("tiff", "bmp").forEach { format ->
      val converter = ImageConverter(encoded(format).inputStream())
      val exception = assertThrows<ValidationException>(format) { converter.originalDimension }
      assertThat(exception.validationErrors.single().message).describedAs(format).isEqualTo(Message.FILE_NOT_IMAGE)
    }
  }

  private fun encoded(format: String): ByteArray {
    val image = BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB)
    return ByteArrayOutputStream().also { ImageIO.write(image, format, it).assert.isTrue() }.toByteArray()
  }

  private fun nonInterlacedGif(image: BufferedImage): ByteArray {
    val output = ByteArrayOutputStream()
    val writer = ImageIO.getImageWritersByFormatName("gif").next()
    val params = writer.defaultWriteParam.apply { progressiveMode = ImageWriteParam.MODE_DISABLED }
    ImageIO.createImageOutputStream(output).use {
      writer.output = it
      writer.write(null, IIOImage(image, null, null), params)
    }
    writer.dispose()
    return output.toByteArray()
  }

  private fun solidPng(
    width: Int,
    height: Int,
    rows: Int = height,
  ): ByteArray {
    val row = ByteArray(1 + width * 4) { if (it == 0) 0 else 0xFF.toByte() }
    val pixels = ByteArrayOutputStream()
    DeflaterOutputStream(pixels, Deflater(Deflater.BEST_SPEED)).use { out -> repeat(rows) { out.write(row) } }
    val header = ByteArrayOutputStream()
    DataOutputStream(header).apply {
      writeInt(width)
      writeInt(height)
      write(byteArrayOf(8, 6, 0, 0, 0))
    }
    val png = ByteArrayOutputStream()
    png.write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
    png.writeChunk("IHDR", header.toByteArray())
    png.writeChunk("IDAT", pixels.toByteArray())
    png.writeChunk("IEND", ByteArray(0))
    return png.toByteArray()
  }

  private fun ByteArrayOutputStream.writeChunk(
    type: String,
    data: ByteArray,
  ) {
    val typeBytes = type.toByteArray(Charsets.US_ASCII)
    val crc =
      CRC32().apply {
        update(typeBytes)
        update(data)
      }
    DataOutputStream(this).apply {
      writeInt(data.size)
      write(typeBytes)
      write(data)
      writeInt(crc.value.toInt())
    }
  }
}
