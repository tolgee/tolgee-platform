package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.document.ProjectType
import io.tolgee.model.enums.Scope

class DocumentsE2eTestData : BaseTestData("documents_e2e_user", "Documents project") {
  init {
    projectBuilder.self.type = ProjectType.DOCUMENTS
    projectBuilder.addCzech()
    projectBuilder.addGerman()
    val editor = root.addUserAccount { username = "documents_e2e_editor" }.self
    projectBuilder.addPermission {
      user = editor
      scopes = arrayOf(Scope.KEYS_VIEW, Scope.KEYS_CREATE, Scope.TRANSLATIONS_EDIT)
    }
  }
}
