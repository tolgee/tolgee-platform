package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.document.ProjectType

class DocumentsE2eTestData : BaseTestData("documents_e2e_user", "Documents project") {
  init {
    projectBuilder.self.type = ProjectType.DOCUMENTS
    projectBuilder.addCzech()
    projectBuilder.addGerman()
  }
}
