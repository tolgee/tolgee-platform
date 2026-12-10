package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.constants.Feature
import io.tolgee.ee.data.gitIntegration.GitHubReturnRequest
import io.tolgee.ee.service.gitIntegration.GitHubConnectService
import io.tolgee.ee.service.gitIntegration.GitTranslationFilesService
import io.tolgee.formats.ExportFormat
import io.tolgee.hateoas.ee.gitIntegration.GitAvailableRepositoryModel
import io.tolgee.hateoas.ee.gitIntegration.GitBranchModel
import io.tolgee.hateoas.ee.gitIntegration.GitInstallationRequestModel
import io.tolgee.hateoas.ee.gitIntegration.GitPathCheckModel
import io.tolgee.hateoas.ee.gitIntegration.GitPathSuggestionModel
import io.tolgee.hateoas.ee.gitIntegration.GitTranslationFilesModel
import io.tolgee.hateoas.ee.gitIntegration.GitTranslationFilesPlaceModel
import io.tolgee.hateoas.ee.gitIntegration.GitUrlModel
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiEeExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresProjectPermissions
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/projects/{projectId:[0-9]+}/git-integration/github",
  ],
)
@Tag(name = "Git integration: GitHub")
@OpenApiEeExtension
class GitHubConnectController(
  private val gitHubConnectService: GitHubConnectService,
  private val gitTranslationFilesService: GitTranslationFilesService,
  private val projectHolder: ProjectHolder,
) {
  @GetMapping("/authorize-url")
  @Operation(summary = "Get the address where the user signs in on GitHub")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun getGitHubAuthorizeUrl(): GitUrlModel {
    return GitUrlModel(gitHubConnectService.authorizeUrl(projectHolder.project.id))
  }

  @GetMapping("/install-url")
  @Operation(summary = "Get the address where the GitHub App is installed or its access is changed")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun getGitHubInstallUrl(): GitUrlModel {
    return GitUrlModel(gitHubConnectService.installUrl(projectHolder.project.id))
  }

  @PostMapping("/return")
  @Operation(
    summary = "Finish signing in on GitHub",
    description =
      "Adds the repositories the user can push to on GitHub to the list of repositories " +
        "available in the organization.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun handleGitHubReturn(
    @Valid @RequestBody
    dto: GitHubReturnRequest,
  ) {
    gitHubConnectService.handleReturn(projectHolder.project.id, dto.code, dto.state)
  }

  @PostMapping("/installation-request")
  @Operation(
    summary = "Remember that an owner on GitHub was asked to approve the app",
    description = "Called after GitHub returns from a member's request. The organization then shows that it waits.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun storeGitHubInstallationRequest() {
    gitHubConnectService.storeInstallationRequest(projectHolder.project.id)
  }

  @GetMapping("/installation-request")
  @Operation(summary = "Tell whether the organization waits for an owner on GitHub to approve the app")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun getGitHubInstallationRequest(): GitInstallationRequestModel {
    return GitInstallationRequestModel(gitHubConnectService.isWaitingForInstallation(projectHolder.project.id))
  }

  @GetMapping("/repositories")
  @Operation(summary = "List the GitHub repositories available in the organization")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun listGitHubRepositories(): List<GitAvailableRepositoryModel> {
    return gitHubConnectService
      .availableRepositories(projectHolder.project.id)
      .map { GitAvailableRepositoryModel(it.repositoryId, it.fullName, it.defaultBranch) }
  }

  @GetMapping("/repositories/{repositoryId}/branches")
  @Operation(summary = "List the branches of an available GitHub repository")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun listGitHubBranches(
    @PathVariable repositoryId: Long,
  ): List<GitBranchModel> {
    return gitHubConnectService
      .listBranches(projectHolder.project.id, repositoryId)
      .map { GitBranchModel(it.name, it.isProtected) }
  }

  @GetMapping("/repositories/{repositoryId}/translation-files")
  @Operation(
    summary = "Find the translation files of a repository",
    description = "Looks through the files of the branch for places that hold one file per language.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun findGitHubTranslationFiles(
    @PathVariable repositoryId: Long,
    @RequestParam branch: String,
  ): GitTranslationFilesModel {
    val found = gitTranslationFilesService.places(projectHolder.project.id, repositoryId, branch)
    val places =
      found.places.map {
        GitTranslationFilesPlaceModel(
          path = it.examplePath,
          format = it.format.format,
          structureDelimiter = it.format.structureDelimiter,
          foundFiles = it.count.found,
          newFiles = it.count.new,
          languages = it.count.languages,
        )
      }
    return GitTranslationFilesModel(places, found.defaultPath, found.listed)
  }

  @GetMapping("/repositories/{repositoryId}/path-check")
  @Operation(
    summary = "Check a path for translation files",
    description =
      "Tells what a path means: a file of one language, a folder, or a path with placeholders. " +
        "Counts the files that are in the repository and the files the first push creates.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun checkGitHubPath(
    @PathVariable repositoryId: Long,
    @RequestParam branch: String,
    @RequestParam path: String,
    @RequestParam format: ExportFormat,
  ): GitPathCheckModel {
    val check = gitTranslationFilesService.check(projectHolder.project.id, repositoryId, branch, path, format)
    return GitPathCheckModel(
      status = GitPathCheckModel.Status.valueOf(check.status.name),
      foundFiles = check.count?.found ?: 0,
      newFiles = check.count?.new ?: 0,
      exampleFileName = check.count?.examplePath?.substringAfterLast('/'),
      otherFileName = check.count?.otherNameExample,
      format = check.format?.format,
      structureDelimiter = check.format?.structureDelimiter,
    )
  }

  @GetMapping("/repositories/{repositoryId}/path-suggestions")
  @Operation(summary = "Suggest folders and translation files for a path that is being typed")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun suggestGitHubPaths(
    @PathVariable repositoryId: Long,
    @RequestParam branch: String,
    @RequestParam path: String,
  ): List<GitPathSuggestionModel> {
    return gitTranslationFilesService
      .suggestions(projectHolder.project.id, repositoryId, branch, path)
      .map { GitPathSuggestionModel(it.path, it.folder, it.languageCount) }
  }
}
