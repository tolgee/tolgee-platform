package io.tolgee.model.branching

import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.model.EntityWithId
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.Key
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction

/**
 * Represents a change that occurred during a branch merge. This entity is used to record the nature
 * of the change, the keys involved in the merge, and the resolution applied to the change.
 *
 * The `BranchMergeChange` entity ties the branch merge process to specific changes in branch keys.
 * It encapsulates details about the source and target keys, the type of change that occurred, and
 * the resolution applied in cases of conflict.
 *
 * The change type is represented by the [BranchKeyMergeChangeType] enum, indicating whether the key
 * was added, updated, deleted, or caused a conflict. Resolution strategy can be defined
 * using the `BranchKeyMergeResolutionType` enum. If [change] is [BranchKeyMergeChangeType.CONFLICT],
 * user must solve resolution.
 */
@Entity
@Table(
  indexes = [
    Index(name = "branch_merge_change_key_snapshot_id", columnList = "key_snapshot_id"),
  ],
)
@ActivityLoggedEntity
class BranchMergeChange :
  StandardAuditModel(),
  EntityWithId {
  @ManyToOne(targetEntity = BranchMerge::class)
  @JoinColumn(name = "branch_merge_id", nullable = false)
  lateinit var branchMerge: BranchMerge

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "source_key_id", nullable = true)
  @OnDelete(action = OnDeleteAction.SET_NULL)
  var sourceKey: Key? = null

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "target_key_id", nullable = true)
  @OnDelete(action = OnDeleteAction.SET_NULL)
  var targetKey: Key? = null

  /** The baseline both keys were compared with. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "key_snapshot_id", nullable = true)
  @OnDelete(action = OnDeleteAction.SET_NULL)
  var keySnapshot: KeySnapshot? = null

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  lateinit var change: BranchKeyMergeChangeType

  @Column(nullable = true)
  @Enumerated(EnumType.STRING)
  var resolution: BranchKeyMergeResolutionType? = null

  @Column(nullable = false)
  @ColumnDefault("false")
  var excluded: Boolean = false

  @Column(nullable = false)
  @ColumnDefault("false")
  var hiddenByFilters: Boolean = false

  val isResolved: Boolean
    get() = resolution != null

  /** The API can resolve an addition or a deletion as target, which keeps the target as it is. */
  val isDeclined: Boolean
    get() =
      change in setOf(BranchKeyMergeChangeType.ADD, BranchKeyMergeChangeType.DELETE) &&
        resolution == BranchKeyMergeResolutionType.TARGET
}
