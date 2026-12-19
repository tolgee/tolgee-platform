package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.DocumentsE2eTestData

@InternalController(["internal/e2e-data/documents"])
class DocumentsE2eDataController : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() = DocumentsE2eTestData().root
}
