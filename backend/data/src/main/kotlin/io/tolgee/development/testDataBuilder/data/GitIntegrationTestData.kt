package io.tolgee.development.testDataBuilder.data

import io.tolgee.formats.ExportFormat

class GitIntegrationTestData : BaseTestData() {
  val organizationBuilder = userAccountBuilder.defaultOrganizationBuilder

  val availableRepository =
    organizationBuilder.addGitAvailableRepository {
      installationId = INSTALLATION_ID
      repositoryId = 1001
      fullName = "acme/app"
      defaultBranch = "main"
      addedBy = user
    }

  val otherAvailableRepository =
    organizationBuilder.addGitAvailableRepository {
      installationId = INSTALLATION_ID
      repositoryId = 1002
      fullName = "acme/web"
      defaultBranch = "main"
      addedBy = user
    }

  init {
    projectBuilder.addCzech()
  }

  val helloKey =
    projectBuilder.addKey("hello").apply {
      addTranslation("en", "Hello")
      addTranslation("cs", "Ahoj")
    }

  init {
    projectBuilder.addKey("cart.items").apply {
      addTranslation("en", "Items")
      addTranslation("cs", "Položky")
    }
  }

  val connection =
    projectBuilder.addGitRepositoryConnection {
      installationId = INSTALLATION_ID
      repositoryId = availableRepository.self.repositoryId
      repositoryFullName = "acme/app"
      commitMessage = "i18n: update translations"
      format = ExportFormat.JSON
      fileStructureTemplate = "i18n/{languageTag}.json"
    }

  val branchMapping =
    connection.addBranch {
      gitBranch = "main"
    }

  companion object {
    const val INSTALLATION_ID = 77L
  }
}
