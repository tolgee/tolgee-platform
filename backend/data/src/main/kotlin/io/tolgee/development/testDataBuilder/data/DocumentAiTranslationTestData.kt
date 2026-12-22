package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.document.Document
import io.tolgee.model.document.ProjectType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key

class DocumentAiTranslationTestData : BaseTestData() {
  lateinit var document: Document
  val keys = mutableListOf<Key>()
  val keysCreator = root.addUserAccount { username = "keysCreator" }.self

  init {
    root.apply {
      projectBuilder.apply {
        self.type = ProjectType.DOCUMENTS
        addPermission {
          user = keysCreator
          scopes = arrayOf(Scope.KEYS_VIEW, Scope.KEYS_CREATE, Scope.TRANSLATIONS_EDIT)
        }
        addCzech()
        addGerman()
        val paragraphs =
          listOf(
            "Non-disclosure agreement",
            "The <b1>parties</b1> agree{c1}.",
            "Second paragraph.",
            "Unreviewed paragraph.",
            "Reviewed paragraph.",
            "Last paragraph.",
          )
        paragraphs.forEachIndexed { index, text ->
          keys +=
            addKey { name = "doc_$index" }
              .build {
                addTranslation("en", text)
                if (index == 3) addTranslation("cs", "Stará verze.")
                if (index == 4) addTranslation("cs", "Zkontrolováno.").self.state = TranslationState.REVIEWED
              }.self
        }
        document =
          addDocument { name = "nda.docx" }
            .build { keys.forEachIndexed { index, key -> addSegment(key, index) } }
            .self
      }
    }
  }
}
