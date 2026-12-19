package io.tolgee.formats.pdf

import org.apache.pdfbox.Loader
import org.apache.pdfbox.io.MemoryUsageSetting
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException
import java.io.IOException
import java.io.InputStream

/**
 * Converts a text PDF into an editable DOCX whose paragraphs are real paragraphs (not one text box per line),
 * so each of them can become a translation key.
 *
 * Runs synchronously and checks the thread's interrupt flag between pages, so callers can enforce a timeout
 * by running it on a worker thread and interrupting it.
 */
object PdfToDocxConverter {
  const val MAX_INPUT_BYTES = 100 * 1024 * 1024
  const val MAX_PAGES = 500
  private const val MAX_MAIN_MEMORY_BYTES = 64L * 1024 * 1024

  /** @throws PdfConversionException when the input is not a convertible PDF */
  fun convert(pdf: InputStream): ByteArray {
    val bytes = pdf.readNBytes(MAX_INPUT_BYTES + 1)
    if (bytes.size > MAX_INPUT_BYTES) {
      throw PdfConversionException(
        PdfConversionException.Reason.TOO_LARGE,
        "The PDF is larger than $MAX_INPUT_BYTES bytes",
      )
    }
    load(bytes).use { document ->
      if (document.numberOfPages > MAX_PAGES) {
        throw PdfConversionException(PdfConversionException.Reason.TOO_LARGE, "The PDF has more than $MAX_PAGES pages")
      }
      val pages = readContent(document)
      return DocxWriter.write(PdfLayoutAnalyzer.analyze(pages, PageRegionRenderer(document)))
    }
  }

  private fun load(bytes: ByteArray): PDDocument {
    try {
      return Loader.loadPDF(bytes, "", null, null, MemoryUsageSetting.setupMixed(MAX_MAIN_MEMORY_BYTES).streamCache)
    } catch (e: InvalidPasswordException) {
      throw PdfConversionException(PdfConversionException.Reason.ENCRYPTED, "The PDF is password protected", e)
    } catch (e: IOException) {
      throw PdfConversionException(PdfConversionException.Reason.INVALID_PDF, "The file is not a readable PDF", e)
    }
  }

  private fun readContent(document: PDDocument): List<PageContent> {
    try {
      return PdfContentReader.read(document)
    } catch (e: IOException) {
      throw PdfConversionException(PdfConversionException.Reason.INVALID_PDF, "The PDF content cannot be read", e)
    }
  }
}
