package io.tolgee.repository.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.activity.data.RevisionType
import io.tolgee.dtos.queryResults.ActivityRevisionInfo
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.repository.ProjectRepository.Companion.PUBLIC_PROJECT_VISIBILITY
import io.tolgee.repository.activity.ActivityModifiedEntityRepository.Companion.HAS_VISIBLE_CHANGE
import io.tolgee.repository.activity.ActivityModifiedEntityRepository.Companion.NOT_IN_HIDDEN_LANGUAGE
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface ActivityRevisionRepository : JpaRepository<ActivityRevision, Long> {
  @Query(value = VISIBLE_IN_PROJECT, countQuery = "select count(ar.id) $VISIBLE_IN_PROJECT")
  fun getForProject(
    projectId: Long,
    pageable: Pageable,
    types: List<ActivityType>,
    branchId: Long? = null,
    defaultBranchId: Long? = null,
    hiddenWithoutChanges: List<ActivityType> = ActivityType.hiddenWithoutChanges,
  ): Page<ActivityRevision>

  @Query(value = VISIBLE_IN_LANGUAGES, countQuery = "select count(ar.id) $VISIBLE_IN_LANGUAGES")
  fun getForProjectInLanguages(
    projectId: Long,
    pageable: Pageable,
    types: List<ActivityType>,
    viewLanguageIds: Collection<Long>,
    branchId: Long? = null,
    defaultBranchId: Long? = null,
    hiddenWithoutChanges: List<ActivityType> = ActivityType.hiddenWithoutChanges,
  ): Page<ActivityRevision>

  @Query(
    """
    from ActivityRevision ar
    where ar.organizationId = :organizationId and ar.projectId is null and ar.type in :types
    and (
      :entityId is null
      or exists (
        select 1 from ActivityModifiedEntity me
        where me.activityRevision = ar and me.entityClass = :entityClass and me.entityId = :entityId
      )
      or exists (
        select 1 from ActivityDescribingEntity de
        where de.activityRevision = ar and de.entityClass = :entityClass and de.entityId = :entityId
      )
    )
    order by ar.id desc
  """,
  )
  fun getForOrganization(
    organizationId: Long,
    types: Collection<ActivityType>,
    entityClass: String,
    entityId: Long?,
    pageable: Pageable,
  ): Page<ActivityRevision>

  @Query(
    """
    from ActivityRevision ar
    where ar.id = :revisionId and ar.organizationId = :organizationId and ar.projectId is null and ar.type in :types
  """,
  )
  fun findForOrganization(
    organizationId: Long,
    revisionId: Long,
    types: Collection<ActivityType>,
  ): ActivityRevision?

  @Query(
    """
      from ActivityRevision ar
      join Project r on r.id = ar.projectId
      left join r.baseLanguage bl
      left join r.organizationOwner o
      where ar.authorId = :userId and ar.type in :types and $PUBLIC_PROJECT_VISIBILITY
      order by ar.timestamp desc, ar.id desc
    """,
    countQuery = """
      select count(ar.id)
      from ActivityRevision ar
      join Project r on r.id = ar.projectId
      left join r.baseLanguage bl
      left join r.organizationOwner o
      where ar.authorId = :userId and ar.type in :types and $PUBLIC_PROJECT_VISIBILITY
    """,
  )
  fun getPublicContributionsOfUser(
    userId: Long,
    types: Collection<ActivityType>,
    pageable: Pageable,
  ): Page<ActivityRevision>

  @Query(
    """
      select ar.id, me.entityClass, count(me)
      from ActivityRevision ar 
      join ar.modifiedEntities me
      left join Branch b on me.branchId = b.id
      where ar.id in :revisionIds
      and ar.type in :allowedTypes
      and (:viewLanguageIds is null or $NOT_IN_HIDDEN_LANGUAGE)
      and $HAS_VISIBLE_CHANGE
      and $IN_BRANCH_SCOPE
      group by ar.id, me.entityClass
    """,
  )
  fun getModifiedEntityTypeCounts(
    revisionIds: List<Long>,
    allowedTypes: Collection<ActivityType>,
    branchId: Long? = null,
    allActiveBranches: Boolean = false,
    viewLanguageIds: Collection<Long>?,
  ): List<Array<Any>>

  @Query(
    """
      select ar.id,
        sum(case when me.entityClass = 'Key' and me.revisionType = :added then 1 else 0 end),
        sum(case when me.entityClass = 'Translation' and me.revisionType <> :deleted then 1 else 0 end)
      from ActivityRevision ar
      join ar.modifiedEntities me
      left join Branch b on me.branchId = b.id
      where ar.id in :revisionIds
      and me.entityClass in ('Key', 'Translation')
      and (:viewLanguageIds is null or $NOT_IN_HIDDEN_LANGUAGE)
      and $HAS_VISIBLE_CHANGE
      and $IN_BRANCH_SCOPE
      group by ar.id
    """,
  )
  fun getImportedKeyAndTranslationCounts(
    revisionIds: List<Long>,
    branchId: Long?,
    allActiveBranches: Boolean,
    viewLanguageIds: Collection<Long>?,
    added: RevisionType = RevisionType.ADD,
    deleted: RevisionType = RevisionType.DEL,
  ): List<Array<Any>>

  @Query(
    """
      select count(ar.id) as count, function('to_char', ar.timestamp, 'yyyy-MM-dd') as date
      from ActivityRevision ar
      where ar.projectId = :projectId
      group by date
      order by date
    """,
  )
  fun getProjectDailyActivity(projectId: Long): List<Array<Any>>

  @Query(
    """
      select count(ar.id) as count, function('to_char', ar.timestamp, 'yyyy-MM-dd') as date
      from ActivityRevision ar
      where ar.projectId = :projectId and ar.type in :types
      group by date
      order by date
    """,
  )
  fun getProjectDailyActivityOfTypes(
    projectId: Long,
    types: Collection<ActivityType>,
  ): List<Array<Any>>

  @Query(
    """
    from ActivityRevision ar where ar.id = :revisionId and (ar.projectId = :projectId or :projectId is null) 
  """,
  )
  fun find(
    projectId: Long?,
    revisionId: Long,
  ): ActivityRevision?

  @Query(
    """
    select new io.tolgee.dtos.queryResults.ActivityRevisionInfo(
      ar.id,
      ar.projectId,
      size(ar.modifiedEntities),
      ar.type,
      case 
          when exists (
              select 1 from ActivityModifiedEntity me
              where me.activityRevision = ar 
              and me.entityClass in ('Translation', 'Key', 'Project', 'Language')
          ) then true 
          else false 
      end
    )
    from ActivityRevision ar
    where ar.id = :id
  """,
  )
  fun findInfo(id: Long): ActivityRevisionInfo?

  companion object {
    private const val ON_BRANCH =
      "((:branchId is not null and me.branchId = :branchId) " +
        "or (:branchId is null and (me.branchId is null or me.branchId = :defaultBranchId)))"

    /**
     * Don't merge the two `exists` conditions: Postgres then reads every modified entity of the project to count
     * the revisions.
     */
    private const val VISIBLE_IN_PROJECT = """
    from ActivityRevision ar
    where ar.projectId = :projectId and ar.type is not null and ar.batchJobChunkExecution is null and ar.type in :types
    and exists (
      select 1 from ActivityModifiedEntity me where me.activityRevision = ar and $ON_BRANCH
    )
    and (
      ar.type not in :hiddenWithoutChanges
      or exists (
        select 1 from ActivityModifiedEntity me where me.activityRevision = ar and $ON_BRANCH and $HAS_VISIBLE_CHANGE
      )
    )
    """

    /**
     * The merged `exists` is faster here, unlike in [VISIBLE_IN_PROJECT]: checking the language reads each row anyway.
     */
    private const val VISIBLE_IN_LANGUAGES = """
    from ActivityRevision ar
    where ar.projectId = :projectId and ar.batchJobChunkExecution is null and ar.type in :types
    and exists (
      select 1 from ActivityModifiedEntity me
      where me.activityRevision = ar and $ON_BRANCH and $NOT_IN_HIDDEN_LANGUAGE
      and (ar.type not in :hiddenWithoutChanges or $HAS_VISIBLE_CHANGE)
    )
    """

    private const val IN_BRANCH_SCOPE = """(
      (:allActiveBranches = true and (me.branchId is null or b.deletedAt is null and b.id is not null))
      or (b.id = :branchId and b.deletedAt is null)
      or (:allActiveBranches = false and :branchId is null and (me.branchId is null or b.isDefault))
    )"""
  }
}
