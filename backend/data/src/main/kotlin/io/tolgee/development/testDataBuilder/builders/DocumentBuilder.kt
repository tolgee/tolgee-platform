package io.tolgee.development.testDataBuilder.builders

import io.tolgee.model.document.Document
import io.tolgee.model.document.DocumentFormat
import io.tolgee.model.document.DocumentSegment
import io.tolgee.model.key.Key

class DocumentBuilder(
  val projectBuilder: ProjectBuilder,
) : BaseEntityDataBuilder<Document, DocumentBuilder>() {
  override var self: Document =
    Document(
      project = projectBuilder.self,
      name = "document.docx",
      format = DocumentFormat.DOCX,
      storedFileName = "document.docx",
    )

  val segments = mutableListOf<DocumentSegment>()

  fun addSegment(
    key: Key,
    position: Int,
    blockType: String = "paragraph",
  ) {
    segments += DocumentSegment(document = self, key = key, position = position, blockType = blockType)
  }
}
