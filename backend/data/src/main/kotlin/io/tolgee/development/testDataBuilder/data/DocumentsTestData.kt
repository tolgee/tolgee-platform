package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.document.Document
import io.tolgee.model.document.ProjectType
import io.tolgee.model.enums.Scope

class DocumentsTestData : BaseTestData() {
  lateinit var document: Document
  lateinit var otherDocument: Document
  val keysCreator = root.addUserAccount { username = "keysCreator" }.self
  val keysViewer = root.addUserAccount { username = "keysViewer" }.self
  val documentEditor = root.addUserAccount { username = "documentEditor" }.self
  val englishViewer = root.addUserAccount { username = "englishViewer" }.self

  init {
    root.apply {
      projectBuilder.apply {
        self.type = ProjectType.DOCUMENTS
        addPermission {
          user = keysCreator
          scopes = arrayOf(Scope.KEYS_VIEW, Scope.KEYS_CREATE, Scope.TRANSLATIONS_EDIT)
        }
        addPermission {
          user = documentEditor
          scopes = arrayOf(Scope.KEYS_VIEW, Scope.KEYS_CREATE, Scope.KEYS_DELETE, Scope.TRANSLATIONS_EDIT)
        }
        addPermission {
          user = keysViewer
          scopes = arrayOf(Scope.KEYS_VIEW)
        }
        addPermission {
          user = englishViewer
          scopes = arrayOf(Scope.KEYS_VIEW, Scope.TRANSLATIONS_VIEW)
          viewLanguages = mutableSetOf(englishLanguage)
        }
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

  fun asStringsProject() {
    projectBuilder.self.type = ProjectType.STRINGS
  }

  fun addProtectedDefaultBranch() {
    projectBuilder.self.useBranching = true
    projectBuilder.addBranch {
      name = "main"
      project = projectBuilder.self
      isDefault = true
      isProtected = true
    }
  }
}
