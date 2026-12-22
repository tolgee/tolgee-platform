package io.tolgee.ee.service.document

import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.document.Document
import io.tolgee.model.document.DocumentFormat
import org.springframework.stereotype.Service
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Service
class DocumentExportService(
  private val documentService: DocumentService,
  private val documentPreviewService: DocumentPreviewService,
  private val gotenbergClient: GotenbergClient,
) {
  companion object {
    const val MAX_ZIP_ENTRIES = 500
    const val MAX_ZIP_PDF_ENTRIES = 20
    private val UNSAFE_NAME_CHARS = Regex("""[/\\\p{Cntrl}]|\.\.""")
  }

  fun export(
    projectId: Long,
    documentId: Long,
    languageTag: String,
    format: DocumentFormat,
  ): ByteArray =
    when (format) {
      DocumentFormat.DOCX -> documentService.rebuild(projectId, documentId, languageTag).docx
      DocumentFormat.PDF -> documentPreviewService.exportPdf(projectId, documentId, languageTag)
    }

  fun checkZipExport(
    documentCount: Int,
    languageTags: Set<String>,
    formats: Set<DocumentFormat>,
  ) {
    if (documentCount * languageTags.size * formats.size > MAX_ZIP_ENTRIES) {
      throw BadRequestException(Message.DOCUMENT_EXPORT_TOO_LARGE, listOf(MAX_ZIP_ENTRIES))
    }
    if (DocumentFormat.PDF !in formats) return
    if (documentCount * languageTags.size > MAX_ZIP_PDF_ENTRIES) {
      throw BadRequestException(Message.DOCUMENT_EXPORT_TOO_LARGE, listOf(MAX_ZIP_PDF_ENTRIES))
    }
    gotenbergClient.requireConfigured()
  }

  // shortcut: PDFs are rendered by Gotenberg one after another on the shared streaming pool, so a ZIP
  // fails past roughly the 180 s async request timeout (hence MAX_ZIP_PDF_ENTRIES);
  // upgrade to a download prepared in the background when users need more
  fun writeZip(
    out: OutputStream,
    projectId: Long,
    documents: List<Document>,
    languageTags: Set<String>,
    formats: Set<DocumentFormat>,
  ) {
    val entryNames = ZipEntryNames()
    ZipOutputStream(out).use { zip ->
      languageTags.forEach { languageTag ->
        documents.forEach { document ->
          val baseName = safeBaseName(document.name)
          formats.forEach { format ->
            zip.putNextEntry(ZipEntry(entryNames.reserve(languageTag, baseName, format.name.lowercase())))
            zip.write(export(projectId, document.id, languageTag, format))
            zip.closeEntry()
          }
        }
      }
    }
  }

  private fun safeBaseName(documentName: String): String =
    documentName.substringBeforeLast('.').replace(UNSAFE_NAME_CHARS, "_").ifBlank { "document" }

  private class ZipEntryNames {
    private val usedLowercase = mutableSetOf<String>()

    fun reserve(
      folder: String,
      baseName: String,
      extension: String,
    ): String =
      generateSequence(1) { it + 1 }
        .map { number -> "$folder/$baseName${suffix(number)}.$extension" }
        .first { usedLowercase.add(it.lowercase()) }

    private fun suffix(number: Int): String {
      if (number == 1) return ""
      return " ($number)"
    }
  }
}
