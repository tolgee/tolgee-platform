package io.tolgee.development.testDataBuilder.data

import io.tolgee.formats.ExportFormat
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.gitIntegration.GitPushSchedule

class GitIntegrationTestData : BaseTestData() {
  val organizationBuilder = userAccountBuilder.defaultOrganizationBuilder

  val availableRepository =
    organizationBuilder.addGitAvailableRepository {
      installationId = INSTALLATION_ID
      repositoryId = 1001
      fullName = "tolgee/app"
      defaultBranch = "main"
      addedBy = user
    }

  val otherAvailableRepository =
    organizationBuilder.addGitAvailableRepository {
      installationId = INSTALLATION_ID
      repositoryId = 1002
      fullName = "tolgee/web"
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

  /** Manages the project and has never been to GitHub. */
  val manager =
    root
      .addUserAccount { username = "git_manager" }
      .also { managerBuilder ->
        projectBuilder.addPermission {
          user = managerBuilder.self
          type = ProjectPermissionType.MANAGE
        }
      }.self

  /** May push, but not connect or disconnect. */
  val pusher =
    root
      .addUserAccount { username = "git_pusher" }
      .also { pusherBuilder ->
        projectBuilder.addPermission {
          user = pusherBuilder.self
          type = null
          scopes = arrayOf(Scope.GIT_PUSH)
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
      repositoryFullName = "tolgee/app"
      commitMessage = "i18n: update translations"
      format = ExportFormat.JSON
      fileStructureTemplate = "i18n/{languageTag}.json"
    }

  val branchMapping =
    connection.addBranch {
      gitBranch = "main"
    }

  fun setSchedule(schedule: GitPushSchedule) {
    connection.self.pushSchedule = schedule
  }

  /** More repositories of the same project, each with its `main` branch and an automatic rhythm. */
  fun addConnections(count: Int) =
    (1..count).map { index ->
      projectBuilder
        .addGitRepositoryConnection {
          installationId = INSTALLATION_ID
          repositoryId = 3000L + index
          repositoryFullName = "tolgee/repo-$index"
          commitMessage = "i18n: update translations"
          format = ExportFormat.JSON
          fileStructureTemplate = "i18n/{languageTag}.json"
          pushSchedule = GitPushSchedule.QUIET
        }.addBranch { gitBranch = "main" }
    }

  /** A project of the other organization that is connected to the same repository as [connection]. */
  fun addConnectionOfOtherOrganization() =
    root
      .addProject {
        name = "Other organization's project"
        organizationOwner = otherOrganizationUserBuilder.defaultOrganizationBuilder.self
      }.addGitRepositoryConnection {
        installationId = 55
        repositoryId = availableRepository.self.repositoryId
        repositoryFullName = "tolgee/app"
        commitMessage = "i18n: update translations"
        format = ExportFormat.JSON
        fileStructureTemplate = "i18n/{languageTag}.json"
        pushSchedule = GitPushSchedule.QUIET
      }

  fun addLanguageWithPathInTag() {
    projectBuilder.addLanguage {
      name = "Path"
      tag = PATH_LANGUAGE_TAG
    }
    helloKey.addTranslation(PATH_LANGUAGE_TAG, "outside")
  }

  fun addArrayKeys() {
    projectBuilder.addKey("steps[0]").addTranslation("en", "One")
    projectBuilder.addKey("steps[1]").addTranslation("en", "Two")
  }

  companion object {
    const val PATH_LANGUAGE_TAG = "../package"
    const val INSTALLATION_ID = 77L
  }
}
