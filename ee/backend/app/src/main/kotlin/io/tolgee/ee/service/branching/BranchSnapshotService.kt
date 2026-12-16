package io.tolgee.ee.service.branching

import io.tolgee.ee.data.branching.AppliedChange
import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.ee.data.branching.signature
import io.tolgee.ee.repository.branching.KeySnapshotRepository
import io.tolgee.ee.service.branching.merging.MergeSnapshots
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.snapshot.KeyMetaSnapshot
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.branching.snapshot.TranslationSnapshot
import io.tolgee.model.key.Key
import io.tolgee.repository.KeyRepository
import jakarta.persistence.EntityManager
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.util.LinkedHashMap

@Service
class BranchSnapshotService(
  private val keySnapshotRepository: KeySnapshotRepository,
  private val keyRepository: KeyRepository,
  private val entityManager: EntityManager,
) {
  @Transactional
  fun createInitialSnapshot(
    projectId: Long,
    sourceBranch: Branch,
    targetBranch: Branch,
  ) {
    deleteSnapshots(targetBranch.id)
    insertKeySnapshots(projectId, sourceBranch, targetBranch)
    insertTranslationSnapshots(targetBranch.id)
    insertKeyMetaSnapshots(targetBranch.id)
  }

  private fun getBranchFilter(
    keyAlias: String,
    isDefault: Boolean,
    paramName: String,
  ): String {
    return if (isDefault) {
      "($keyAlias.branch_id = :$paramName OR $keyAlias.branch_id IS NULL)"
    } else {
      "$keyAlias.branch_id = :$paramName"
    }
  }

  private fun insertKeySnapshots(
    projectId: Long,
    sourceBranch: Branch,
    targetBranch: Branch,
  ) {
    // Read data from targetBranch (just copied from sourceBranch within the same transaction).
    // Read original_key_id from sourceBranch for merge-analyzer correlation.
    val sql =
      """
      INSERT INTO branch_key_snapshot (
        id, name, namespace, is_plural, plural_arg_name, max_char_limit,
        original_key_id, branch_key_id, branch_id, project_id,
        screenshot_references, created_at, updated_at
      )
      SELECT
        nextval('hibernate_sequence'),
        tk.name,
        ns.name,
        tk.is_plural,
        tk.plural_arg_name,
        tk.max_char_limit,
        sk.id,
        tk.id,
        :targetBranchId,
        :projectId,
        (SELECT coalesce(jsonb_agg(jsonb_build_object(
            'screenshotId', ksr.screenshot_id,
            'positions', ksr.positions,
            'originalText', ksr.original_text
        )), '[]'::jsonb)
        FROM key_screenshot_reference ksr WHERE ksr.key_id = tk.id),
        now(), now()
      FROM key tk
      LEFT JOIN namespace ns ON ns.id = tk.namespace_id
      JOIN key sk ON sk.project_id = :projectId
                 AND ${getBranchFilter("sk", sourceBranch.isDefault, "sourceBranchId")}
                 AND sk.name = tk.name
                 AND coalesce(sk.namespace_id, -1) = coalesce(tk.namespace_id, -1)
                 AND sk.deleted_at IS NULL
      WHERE tk.project_id = :projectId
        AND tk.branch_id = :targetBranchId
        AND tk.deleted_at IS NULL
      """.trimIndent()

    entityManager
      .createNativeQuery(sql)
      .setParameter("projectId", projectId)
      .setParameter("sourceBranchId", sourceBranch.id)
      .setParameter("targetBranchId", targetBranch.id)
      .executeUpdate()
  }

  /**
   * Inserts translation snapshots by joining directly to the already-committed
   * branch_key_snapshot rows for the given branch, avoiding a temporary table.
   */
  private fun insertTranslationSnapshots(branchId: Long) {
    val sql =
      """
      INSERT INTO branch_translation_snapshot (
        id, language, value, state, labels, key_snapshot_id, created_at, updated_at
      )
      SELECT
        nextval('hibernate_sequence'),
        lang.tag,
        coalesce(t.text, ''),
        t.state,
        (SELECT coalesce(jsonb_agg(l.name), '[]'::jsonb)
         FROM translation_label tl
         JOIN label l ON l.id = tl.label_id
         WHERE tl.translation_id = t.id),
        ks.id,
        now(), now()
      FROM translation t
      JOIN language lang ON lang.id = t.language_id
      JOIN branch_key_snapshot ks ON ks.branch_key_id = t.key_id AND ks.branch_id = :branchId
      """.trimIndent()

    entityManager.createNativeQuery(sql).setParameter("branchId", branchId).executeUpdate()
  }

  /**
   * Inserts key meta snapshots by joining directly to the already-committed
   * branch_key_snapshot rows for the given branch, avoiding a temporary table.
   */
  private fun insertKeyMetaSnapshots(branchId: Long) {
    val sql =
      """
      INSERT INTO branch_key_meta_snapshot (
        id, description, custom, usage_context, tags, key_snapshot_id, created_at, updated_at
      )
      SELECT
        nextval('hibernate_sequence'),
        km.description,
        km.custom,
        km.usage_context,
        (SELECT coalesce(jsonb_agg(t.name), '[]'::jsonb)
         FROM key_meta_tags kmt
         JOIN tag t ON t.id = kmt.tags_id
         WHERE kmt.key_metas_id = km.id),
        ks.id,
        now(), now()
      FROM key_meta km
      JOIN branch_key_snapshot ks ON ks.branch_key_id = km.key_id AND ks.branch_id = :branchId
      """.trimIndent()

    entityManager.createNativeQuery(sql).setParameter("branchId", branchId).executeUpdate()
  }

  @Transactional
  fun advanceSnapshot(
    merge: BranchMerge,
    applied: List<AppliedChange>,
  ) {
    deleteAbandonedSnapshots(merge)
    if (applied.isEmpty()) {
      return
    }
    val child = merge.childBranch
    val ids = applied.map { originAndChild(merge, it.sourceKey?.id, it.targetKey.id) }
    val originIds = ids.mapNotNull { it.first }
    val childIds = ids.mapNotNull { it.second }
    val stale = findAllByKeyIds(child, originIds, childIds) + applied.mapNotNull { it.snapshot }
    keySnapshotRepository.deleteAll(stale)
    keySnapshotRepository.flush()
    val fresh =
      applied.mapNotNull { change ->
        val source = change.sourceKey ?: return@mapNotNull null
        val (originId, childId) = originAndChild(merge, source.id, change.targetKey.id)
        snapshotOf(source, originId, childId, child)
      }
    keySnapshotRepository.saveAll(fresh)
    invalidateOpenMerges(child)
  }

  /**
   * A baseline nobody can use any more would later hide a new key of the same name and content. It stays while
   * a key of that name lives on either branch, because a merge may still pair the key with it.
   */
  private fun deleteAbandonedSnapshots(merge: BranchMerge) {
    val gone = getSnapshotKeysWithBothKeysGone(merge.childBranch.id)
    if (gone.isEmpty()) {
      return
    }
    val branchIds = setOf(merge.sourceBranch.id, merge.targetBranch.id)
    val live =
      keyRepository
        .findActiveByProjectIdAndNames(merge.childBranch.project.id, gone.map { it.name }.toSet())
        .filter { it.branch == null || it.branch?.id in branchIds }
        .map { it.signature }
        .toSet()
    keySnapshotRepository.deleteAll(gone.filter { KeySignature(it.namespace, it.name) !in live })
  }

  /**
   * Open merges of the branch were resolved against the old baseline. Keeping the target changes no key, so
   * nothing else would move the revision that marks them as outdated.
   */
  private fun invalidateOpenMerges(child: Branch) {
    entityManager
      .createQuery("update Branch b set b.revision = b.revision + 1 where b.id = :id")
      .setParameter("id", child.id)
      .executeUpdate()
  }

  private fun <T> originAndChild(
    merge: BranchMerge,
    sourceSide: T,
    targetSide: T,
  ): Pair<T, T> {
    if (merge.isUpdate) return sourceSide to targetSide
    return targetSide to sourceSide
  }

  private fun snapshotOf(
    source: Key,
    originalKeyId: Long,
    branchKeyId: Long,
    child: Branch,
  ): KeySnapshot {
    val snapshot =
      KeySnapshot(
        name = source.name,
        namespace = source.namespace?.name,
        isPlural = source.isPlural,
        pluralArgName = source.pluralArgName,
        maxCharLimit = source.maxCharLimit,
        originalKeyId = originalKeyId,
        branchKeyId = branchKeyId,
      )
    snapshot.project = child.project
    snapshot.branch = child
    snapshot.translations =
      source.translations
        .map { translation ->
          TranslationSnapshot(translation.language.tag, translation.text ?: "", translation.state).also {
            it.labels = translation.labels.map { label -> label.name }.toMutableSet()
            it.keySnapshot = snapshot
          }
        }.toMutableList()
    snapshot.keyMetaSnapshot =
      source.keyMeta?.let { meta ->
        KeyMetaSnapshot(
          meta.description,
          meta.custom?.let { LinkedHashMap(it) },
          meta.tags.map { it.name }.toMutableSet(),
          meta.usageContext,
        ).also { it.keySnapshot = snapshot }
      }
    snapshot.screenshotReferences = source.toScreenshotViews().toMutableSet()
    return snapshot
  }

  fun getSnapshotKeys(branchId: Long): List<KeySnapshot> = keySnapshotRepository.findAllByBranchId(branchId)

  fun getSnapshotKeysWithBothKeysGone(branchId: Long): List<KeySnapshot> =
    keySnapshotRepository.findAllWithBothKeysGone(branchId)

  fun getMergeSnapshots(merge: BranchMerge): MergeSnapshots {
    // Read before anything is applied: the merge deletes and renames keys, which changes this result.
    val withBothKeysGone = getSnapshotKeysWithBothKeysGone(merge.childBranch.id)
    return MergeSnapshots(merge, { getSnapshotKeys(merge.childBranch.id) }, { withBothKeysGone })
  }

  fun getMergeSnapshots(
    merge: BranchMerge,
    sourceKeyIds: Collection<Long>,
    targetKeyIds: Collection<Long>,
  ): MergeSnapshots {
    val (originKeyIds, childKeyIds) = originAndChild(merge, sourceKeyIds, targetKeyIds)
    return MergeSnapshots(
      merge,
      { findAllByKeyIds(merge.childBranch, originKeyIds, childKeyIds).toList() },
      { getSnapshotKeysWithBothKeysGone(merge.childBranch.id) },
    )
  }

  private fun findAllByKeyIds(
    child: Branch,
    originKeyIds: Collection<Long>,
    childKeyIds: Collection<Long>,
  ): Set<KeySnapshot> =
    (
      keySnapshotRepository.findAllByBranchIdAndOriginalKeyIdIn(child.id, originKeyIds) +
        keySnapshotRepository.findAllByBranchIdAndBranchKeyIdIn(child.id, childKeyIds)
    ).toSet()

  fun deleteSnapshots(branchId: Long) {
    entityManager
      .createNativeQuery(
        """
        delete from branch_key_meta_snapshot
        where key_snapshot_id in (
          select id from branch_key_snapshot where branch_id = :branchId
        )
        """.trimIndent(),
      ).setParameter("branchId", branchId)
      .executeUpdate()
    entityManager
      .createNativeQuery(
        """
        delete from branch_translation_snapshot
        where key_snapshot_id in (
          select id from branch_key_snapshot where branch_id = :branchId
        )
        """.trimIndent(),
      ).setParameter("branchId", branchId)
      .executeUpdate()
    entityManager
      .createNativeQuery("delete from branch_key_snapshot where branch_id = :branchId")
      .setParameter("branchId", branchId)
      .executeUpdate()
  }
}
