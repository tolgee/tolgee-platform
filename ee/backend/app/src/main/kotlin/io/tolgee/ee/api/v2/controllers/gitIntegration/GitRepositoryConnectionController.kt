package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.activity.RequestActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.constants.Feature
import io.tolgee.dtos.request.GitBranchMappingRequest
import io.tolgee.dtos.request.GitBranchMappingSettingsRequest
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.dtos.request.GitRepositoryConnectionSettingsRequest
import io.tolgee.ee.api.v2.hateoas.assemblers.GitPushPreviewModelAssembler
import io.tolgee.ee.api.v2.hateoas.assemblers.GitRepositoryConnectionModelAssembler
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.ee.service.gitIntegration.GitRepositoryConnectionService
import io.tolgee.hateoas.ee.gitIntegration.GitBranchMappingModel
import io.tolgee.hateoas.ee.gitIntegration.GitPushPreviewModel
import io.tolgee.hateoas.ee.gitIntegration.GitRepositoryConnectionModel
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiEeExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresProjectPermissions
import jakarta.validation.Valid
import org.springframework.hateoas.CollectionModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/projects/{projectId:[0-9]+}/git-repositories",
  ],
)
@Tag(name = "Git integration")
@OpenApiEeExtension
class GitRepositoryConnectionController(
  private val connectionService: GitRepositoryConnectionService,
  private val pushService: GitPushService,
  private val modelAssembler: GitRepositoryConnectionModelAssembler,
  private val previewModelAssembler: GitPushPreviewModelAssembler,
  private val projectHolder: ProjectHolder,
) {
  @GetMapping("")
  @Operation(summary = "List connected Git repositories")
  @RequiresProjectPermissions([Scope.GIT_PUSH])
  @AllowApiAccess
  fun listGitRepositoryConnections(): CollectionModel<GitRepositoryConnectionModel> {
    return modelAssembler.toCollectionModel(connectionService.findAll(projectHolder.project.id))
  }

  @PostMapping("")
  @Operation(summary = "Connect a Git repository")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @AllowApiAccess
  @RequestActivity(ActivityType.GIT_REPOSITORY_CONNECT)
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun connectGitRepository(
    @Valid @RequestBody
    dto: GitRepositoryConnectionRequest,
  ): GitRepositoryConnectionModel {
    return modelAssembler.toModel(connectionService.create(projectHolder.projectEntity, dto))
  }

  @PutMapping("/{connectionId}")
  @Operation(
    summary = "Change the settings of a connected Git repository",
    description =
      "Nothing is pushed. The changed settings wait for the next push like a change in Tolgee does, " +
        "and that push rebuilds the pull request with them.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @AllowApiAccess
  @RequestActivity(ActivityType.GIT_REPOSITORY_EDIT)
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun updateGitRepositoryConnection(
    @PathVariable connectionId: Long,
    @Valid @RequestBody
    dto: GitRepositoryConnectionSettingsRequest,
  ): GitRepositoryConnectionModel {
    return modelAssembler.toModel(connectionService.update(projectHolder.project.id, connectionId, dto))
  }

  @DeleteMapping("/{connectionId}")
  @Operation(summary = "Disconnect a Git repository")
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @AllowApiAccess
  @RequestActivity(ActivityType.GIT_REPOSITORY_DISCONNECT)
  fun disconnectGitRepository(
    @PathVariable connectionId: Long,
  ) {
    connectionService.delete(projectHolder.project.id, connectionId)
  }

  @PostMapping("/{connectionId}/branches")
  @Operation(
    summary = "Add a Tolgee branch to a connected Git repository",
    description = "The branch gets a pull request of its own. The default branch comes with the repository.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @AllowApiAccess
  @RequestActivity(ActivityType.GIT_REPOSITORY_EDIT)
  @RequiresFeatures(Feature.GIT_INTEGRATION, Feature.BRANCHING)
  fun addGitBranch(
    @PathVariable connectionId: Long,
    @Valid @RequestBody
    dto: GitBranchMappingRequest,
  ): GitBranchMappingModel {
    val mapping = connectionService.addBranch(projectHolder.project.id, connectionId, dto)
    return modelAssembler.toBranchModel(mapping)
  }

  @PutMapping("/{connectionId}/branches/{branchMappingId}")
  @Operation(
    summary = "Change the Git branch or the push method of a branch",
    description =
      "With another Git branch the Tolgee branch starts again, like one that was just added, and the pull " +
        "request to the old Git branch stays as it is. The Git branch of the default branch cannot be changed. " +
        "A branch that is switched to commits gives up its open pull request.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @AllowApiAccess
  @RequestActivity(ActivityType.GIT_REPOSITORY_EDIT)
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun changeGitBranch(
    @PathVariable connectionId: Long,
    @PathVariable branchMappingId: Long,
    @Valid @RequestBody
    dto: GitBranchMappingSettingsRequest,
  ): GitBranchMappingModel {
    val projectId = projectHolder.project.id
    val mapping = connectionService.changeGitBranch(projectId, connectionId, branchMappingId, dto)
    val method = dto.pushMethod ?: return modelAssembler.toBranchModel(mapping)
    return modelAssembler.toBranchModel(pushService.switchMethod(mapping.id, method))
  }

  @DeleteMapping("/{connectionId}/branches/{branchMappingId}")
  @Operation(
    summary = "Stop pushing a Tolgee branch to a Git repository",
    description = "An open pull request stays as it is. The default branch goes only with the repository.",
  )
  @RequiresProjectPermissions([Scope.GIT_MANAGE])
  @AllowApiAccess
  @RequestActivity(ActivityType.GIT_REPOSITORY_EDIT)
  fun disconnectGitBranch(
    @PathVariable connectionId: Long,
    @PathVariable branchMappingId: Long,
  ) {
    connectionService.removeBranch(projectHolder.project.id, connectionId, branchMappingId)
  }

  @PostMapping("/{connectionId}/branches/{branchMappingId}/push")
  @Operation(
    summary = "Push translations to a Git branch",
    description =
      "Opens a pull request with the changed strings, or updates the open one. " +
        "A failure the user can act on is returned in `lastError`, not as an error response. " +
        "An approved pull request, or one a person committed to, is left alone and returned in its " +
        "state unless `confirmed` says the user agreed to update it: `APPROVED` to update an approved " +
        "one, `REPLACE_COMMITS` to replace the commits of other people, which covers an approved one too.",
  )
  @RequiresProjectPermissions([Scope.GIT_PUSH])
  @AllowApiAccess
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun pushToGitBranch(
    @PathVariable connectionId: Long,
    @PathVariable branchMappingId: Long,
    @RequestParam(required = false)
    confirmed: GitPushConfirmation?,
  ): GitBranchMappingModel {
    val mapping = connectionService.getBranchMapping(projectHolder.project.id, connectionId, branchMappingId)
    return modelAssembler.toBranchModel(pushService.push(mapping.id, confirmed))
  }

  @PostMapping("/check")
  @Operation(
    summary = "Ask the Git provider about the connected branches now",
    description =
      "Tolgee asks about open pull requests regularly by itself. This asks right away, so a merge, an " +
        "approval, a commit by a person or a close shows in the list of connected repositories without " +
        "waiting. It also looks at the branches that are up to date: when someone changed their " +
        "translation files in Git, the branch is paused.",
  )
  @RequiresProjectPermissions([Scope.GIT_PUSH])
  @AllowApiAccess
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun checkGitBranches(
    @Parameter(
      description =
        "Also looks at a branch whose Git branch did not move since the last look. " +
          "That finds a change in Tolgee that was not noticed, and costs more requests to the provider",
    )
    @RequestParam(defaultValue = "false")
    thorough: Boolean,
  ) {
    pushService.checkBranches(projectHolder.project.id, thorough)
  }

  @GetMapping("/{connectionId}/branches/{branchMappingId}/preview")
  @Operation(
    summary = "Preview a push to a Git branch",
    description =
      "Returns the files a push would change right now and the strings it would hold back. " +
        "Nothing is pushed or stored.",
  )
  @RequiresProjectPermissions([Scope.GIT_PUSH])
  @AllowApiAccess
  @RequiresFeatures(Feature.GIT_INTEGRATION)
  fun previewGitPush(
    @PathVariable connectionId: Long,
    @PathVariable branchMappingId: Long,
  ): GitPushPreviewModel {
    val mapping = connectionService.getBranchMapping(projectHolder.project.id, connectionId, branchMappingId)
    return previewModelAssembler.toModel(pushService.preview(mapping.id))
  }
}
