package io.tolgee.formats.docx

import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.InputStream

data class DocxSegment(
  val position: Int,
  val blockType: String,
  val text: String,
  val inlineCodes: Map<String, String>,
)

object DocxSegmenter {
  fun segment(docx: InputStream): List<DocxSegment> =
    XWPFDocument(docx).use { doc ->
      DocxParagraphWalker.segments(doc).mapIndexed { position, walked ->
        DocxSegment(position, walked.blockType, walked.content.text, walked.content.inlineCodes)
      }
    }
}
