package io.tolgee.repository

import io.tolgee.model.Project
import io.tolgee.model.SEQUENCE_NAME
import io.tolgee.model.dataImport.ImportKey
import io.tolgee.model.key.Key
import io.tolgee.model.key.Tag
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.Date

@Repository
@Lazy
interface TagRepository : JpaRepository<Tag, Long> {
  fun findByProjectAndName(
    project: Project,
    name: String,
  ): Tag?

  @Query(
    """
    from Tag t where t.project.id = :projectId
    and (
      :search is null
      or (:literalSearch = false and lower(name) like lower(concat('%', cast(:search as text),'%')))
      or (:literalSearch = true and locate(lower(cast(:search as text)), lower(name)) > 0)
    )
  """,
  )
  fun findAllByProject(
    projectId: Long,
    search: String? = null,
    pageable: Pageable,
    literalSearch: Boolean = false,
  ): Page<Tag>

  @Query(
    """
    from Tag t where t.project.id = :projectId and t.name in :tags
  """,
  )
  fun findAllByProject(
    projectId: Long,
    tags: Collection<String>,
  ): List<Tag>

  @Query(
    """
    from Key k
    left join fetch k.keyMeta km
    left join fetch km.tags
    where k.id in :keyIds
  """,
  )
  fun getKeysWithTags(keyIds: Iterable<Long>): List<Key>

  @Query(
    """
    select k.id as keyId, t.name as tagName from Key k
    join k.keyMeta km
    join km.tags t
    where t.project.id = :projectId and t.name in :tagNames
  """,
  )
  fun getKeyIdsWithTagNames(
    projectId: Long,
    tagNames: Collection<String>,
  ): List<KeyIdWithTagName>

  interface KeyIdWithTagName {
    val keyId: Long
    val tagName: String
  }

  @Query(
    """
    from ImportKey k
    join fetch k.keyMeta km
    join fetch km.tags
    where k.id in :keyIds
  """,
  )
  fun getImportKeysWithTags(keyIds: Iterable<Long>): List<ImportKey>

  /**
   * Deletes tags atomically: only removes a tag if it has no remaining keyMeta links at delete time.
   *
   * This avoids the race condition where two concurrent transactions each check emptiness before
   * either has flushed their join-table removal — both see the other's link, both skip the delete,
   * and the tag survives with zero keyMetas.
   *
   * flushAutomatically = true is required so that pending key_meta_tags removals are written
   * before this DELETE FROM tag runs (same reason as deleteByIdIn).
   */
  @Transactional
  @Modifying(flushAutomatically = true)
  @Query(
    """
    delete from Tag t where t.id in :tagIds
    and not exists (
        select km from KeyMeta km
        join km.tags tg
        where tg.id = t.id
    )
    """,
  )
  fun deleteUnusedByIdIn(tagIds: Collection<Long>)

  fun findAllByProjectId(projectId: Long): List<Tag>

  @Modifying(flushAutomatically = true)
  @Query(
    """
    delete from tag t
    where t.project_id = :projectId
      and not exists (
        select 1 from key_meta_tags kmt
        join key_meta km on km.id = kmt.key_metas_id
        where kmt.tags_id = t.id
      )
  """,
    nativeQuery = true,
  )
  fun deleteAllUnused(projectId: Long)

  @Modifying
  @Query(
    """
    insert into tag (id, name, project_id, created_at, updated_at)
    select nextval('$SEQUENCE_NAME'), name, :projectId, :now, :now from unnest(:names) as name
    on conflict (project_id, name) do nothing
    """,
    nativeQuery = true,
  )
  fun insertMissing(
    projectId: Long,
    names: Array<String>,
    now: Date,
  )

  @Query(
    """
    from Tag t where t.project.id = :projectId and t.id = :tagId
  """,
  )
  fun findByIdAndProjectId(
    tagId: Long,
    projectId: Long,
  ): Tag?

  @Query(
    """
    from Tag t left join fetch t.keyMetas km where t.project.id = :projectId and t.id = :tagId
  """,
  )
  fun findWithKeyMetasFetched(
    projectId: Long,
    tagId: Long,
  ): Tag?
}
