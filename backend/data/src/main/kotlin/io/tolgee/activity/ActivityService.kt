package io.tolgee.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.activity.data.RevisionType
import io.tolgee.activity.projectActivity.ActivityViewByRevisionsProvider
import io.tolgee.activity.projectActivity.BranchScope
import io.tolgee.activity.projectActivity.ModificationsByRevisionsProvider
import io.tolgee.activity.projectActivity.ProjectActivityViewByPageableProvider
import io.tolgee.activity.projectActivity.ProjectActivityViewByRevisionProvider
import io.tolgee.dtos.queryResults.ActivityRevisionInfo
import io.tolgee.dtos.queryResults.TranslationHistoryView
import io.tolgee.events.OnProjectActivityStoredEvent
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.key.Namespace
import io.tolgee.model.views.activity.ModifiedEntityView
import io.tolgee.model.views.activity.ProjectActivityView
import io.tolgee.repository.activity.ActivityModifiedEntityRepository
import io.tolgee.repository.activity.ActivityRevisionRepository
import io.tolgee.service.branching.BranchService
import io.tolgee.util.Logging
import io.tolgee.util.flushAndClear
import jakarta.persistence.EntityManager
import org.postgresql.util.PGobject
import org.springframework.context.ApplicationContext
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Service
class ActivityService(
  private val entityManager: EntityManager,
  private val applicationContext: ApplicationContext,
  private val activityModifiedEntityRepository: ActivityModifiedEntityRepository,
  private val objectMapper: ObjectMapper,
  private val jdbcTemplate: JdbcTemplate,
  private val activityRevisionRepository: ActivityRevisionRepository,
  private val branchService: BranchService,
) : Logging {
  @Transactional
  fun storeActivityData(
    activityRevision: ActivityRevision,
    modifiedEntities: ModifiedEntitiesType,
  ) {
    if (!activityRevision.shouldSaveWithoutModification() && modifiedEntities.isEmpty()) {
      return
    }

    assignChangedBranchToEntitiesWithoutBranch(modifiedEntities)

    // let's keep the persistent context small
    entityManager.flushAndClear()

    val mergedActivityRevision = persistActivityRevision(activityRevision)

    persistDescribingRelations(mergedActivityRevision)
    mergedActivityRevision.modifiedEntities = persistModifiedEntities(modifiedEntities)
    applicationContext.publishEvent(OnProjectActivityStoredEvent(this, mergedActivityRevision))
  }

  private fun assignChangedBranchToEntitiesWithoutBranch(modifiedEntities: ModifiedEntitiesType) {
    val entities = modifiedEntities.values.flatMap { it.values }
    val changedBranchId = entities.firstNotNullOfOrNull { it.branchId } ?: return
    entities
      .filter { it.branchId == null && it.entityClass in ENTITIES_WITHOUT_OWN_BRANCH }
      .forEach { it.branchId = changedBranchId }
  }

  /** Clears the persistence context, so it has to be the last write of the caller's transaction. */
  @Transactional
  fun storeSystemActivity(activity: SystemActivity) {
    val revision =
      ActivityRevision().apply {
        type = activity.type
        systemActor = activity.actor
        projectId = activity.projectId
        organizationId = activity.organizationId
        meta = activity.meta
      }
    val entity =
      ActivityModifiedEntity(revision, activity.entityClass.simpleName!!, activity.entityId).apply {
        branchId = activity.branchId
      }
    storeActivityData(revision, mutableMapOf(activity.entityClass to mutableMapOf(activity.entityId to entity)))
  }

  private fun persistModifiedEntities(modifiedEntities: ModifiedEntitiesType): MutableList<ActivityModifiedEntity> {
    val list = modifiedEntities.values.flatMap { it.values }.toMutableList()
    jdbcTemplate.batchUpdate(
      "INSERT INTO activity_modified_entity " +
        "(entity_class, entity_id, describing_data, " +
        "describing_relations, modifications, revision_type, activity_revision_id, branch_id) " +
        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
      list,
      1000,
    ) { ps, entity ->
      ps.setString(1, entity.entityClass)
      ps.setLong(2, entity.entityId)
      ps.setObject(3, getJsonbObject(entity.describingData))
      ps.setObject(4, getJsonbObject(entity.describingRelations))
      ps.setObject(5, getJsonbObject(entity.modifications))
      ps.setInt(6, RevisionType.entries.indexOf(entity.revisionType))
      ps.setLong(7, entity.activityRevision.id)
      ps.setObject(8, entity.branchId)
    }

    return list
  }

  private fun persistDescribingRelations(activityRevision: ActivityRevision) {
    jdbcTemplate.batchUpdate(
      "INSERT INTO activity_describing_entity " +
        "(entity_class, entity_id, data, describing_relations, activity_revision_id) " +
        "VALUES (?, ?, ?, ?, ?)",
      activityRevision.describingRelations,
      1000,
    ) { ps, entity ->
      ps.setString(1, entity.entityClass)
      ps.setLong(2, entity.entityId)
      ps.setObject(3, getJsonbObject(entity.data))
      ps.setObject(4, getJsonbObject(entity.describingRelations))
      ps.setLong(5, activityRevision.id)
    }
  }

  private fun getJsonbObject(data: Any?): PGobject {
    val pgObject = PGobject()
    pgObject.type = "jsonb"
    pgObject.value = objectMapper.writeValueAsString(data)
    return pgObject
  }

  private fun persistActivityRevision(activityRevision: ActivityRevision): ActivityRevision {
    return if (activityRevision.id == 0L) {
      entityManager.persist(activityRevision)
      entityManager.flushAndClear()
      activityRevision
    } else {
      entityManager.getReference(ActivityRevision::class.java, activityRevision.id)
    }
  }

  @Transactional(readOnly = true)
  fun findProjectActivity(
    projectId: Long,
    pageable: Pageable,
    branchName: String? = null,
    types: Collection<ActivityType> = ActivityType.entries,
    viewLanguageIds: Set<Long>?,
  ): Page<ProjectActivityView> {
    val branch = branchService.getActiveNonDefaultBranch(projectId, branchName)
    val defaultBranchId = if (branch == null) branchService.getDefaultBranch(projectId)?.id else null
    return ProjectActivityViewByPageableProvider(
      applicationContext = applicationContext,
      projectId = projectId,
      pageable = pageable,
      branchId = branch?.id,
      defaultBranchId = defaultBranchId,
      types = types,
      viewLanguageIds = viewLanguageIds,
    ).get()
  }

  @Transactional(readOnly = true)
  fun findRevisionType(
    projectId: Long,
    revisionId: Long,
  ): ActivityType? = activityRevisionRepository.find(projectId, revisionId)?.type

  @Transactional(readOnly = true)
  fun isRevisionVisibleInLanguages(
    revisionId: Long,
    viewLanguageIds: Set<Long>?,
  ): Boolean {
    viewLanguageIds ?: return true
    return activityModifiedEntityRepository.hasEntityOutsideHiddenLanguages(revisionId, viewLanguageIds) == true
  }

  @Transactional(readOnly = true)
  fun findPublicContributionsOfUser(
    userId: Long,
    types: Collection<ActivityType>,
    pageable: Pageable,
  ): Page<ProjectActivityView> {
    val revisions = activityRevisionRepository.getPublicContributionsOfUser(userId, types, pageable)
    val views =
      ActivityViewByRevisionsProvider(
        applicationContext,
        revisions.content,
        BranchScope.AllActive,
        viewLanguageIds = null,
      ).get()
    return PageImpl(views, revisions.pageable, revisions.totalElements)
  }

  @Transactional(readOnly = true)
  fun findProjectActivity(revisionId: Long): ProjectActivityView? {
    return ProjectActivityViewByRevisionProvider(
      applicationContext = applicationContext,
      revisionId = revisionId,
      branchScope = BranchScope.AllActive,
      viewLanguageIds = null,
    ).get()
  }

  @Transactional(readOnly = true)
  fun findProjectActivity(
    projectId: Long,
    revisionId: Long,
    branchName: String? = null,
    viewLanguageIds: Set<Long>?,
  ): ProjectActivityView? {
    if (!isRevisionVisibleInLanguages(revisionId, viewLanguageIds)) return null
    val branch = branchService.getActiveNonDefaultBranch(projectId, branchName)
    return ProjectActivityViewByRevisionProvider(
      applicationContext = applicationContext,
      revisionId = revisionId,
      projectId = projectId,
      branchScope = BranchScope.singleOrDefault(branch?.id),
      viewLanguageIds = viewLanguageIds,
    ).get()
  }

  @Transactional(readOnly = true)
  fun getTranslationHistory(
    translationId: Long,
    pageable: Pageable,
  ): Page<TranslationHistoryView> {
    return activityModifiedEntityRepository.getTranslationHistory(
      translationId = translationId,
      pageable = pageable,
      ignoredActivityTypes = listOf(ActivityType.TRANSLATION_COMMENT_ADD),
    )
  }

  fun getRevisionModifications(
    projectId: Long,
    revisionId: Long,
    pageable: Pageable,
    filterEntityClass: List<String>?,
    branchName: String? = null,
    viewLanguageIds: Set<Long>?,
  ): Page<ModifiedEntityView> {
    val branch = branchService.getActiveNonDefaultBranch(projectId, branchName)
    val provider =
      ModificationsByRevisionsProvider(
        applicationContext,
        projectId,
        listOf(revisionId),
        pageable,
        filterEntityClass,
        branch?.id,
        viewLanguageIds,
      )
    return provider.get()
  }

  @Transactional(readOnly = true)
  fun findOrganizationActivity(
    organizationId: Long,
    types: Collection<ActivityType>,
    entityClass: String,
    entityId: Long?,
    pageable: Pageable,
  ): Page<ProjectActivityView> {
    val revisions =
      activityRevisionRepository.getForOrganization(organizationId, types, entityClass, entityId, pageable)
    val views =
      ActivityViewByRevisionsProvider(
        applicationContext,
        revisions.content,
        BranchScope.Default,
        viewLanguageIds = null,
      ).get()
    return PageImpl(views, revisions.pageable, revisions.totalElements)
  }

  /** Not found unless the revision belongs to the organization, to no project, and is one of the [types]. */
  @Transactional(readOnly = true)
  fun getOrganizationRevisionModifications(
    organizationId: Long,
    revisionId: Long,
    types: Collection<ActivityType>,
    pageable: Pageable,
    filterEntityClass: List<String>?,
  ): Page<ModifiedEntityView> {
    activityRevisionRepository.findForOrganization(organizationId, revisionId, types) ?: throw NotFoundException()
    return ModificationsByRevisionsProvider(
      applicationContext,
      projectId = null,
      listOf(revisionId),
      pageable,
      filterEntityClass,
      branchId = null,
      viewLanguageIds = null,
    ).get()
  }

  fun hasModifiedEntitiesOnBranch(
    revisionId: Long,
    branchId: Long,
  ): Boolean {
    return activityModifiedEntityRepository.hasModifiedEntitiesOnBranch(revisionId, branchId)
  }

  fun findActivityRevisionInfo(id: Long): ActivityRevisionInfo? {
    return activityRevisionRepository.findInfo(id)
  }

  fun findModifiedEntitiesByRevisionId(revisionId: Long): List<ActivityModifiedEntity> {
    return activityModifiedEntityRepository.findByRevisionId(revisionId)
  }

  private fun ActivityRevision.shouldSaveWithoutModification(): Boolean {
    val type = this.type ?: return false
    return type.saveWithoutModification
  }

  companion object {
    private val ENTITIES_WITHOUT_OWN_BRANCH = setOf(Namespace::class.simpleName)
  }
}
