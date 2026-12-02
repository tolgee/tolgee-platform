package io.tolgee.development.testDataBuilder.data

import io.tolgee.formats.ExportFormat
import io.tolgee.model.enums.ProjectPermissionType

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

  val otherOrganizationUserBuilder = root.addUserAccount { username = "git_other_organization_user" }

  /** Belongs to another organization, so the project must not be able to connect it. */
  val foreignAvailableRepository =
    otherOrganizationUserBuilder.defaultOrganizationBuilder.addGitAvailableRepository {
      installationId = 88
      repositoryId = 2001
      fullName = "other/secret"
      defaultBranch = "main"
    }

  val translator =
    root
      .addUserAccount { username = "git_translator" }
      .also { translatorBuilder ->
        projectBuilder.addPermission {
          user = translatorBuilder.self
          type = ProjectPermissionType.TRANSLATE
        }
      }.self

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
