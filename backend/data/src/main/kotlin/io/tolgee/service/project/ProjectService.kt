package io.tolgee.service.project

import io.tolgee.activity.ActivityHolder
import io.tolgee.batch.BatchJobService
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.constants.Caches
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.request.project.CommunityPageRequest
import io.tolgee.dtos.request.project.EditProjectRequest
import io.tolgee.dtos.request.project.ProjectFilters
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.dtos.response.ProjectDTO
import io.tolgee.dtos.response.ProjectDTO.Companion.fromEntityAndPermission
import io.tolgee.events.OnProjectSoftDeleted
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.ProjectNotFoundException
import io.tolgee.model.Organization
import io.tolgee.model.OrganizationRole
import io.tolgee.model.Permission
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.views.ProjectView
import io.tolgee.model.views.ProjectWithLanguagesView
import io.tolgee.repository.ProjectRepository
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.AiPlaygroundResultService
import io.tolgee.service.AvatarService
import io.tolgee.service.GlossaryCleanupService
import io.tolgee.service.SlackConfigCleanupService
import io.tolgee.service.bigMeta.BigMetaService
import io.tolgee.service.branching.BranchService
import io.tolgee.service.dataImport.ImportService
import io.tolgee.service.key.KeyService
import io.tolgee.service.key.NamespaceService
import io.tolgee.service.key.ScreenshotService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.machineTranslation.MtServiceConfigService
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.security.ApiKeyService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationService
import io.tolgee.service.translationMemory.TranslationMemoryManagementService
import io.tolgee.util.Logging
import io.tolgee.util.SlugGenerator
import io.tolgee.util.nullIfBlank
import io.tolgee.util.withoutSort
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.io.InputStream
import java.io.Serializable

