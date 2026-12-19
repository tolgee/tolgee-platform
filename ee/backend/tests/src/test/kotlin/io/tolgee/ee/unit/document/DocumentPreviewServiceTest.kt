package io.tolgee.ee.unit.document

import io.tolgee.ee.service.document.DocumentPreviewService
import io.tolgee.ee.service.document.DocumentService
import io.tolgee.ee.service.document.GotenbergClient
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.ByteArrayOutputStream

class DocumentPreviewServiceTest {
  private val documentService = mock<DocumentService>()
  private val gotenbergClient = mock<GotenbergClient> { on { convertDocxToPdf(any()) } doReturn blankPdf() }
  private val service = DocumentPreviewService(documentService, gotenbergClient)

  @Test
  fun `page of an unchanged document comes from the cache without rebuilding the DOCX`() {
    whenever(documentService.revision(1, 2, "cs")).thenReturn("2:1:cs:0:null")
    whenever(
      documentService.rebuild(1, 2, "cs"),
    ).thenReturn(DocumentService.RebuiltDocument(mock(), ByteArray(0), "", emptyList()))

    service.pagePng(1, 2, "cs", 0)
    service.pagePng(1, 2, "cs", 0)
    verify(documentService, times(1)).rebuild(1, 2, "cs")

    whenever(documentService.revision(1, 2, "cs")).thenReturn("2:1:cs:1:123")
    service.pagePng(1, 2, "cs", 0)
    verify(documentService, times(2)).rebuild(1, 2, "cs")
  }

  private fun blankPdf(): ByteArray =
    PDDocument().use { document ->
      document.addPage(PDPage())
      ByteArrayOutputStream().also { document.save(it) }.toByteArray()
    }
}
