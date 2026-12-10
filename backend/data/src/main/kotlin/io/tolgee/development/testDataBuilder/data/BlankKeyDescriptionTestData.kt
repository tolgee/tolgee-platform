package io.tolgee.development.testDataBuilder.data

class BlankKeyDescriptionTestData : BaseTestData() {
  init {
    projectBuilder.apply {
      addKey { name = "empty-description" }.build { setDescription("") }
      addKey { name = "whitespace-description" }.build { setDescription(" ") }
    }
  }
}
