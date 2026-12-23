package io.tolgee.activity.stream

import io.tolgee.activity.data.ActivityType
import io.tolgee.activity.projectActivity.ActivityViewByRevisionsProvider
import io.tolgee.activity.projectActivity.BranchScope
import io.tolgee.dtos.request.activity.ActivityStreamFilters
import io.tolgee.model.views.activity.ProjectActivityView
import io.tolgee.repository.activity.ActivityRevisionRepository
import io.tolgee.service.branching.BranchService
import jakarta.persistence.EntityManager
import jakarta.persistence.Query
import org.springframework.context.ApplicationContext
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Date

@Service
class ActivityStreamService(
  private val entityManager: EntityManager,
  private val applicationContext: ApplicationContext,
  private val activityRevisionRepository: ActivityRevisionRepository,
  private val branchService: BranchService,
) {
  @Transactional(readOnly = true)
  fun findFirstActivityByType(
    projectId: Long,
    visibleTypes: Collection<ActivityType>,
  ): Map<ActivityType, Date> =
    activityRevisionRepository
      .findFirstActivityByType(projectId, visibleTypes.filter { !it.hideInList })
      .associate { (type, timestamp) -> type as ActivityType to timestamp as Date }

  @Transactional(readOnly = true)
  fun find(
    projectId: Long,
    branchName: String?,
    visibleTypes: Collection<ActivityType>,
    filters: ActivityStreamFilters,
    pageable: Pageable,
  ): Page<ProjectActivityView> {
    val branchId = branchService.getActiveNonDefaultBranch(projectId, branchName)?.id
    val conditions = Conditions()
    conditions.add("ar.project_id = :projectId", "projectId" to projectId)
    conditions.add("ar.batch_job_chunk_execution_id is null")
    conditions.addVisibleOnBranch(projectId, branchId)
    conditions.addTypes(filters, visibleTypes.filter { !it.hideInList })
    conditions.addAuthors(filters)
    conditions.addTime(filters)
    conditions.addLanguages(filters)

    val page = PageRequest.of(pageable.pageNumber, minOf(pageable.pageSize, MAX_PAGE_SIZE))
    val total = conditions.createQuery("select count(*)").singleResult as Number
    if (page.offset >= total.toLong()) return PageImpl(emptyList(), page, total.toLong())
    val ids =
      conditions
        .createQuery("select ar.id", "order by ar.timestamp desc, ar.id desc")
        .setFirstResult(page.offset.toInt())
        .setMaxResults(page.pageSize)
        .resultList
        .map { (it as Number).toLong() }
    val revisions = activityRevisionRepository.findAllById(ids).sortedBy { ids.indexOf(it.id) }
    val views =
      ActivityViewByRevisionsProvider(
        applicationContext,
        revisions,
        BranchScope.singleOrDefault(branchId),
        onlyCountInListAbove = MAX_LISTED_ENTITIES_OF_CLASS,
      ).get()
    return PageImpl(views, page, total.toLong())
  }

  private fun Conditions.addVisibleOnBranch(
    projectId: Long,
    branchId: Long?,
  ) {
    val changedOnBranch = "select 1 $MODIFIED_ENTITY and ${onBranch(projectId, branchId)}"
    add("exists ($changedOnBranch)")
    // Merging this with the condition above makes counting about 10x slower.
    add(
      "(ar.type not in (:hiddenWithoutChanges) or exists ($changedOnBranch and $HAS_VISIBLE_CHANGE))",
      "hiddenWithoutChanges" to ActivityType.hiddenWithoutChanges.map { it.name },
    )
  }

  private fun Conditions.onBranch(
    projectId: Long,
    branchId: Long?,
  ): String {
    if (branchId != null) {
      addParam("branchId", branchId)
      return "me.branch_id = :branchId"
    }
    addParam("defaultBranchId", branchService.getDefaultBranch(projectId)?.id ?: NO_ID)
    return "(me.branch_id is null or me.branch_id = :defaultBranchId)"
  }

  private fun Conditions.addTypes(
    filters: ActivityStreamFilters,
    listedTypes: Collection<ActivityType>,
  ) {
    val ofType = "ar.type in (:types)"
    val types = "types" to typesToMatch(filters, listedTypes).namesOrNone()
    if (filters.filterMentions != true) {
      add(ofType, types)
      return
    }
    add(
      """
      ($ofType or (ar.type in (:mentionTypes) and exists (
        select 1 $MODIFIED_ENTITY
          and me.entity_class = 'TranslationComment'
          and me.modifications -> 'text' ->> 'new' like '%@[user:%'
      )))
      """,
      types,
      "mentionTypes" to MENTION_TYPES.filter { it in listedTypes }.namesOrNone(),
    )
  }

  private fun typesToMatch(
    filters: ActivityStreamFilters,
    listedTypes: Collection<ActivityType>,
  ): Collection<ActivityType> {
    if (!filters.filterType.isNullOrEmpty()) return filters.filterType.filter { it in listedTypes }
    if (filters.filterMentions == true) return emptyList()
    return listedTypes
  }

  private fun Collection<ActivityType>.namesOrNone() = map { it.name }.ifEmpty { listOf(NO_TYPE) }

  private fun Conditions.addAuthors(filters: ActivityStreamFilters) {
    filters.filterAuthor?.takeIf { it.isNotEmpty() }?.let {
      add("ar.author_id in (:authorIds)", "authorIds" to it)
    }
    filters.filterNotAuthor?.takeIf { it.isNotEmpty() }?.let {
      add("(ar.author_id is null or ar.author_id not in (:excludeAuthorIds))", "excludeAuthorIds" to it)
    }
  }

  private fun Conditions.addTime(filters: ActivityStreamFilters) {
    filters.filterFrom?.let { add("ar.timestamp >= :from", "from" to Date(it)) }
    filters.filterTo?.let { add("ar.timestamp < :to", "to" to Date(it)) }
  }

  private fun Conditions.addLanguages(filters: ActivityStreamFilters) {
    filters.filterLanguage?.takeIf { it.isNotEmpty() }?.let {
      add(touchesLanguage("in (:languageIds)"), "languageIds" to it)
    }
    filters.filterNotLanguage?.takeIf { it.isNotEmpty() }?.let {
      val touchesExcluded = touchesLanguage("in (:excludeLanguageIds)")
      val touchesOther = touchesLanguage("not in (:excludeLanguageIds)")
      add("(not $touchesExcluded or $touchesOther)", "excludeLanguageIds" to it)
    }
  }

  private fun touchesLanguage(idCondition: String) =
    """
    (exists (
      select 1 from activity_describing_entity de
      where de.activity_revision_id = ar.id and de.entity_class = 'Language' and de.entity_id $idCondition
    ) or exists (
      select 1 $MODIFIED_ENTITY and me.entity_class = 'Language' and me.entity_id $idCondition
    ))
    """

  private inner class Conditions {
    private val conditions = mutableListOf<String>()
    private val params = mutableMapOf<String, Any>()

    fun add(
      condition: String,
      vararg params: Pair<String, Any>,
    ) {
      conditions.add(condition)
      this.params.putAll(params)
    }

    fun addParam(
      name: String,
      value: Any,
    ) {
      params[name] = value
    }

    fun createQuery(
      select: String,
      suffix: String = "",
    ): Query {
      val where = conditions.joinToString(" and ")
      val query = entityManager.createNativeQuery("$select from activity_revision ar where $where $suffix")
      params.forEach { (name, value) -> query.setParameter(name, value) }
      return query
    }
  }

  companion object {
    const val MAX_LISTED_ENTITIES_OF_CLASS = 20
    const val MAX_PAGE_SIZE = 100
    private const val MODIFIED_ENTITY = "from activity_modified_entity me where me.activity_revision_id = ar.id"

    /** Native form of [io.tolgee.repository.activity.ActivityModifiedEntityRepository.HAS_VISIBLE_CHANGE] */
    private const val HAS_VISIBLE_CHANGE = "(not empty_json(me.modifications) or me.entity_class = 'Screenshot')"
    private const val NO_ID = -1L
    private const val NO_TYPE = ""
    private val MENTION_TYPES = listOf(ActivityType.TRANSLATION_COMMENT_ADD, ActivityType.TRANSLATION_COMMENT_EDIT)
  }
}
