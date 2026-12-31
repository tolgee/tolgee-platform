package io.tolgee.api.v2.controllers.gitIntegration

import io.tolgee.api.mcp.McpFacade
import io.tolgee.dtos.request.GitBranchMappingRequest
import io.tolgee.dtos.request.GitBranchMappingSettingsRequest
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.formats.ExportFormat
import io.tolgee.hateoas.ee.gitIntegration.GitBranchMappingModel
import io.tolgee.hateoas.ee.gitIntegration.GitPushPreviewModel
import io.tolgee.hateoas.ee.gitIntegration.GitRepositoryConnectionModel
import io.tolgee.model.gitIntegration.GitProvider

/** A repository the project can connect, as its provider knows it. */
class GitRepositoryToConnect(
  val provider: GitProvider,
  val repositoryId: Long,
  val accessTokenId: Long?,
  val defaultBranch: String?,
  /** Address of the GitLab it is on, null for GitHub. */
  val baseUrl: String?,
)

interface GitIntegrationFacade : McpFacade {
  fun getConnections(): List<GitRepositoryConnectionModel>

  fun connect(dto: GitRepositoryConnectionRequest): GitRepositoryConnectionModel

  /** The repositories of that name the project can reach now. More than one when two providers have one. */
  fun findConnectable(
    fullName: String,
    provider: GitProvider?,
  ): List<GitRepositoryToConnect>

  /**
   * How the keys of the JSON files at [path] are structured, as the files in the repository show:
   * a delimiter for nested objects, null for flat names. Nested when there is no file yet.
   */
  fun guessStructureDelimiter(
    repository: GitRepositoryToConnect,
    gitBranch: String,
    path: String,
    format: ExportFormat,
  ): Char?

  fun addBranch(
    connectionId: Long,
    dto: GitBranchMappingRequest,
  ): GitBranchMappingModel

  fun changeBranch(
    connectionId: Long,
    branchMappingId: Long,
    dto: GitBranchMappingSettingsRequest,
  ): GitBranchMappingModel

  fun removeBranch(
    connectionId: Long,
    branchMappingId: Long,
  )

  fun push(
    connectionId: Long,
    branchMappingId: Long,
    confirmed: GitPushConfirmation?,
  ): GitBranchMappingModel

  fun check(thorough: Boolean)

  fun preview(
    connectionId: Long,
    branchMappingId: Long,
  ): GitPushPreviewModel
}
