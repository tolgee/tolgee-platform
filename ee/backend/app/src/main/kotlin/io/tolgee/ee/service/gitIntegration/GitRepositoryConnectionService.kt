package io.tolgee.ee.service.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.ExportFormat
import io.tolgee.model.Project
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class GitRepositoryConnectionService(
  private val connectionRepository: GitRepositoryConnectionRepository,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val gitHubConnectService: GitHubConnectService,
) {
  fun findAll(projectId: Long): List<GitRepositoryConnection> {
    return connectionRepository.findAllByProjectId(projectId)
  }

  fun get(
    projectId: Long,
    id: Long,
  ): GitRepositoryConnection {
    return connectionRepository.findByProjectIdAndId(projectId, id) ?: throw NotFoundException()
  }

  fun getBranchMapping(
    projectId: Long,
    connectionId: Long,
    branchMappingId: Long,
  ): GitBranchMapping {
    return branchMappingRepository.findByProjectIdAndConnectionIdAndId(projectId, connectionId, branchMappingId)
      ?: throw NotFoundException()
  }

  @Transactional
  fun create(
    project: Project,
    dto: GitRepositoryConnectionRequest,
  ): GitRepositoryConnection {
    checkFormat(dto.format)
    checkPath(dto.fileStructureTemplate)
    val repository = gitHubConnectService.getAvailableRepository(project.id, dto.repositoryId)
    val connection =
      GitRepositoryConnection(project).apply {
        provider = repository.provider
        installationId = repository.installationId
        repositoryId = repository.repositoryId
        repositoryFullName = repository.fullName
        commitMessage = dto.commitMessage
        format = dto.format
        structureDelimiter = dto.structureDelimiter
        supportArrays = dto.structureDelimiter != null
        fileStructureTemplate = dto.fileStructureTemplate
      }
    connectionRepository.save(connection)
    val mapping = GitBranchMapping(connection).apply { gitBranch = dto.gitBranch }
    branchMappingRepository.save(mapping)
    connection.branches.add(mapping)
    return connection
  }

  @Transactional
  fun delete(
    projectId: Long,
    id: Long,
  ) {
    val connection = get(projectId, id)
    branchMappingRepository.deleteAll(connection.branches)
    connectionRepository.delete(connection)
  }

  private fun checkFormat(format: ExportFormat) {
    if (format !in SUPPORTED_FORMATS) throw BadRequestException(Message.GIT_FORMAT_NOT_SUPPORTED)
  }

  /**
   * The path decides where Tolgee writes in the repository, so it must stay inside the folder
   * the user named and must give every language its own file.
   */
  private fun checkPath(template: String) {
    val leavesItsFolder = template.startsWith("/") || '\\' in template || template.split('/').any { it == ".." }
    if (leavesItsFolder || LANGUAGE_PLACEHOLDER !in template) {
      throw BadRequestException(Message.GIT_FILE_PATH_INVALID)
    }
  }

  companion object {
    private const val LANGUAGE_PLACEHOLDER = "{languageTag}"
    private val SUPPORTED_FORMATS = setOf(ExportFormat.JSON, ExportFormat.JSON_TOLGEE, ExportFormat.JSON_I18NEXT)
  }
}
