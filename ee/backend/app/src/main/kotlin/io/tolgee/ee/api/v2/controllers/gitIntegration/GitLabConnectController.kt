package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.constants.Feature
import io.tolgee.ee.data.gitIntegration.GitLabTokenChangeRequest
import io.tolgee.ee.data.gitIntegration.GitLabTokenRequest
import io.tolgee.ee.service.gitIntegration.GitLabConnectService
import io.tolgee.hateoas.ee.gitIntegration.GitAccessTokenModel
import io.tolgee.hateoas.ee.gitIntegration.GitAvailableRepositoryModel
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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/projects/{projectId:[0-9]+}/git-integration/gitlab",
  ],
)
@Tag(name = "Git integration: GitLab")
@OpenApiEeExtension
class GitLabConnectController(
  private val gitLabConnectService: GitLabConnectService,
  private val projectHolder: ProjectHolder,
) {
  @PostMapping("/tokens")
  @Operation(
    summary = "Add a GitLab access token",
    description =
      "GitLab is asked whether it accepts the token. The token is kept for the project, " +
        "and the repositories it can push to are offered for connecting. It is never returned.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun addGitLabToken(
    @Valid @RequestBody
    dto: GitLabTokenRequest,
  ): GitAccessTokenModel {
    val token = gitLabConnectService.addToken(projectHolder.project.id, dto.url, dto.token)
    return GitAccessTokenModel(token.id, token.name, token.expiresAt?.time, token.baseUrl)
  }

  @PutMapping("/tokens/{accessTokenId}")
  @Operation(
    summary = "Replace a GitLab access token",
    description =
      "The new token is used for every repository connected with the old one, on the same GitLab. " +
        "Branches that failed are tried again right away.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun changeGitLabToken(
    @PathVariable accessTokenId: Long,
    @Valid @RequestBody
    dto: GitLabTokenChangeRequest,
  ): GitAccessTokenModel {
    val token = gitLabConnectService.changeToken(projectHolder.project.id, accessTokenId, dto.token)
    return GitAccessTokenModel(token.id, token.name, token.expiresAt?.time, token.baseUrl)
  }

  @GetMapping("/repositories")
  @Operation(summary = "List the GitLab repositories the project's access tokens can push to")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun listGitLabRepositories(): List<GitAvailableRepositoryModel> {
    return gitLabConnectService.availableRepositories(projectHolder.project.id).map {
      GitAvailableRepositoryModel(it.repository.id, it.repository.fullName, it.repository.defaultBranch, it.token.id)
    }
  }
}
