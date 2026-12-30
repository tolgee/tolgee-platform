package io.tolgee.activity.projectActivity

import io.tolgee.activity.data.ActivityType
import io.tolgee.model.Project_
import io.tolgee.model.Screenshot
import io.tolgee.model.UserAccount
import io.tolgee.model.activity.ActivityDescribingEntity
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityModifiedEntity_
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.activity.ActivityRevision_
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.Branch_
import io.tolgee.model.views.activity.ModifiedEntityView
import io.tolgee.model.views.activity.ProjectActivityView
import io.tolgee.repository.activity.ActivityModifiedEntityRepository
import io.tolgee.repository.activity.ActivityRevisionRepository
import io.tolgee.service.security.UserAccountService
import jakarta.persistence.EntityManager
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.Join
import jakarta.persistence.criteria.Predicate
import jakarta.persistence.criteria.Root
import org.springframework.context.ApplicationContext

class ActivityViewByRevisionsProvider(
  private val applicationContext: ApplicationContext,
  private val revisions: Collection<ActivityRevision>,
  private val branchScope: BranchScope,
  /**
   * For Activities, which have onlyCountInList = true in io.tolgee.activity.data.ActivityType,
   * this parameter specifies what's the maximum per-entity modification to be included in the list.
   */
  private val onlyCountInListAbove: Int = 0,
  private val viewLanguageIds: Set<Long>?,
) {
  val userAccountService: UserAccountService =
    applicationContext.getBean(UserAccountService::class.java)

  private val activityRevisionRepository: ActivityRevisionRepository =
    applicationContext.getBean(ActivityRevisionRepository::class.java)

  private val activityModifiedEntityRepository: ActivityModifiedEntityRepository =
    applicationContext.getBean(ActivityModifiedEntityRepository::class.java)

  private val entityManager: EntityManager =
    applicationContext.getBean(EntityManager::class.java)

  private lateinit var authors: Map<Long, UserAccount>
  private lateinit var modifiedEntities: Map<Long, List<ModifiedEntityView>>
  private lateinit var revisionIds: MutableList<Long>
  private lateinit var counts: MutableMap<Long, MutableMap<String, Long>>
  private lateinit var allDataReturningActivityTypes: List<ActivityType>
  private lateinit var allRelationData: MutableMap<Long, MutableList<ActivityDescribingEntity>>
  private lateinit var rawModifiedEntities: List<ActivityModifiedEntity>
  private lateinit var entityExistences: Map<Pair<String, Long>, Boolean>
  private lateinit var params: Map<Long, Any?>

  fun get(): List<ProjectActivityView> {
    prepareData()

    return revisions.map { revision ->
      val author = authors[revision.authorId]
      val actingAuthor = authors[revision.actingAuthorId]
      ProjectActivityView(
        revisionId = revision.id,
        projectId = revision.projectId,
        timestamp = revision.timestamp.time,
        type = revision.type ?: ActivityType.UNKNOWN,
        authorId = revision.authorId,
        authorUsername = author?.username,
        authorName = author?.name,
        authorAvatarHash = author?.avatarHash,
        authorDeleted = author?.deletedAt != null,
        actingAuthorId = actingAuthor?.id,
        actingAuthorName = actingAuthor?.name,
        actingAuthorUsername = actingAuthor?.username,
        actingAuthorAvatarHash = actingAuthor?.avatarHash,
        actingAuthorDeleted = actingAuthor?.deletedAt != null,
        systemActor = revision.systemActor,
        meta = revision.meta,
        modifications = modifiedEntities[revision.id],
        counts = counts[revision.id],
        params = params[revision.id],
      )
    }
  }

  private fun prepareData() {
    revisionIds = revisions.map { it.id }.toMutableList()

    allDataReturningActivityTypes = ActivityType.entries.filter { !it.onlyCountsInList }

    counts = getCounts()

    rawModifiedEntities = withoutHiddenLanguages(getModifiedEntitiesRaw())

    allRelationData = RelationDataProvider(entityManager, rawModifiedEntities).provide()

    entityExistences = getEntityExistences()

    modifiedEntities = this.getModifiedEntities()

    params = getParams()

    authors = getAuthors(revisions)
  }

  private fun getParams(): Map<Long, Any?> {
    val result = mutableMapOf<Long, Any?>()

    revisions
      .filter { it.type?.paramsProvider != null }
      .groupBy { it.type?.paramsProvider }
      .forEach { (providerClass, revisions) ->
        providerClass ?: return@forEach
        val revisionIds = revisions.map { it.id }
        applicationContext
          .getBean(providerClass.java)
          .provide(revisionIds, branchScope, viewLanguageIds)
          .forEach(result::put)
      }

    return result
  }

  private fun getCounts(): MutableMap<Long, MutableMap<String, Long>> {
    val allowedTypes = ActivityType.entries.filter { it.onlyCountsInList }
    val counts: MutableMap<Long, MutableMap<String, Long>> = mutableMapOf()
    activityRevisionRepository
      .getModifiedEntityTypeCounts(
        revisionIds = revisionIds,
        allowedTypes = allowedTypes,
        branchId = branchScope.singleBranchId,
        allActiveBranches = branchScope == BranchScope.AllActive,
        viewLanguageIds = viewLanguageIds,
      ).forEach { (revisionId, entityClass, count) ->
        counts
          .computeIfAbsent(revisionId as Long) { mutableMapOf() }
          .computeIfAbsent(entityClass as String) { count as Long }
      }
    return counts
  }

  private fun getAuthors(revisions: Collection<ActivityRevision>) =
    userAccountService
      .getAllByIdsIncludingDeleted(
        revisions.flatMap { listOfNotNull(it.authorId, it.actingAuthorId) }.toSet(),
      ).associateBy { it.id }

  private fun getModifiedEntities(): Map<Long, List<ModifiedEntityView>> {
    val factory = ModifiedEntityViewFactory(entityExistences, allRelationData)
    return rawModifiedEntities
      .groupBy { it.activityRevision.id }
      .mapValues { (_, modifiedEntities) ->
        modifiedEntities.map { modifiedEntity ->
          factory.create(modifiedEntity)
        }
      }
  }

  private fun getEntityExistences(): Map<Pair<String, Long>, Boolean> {
    return EntityExistenceProvider(applicationContext, rawModifiedEntities, allRelationData).provide()
  }

  private fun getModifiedEntitiesRaw(): List<ActivityModifiedEntity> {
    val cb = entityManager.criteriaBuilder
    val query = cb.createQuery(ActivityModifiedEntity::class.java)
    val root = query.from(ActivityModifiedEntity::class.java)
    val revision = root.join(ActivityModifiedEntity_.activityRevision)

    val filter = getClassesToExpandFilter(cb, revision, root)

    val whereConditions = mutableListOf<Predicate>()
    whereConditions.add(filter)
    whereConditions.add(revision.get(ActivityRevision_.id).`in`(revisionIds))
    whereConditions.add(getBranchPredicate(cb, query, root, revision))
    ActivityType.entries.forEach {
      it.restrictEntitiesInList?.let { restrictEntitiesInList ->
        val restrictedEntityNames = restrictEntitiesInList.map { it.simpleName }
        whereConditions.add(
          cb.or(
            cb.notEqual(revision.get(ActivityRevision_.type), it),
            root.get(ActivityModifiedEntity_.entityClass).`in`(restrictedEntityNames),
          ),
        )
      }
    }

    query.where(cb.and(*whereConditions.toTypedArray()))
    query.orderBy(cb.asc(root.get(ActivityModifiedEntity_.entityId)))
    return entityManager.createQuery(query).resultList
  }

  private fun withoutHiddenLanguages(entities: List<ActivityModifiedEntity>): List<ActivityModifiedEntity> {
    if (viewLanguageIds == null || entities.isEmpty()) return entities
    val visibleIds =
      activityModifiedEntityRepository
        .getIdsOutsideHiddenLanguages(entities.map { it.activityRevision.id }.distinct(), viewLanguageIds)
        .map { (revisionId, entityClass, entityId) -> Triple(revisionId, entityClass, entityId) }
        .toSet()
    return entities.filter { Triple(it.activityRevision.id, it.entityClass, it.entityId) in visibleIds }
  }

  private fun getBranchPredicate(
    cb: CriteriaBuilder,
    query: jakarta.persistence.criteria.CriteriaQuery<*>,
    root: Root<ActivityModifiedEntity>,
    revision: Join<ActivityModifiedEntity, ActivityRevision>,
  ): Predicate {
    val branchPath = root.get(ActivityModifiedEntity_.branchId)
    if (branchScope is BranchScope.Single) {
      return cb.equal(branchPath, branchScope.branchId)
    }

    val subquery = query.subquery(Long::class.java)
    val branch = subquery.from(Branch::class.java)
    subquery.select(branch.get(Branch_.id))
    subquery.where(
      *listOfNotNull(
        cb.equal(branch.get(Branch_.project).get(Project_.id), revision.get(ActivityRevision_.projectId)),
        cb.isNull(branch.get(Branch_.deletedAt)),
        cb.isTrue(branch.get(Branch_.isDefault)).takeIf { branchScope == BranchScope.Default },
      ).toTypedArray(),
    )

    return cb.or(
      cb.isNull(branchPath),
      branchPath.`in`(subquery),
    )
  }

  private fun getClassesToExpandFilter(
    cb: CriteriaBuilder,
    revision: Join<ActivityModifiedEntity, ActivityRevision>,
    root: Root<ActivityModifiedEntity>,
  ): Predicate {
    val toExpand = classesToExpand

    val expandFilters =
      toExpand.map {
        cb.and(
          cb.equal(revision.get(ActivityRevision_.id), it.key),
          root.get(ActivityModifiedEntity_.entityClass).`in`(it.value),
        )
      }

    val allActivityTypeFilter = revision.get(ActivityRevision_.type).`in`(allDataReturningActivityTypes)

    if (expandFilters.isEmpty()) {
      return allActivityTypeFilter
    }

    val filter =
      cb.or(
        cb.and(*expandFilters.toTypedArray(), getVisibleChangePredicate(cb, root)),
        allActivityTypeFilter,
      )

    return filter
  }

  private fun getVisibleChangePredicate(
    cb: CriteriaBuilder,
    root: Root<ActivityModifiedEntity>,
  ): Predicate {
    val hasNoModification =
      cb.function("empty_json", Boolean::class.javaObjectType, root.get(ActivityModifiedEntity_.modifications))
    return cb.or(
      cb.isFalse(hasNoModification),
      cb.equal(root.get(ActivityModifiedEntity_.entityClass), Screenshot::class.simpleName),
    )
  }

  private val classesToExpand: Map<Long, Set<String>>
    by lazy {
      counts
        .mapNotNull { (revisionId, counts) ->
          val allowedClasses =
            counts.entries
              .filter { it.value <= onlyCountInListAbove }
              .map { it.key }
              .toSet()
          if (allowedClasses.isEmpty()) {
            return@mapNotNull null
          }
          revisionId to allowedClasses
        }.toMap()
    }
}
