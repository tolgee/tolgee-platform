package io.tolgee.ee.service.document

import com.github.benmanes.caffeine.cache.Caffeine
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.escaping.IcuUnescaper
import io.tolgee.formats.pdf.PdfPagePreview
import org.springframework.stereotype.Service

@Service
class DocumentPreviewService(
  private val documentService: DocumentService,
  private val gotenbergClient: GotenbergClient,
) {
  companion object {
    const val PAGE_DPI = 150f
    private val TAG = Regex("""</?[a-z]+\d+>""")
    private val PLACEHOLDER = Regex("""\{\s*[a-z]+\d+\s*}""")
  }

  class Preview(
    val revision: String,
    val pages: List<PdfPagePreview.Page>,
    val boxes: List<Pair<Long, PdfPagePreview.Box>>,
  )

  // shortcut: in-memory per instance, move to the shared cache when running more replicas matters
  private val pdfCache =
    Caffeine
      .newBuilder()
      .maximumWeight(200L * 1024 * 1024)
      .weigher<String, ByteArray> { _, pdf -> pdf.size }
      .build<String, ByteArray>()

  private val previewCache =
    Caffeine
      .newBuilder()
      .maximumSize(1000)
      .build<String, Preview>()

  fun exportPdf(
    projectId: Long,
    documentId: Long,
    languageTag: String,
  ): ByteArray = renderPdf(documentService.rebuild(projectId, documentId, languageTag))

  fun preview(
    projectId: Long,
    documentId: Long,
    languageTag: String,
  ): Preview =
    previewCache.get(documentService.revision(projectId, documentId, languageTag)) {
      val rebuilt = documentService.rebuild(projectId, documentId, languageTag)
      val pdf = renderPdf(rebuilt)
      val boxes = PdfPagePreview.findBoxes(pdf, rebuilt.segmentTexts.map { plainText(it.second) })
      Preview(
        revision = rebuilt.revision,
        pages = PdfPagePreview.pages(pdf),
        boxes = rebuilt.segmentTexts.zip(boxes).mapNotNull { (segment, box) -> box?.let { segment.first to it } },
      )
    }

  fun pagePng(
    projectId: Long,
    documentId: Long,
    languageTag: String,
    pageIndex: Int,
  ): ByteArray {
    val revision = documentService.revision(projectId, documentId, languageTag)
    val pdf =
      pdfCache.get(revision) {
        gotenbergClient.convertDocxToPdf(documentService.rebuild(projectId, documentId, languageTag).docx)
      }
    return PdfPagePreview.renderPng(pdf, pageIndex, PAGE_DPI) ?: throw NotFoundException()
  }

  private fun renderPdf(rebuilt: DocumentService.RebuiltDocument): ByteArray =
    pdfCache.get(rebuilt.revision) { gotenbergClient.convertDocxToPdf(rebuilt.docx) }

  private fun plainText(segmentText: String): String =
    IcuUnescaper(segmentText.replace(TAG, "").replace(PLACEHOLDER, " ")).unescaped
}
