package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.ExportFormat
import io.tolgee.model.Project
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Date

@Service
class GitRepositoryConnectionService(
  private val connectionRepository: GitRepositoryConnectionRepository,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val gitHubConnectService: GitHubConnectService,
  private val currentDateProvider: CurrentDateProvider,
  private val entityManager: EntityManager,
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
    lockProject(project.id)
    val repository = gitHubConnectService.getAvailableRepository(project.id, dto.repositoryId)
    checkNotConnected(project.id, repository.repositoryId, dto.gitBranch)
    val connection =
      GitRepositoryConnection(project).apply {
        provider = repository.provider
        installationId = repository.installationId
        repositoryId = repository.repositoryId
        repositoryFullName = repository.fullName
        commitMessage = dto.commitMessage
        format = dto.format
        structureDelimiter = dto.structureDelimiter
        pushSchedule = dto.pushSchedule
        supportArrays = dto.structureDelimiter != null
        fileStructureTemplate = dto.fileStructureTemplate
      }
    connectionRepository.save(connection)
    val mapping =
      GitBranchMapping(connection).apply {
        gitBranch = dto.gitBranch
        nextPushAt = firstPushAt(dto.pushSchedule)
      }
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

  private fun firstPushAt(schedule: GitPushSchedule): Date? {
    if (schedule == GitPushSchedule.MANUAL) return null
    return currentDateProvider.date
  }

  /**
   * One at a time per project, on the project as it is now. Without it two requests could connect
   * the same branch, and a transfer to another organization (which locks the project too) could
   * miss a connection that is being created.
   */
  private fun lockProject(projectId: Long) {
    val project = entityManager.find(Project::class.java, projectId) ?: throw NotFoundException()
    entityManager.refresh(project, LockModeType.PESSIMISTIC_WRITE)
  }

  /** Two connections of one branch would share the Tolgee branch and overwrite each other's pull request. */
  private fun checkNotConnected(
    projectId: Long,
    repositoryId: Long,
    gitBranch: String,
  ) {
    val isConnected =
      connectionRepository
        .findAllByProjectId(projectId)
        .any { it.repositoryId == repositoryId && it.branches.any { branch -> branch.gitBranch == gitBranch } }
    if (isConnected) throw BadRequestException(Message.GIT_BRANCH_ALREADY_CONNECTED)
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
