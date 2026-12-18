package io.tolgee.ee.api.v2.hateoas.assemblers

import io.tolgee.ee.api.v2.controllers.gitIntegration.GitRepositoryConnectionController
import io.tolgee.ee.service.gitIntegration.GitTranslationFilesService
import io.tolgee.hateoas.ee.gitIntegration.GitAccessTokenModel
import io.tolgee.hateoas.ee.gitIntegration.GitBranchMappingModel
import io.tolgee.hateoas.ee.gitIntegration.GitRepositoryConnectionModel
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

@Component
class GitRepositoryConnectionModelAssembler(
  private val translationFilesService: GitTranslationFilesService,
) : RepresentationModelAssemblerSupport<GitRepositoryConnection, GitRepositoryConnectionModel>(
    GitRepositoryConnectionController::class.java,
    GitRepositoryConnectionModel::class.java,
  ) {
  override fun toModel(entity: GitRepositoryConnection): GitRepositoryConnectionModel {
    return GitRepositoryConnectionModel(
      id = entity.id,
      provider = entity.provider,
      accessToken = entity.accessToken?.let { GitAccessTokenModel(it.id, it.name, it.expiresAt?.time, it.baseUrl) },
      repositoryId = entity.repositoryId,
      repositoryFullName = entity.repositoryFullName,
      format = entity.format,
      structureDelimiter = entity.structureDelimiter,
      fileStructureTemplate = entity.fileStructureTemplate,
      path = translationFilesService.pathOf(entity),
      languages = entity.languages,
      filterState = entity.filterState.orEmpty(),
      filterTagIn = entity.filterTagIn.orEmpty(),
      filterTagNotIn = entity.filterTagNotIn.orEmpty(),
      pushKeys = entity.pushKeys,
      commitMessage = entity.commitMessage,
      pushSchedule = entity.pushSchedule,
      branches = entity.branches.sortedBy { it.id }.map { toBranchModel(it) },
    )
  }

  fun toBranchModel(entity: GitBranchMapping): GitBranchMappingModel {
    return GitBranchMappingModel(
      id = entity.id,
      tolgeeBranchName = entity.branch?.name,
      tolgeeBranchId = entity.branch?.id,
      gitBranch = entity.gitBranch,
      pushMethod = entity.pushMethod,
      commitSha = commitOf(entity),
      commitUrl = commitOf(entity)?.let { commitUrl(entity.connection, it) },
      lastPushedAt = entity.lastPushedAt?.time,
      pullRequestNumber = entity.pullRequestNumber,
      pullRequestUrl = entity.pullRequestUrl,
      pullRequestChanges = entity.pullRequestChanges,
      pullRequestState = entity.pullRequestState,
      pullRequestMergedAt = entity.pullRequestMergedAt?.time,
      mergeBlocker = entity.mergeBlocker.takeIf { entity.pullRequestState?.isOpen == true },
      lastError = entity.lastError,
      lastErrorDetail = entity.lastErrorDetail,
      nextPushAt = entity.nextPushAt?.time,
      hasPendingChanges = entity.pendingSince != null,
      changedInGit = entity.changedInGit,
    )
  }

  private fun commitUrl(
    connection: GitRepositoryConnection,
    sha: String,
  ): String {
    val token = connection.accessToken ?: return "$GITHUB/${connection.repositoryFullName}/commit/$sha"
    return "${token.baseUrl}/${connection.repositoryFullName}/-/commit/$sha"
  }

  private fun commitOf(entity: GitBranchMapping) =
    entity.pushedCommitSha.takeIf { entity.pushMethod == GitPushMethod.COMMIT }

  companion object {
    private const val GITHUB = "https://github.com"
  }
}
