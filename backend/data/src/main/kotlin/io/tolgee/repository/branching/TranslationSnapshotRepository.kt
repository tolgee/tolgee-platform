package io.tolgee.repository.branching

import io.tolgee.model.branching.snapshot.TranslationSnapshot
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface TranslationSnapshotRepository : JpaRepository<TranslationSnapshot, Long> {
  @Modifying
  @Query(
    """
    delete from TranslationSnapshot ts
    where ts.keySnapshot.id in (select ks.id from KeySnapshot ks where ks.project.id = :projectId)
    """,
  )
  fun deleteAllByProjectId(projectId: Long)

  @Modifying
  @Query(
    """
    delete from TranslationSnapshot ts
    where ts.language = :languageTag
      and ts.keySnapshot.id in (select ks.id from KeySnapshot ks where ks.project.id = :projectId)
    """,
  )
  fun deleteAllByLanguage(
    projectId: Long,
    languageTag: String,
  )

  @Modifying
  @Query(
    """
    update TranslationSnapshot ts set ts.language = :newTag
    where ts.language = :oldTag
      and ts.keySnapshot.id in (select ks.id from KeySnapshot ks where ks.project.id = :projectId)
    """,
  )
  fun renameLanguage(
    projectId: Long,
    oldTag: String,
    newTag: String,
  )

  @Modifying
  @Query(
    nativeQuery = true,
    value = """
    update branch_translation_snapshot
    set labels = (labels - cast(:oldName as text)) || to_jsonb(cast(:newName as text))
    where jsonb_exists(labels, :oldName)
      and key_snapshot_id in (select id from branch_key_snapshot where project_id = :projectId)
    """,
  )
  fun renameLabel(
    projectId: Long,
    oldName: String,
    newName: String,
  )

  @Modifying
  @Query(
    nativeQuery = true,
    value = """
    update branch_translation_snapshot
    set labels = labels - cast(:name as text)
    where jsonb_exists(labels, :name)
      and key_snapshot_id in (select id from branch_key_snapshot where project_id = :projectId)
    """,
  )
  fun removeLabel(
    projectId: Long,
    name: String,
  )
}
