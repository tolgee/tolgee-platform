package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.tolgee.api.mcp.checkValid
import io.tolgee.api.v2.controllers.gitIntegration.GitIntegrationFacade
import io.tolgee.api.v2.controllers.gitIntegration.GitRepositoryToConnect
import io.tolgee.dtos.request.GitBranchMappingRequest
import io.tolgee.dtos.request.GitBranchMappingSettingsRequest
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.ee.api.v2.hateoas.assemblers.GitPushPreviewModelAssembler
import io.tolgee.ee.api.v2.hateoas.assemblers.GitRepositoryConnectionModelAssembler
import io.tolgee.ee.service.gitIntegration.GitHubConnectService
import io.tolgee.ee.service.gitIntegration.GitLabConnectService
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.ee.service.gitIntegration.GitRepositoryConnectionService
import io.tolgee.ee.service.gitIntegration.GitRepositoryKey
import io.tolgee.ee.service.gitIntegration.GitTranslationFilesService
import io.tolgee.formats.ExportFormat
import io.tolgee.hateoas.ee.gitIntegration.GitBranchMappingModel
import io.tolgee.hateoas.ee.gitIntegration.GitPushPreviewModel
import io.tolgee.hateoas.ee.gitIntegration.GitRepositoryConnectionModel
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.security.ProjectHolder
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.SecurityService
import io.tolgee.util.executeInNewTransaction
import jakarta.validation.Validator
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager

/**
 * A model is built in a transaction of its own: an MCP tool has no session that spans the request,
 * and a push must not run inside one.
 */
@Service
class GitIntegrationFacadeImpl(
  private val connectionService: GitRepositoryConnectionService,
  private val pushService: GitPushService,
  private val gitHubConnectService: GitHubConnectService,
  private val gitLabConnectService: GitLabConnectService,
  private val translationFilesService: GitTranslationFilesService,
  private val modelAssembler: GitRepositoryConnectionModelAssembler,
  private val previewModelAssembler: GitPushPreviewModelAssembler,
  private val projectHolder: ProjectHolder,
  private val validator: Validator,
  private val transactionManager: PlatformTransactionManager,
  private val languageService: LanguageService,
  private val securityService: SecurityService,
) : GitIntegrationFacade {
  private val projectId get() = projectHolder.project.id

  override fun getConnections(): List<GitRepositoryConnectionModel> {
    return read { connectionService.findAll(projectId).map { modelAssembler.toModel(it) } }
  }

  override fun connect(dto: GitRepositoryConnectionRequest): GitRepositoryConnectionModel {
    validator.checkValid(dto)
    val created = connectionService.create(projectHolder.projectEntity, dto)
    return read { modelAssembler.toModel(connectionService.get(projectId, created.id)) }
  }

  override fun findConnectable(
    fullName: String,
    provider: GitProvider?,
  ): List<GitRepositoryToConnect> {
    val onGitHub =
      runCatching { gitHubConnectService.availableRepositories(projectId) }
        .getOrDefault(emptyList())
        .filter { it.fullName.equals(fullName, ignoreCase = true) }
        .map { GitRepositoryToConnect(GitProvider.GITHUB, it.repositoryId, null, it.defaultBranch, null) }
    val onGitLab =
      gitLabConnectService
        .availableRepositories(projectId)
        .filter { it.repository.fullName.equals(fullName, ignoreCase = true) }
        .map {
          GitRepositoryToConnect(
            GitProvider.GITLAB,
            it.repository.id,
            it.token.id,
            it.repository.defaultBranch,
            it.token.baseUrl,
          )
        }
    return (onGitHub + onGitLab).filter { provider == null || it.provider == provider }
  }

  override fun guessStructureDelimiter(
    repository: GitRepositoryToConnect,
    gitBranch: String,
    path: String,
    format: ExportFormat,
  ): Char? {
    val key = GitRepositoryKey(repository.provider, repository.repositoryId, repository.accessTokenId)
    // A path that cannot be checked is refused by the connecting itself, with its reason.
    val guess =
      runCatching {
        translationFilesService
          .check(
            projectId,
            key,
            gitBranch,
            path,
            format,
          ).format
      }.getOrNull()
    return guess?.structureDelimiter ?: DEFAULT_DELIMITER.takeIf { guess == null }
  }

  override fun addBranch(
    connectionId: Long,
    dto: GitBranchMappingRequest,
  ): GitBranchMappingModel {
    validator.checkValid(dto)
    val mapping = connectionService.addBranch(projectId, connectionId, dto)
    return branchModel(connectionId, mapping.id)
  }

  override fun changeBranch(
    connectionId: Long,
    branchMappingId: Long,
    dto: GitBranchMappingSettingsRequest,
  ): GitBranchMappingModel {
    validator.checkValid(dto)
    val mapping = connectionService.changeGitBranch(projectId, connectionId, branchMappingId, dto)
    dto.pushMethod?.let { pushService.switchMethod(mapping.id, it) }
    // A changed Git branch starts the row again, under a new id.
    return branchModel(connectionId, mapping.id)
  }

  override fun removeBranch(
    connectionId: Long,
    branchMappingId: Long,
  ) {
    connectionService.removeBranch(projectId, connectionId, branchMappingId)
  }

  override fun push(
    connectionId: Long,
    branchMappingId: Long,
    confirmed: GitPushConfirmation?,
  ): GitBranchMappingModel {
    val mappingId = read { connectionService.getBranchMapping(projectId, connectionId, branchMappingId).id }
    pushService.push(mappingId, confirmed)
    return branchModel(connectionId, branchMappingId)
  }

  override fun check(thorough: Boolean) {
    pushService.checkBranches(projectId, thorough)
  }

  override fun preview(
    connectionId: Long,
    branchMappingId: Long,
  ): GitPushPreviewModel {
    val (mappingId, tags) =
      read {
        val mapping = connectionService.getBranchMapping(projectId, connectionId, branchMappingId)
        mapping.id to mapping.connection.languages
      }
    val languageIds =
      languageService
        .getProjectLanguages(
          projectId,
        ).filter { tags == null || it.tag in tags }
        .map { it.id }
    securityService.checkLanguageViewPermission(projectId, languageIds)
    return previewModelAssembler.toModel(pushService.preview(mappingId))
  }

  private fun branchModel(
    connectionId: Long,
    branchMappingId: Long,
  ): GitBranchMappingModel {
    return read {
      modelAssembler.toBranchModel(connectionService.getBranchMapping(projectId, connectionId, branchMappingId))
    }
  }

  private fun <T> read(block: () -> T): T = executeInNewTransaction(transactionManager, readOnly = true) { block() }

  companion object {
    private const val DEFAULT_DELIMITER = '.'
  }
}
