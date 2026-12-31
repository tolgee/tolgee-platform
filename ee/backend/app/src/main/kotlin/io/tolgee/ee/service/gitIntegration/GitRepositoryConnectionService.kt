package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.enabledFeaturesProvider.EnabledFeaturesProvider
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.request.GitBranchMappingRequest
import io.tolgee.dtos.request.GitBranchMappingSettingsRequest
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.dtos.request.GitRepositoryConnectionSettingsRequest
import io.tolgee.ee.component.gitIntegration.GitFileFormats
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.ExportFormat
import io.tolgee.model.Project
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.service.language.LanguageService
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Date

@Service
class GitRepositoryConnectionService(
  private val connectionRepository: GitRepositoryConnectionRepository,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val branchRepository: BranchRepository,
  private val enabledFeaturesProvider: EnabledFeaturesProvider,
  private val lookupService: GitRepositoryLookupService,
  private val gitLabConnectService: GitLabConnectService,
  private val gitTranslationFilesService: GitTranslationFilesService,
  private val schedulingService: GitPushSchedulingService,
  private val languageService: LanguageService,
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
    val template = templateOf(project.id, dto)
    val key = GitRepositoryKey(dto.provider, dto.repositoryId, dto.accessTokenId)
    // GitLab is asked over the network, which must not happen while the project is locked. What a
    // GitHub repository is depends on the organization, so that one is read under the lock.
    val asked = key.takeIf { it.provider == GitProvider.GITLAB }?.let { lookupService.get(project.id, it) }
    lockProject(project.id)
    val repository = asked ?: lookupService.get(project.id, key)
    val ofRepository = ofRepository(project.id, dto.provider, dto.repositoryId, repository.accessToken?.baseUrl)
    checkNotConnected(ofRepository, dto.gitBranch, template, dto.format)
    val connection =
      GitRepositoryConnection(project).apply {
        provider = dto.provider
        installationId = repository.repo.installationId
        accessToken = repository.accessToken
        repositoryId = dto.repositoryId
        headNumber = freeHeadNumber(ofRepository)
        repositoryFullName = repository.fullName
        set(dto, template)
      }
    connectionRepository.save(connection)
    val mapping =
      GitBranchMapping(connection).apply {
        gitBranch = dto.gitBranch
        start(dto.pushMethod, dto.pushSchedule)
      }
    branchMappingRepository.save(mapping)
    connection.branches.add(mapping)
    return connection
  }

  /**
   * Changes the settings and pushes nothing. When the pushed files would differ, the branches
   * wait for the next push like after a change in Tolgee, so an approved pull request is not
   * touched without a confirmation and a closed one gets a successor.
   */
  @Transactional
  fun update(
    projectId: Long,
    id: Long,
    dto: GitRepositoryConnectionSettingsRequest,
  ): GitRepositoryConnection {
    val template = templateOf(projectId, dto)
    lockProject(projectId)
    val connection = get(projectId, id)
    val others = ofRepository(connection).filter { it.id != connection.id }
    connection.branches.forEach { checkNotConnected(others, it.gitBranch, template, dto.format) }
    // A return from GitHub may be writing the installation and the name of the same row.
    entityManager.refresh(connection, LockModeType.PESSIMISTIC_WRITE)
    val pushedBefore = connection.whatIsPushed()
    val scheduleBefore = connection.pushSchedule
    connection.set(dto, template)
    connectionRepository.save(connection)
    if (connection.whatIsPushed() != pushedBefore) {
      schedulingService.markSettingsChanged(connection)
      return connection
    }
    val leavesManual = scheduleBefore == GitPushSchedule.MANUAL && connection.pushSchedule != GitPushSchedule.MANUAL
    schedulingService.planAgain(connection, leavesManual)
    return connection
  }

  /** The settings that decide the content of the pushed files. The rhythm and the commit message do not. */
  private fun GitRepositoryConnection.whatIsPushed(): List<Any?> {
    return listOf(
      fileStructureTemplate,
      format,
      structureDelimiter,
      supportArrays,
      languages,
      filterState,
      filterTagIn,
      filterTagNotIn,
      pushKeys,
    )
  }

  private fun templateOf(
    projectId: Long,
    dto: GitRepositoryConnectionSettingsRequest,
  ): String {
    checkFormat(dto.format)
    checkLanguages(projectId, dto.languages.orEmpty())
    return gitTranslationFilesService.templateFor(projectId, dto.path, dto.format)
  }

  private fun GitRepositoryConnection.set(
    dto: GitRepositoryConnectionSettingsRequest,
    template: String,
  ) {
    commitMessage = dto.commitMessage
    format = dto.format
    structureDelimiter = dto.structureDelimiter.takeIf { GitFileFormats.isJson(dto.format) }
    pushSchedule = dto.pushSchedule
    supportArrays = structureDelimiter != null
    fileStructureTemplate = template
    languages = dto.languages?.takeIf { it.isNotEmpty() }
    filterState = dto.filterState ?: DEFAULT_STATES
    filterTagIn = dto.filterTagIn?.takeIf { it.isNotEmpty() }
    filterTagNotIn = dto.filterTagNotIn?.takeIf { it.isNotEmpty() }
    pushKeys = dto.pushKeys
  }

  private fun checkLanguages(
    projectId: Long,
    tags: Set<String>,
  ) {
    val known = languageService.getProjectLanguages(projectId).map { it.tag }
    if (!known.containsAll(tags)) throw BadRequestException(Message.LANGUAGE_NOT_FROM_PROJECT)
  }

  @Transactional
  fun delete(
    projectId: Long,
    id: Long,
  ) {
    lockProject(projectId)
    val connection = get(projectId, id)
    val accessToken = connection.accessToken
    branchMappingRepository.deleteAll(connection.branches)
    connectionRepository.delete(connection)
    // The query that removes the token has to see that the connection is gone.
    connectionRepository.flush()
    accessToken?.let { gitLabConnectService.removeIfUnused(it) }
  }

  /** Adds a Tolgee branch to a connected repository. Its first push comes like the one after connecting. */
  @Transactional
  fun addBranch(
    projectId: Long,
    connectionId: Long,
    dto: GitBranchMappingRequest,
  ): GitBranchMapping {
    lockProject(projectId)
    val connection = get(projectId, connectionId)
    val branch =
      branchRepository.findActiveByProjectIdAndId(projectId, dto.tolgeeBranchId)
        ?: throw NotFoundException(Message.BRANCH_NOT_FOUND)
    val isConnected = branch.isDefault || connection.branches.any { it.branch?.id == branch.id }
    if (isConnected) throw BadRequestException(Message.GIT_BRANCH_ALREADY_CONNECTED)
    return addMapping(connection, branch, dto.gitBranch, dto.pushMethod ?: GitPushMethod.PULL_REQUEST)
  }

  /**
   * The Tolgee branch starts again with the new Git branch, like one that was just added. The pull
   * request to the old Git branch stays as it is. A request with the Git branch the row has changes
   * nothing here: the push method is switched by [GitPushService.switchMethod].
   */
  @Transactional
  fun changeGitBranch(
    projectId: Long,
    connectionId: Long,
    branchMappingId: Long,
    dto: GitBranchMappingSettingsRequest,
  ): GitBranchMapping {
    lockProject(projectId)
    val mapping = getBranchMapping(projectId, connectionId, branchMappingId)
    if (mapping.gitBranch == dto.gitBranch) return mapping
    val branch = mapping.branch ?: throw BadRequestException(Message.OPERATION_NOT_PERMITTED)
    enabledFeaturesProvider.checkFeatureEnabled(mapping.connection.project.organizationOwner.id, Feature.BRANCHING)
    removeMapping(mapping)
    return addMapping(mapping.connection, branch, dto.gitBranch, dto.pushMethod ?: mapping.pushMethod)
  }

  /** The default branch has no Tolgee branch set, and goes only with the repository. */
  @Transactional
  fun removeBranch(
    projectId: Long,
    connectionId: Long,
    branchMappingId: Long,
  ) {
    lockProject(projectId)
    val mapping = getBranchMapping(projectId, connectionId, branchMappingId)
    if (mapping.branch == null) throw BadRequestException(Message.OPERATION_NOT_PERMITTED)
    removeMapping(mapping)
  }

  /** Under the project lock, so a row that is being added for the branch is seen. */
  @Transactional
  fun removeBranchesOf(
    projectId: Long,
    tolgeeBranchId: Long,
  ) {
    lockProject(projectId)
    branchMappingRepository.findAllByBranchId(tolgeeBranchId).forEach { removeMapping(it) }
  }

  private fun addMapping(
    connection: GitRepositoryConnection,
    branch: Branch,
    gitBranch: String,
    pushMethod: GitPushMethod,
  ): GitBranchMapping {
    if (connection.branches.any { it.gitBranch == gitBranch }) {
      throw BadRequestException(Message.GIT_BRANCH_ALREADY_CONNECTED)
    }
    val others = ofRepository(connection).filter { it.id != connection.id }
    checkNotConnected(others, gitBranch, connection.fileStructureTemplate.orEmpty(), connection.format)
    val mapping =
      GitBranchMapping(connection).apply {
        this.branch = branch
        this.gitBranch = gitBranch
        start(pushMethod, connection.pushSchedule)
      }
    branchMappingRepository.save(mapping)
    connection.branches.add(mapping)
    return mapping
  }

  private fun removeMapping(mapping: GitBranchMapping) {
    mapping.connection.branches.remove(mapping)
    branchMappingRepository.delete(mapping)
  }

  /** A new row is pushed by the rhythm at once, unless it is committed to: see [GitPushSchedulingService.planFirstCommit]. */
  private fun GitBranchMapping.start(
    method: GitPushMethod,
    schedule: GitPushSchedule,
  ) {
    pushMethod = method
    if (method == GitPushMethod.COMMIT) return schedulingService.planFirstCommit(this)
    nextPushAt = firstPushAt(schedule)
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

  /**
   * A repository can be connected more than once, each connection with a Tolgee branch and a pull
   * request of its own. Two connections that write the same files into one branch would undo
   * each other's changes.
   */
  private fun checkNotConnected(
    ofRepository: List<GitRepositoryConnection>,
    gitBranch: String,
    template: String,
    format: ExportFormat,
  ) {
    val ofBranch = ofRepository.filter { it.branches.any { branch -> branch.gitBranch == gitBranch } }
    if (ofBranch.isEmpty()) return
    val projectId = ofBranch.first().project.id
    // Patterns written differently can give the same files, so the files themselves are compared.
    val files = gitTranslationFilesService.writtenFiles(projectId, template, format)
    val isConnected = ofBranch.any { other -> gitTranslationFilesService.baseFiles(other).keys.any { it in files } }
    if (isConnected) throw BadRequestException(Message.GIT_FILES_ALREADY_CONNECTED)
  }

  private fun ofRepository(connection: GitRepositoryConnection) =
    ofRepository(
      connection.project.id,
      connection.provider,
      connection.repositoryId,
      connection.accessToken?.baseUrl,
    )

  /** A GitLab project id is unique only at its GitLab, so the address in [baseUrl] tells two of them apart. */
  private fun ofRepository(
    projectId: Long,
    provider: GitProvider,
    repositoryId: Long,
    baseUrl: String?,
  ) = connectionRepository.findAllByProjectId(projectId).filter {
    it.provider == provider && it.repositoryId == repositoryId && it.accessToken?.baseUrl == baseUrl
  }

  /**
   * The lowest number no connection of the repository has. A repository that is connected again
   * gets the number, and so the Tolgee branch and its open pull request, of the one before.
   */
  private fun freeHeadNumber(ofRepository: List<GitRepositoryConnection>): Int {
    val taken = ofRepository.map { it.headNumber }
    return generateSequence(0) { it + 1 }.first { it !in taken }
  }

  private fun checkFormat(format: ExportFormat) {
    if (!GitFileFormats.isSupported(format)) throw BadRequestException(Message.GIT_FORMAT_NOT_SUPPORTED)
  }

  companion object {
    private val DEFAULT_STATES = listOf(TranslationState.TRANSLATED, TranslationState.REVIEWED)
  }
}
