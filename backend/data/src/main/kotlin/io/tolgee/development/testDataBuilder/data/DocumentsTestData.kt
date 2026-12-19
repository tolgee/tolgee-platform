package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.document.Document
import io.tolgee.model.document.ProjectType

class DocumentsTestData : BaseTestData() {
  lateinit var document: Document
  lateinit var otherDocument: Document

  init {
    root.apply {
      projectBuilder.apply {
        self.type = ProjectType.DOCUMENTS
        addCzech()
        val keys =
          listOf("doc_c", "doc_a", "doc_b", "doc_other").map { keyName ->
            addKey { name = keyName }.build { addTranslation("en", "Text of $keyName") }.self
          }
        document =
          addDocument { name = "agreement.docx" }
            .build {
              addSegment(keys[0], 0, "heading1")
              addSegment(keys[1], 1)
              addSegment(keys[2], 2)
            }.self
        otherDocument =
          addDocument { name = "other.docx" }
            .build { addSegment(keys[3], 0) }
            .self
      }
    }
  }
}
