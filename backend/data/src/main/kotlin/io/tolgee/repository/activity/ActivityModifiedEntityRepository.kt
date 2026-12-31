package io.tolgee.repository.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.dtos.queryResults.TranslationHistoryView
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityModifiedEntityId
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface ActivityModifiedEntityRepository : JpaRepository<ActivityModifiedEntity, ActivityModifiedEntityId> {
  @Query(
    """
    select ame.modifications as modifications, ar.timestamp as timestamp,
    u.name as authorName, u.avatarHash as authorAvatarHash, u.username as authorEmail,
    u.id as authorId, u.deletedAt as authorDeletedAt, ame.revisionType as revisionType,
    ar.systemActor as systemActor
    from ActivityModifiedEntity ame 
    join ame.activityRevision ar
    left join UserAccount u on ar.authorId = u.id
    where ame.entityClass = 'Translation' and ame.entityId = :translationId
    and ar.type not in :ignoredActivityTypes
    and (u.id is not null or ar.systemActor is not null)
  """,
  )
  fun getTranslationHistory(
    translationId: Long,
    pageable: Pageable,
    ignoredActivityTypes: List<ActivityType>,
  ): Page<TranslationHistoryView>

  @Query(
    """
    select case when count(ame) > 0 then true else false end
    from ActivityModifiedEntity ame
    where ame.activityRevision.id = :revisionId and ame.branchId = :branchId
    """,
  )
  fun hasModifiedEntitiesOnBranch(
    revisionId: Long,
    branchId: Long,
  ): Boolean

  @Query("select distinct ame.branchId from ActivityModifiedEntity ame where ame.activityRevision.id = :revisionId")
  fun findBranchIds(revisionId: Long): List<Long?>

  @Query(
    """
      select me from ActivityModifiedEntity me
        left join Branch b on me.branchId = b.id
        where (:projectId is null or me.activityRevision.projectId = :projectId)
        and me.activityRevision.id in :revisionIds
        and $HAS_VISIBLE_CHANGE
        and (:filterEntityClass is null or me.entityClass in :filterEntityClass)
        and (:viewLanguageIds is null or $NOT_IN_HIDDEN_LANGUAGE)
        and ((b.id = :branchId and b.deletedAt is null) or (:branchId is null and (me.branchId is null or b.isDefault)))
        order by me.activityRevision.id, me.entityClass, me.entityId
    """,
  )
  fun getModifiedEntities(
    projectId: Long?,
    revisionIds: List<Long>,
    filterEntityClass: List<String>?,
    pageable: Pageable,
    branchId: Long? = null,
    viewLanguageIds: Collection<Long>?,
  ): Page<ActivityModifiedEntity>

  @Query(
    """
    select case when exists (
      select 1 from ActivityModifiedEntity me where me.activityRevision = ar and $NOT_IN_HIDDEN_LANGUAGE
    ) then true else false end
    from ActivityRevision ar
    where ar.id = :revisionId
    """,
  )
  fun hasEntityOutsideHiddenLanguages(
    revisionId: Long,
    viewLanguageIds: Collection<Long>,
  ): Boolean?

  @Query(
    """
    select me.activityRevision.id, me.entityClass, me.entityId from ActivityModifiedEntity me
    where me.activityRevision.id in :revisionIds and $NOT_IN_HIDDEN_LANGUAGE
    """,
  )
  fun getIdsOutsideHiddenLanguages(
    revisionIds: Collection<Long>,
    viewLanguageIds: Collection<Long>,
  ): List<Array<Any>>

  @Query(
    """
    from ActivityModifiedEntity ame
    where ame.activityRevision.id = :revisionId
    """,
  )
  fun findByRevisionId(revisionId: Long): List<ActivityModifiedEntity>

  @Query(
    """
    select count(distinct t.key.id)
    from ActivityModifiedEntity ame
      join Translation t on t.id = ame.entityId
      left join Branch b on ame.branchId = b.id
    where ame.activityRevision.id = :revisionId
      and ame.entityClass = 'Translation'
      and (
        cast(jsonb_exists(ame.modifications, 'text') as boolean) = true
        or cast(jsonb_exists(ame.modifications, 'state') as boolean) = true
      )
      and (b is null or b.isDefault)
    """,
  )
  fun countModifiedTranslationKeys(revisionId: Long): Long

  @Query(
    """
    select distinct t.language.tag
    from ActivityModifiedEntity ame
      join Translation t on t.id = ame.entityId
      left join Branch b on ame.branchId = b.id
    where ame.activityRevision.id = :revisionId
      and ame.entityClass = 'Translation'
      and (
        cast(jsonb_exists(ame.modifications, 'text') as boolean) = true
        or cast(jsonb_exists(ame.modifications, 'state') as boolean) = true
      )
      and (b is null or b.isDefault)
    """,
  )
  fun findModifiedTranslationLanguageTags(revisionId: Long): List<String>

  companion object {
    private const val HAS_CHANGED_FIELD = "cast(empty_json(me.modifications) as boolean) = false"
    private const val IS_ENTITY_WITHOUT_LOGGED_FIELDS = "me.entityClass = 'Screenshot'"

    /**
     * Comments logged by versions before 3.244.0 and QA issues have no language relation, only their translation has it.
     *
     * Don't rewrite the subquery to `exists`: Postgres then hashes the describing entities of all projects.
     */
    const val NOT_IN_HIDDEN_LANGUAGE = """(
      me.entityClass not in ('Translation', 'TranslationComment', 'TranslationSuggestion', 'TranslationQaIssue')
      or coalesce(
        cast(function('jsonb_extract_path_text', me.describingRelations, 'language', 'entityId') as Long),
        (
          select cast(function('jsonb_extract_path_text', de.describingRelations, 'language', 'entityId') as Long)
          from ActivityDescribingEntity de
          where de.activityRevision = me.activityRevision
          and de.entityClass = 'Translation'
          and de.entityId =
            cast(function('jsonb_extract_path_text', me.describingRelations, 'translation', 'entityId') as Long)
        )
      ) in :viewLanguageIds
    )"""
    const val HAS_VISIBLE_CHANGE = "($HAS_CHANGED_FIELD or $IS_ENTITY_WITHOUT_LOGGED_FIELDS)"
  }
}
