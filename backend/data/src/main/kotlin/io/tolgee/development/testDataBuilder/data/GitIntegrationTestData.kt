package io.tolgee.development.testDataBuilder.data

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.builders.GitBranchMappingBuilder
import io.tolgee.development.testDataBuilder.builders.GitRepositoryConnectionBuilder
import io.tolgee.formats.ExportFormat
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushKeys
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import java.util.Date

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

  /** May push and see the translations, but not connect or disconnect. */
  val pusher =
    root
      .addUserAccount { username = "git_pusher" }
      .also { pusherBuilder ->
        projectBuilder.addPermission {
          user = pusherBuilder.self
          type = null
          scopes = arrayOf(Scope.GIT_PUSH, Scope.TRANSLATIONS_VIEW)
        }
      }.self

  /** May push, but sees no translations. */
  val pushOnly =
    root
      .addUserAccount { username = "git_push_only" }
      .also { builder ->
        projectBuilder.addPermission {
          user = builder.self
          type = null
          scopes = arrayOf(Scope.GIT_PUSH)
        }
      }.self

  /** May push and sees only the English translations. */
  val englishPusher =
    root
      .addUserAccount { username = "git_english_pusher" }
      .also { builder ->
        projectBuilder.addPermission {
          user = builder.self
          type = null
          scopes = arrayOf(Scope.GIT_PUSH, Scope.TRANSLATIONS_VIEW)
          viewLanguages = mutableSetOf(englishLanguage)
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

  lateinit var mainBranch: Branch
  lateinit var featureBranch: Branch

  /** The project uses branching: besides the default branch it has "feature", with a text of its own. */
  fun addFeatureBranch() {
    projectBuilder.self.useBranching = true
    mainBranch =
      projectBuilder
        .addBranch {
          name = "main"
          isDefault = true
        }.self
    featureBranch = projectBuilder.addBranch { name = "feature" }.self
    projectBuilder
      .addKey {
        name = "feature_text"
        branch = featureBranch
      }.addTranslation("en", "Feature text")
  }

  fun setAutoMerge() {
    branchMapping.self.pushMethod = GitPushMethod.PULL_REQUEST_AUTO_MERGE
  }

  fun setCommitMethod() {
    branchMapping.self.pushMethod = GitPushMethod.COMMIT
  }

  /** [branchMapping] was pushed when nothing remembered yet how Tolgee left the files. */
  fun setPushedBefore() {
    branchMapping.self.lastPushedAt = Date(Date().time - 3_600_000)
  }

  fun setSchedule(schedule: GitPushSchedule) {
    connection.self.pushSchedule = schedule
  }

  /** A change waits on [branchMapping]; it is pushed at [nextPushAt], if a push is planned. */
  fun setPending(
    since: Date,
    nextPushAt: Date? = null,
  ) {
    branchMapping.self.apply {
      pendingSince = since
      lastChangeAt = since
      this.nextPushAt = nextPushAt
    }
  }

  /** An automatic [connection] whose waiting change is pushed at [at]. */
  fun setDue(at: Date) {
    setSchedule(GitPushSchedule.QUIET)
    setPending(Date(at.time - 60_000), at)
  }

  /** The last push of [branchMapping] failed because the repository could not be reached. */
  fun setFailing(
    attempts: Int = 1,
    failedAt: Date? = null,
    error: Message = Message.GIT_PROVIDER_ACCESS_LOST,
  ) {
    branchMapping.self.apply {
      lastError = error
      failedAttempts = attempts
      lastFailedAt = failedAt
    }
  }

  /** The same repository and branch as [connection], connected again and never pushed. */
  lateinit var sameBranchAgain: GitBranchMappingBuilder

  fun addSameBranchAgain() {
    sameBranchAgain =
      projectBuilder
        .addGitRepositoryConnection {
          installationId = INSTALLATION_ID
          repositoryId = availableRepository.self.repositoryId
          repositoryFullName = "tolgee/app"
          commitMessage = "i18n: update translations"
          format = ExportFormat.JSON
          fileStructureTemplate = "i18n/{languageTag}.json"
        }.addBranch { gitBranch = "main" }
  }

  /**
   * More repositories of the same project, each with its `main` branch and an automatic rhythm.
   * With [dueAt] each has a waiting change that is pushed then.
   */
  fun addConnections(
    count: Int,
    dueAt: Date? = null,
  ) = (1..count).map { index ->
    projectBuilder
      .addGitRepositoryConnection {
        installationId = INSTALLATION_ID
        repositoryId = 3000L + index
        repositoryFullName = "tolgee/repo-$index"
        commitMessage = "i18n: update translations"
        format = ExportFormat.JSON
        fileStructureTemplate = "i18n/{languageTag}.json"
        pushSchedule = GitPushSchedule.QUIET
      }.addBranch {
        gitBranch = "main"
        pendingSince = dueAt?.let { Date(it.time - 60_000) }
        lastChangeAt = pendingSince
        nextPushAt = dueAt
      }
  }

  /** A GitLab access token of the project that no repository uses yet. */
  fun addGitLabToken() =
    projectBuilder.addGitAccessToken {
      provider = GitProvider.GITLAB
      baseUrl = "https://gitlab.com"
      token = GITLAB_TOKEN
      name = "tolgee-bot"
    }

  fun addSelfManagedGitLabToken() =
    projectBuilder.addGitAccessToken {
      provider = GitProvider.GITLAB
      baseUrl = "https://gitlab.example.com"
      token = "glpat-self-managed"
      name = "self-managed-bot"
    }

  /** [connection] is a GitLab repository, reached with a kept access token. */
  fun setGitLab() {
    connection.self.provider = GitProvider.GITLAB
    connection.self.accessToken = addGitLabToken().self
  }

  /** [connection] is a GitLab repository whose access token stopped working. */
  fun setGitLabFailing() {
    setGitLab()
    connection.self.accessToken!!.expiresAt = Date(1_804_809_600_000)
    setFailing()
  }

  /** A GitLab access token that belongs to a project of the other organization. */
  fun addGitLabTokenOfOtherProject() =
    root
      .addProject {
        name = "Other organization's project"
        organizationOwner = otherOrganizationUserBuilder.defaultOrganizationBuilder.self
      }.addGitAccessToken {
        provider = GitProvider.GITLAB
        baseUrl = "https://gitlab.com"
        token = "glpat-other"
        name = "other-bot"
      }

  /** A project of the other organization that is connected to the same repository as [connection]. */
  lateinit var connectionOfOtherOrganization: GitRepositoryConnectionBuilder

  fun addConnectionOfOtherOrganization() {
    connectionOfOtherOrganization =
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
  }

  /** A branch whose changes wait for the next push, and a second repository that lost access. */
  fun addBranchStates() {
    val now = Date()
    connection.self.pushSchedule = GitPushSchedule.QUIET
    branchMapping.self.apply {
      lastPushedAt = Date(now.time - 3_600_000)
      pendingSince = now
      lastChangeAt = now
      nextPushAt = Date(now.time + 660_000)
    }
    projectBuilder
      .addGitRepositoryConnection {
        installationId = INSTALLATION_ID
        repositoryId = otherAvailableRepository.self.repositoryId
        repositoryFullName = "tolgee/web"
        commitMessage = "i18n: update translations"
        format = ExportFormat.JSON
        fileStructureTemplate = "i18n/{languageTag}.json"
        pushSchedule = GitPushSchedule.HOURLY
      }.addBranch {
        gitBranch = "main"
        lastError = Message.GIT_PROVIDER_ACCESS_LOST
        lastErrorDetail = "This GitHub App installation is currently suspended."
        lastFailedAt = now
        failedAttempts = 1
      }
  }

  /** A check of [branchMapping] is planned although it has no open pull request. */
  fun setCheckDue() {
    branchMapping.self.nextCheckAt = Date()
  }

  fun addPullRequestStates() {
    val now = Date()
    branchMapping.self.apply {
      lastPushedAt = Date(now.time - 10_800_000)
      pullRequestNumber = 1
      pullRequestUrl = "https://git.example/pull/1"
      pullRequestState = GitPullRequestState.MERGED
      pullRequestMergedAt = Date(now.time - 7_200_000)
    }
    val states = listOf(GitPullRequestState.APPROVED, GitPullRequestState.PAUSED, GitPullRequestState.CLOSED)
    val branches = addConnections(states.size + 1)
    states.forEachIndexed { index, state ->
      val number = index + 2
      branches[index].self.apply {
        lastPushedAt = Date(now.time - 3_600_000)
        pullRequestNumber = number
        pullRequestUrl = "https://git.example/pull/$number"
        pullRequestChanges = 8
        pullRequestState = state
        if (state == GitPullRequestState.APPROVED) {
          pendingSince = now
          lastChangeAt = now
        }
      }
    }
    // Paused because someone changed its translation files in Git.
    branches.last().self.apply {
      lastPushedAt = Date(now.time - 3_600_000)
      changedInGit = true
    }
  }

  fun addLanguageWithPathInTag() {
    projectBuilder.addLanguage {
      name = "Path"
      tag = PATH_LANGUAGE_TAG
    }
    helloKey.addTranslation(PATH_LANGUAGE_TAG, "outside")
  }

  /**
   * Three keys that make an array in a nested file, on a [connection] that writes arrays. With
   * [notReviewedItem] every item is reviewed except the one at that index.
   */
  fun addArrayKeys(notReviewedItem: Int? = null) {
    connection.self.supportArrays = true
    listOf("One", "Two", "Three").forEachIndexed { index, text ->
      val translation = projectBuilder.addKey("steps[$index]").addTranslation("en", text).self
      if (notReviewedItem != null && index != notReviewedItem) translation.state = TranslationState.REVIEWED
    }
  }

  /** Only the "feature" branch has a key in the namespace [PATH_LANGUAGE_TAG]. */
  fun addPathNamespaceOnFeatureBranch() {
    addFeatureBranch()
    projectBuilder.addKey(PATH_LANGUAGE_TAG, "scripts.postinstall").apply {
      self.branch = featureBranch
      addTranslation("en", "outside")
    }
  }

  /** An array item so far after the others that its place cannot be kept, on a [connection] that writes arrays. */
  fun addFarArrayItem() {
    connection.self.supportArrays = true
    projectBuilder.addKey("steps[1001]").addTranslation("en", "Far")
  }

  /** A key in a namespace, so the keys of the project live in more than one. */
  fun addNamespacedKey() {
    projectBuilder.addKey("common", "title").addTranslation("en", "Title")
  }

  /** A key named `title` in the default namespace, and one in "common" that was deleted. */
  fun addTitleDeletedInOneNamespace() {
    setNamespaceFolders()
    projectBuilder.addKey("title").addTranslation("en", "Title")
    projectBuilder.addKey("common", "subtitle").addTranslation("en", "Subtitle")
    projectBuilder.addKey("common", "title").apply {
      self.deletedAt = Date()
      addTranslation("en", "Common title")
    }
  }

  /** The [connection] pushes only keys the repository's base language file already has. */
  fun setExistingKeysOnly() {
    connection.self.pushKeys = GitPushKeys.EXISTING
  }

  /** The [connection] keeps a file per namespace, in a folder per namespace. */
  fun setNamespaceFolders() {
    connection.self.fileStructureTemplate = "i18n/{namespace}/{languageTag}.json"
  }

  /** The [connection] writes i18next files, and a key has more plural forms in Czech than in English. */
  fun addI18nextPlural() {
    connection.self.format = ExportFormat.JSON_I18NEXT
    projectBuilder.addKey("item").apply {
      self.isPlural = true
      addTranslation("en", "{count, plural, one {# item} other {# items}}")
      addTranslation("cs", "{count, plural, one {# kus} few {# kusy} many {# kusu} other {# kusů}}")
    }
  }

  /** The [connection] writes Flutter ARB files. */
  fun setFlutterArb() {
    connection.self.format = ExportFormat.FLUTTER_ARB
    connection.self.structureDelimiter = null
    connection.self.fileStructureTemplate = "lib/l10n/app_{languageTag}.arb"
  }

  /** The [connection] writes Android resources. */
  fun setAndroidXml() {
    connection.self.format = ExportFormat.ANDROID_XML
    connection.self.structureDelimiter = null
    connection.self.fileStructureTemplate = "app/src/main/res/values-{androidLanguageTag}/strings.xml"
  }

  /** The [connection] writes Apple `.strings` and `.stringsdict` files. */
  fun setAppleStrings() {
    connection.self.format = ExportFormat.APPLE_STRINGS_STRINGSDICT
    connection.self.structureDelimiter = null
    connection.self.fileStructureTemplate = "ios/{languageTag}.lproj/Localizable.{extension}"
  }

  /** The [connection] writes an Apple String Catalog, one file for every language. */
  fun setXcstrings() {
    connection.self.format = ExportFormat.APPLE_XCSTRINGS
    connection.self.structureDelimiter = null
    connection.self.fileStructureTemplate = "App/Localizable.xcstrings"
  }

  fun setLanguages(vararg tags: String) {
    connection.self.languages = tags.toSet()
  }

  /** The [connection] pushes only reviewed strings; every string of the project is translated. */
  fun setReviewedOnly() {
    connection.self.filterState = listOf(TranslationState.REVIEWED)
  }

  companion object {
    const val PATH_LANGUAGE_TAG = "../package"
    const val GITLAB_TOKEN = "glpat-stored"
    const val INSTALLATION_ID = 77L
  }
}
