package io.tolgee.development.testDataBuilder.data

class McpLinguistTestData(
  userName: String = "linguist_user",
  projectName: String = "linguist_project",
) : BaseTestData(userName, projectName) {
  init {
    projectBuilder.addKey { name = "greeting" }.build { addTranslation("en", "Hello") }
  }
}