@Transactional
@Service
class ProjectService(
  private val projectRepository: ProjectRepository,
  private val entityManager: EntityManager,
  private val authenticationFacade: AuthenticationFacade,
  private val permissionService: PermissionService,
  private val namespaceService: NamespaceService,
  @Lazy
  private val languageService: LanguageService,
  private val currentDateProvider: CurrentDateProvider,
  private val applicationContext: ApplicationContext,
  private val avatarService: AvatarService,
  private val activityHolder: ActivityHolder,
  private val projectHolder: ProjectHolder,
  private val slugGenerator: SlugGenerator,
  @Lazy
  private val organizationService: OrganizationService,
  private val screenshotService: ScreenshotService,
  @Lazy
  private val batchJobService: BatchJobService,
  @Lazy
  private val branchService: BranchService,
  private val businessEventPublisher: BusinessEventPublisher,
) : Logging {
  @set:Autowired
  @set:Lazy
  lateinit var glossaryCleanupService: GlossaryCleanupService

  @set:Autowired
  @set:Lazy
  lateinit var slackConfigCleanupService: SlackConfigCleanupService

  @set:Autowired
  @set:Lazy
  lateinit var keyService: KeyService

  @set:Autowired
  @set:Lazy
  lateinit var gitRepositoryConnectionRepository: GitRepositoryConnectionRepository

  @set:Autowired
  @set:Lazy
  lateinit var gitBranchMappingRepository: GitBranchMappingRepository

  @set:Autowired
  @set:Lazy
  lateinit var translationService: TranslationService

  @set:Autowired
  @set:Lazy
  lateinit var importService: ImportService

  @set:Autowired
  @set:Lazy
  lateinit var mtServiceConfigService: MtServiceConfigService

  @set:Autowired
  @set:Lazy
  lateinit var securityService: SecurityService

  @set:Autowired
  @set:Lazy
  lateinit var apiKeyService: ApiKeyService

  @set:Autowired
  @set:Lazy
  lateinit var bigMetaService: BigMetaService

  @set:Autowired
  @set:Lazy
  lateinit var aiPlaygroundResultService: AiPlaygroundResultService

  @set:Autowired
  @set:Lazy
  lateinit var translationMemoryManagementService: TranslationMemoryManagementService

  @Transactional(readOnly = true)
  @Cacheable(cacheNames = [Caches.PROJECTS], key = "#id", unless = "#result == null")
  fun findDto(id: Long): ProjectDto? {
    return projectRepository.find(id)?.let {
      ProjectDto.fromEntity(it)
    }
  }

  @Transactional(readOnly = true)
  @Cacheable(cacheNames = [Caches.PROJECTS], key = "#id")
  fun getDto(id: Long): ProjectDto {
    return findDto(id) ?: throw ProjectNotFoundException(id)
  }

  @Transactional(readOnly = true)
  fun get(id: Long): Project {
    return find(id) ?: throw ProjectNotFoundException(id)
  }

  @Transactional(readOnly = true)
  fun find(id: Long): Project? {
    return projectRepository.find(id)
  }

  @Transactional(readOnly = true)
  fun findAll(ids: Iterable<Long>): List<Project> {
    return projectRepository.findAllById(ids)
  }

  @Transactional(readOnly = true)
  fun findDeleted(id: Long): Project? {
    return projectRepository.findDeleted(id)
  }

  @Transactional(readOnly = true)
  fun getView(id: Long): ProjectWithLanguagesView {
    val userId = authenticationFacade.authenticatedUserOrGuest.id
    val perms = permissionService.getProjectPermissionData(id, userId)
    val withoutPermittedLanguages =
      projectRepository.findViewById(userId, id)
        ?: throw ProjectNotFoundException(id)
    return ProjectWithLanguagesView.fromProjectView(
      withoutPermittedLanguages,
      perms.directPermissions?.translateLanguageIds?.toList(),
    )
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#result.id")
  fun editProject(
    id: Long,
    dto: EditProjectRequest,
  ): Project {
    val project = get(id)
    val wasBranchingEnabled = project.useBranching
    val oldBaseLanguageId = project.baseLanguage?.id
    val oldName = project.name

    if (!dto.useNamespaces && project.namespaces.isNotEmpty()) {
      throw ValidationException(Message.NAMESPACES_CANNOT_BE_DISABLED_WHEN_NAMESPACE_EXISTS)
    }

    project.name = dto.name
    project.description = dto.description
    project.icuPlaceholders = dto.icuPlaceholders
    project.useNamespaces = dto.useNamespaces
    project.useBranching = dto.useBranching
    project.suggestionsMode = dto.suggestionsMode
    project.translationProtection = dto.translationProtection

    if (project.defaultNamespace != null) {
      namespaceService.deleteUnusedNamespaces(listOf(project.defaultNamespace!!))
    }

    if (dto.defaultNamespaceId != null) {
      val namespace =
        project.namespaces.find { it.id == dto.defaultNamespaceId }
          ?: throw BadRequestException(Message.NAMESPACE_NOT_FROM_PROJECT)
      project.defaultNamespace = namespace
    } else {
      project.defaultNamespace = null
    }

    dto.baseLanguageId?.let {
      val language =
        project.languages.find { it.id == dto.baseLanguageId }
          ?: throw BadRequestException(Message.LANGUAGE_NOT_FROM_PROJECT)
      if (language.id != oldBaseLanguageId) {
        resolveSharedTmConflicts(project.id, language.tag, dto.unassignConflictingTms == true)
      }
      project.baseLanguage = language
      languageService.evictCacheForProject(project.id)
    }

    val newSlug = dto.slug
    if (newSlug != null && newSlug != project.slug) {
      validateSlugUniqueness(newSlug)
      project.slug = newSlug
    }

    // if a project has null slug, generate it
    if (project.slug == null) {
      project.slug = generateSlug(project.name, null)
    }

    entityManager.persist(project)

    if (!wasBranchingEnabled && dto.useBranching) {
      branchService.enableBranchingOnProject(project.id)
    }

    val newBaseLanguageId = project.baseLanguage?.id
    if (newBaseLanguageId != null && newBaseLanguageId != oldBaseLanguageId) {
      // Project TM content is virtual (computed from translations at read time), so no rebuild
      // is needed — only the TM's sourceLanguageTag needs to track the project's base language.
      translationMemoryManagementService.updateProjectTmSourceLanguage(project.id)
    }
    if (project.name != oldName) {
      translationMemoryManagementService.renameProjectTm(project.id, project.name)
    }
    return project
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#result.id")
  fun setPublic(
    id: Long,
    public: Boolean,
  ): Project {
    val project = get(id)
    if (project.public != public) {
      if (public) project.suggestionsMode = SuggestionsMode.ENABLED
      businessEventPublisher.publish(
        OnBusinessEventToCaptureEvent(
          eventName = "PROJECT_PUBLIC_SETTINGS_CHANGE",
          projectId = id,
          data = mapOf("public" to public),
        ),
      )
    }
    project.public = public
    return projectRepository.save(project)
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#result.id")
  fun setCommunityPage(
    id: Long,
    dto: CommunityPageRequest,
  ): Project {
    val project = get(id)
    project.communityDescription = dto.communityDescription.nullIfBlank
    project.communityGuidelines = dto.communityGuidelines.nullIfBlank
    project.communityShared = dto.communityShared
    project.communityInContext = dto.communityInContext
    project.communityAppUrl = dto.communityAppUrl?.trim().nullIfBlank
    return projectRepository.save(project)
  }

  /**
   * Shared TMs declare a source language; changing the project base to a different language
   * would leave them misaligned. Without [unassignConflictingTms] this rejects the change and
   * echoes the offending TMs back so the UI can render a confirmation dialog. With the flag —
   * which the frontend only sets after the user explicitly confirms in that dialog — the
   * conflicting assignments are detached in the same transaction as the base-language change.
   *
   * No feature gate on the unassign side on purpose: a project whose org has lost the TM
   * feature can still carry leftover shared-TM assignments, and must be able to rescue itself
   * via a base-language change. `PROJECT_EDIT` is sufficient authorisation.
   */
  private fun resolveSharedTmConflicts(
    projectId: Long,
    newBaseLanguageTag: String,
    unassignConflictingTms: Boolean,
  ) {
    val conflicts =
      translationMemoryManagementService
        .getSharedTmAssignmentsForProject(projectId)
        .filter { it.translationMemory.sourceLanguageTag != newBaseLanguageTag }
    if (conflicts.isEmpty()) return
    if (!unassignConflictingTms) {
      val payload: List<Serializable> =
        conflicts.map {
          hashMapOf<String, Any>(
            "id" to it.translationMemory.id,
            "name" to it.translationMemory.name,
          )
        }
      throw BadRequestException(
        Message.CANNOT_CHANGE_PROJECT_BASE_LANGUAGE_TM_CONFLICT,
        payload,
      )
    }
    translationMemoryManagementService.unassignSharedTmsByProject(
      projectId = projectId,
      translationMemoryIds = conflicts.map { it.translationMemory.id },
    )
  }

  @Transactional(readOnly = true)
  fun findAllPermitted(userAccount: UserAccount): List<ProjectDTO> {
    return projectRepository
      .findAllPermitted(userAccount.id)
      .asSequence()
      .map { result ->
        val project = result[0] as Project
        val permission = result[1] as Permission?
        val organization = result[2] as Organization
        val organizationRole = result[3] as OrganizationRole?
        val scopes =
          permissionService
            .computeProjectPermission(
              organizationRole?.type,
              organization.basePermission,
              permission,
              userAccount.role ?: UserAccount.Role.USER,
              isProjectPublic = project.public,
              asScopedCredential = authenticationFacade.isScopedCredentialFor(userAccount.id),
              isGuest = false,
            ).scopes
        fromEntityAndPermission(project, scopes)
      }.toList()
  }

  @Transactional(readOnly = true)
  fun findAllInOrganization(organizationId: Long): List<Project> {
    return this.projectRepository.findAllByOrganizationOwnerId(organizationId)
  }

  @Transactional(readOnly = true)
  fun findAllActiveInOrganization(organizationId: Long): List<Project> {
    return projectRepository.findAllByOrganizationOwnerIdAndDeletedAtIsNull(organizationId)
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], allEntries = true)
  fun softDeleteAllInOrganization(organizationId: Long) {
    findAllActiveInOrganization(organizationId).forEach { softDeleteProject(it) }
  }

  @Transactional(readOnly = true)
  fun findIdsInDeletedOrganizations(pageable: Pageable): Page<Long> {
    return projectRepository.findIdsInDeletedOrganizations(pageable)
  }

  @Transactional(readOnly = true)
  fun findIncludingDeleted(id: Long): Project? {
    return projectRepository.findById(id).orElse(null)
  }

  @Transactional(readOnly = true)
  fun findAllActive(): List<Project> {
    return projectRepository.findAllByDeletedAtIsNull()
  }

  @Transactional(readOnly = true)
  fun findAllWithQaEnabledInOrganization(organizationId: Long): List<Project> {
    return projectRepository.findAllByOrganizationOwnerIdAndUseQaChecksTrueAndDeletedAtIsNull(organizationId)
  }

  @Transactional(readOnly = true)
  fun findAllWithQaEnabled(): List<Project> {
    return projectRepository.findAllByUseQaChecksTrueAndDeletedAtIsNull()
  }

  private fun addPermittedLanguagesToProjects(
    projectsPage: Page<ProjectView>,
    userId: Long,
  ): Page<ProjectWithLanguagesView> {
    val projectLanguageMap =
      permissionService.getPermittedTranslateLanguagesForProjectIds(
        projectsPage.content.map { it.id },
        userId,
      )
    val newContent =
      projectsPage.content.map {
        ProjectWithLanguagesView.fromProjectView(it, projectLanguageMap[it.id])
      }

    return PageImpl(newContent, projectsPage.pageable, projectsPage.totalElements)
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#id")
  fun deleteProject(id: Long) {
    val project = get(id)
    softDeleteProject(project)
    applicationContext.publishEvent(OnProjectSoftDeleted(project))
  }

  private fun softDeleteProject(project: Project) {
    val currentDate = currentDateProvider.date
    val languages = project.languages
    languages.forEach {
      it.deletedAt = currentDate
    }
    languageService.saveAll(languages)
    project.deletedAt = currentDate
    save(project)
  }

  /**
   * If base language is missing on project it selects language with lowest id
   * It saves updated project and returns project's new baseLanguage
   */
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#projectId")
  fun getOrAssignBaseLanguage(projectId: Long): LanguageDto {
    return languageService.getProjectBaseLanguage(projectId)
  }

  @CacheEvict(cacheNames = [Caches.PROJECTS], allEntries = true)
  fun deleteAllByName(name: String) {
    projectRepository.findAllByName(name).forEach {
      this.deleteProject(it.id)
    }
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#project.id")
  fun removeAvatar(project: Project) {
    avatarService.removeAvatar(project)
  }

  @Transactional
  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#project.id")
  fun setAvatar(
    project: Project,
    avatar: InputStream,
  ) {
    avatarService.setAvatar(project, avatar)
  }

  @Transactional(readOnly = true)
  fun validateSlugUniqueness(slug: String): Boolean {
    return projectRepository.countAllBySlug(slug) < 1
  }

  @Transactional(readOnly = true)
  fun generateSlug(
    name: String,
    oldSlug: String? = null,
  ): String {
    return slugGenerator.generate(name, 3, 60) {
      if (oldSlug == it) {
        return@generate true
      }
      this.validateSlugUniqueness(it)
    }
  }

  @Transactional(readOnly = true)
  fun findPermittedInOrganizationPaged(
    pageable: Pageable,
    search: String?,
    organizationId: Long? = null,
    filters: ProjectFilters? = null,
    literalSearch: Boolean = false,
  ): Page<ProjectWithLanguagesView> {
    val credentialFilters = narrowToCredentialProjects(filters) ?: return Page.empty(pageable)
    return findPermittedInOrganizationPaged(
      pageable = pageable,
      search = search,
      organizationId = organizationId,
      userAccountId = authenticationFacade.authenticatedUser.id,
      filters = credentialFilters,
      literalSearch = literalSearch,
      credentialOrganizationId = authenticationFacade.scopedCredential?.organizationId,
    )
  }

  /** Returns null when the current credential can reach none of the requested projects. */
  private fun narrowToCredentialProjects(filters: ProjectFilters?): ProjectFilters? {
    val credentialProjectIds = authenticationFacade.scopedCredential?.projectIds ?: return filters ?: ProjectFilters()
    val allowedIds = filters?.filterId?.filter { it in credentialProjectIds } ?: credentialProjectIds.toList()
    if (allowedIds.isEmpty()) return null
    return ProjectFilters().apply {
      filterId = allowedIds
      filterNotId = filters?.filterNotId
      filterBaseLanguageTag = filters?.filterBaseLanguageTag
    }
  }

  @Transactional(readOnly = true)
  fun findPermittedInOrganizationPaged(
    pageable: Pageable,
    search: String?,
    organizationId: Long? = null,
    userAccountId: Long,
    filters: ProjectFilters? = ProjectFilters(),
    literalSearch: Boolean = false,
    credentialOrganizationId: Long? = null,
  ): Page<ProjectWithLanguagesView> {
    val withoutPermittedLanguages =
      projectRepository.findAllPermitted(
        userAccountId,
        pageable,
        search,
        organizationId,
        filters ?: ProjectFilters(),
        literalSearch,
        credentialOrganizationId,
        serverRoleSuspended = authenticationFacade.isServerRoleSuspendedFor(userAccountId),
      )
    return addPermittedLanguagesToProjects(withoutPermittedLanguages, userAccountId)
  }

  @Transactional(readOnly = true)
  fun findAllPublicPaged(
    pageable: Pageable,
    search: String?,
    filterContributed: Boolean = false,
  ): Page<ProjectWithLanguagesView> {
    val userAccountId = authenticationFacade.authenticatedUserOrGuest.id
    val projects = findPublicProjectViews(userAccountId, pageable.withoutSort, search, filterContributed)
    return projects.map { ProjectWithLanguagesView.fromProjectView(it, null) }
  }

  private fun findPublicProjectViews(
    userAccountId: Long,
    pageable: Pageable,
    search: String?,
    filterContributed: Boolean,
  ): Page<ProjectView> {
    if (filterContributed) {
      return projectRepository.findAllPublicContributed(userAccountId, pageable, search)
    }
    return projectRepository.findAllPublic(userAccountId, pageable, search)
  }

  @Transactional(readOnly = true)
  fun hasPublicProjects(organizationId: Long): Boolean {
    return projectRepository.hasPublicProjects(organizationId)
  }

  @Transactional(readOnly = true)
  fun getBelowMemberAccessibleProjectIds(
    organizationId: Long,
    userId: Long,
  ): List<Long> {
    return projectRepository.getBelowMemberAccessibleProjectIds(organizationId, userId)
  }

  @CacheEvict(cacheNames = [Caches.PROJECTS], allEntries = true)
  fun saveAll(projects: Collection<Project>): MutableList<Project> = projectRepository.saveAll(projects)

  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#result.id")
  fun save(project: Project): Project {
    val isCreating = project.id == 0L
    projectRepository.save(project)
    if (isCreating) {
      projectHolder.project = ProjectDto.fromEntity(project)
      activityHolder.activityRevision.projectId = projectHolder.project.id
    }
    return project
  }

  @Transactional(readOnly = true)
  fun refresh(project: Project): Project {
    if (project.id == 0L) {
      return project
    }
    return this.projectRepository.findById(project.id).orElseThrow { NotFoundException() }
  }

  @CacheEvict(cacheNames = [Caches.PROJECTS], key = "#projectId")
  fun transferToOrganization(
    projectId: Long,
    organizationId: Long,
  ) {
    val project = get(projectId)
    // Before the connections are read: one that is being created right now waits for this lock.
    entityManager.lock(project, LockModeType.PESSIMISTIC_WRITE)
    val organization = organizationService.find(organizationId) ?: throw NotFoundException()
    if (project.organizationOwner.id != organization.id) {
      glossaryCleanupService.unassignFromAllProjects(project)
      translationMemoryManagementService.unassignAllSharedTmsByProject(projectId)
      translationMemoryManagementService.moveProjectTmToOrganization(projectId, organization)
      slackConfigCleanupService.deleteProjectConfigsOnOrganizationWorkspaces(projectId, project.organizationOwner.id)
      deleteGitRepositoryConnections(projectId)
    }
    project.organizationOwner = organization
    save(project)
  }

  /**
   * A GitHub connection relies on the repository list of the organization the project is leaving.
   * One that is reached with an access token of the project does not.
   */
  private fun deleteGitRepositoryConnections(projectId: Long) {
    val connections =
      gitRepositoryConnectionRepository.findAllByProjectId(projectId).filter { it.provider == GitProvider.GITHUB }
    gitBranchMappingRepository.deleteAll(connections.flatMap { it.branches })
    gitRepositoryConnectionRepository.deleteAll(connections)
  }

  @Transactional(readOnly = true)
  fun findAllByNameAndOrganizationOwner(
    name: String,
    organization: Organization,
  ): List<Project> {
    return projectRepository.findAllByNameAndOrganizationOwner(name, organization)
  }

  @Transactional(readOnly = true)
  fun getProjectsWithDirectPermissions(
    id: Long,
    userIds: List<Long>,
  ): Map<Long, List<Project>> {
    val result = projectRepository.getProjectsWithDirectPermissions(id, userIds)
    return result
      .map { it[0] as Long to it[1] as Project }
      .groupBy { it.first }
      .mapValues { it.value.map { it.second } }
  }

  fun updateLastTaskNumber(
    projectId: Long,
    taskNumber: Long,
  ) {
    val project = get(projectId)
    project.lastTaskNumber = taskNumber
    projectRepository.saveAndFlush(project)
  }
}
