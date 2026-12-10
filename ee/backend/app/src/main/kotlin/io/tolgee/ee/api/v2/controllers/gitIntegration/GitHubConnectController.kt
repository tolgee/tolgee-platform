package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.constants.Feature
import io.tolgee.ee.data.gitIntegration.GitHubReturnRequest
import io.tolgee.ee.service.gitIntegration.GitHubConnectService
import io.tolgee.hateoas.ee.gitIntegration.GitAvailableRepositoryModel
import io.tolgee.hateoas.ee.gitIntegration.GitInstallationRequestModel
import io.tolgee.hateoas.ee.gitIntegration.GitUrlModel
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiEeExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresProjectPermissions
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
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
}
