package io.tolgee.util

import io.tolgee.constants.Message
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.BadRequestException
import java.awt.AlphaComposite
import java.awt.Dimension
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.ImageWriteParam
import javax.imageio.ImageWriter
import javax.imageio.stream.ImageInputStream
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

abstract class ImageProcessor(
  protected val imageStream: InputStream,
) : Closeable {
  private var imageInput: ImageInputStream? = null
  private var imageReader: ImageReader? = null

  private val reader: ImageReader by lazy {
    closingOnFailure {
      val stream = ImageIO.createImageInputStream(imageStream) ?: throw ValidationException(Message.FILE_NOT_IMAGE)
      imageInput = stream
      val readers = ImageIO.getImageReaders(stream)
      if (!readers.hasNext()) throw ValidationException(Message.FILE_NOT_IMAGE)
      readers.next().also {
        imageReader = it
        if (it.formatName.lowercase() !in SUPPORTED_FORMATS) throw ValidationException(Message.FILE_NOT_IMAGE)
        it.setInput(stream, false, true)
      }
    }
  }

  val originalDimension: Dimension by lazy {
    closingOnFailure {
      val dimension = Dimension(reader.getWidth(0), reader.getHeight(0))
      val sideTooLong = dimension.width > MAX_SOURCE_SIDE || dimension.height > MAX_SOURCE_SIDE
      if (sideTooLong || dimension.width.toLong() * dimension.height > MAX_SOURCE_PIXELS) {
        throw BadRequestException(Message.IMAGE_TOO_LARGE)
      }
      dimension
    }
  }

  val targetDimension: Dimension by lazy {
    val width = originalDimension.width
    val height = originalDimension.height
    if (width.toLong() * height <= MAX_STORED_PIXELS) return@lazy Dimension(width, height)
    Dimension(
      floor(sqrt(MAX_STORED_PIXELS.toDouble() * width / height)).toInt(),
      floor(sqrt(MAX_STORED_PIXELS.toDouble() * height / width)).toInt(),
    )
  }

  /** The decoded image; when it is over [MAX_DECODED_PIXELS], already scaled down to [targetDimension]. */
  protected val sourceBufferedImage: BufferedImage by lazy {
    val pixels = originalDimension.width.toLong() * originalDimension.height
    val decoded =
      closingOnFailure {
        if (pixels > MAX_DECODED_PIXELS) return@closingOnFailure readScaledInStrips()
        reader.read(0)
      }
    close()
    decoded
  }

  private fun readScaledInStrips(): BufferedImage {
    val source = originalDimension
    val target = targetDimension
    val stripCount = ceil(source.height.toDouble() * source.width / MAX_DECODED_PIXELS).toInt()
    val stripTops = (0..stripCount).map { target.height * it / stripCount }
    val sourceTops = stripTops.map { (it.toLong() * source.height / target.height).toInt() }
    val stripHeight = sourceTops.zipWithNext { top, bottom -> bottom - top }.max()
    val strip = reader.getImageTypes(0).next().createBufferedImage(source.width, stripHeight)
    val imageType = if (strip.colorModel.hasAlpha()) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB
    val scaled = BufferedImage(target.width, target.height, imageType)
    val graphics = scaled.createGraphics()
    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    for (i in 0 until stripCount) {
      val rows = sourceTops[i + 1] - sourceTops[i]
      val params = reader.defaultReadParam
      params.sourceRegion = Rectangle(0, sourceTops[i], source.width, rows)
      params.destination = strip
      strip.clear()
      reader.read(0, params)
      graphics.drawImage(strip, 0, stripTops[i], target.width, stripTops[i + 1], 0, 0, source.width, rows, null)
    }
    graphics.dispose()
    return scaled
  }

  // A truncated image leaves rows unwritten, which would otherwise repeat the previous strip.
  private fun BufferedImage.clear() {
    val graphics = createGraphics()
    graphics.composite = AlphaComposite.Clear
    graphics.fillRect(0, 0, width, height)
    graphics.dispose()
  }

  // Image readers throw unchecked exceptions on malformed bytes.
  private fun <T> closingOnFailure(read: () -> T): T {
    var succeeded = false
    try {
      return read().also { succeeded = true }
    } catch (e: ValidationException) {
      throw e
    } catch (e: BadRequestException) {
      throw e
    } catch (e: IOException) {
      throw ValidationException(Message.FILE_NOT_IMAGE)
    } catch (e: RuntimeException) {
      throw ValidationException(Message.FILE_NOT_IMAGE)
    } finally {
      if (!succeeded) close()
    }
  }

  override fun close() {
    imageReader?.dispose()
    imageReader = null
    imageInput?.close()
    imageInput = null
  }

  protected fun writeImage(
    bufferedImage: BufferedImage,
    compressionQuality: Float,
  ): ByteArrayOutputStream {
    val imageWriter = getWriter()
    val writerParams = getWriterParams(imageWriter, compressionQuality)
    val outputStream = ByteArrayOutputStream()
    val imageOutputStream = ImageIO.createImageOutputStream(outputStream)
    imageWriter.output = imageOutputStream
    imageWriter.write(null, IIOImage(bufferedImage, null, null), writerParams)
    outputStream.close()
    imageOutputStream.close()
    imageWriter.dispose()
    return outputStream
  }

  protected fun getWriterParams(
    writer: ImageWriter,
    compressionQuality: Float,
  ): ImageWriteParam? {
    val writerParams = writer.defaultWriteParam
    if (compressionQuality > 0) {
      writerParams.compressionMode = ImageWriteParam.MODE_EXPLICIT
      writerParams.compressionQuality = compressionQuality
    }
    return writerParams
  }

  protected fun getWriter() = ImageIO.getImageWritersByFormatName("png").next() as ImageWriter

  companion object {
    const val MAX_STORED_PIXELS = 3_000_000
    const val MAX_DECODED_PIXELS = 12_000_000
    const val MAX_SOURCE_SIDE = 50_000
    const val MAX_SOURCE_PIXELS = 100_000_000L
    private val SUPPORTED_FORMATS = setOf("png", "jpeg", "gif")
  }
}
