package io.tolgee.ee.service.document

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.docx.DocxExternalContent
import io.tolgee.formats.docx.DocxSegment
import io.tolgee.formats.docx.DocxSegmenter
import io.tolgee.formats.pdf.PdfConversionException
import io.tolgee.formats.pdf.PdfToDocxConverter
import io.tolgee.model.document.DocumentFormat
import io.tolgee.model.document.ProjectType
import io.tolgee.util.Logging
import io.tolgee.util.logger
import jakarta.annotation.PreDestroy
import org.springframework.stereotype.Component
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.zip.ZipInputStream

/** Validates, converts and segments an uploaded file, outside of any transaction because this is slow. */
@Component
class DocumentUploadPreparer : Logging {
  companion object {
    const val MAX_FILE_SIZE = 50L * 1024 * 1024
    const val MAX_SEGMENTS = 20_000
    const val MAX_UNCOMPRESSED_SIZE = 200L * 1024 * 1024
    const val PDF_CONVERSION_TIMEOUT_SECONDS = 120L
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
  }

  class PreparedUpload(
    val name: String,
    val format: DocumentFormat,
    val docx: ByteArray,
    val pdf: ByteArray?,
    val segments: List<DocxSegment>,
  )

  // shortcut: two conversions at a time per instance, move to a batch job when uploads queue up
  private val pdfConversionExecutor = Executors.newFixedThreadPool(2)

  @PreDestroy
  fun shutdown() {
    pdfConversionExecutor.shutdownNow()
  }

  fun prepare(
    project: ProjectDto,
    fileName: String,
    bytes: ByteArray,
  ): PreparedUpload {
    if (project.type != ProjectType.DOCUMENTS) throw BadRequestException(Message.PROJECT_IS_NOT_DOCUMENTS_PROJECT)
    if (bytes.size > MAX_FILE_SIZE) throw BadRequestException(Message.DOCUMENT_TOO_LARGE)
    val format = formatOf(bytes)
    if (format == DocumentFormat.DOCX) {
      val segments = segment(bytes)
      return PreparedUpload(fileName, format, withoutExternalContent(bytes), null, segments)
    }
    val docx = convertPdf(bytes)
    return PreparedUpload(fileName, format, docx, bytes, segment(docx))
  }

  private fun formatOf(bytes: ByteArray): DocumentFormat {
    if (bytes.startsWith(ZIP_MAGIC)) return DocumentFormat.DOCX
    // the PDF spec allows junk before the header within the first 1024 bytes
    val head = String(bytes, 0, minOf(bytes.size, 1024), Charsets.ISO_8859_1)
    if (head.contains("%PDF-")) return DocumentFormat.PDF
    throw BadRequestException(Message.UNSUPPORTED_DOCUMENT_FORMAT)
  }

  private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
    size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

  private fun convertPdf(pdf: ByteArray): ByteArray {
    val conversion = pdfConversionExecutor.submit<ByteArray> { PdfToDocxConverter.convert(pdf.inputStream()) }
    try {
      return conversion.get(PDF_CONVERSION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    } catch (e: TimeoutException) {
      conversion.cancel(true)
      throw BadRequestException(Message.DOCUMENT_CONVERSION_TIMEOUT)
    } catch (e: ExecutionException) {
      val cause = e.cause
      if (cause is PdfConversionException) throw BadRequestException(pdfConversionMessage(cause.reason))
      logger.info("Cannot convert uploaded PDF", cause)
      throw BadRequestException(Message.INVALID_DOCUMENT)
    }
  }

  private fun pdfConversionMessage(reason: PdfConversionException.Reason): Message =
    when (reason) {
      PdfConversionException.Reason.INVALID_PDF -> Message.INVALID_DOCUMENT
      PdfConversionException.Reason.ENCRYPTED -> Message.DOCUMENT_ENCRYPTED
      PdfConversionException.Reason.NO_TEXT_LAYER -> Message.PDF_HAS_NO_TEXT_LAYER
      PdfConversionException.Reason.TOO_LARGE -> Message.DOCUMENT_TOO_LARGE
    }

  private fun segment(docx: ByteArray): List<DocxSegment> {
    if (uncompressedSizeExceeds(docx, MAX_UNCOMPRESSED_SIZE)) throw BadRequestException(Message.DOCUMENT_TOO_LARGE)
    val segments =
      try {
        DocxSegmenter.segment(docx.inputStream())
      } catch (e: Exception) {
        logger.info("Cannot read uploaded document", e)
        throw BadRequestException(Message.INVALID_DOCUMENT)
      }
    if (segments.isEmpty()) throw BadRequestException(Message.DOCUMENT_HAS_NO_TEXT)
    if (segments.size > MAX_SEGMENTS) throw BadRequestException(Message.DOCUMENT_HAS_TOO_MANY_SEGMENTS)
    return segments
  }

  // shortcut: covers the link types LibreOffice is known to follow, deny Gotenberg egress in production as well
  private fun withoutExternalContent(docx: ByteArray): ByteArray =
    try {
      DocxExternalContent.remove(docx)
    } catch (e: Exception) {
      logger.info("Cannot read uploaded document", e)
      throw BadRequestException(Message.INVALID_DOCUMENT)
    }

  // POI holds every inflated entry in memory, so a small zip of many highly compressed entries exhausts the heap
  private fun uncompressedSizeExceeds(
    zip: ByteArray,
    limit: Long,
  ): Boolean {
    var total = 0L
    val buffer = ByteArray(64 * 1024)
    try {
      ZipInputStream(zip.inputStream()).use { stream ->
        while (stream.nextEntry != null) {
          while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return true
          }
        }
      }
    } catch (e: IOException) {
      return false
    }
    return false
  }
}
