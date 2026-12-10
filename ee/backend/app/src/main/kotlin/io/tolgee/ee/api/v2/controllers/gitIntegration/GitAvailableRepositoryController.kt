package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.constants.Feature
import io.tolgee.ee.service.gitIntegration.GitRepositoryKey
import io.tolgee.ee.service.gitIntegration.GitRepositoryLookupService
import io.tolgee.ee.service.gitIntegration.GitTranslationFilesService
import io.tolgee.formats.ExportFormat
import io.tolgee.hateoas.ee.gitIntegration.GitBranchModel
import io.tolgee.hateoas.ee.gitIntegration.GitPathCheckModel
import io.tolgee.hateoas.ee.gitIntegration.GitPathSuggestionModel
import io.tolgee.hateoas.ee.gitIntegration.GitTranslationFilesModel
import io.tolgee.hateoas.ee.gitIntegration.GitTranslationFilesPlaceModel
import io.tolgee.model.enums.Scope
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.openApiDocs.OpenApiEeExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresProjectPermissions
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Questions about a repository that can be connected but is not yet. The repository is named by
 * its id at the provider and, for a provider that uses access tokens, by the token.
 */
@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/projects/{projectId:[0-9]+}/git-integration/available-repositories/{repositoryId:[0-9]+}",
  ],
)
@Tag(name = "Git integration")
@OpenApiEeExtension
class GitAvailableRepositoryController(
  private val lookupService: GitRepositoryLookupService,
  private val gitTranslationFilesService: GitTranslationFilesService,
  private val projectHolder: ProjectHolder,
) {
  @GetMapping("/branches")
  @Operation(summary = "List the branches of a repository that can be connected")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun listGitBranches(
    @PathVariable repositoryId: Long,
    @RequestParam provider: GitProvider = GitProvider.GITHUB,
    @RequestParam(required = false) accessTokenId: Long?,
  ): List<GitBranchModel> {
    return lookupService
      .listBranches(projectHolder.project.id, GitRepositoryKey(provider, repositoryId, accessTokenId))
      .map { GitBranchModel(it.name, it.isProtected) }
  }

  @GetMapping("/translation-files")
  @Operation(
    summary = "Find the translation files of a repository",
    description = "Looks through the files of the branch for places that hold one file per language.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun findGitTranslationFiles(
    @PathVariable repositoryId: Long,
    @RequestParam provider: GitProvider = GitProvider.GITHUB,
    @RequestParam(required = false) accessTokenId: Long?,
    @RequestParam branch: String,
  ): GitTranslationFilesModel {
    val found =
      gitTranslationFilesService.places(
        projectHolder.project.id,
        GitRepositoryKey(provider, repositoryId, accessTokenId),
        branch,
      )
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

  @GetMapping("/path-check")
  @Operation(
    summary = "Check a path for translation files",
    description =
      "Tells what a path means: a file of one language, a folder, or a path with placeholders. " +
        "Counts the files that are in the repository and the files the first push creates.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun checkGitPath(
    @PathVariable repositoryId: Long,
    @RequestParam provider: GitProvider = GitProvider.GITHUB,
    @RequestParam(required = false) accessTokenId: Long?,
    @RequestParam branch: String,
    @RequestParam path: String,
    @RequestParam format: ExportFormat,
  ): GitPathCheckModel {
    val check =
      gitTranslationFilesService.check(
        projectHolder.project.id,
        GitRepositoryKey(provider, repositoryId, accessTokenId),
        branch,
        path,
        format,
      )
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

  @GetMapping("/path-suggestions")
  @Operation(summary = "Suggest folders and translation files for a path that is being typed")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun suggestGitPaths(
    @PathVariable repositoryId: Long,
    @RequestParam provider: GitProvider = GitProvider.GITHUB,
    @RequestParam(required = false) accessTokenId: Long?,
    @RequestParam branch: String,
    @RequestParam path: String,
  ): List<GitPathSuggestionModel> {
    return gitTranslationFilesService
      .suggestions(projectHolder.project.id, GitRepositoryKey(provider, repositoryId, accessTokenId), branch, path)
      .map { GitPathSuggestionModel(it.path, it.folder, it.languageCount) }
  }
}
