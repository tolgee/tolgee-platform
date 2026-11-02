package io.tolgee.model.branching

import io.tolgee.activity.annotation.ActivityEntityDescribingPaths
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.model.EntityWithId
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.branching.snapshot.KeySnapshot
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.validation.constraints.NotNull
import java.util.Date

/**
 * Represents a merge operation between branches within a project. This entity stores details
 * about the source and target branches of the merge, along with their respective revision numbers.
 */
@Entity
@Table(
  indexes = [
    Index(name = "branch_merge_source_branch_id", columnList = "source_branch_id"),
    Index(name = "branch_merge_target_branch_id", columnList = "target_branch_id"),
  ],
)
@ActivityLoggedEntity
@ActivityEntityDescribingPaths(["sourceBranch", "targetBranch"])
class BranchMerge :
  StandardAuditModel(),
  EntityWithId {
  @ManyToOne(targetEntity = Branch::class)
  @JoinColumn(name = "source_branch_id", nullable = false)
  @NotNull
  lateinit var sourceBranch: Branch

  @ManyToOne(targetEntity = Branch::class)
  @JoinColumn(name = "target_branch_id", nullable = false)
  @NotNull
  lateinit var targetBranch: Branch

  @Column(nullable = false)
  var sourceRevision: Int = 0

  @Column(nullable = false)
  var targetRevision: Int = 0

  @Column(nullable = true)
  var mergedAt: Date? = null

  @Embedded
  var filters: BranchMergeFilters = BranchMergeFilters()

  @OneToMany(
    targetEntity = BranchMergeChange::class,
    orphanRemoval = true,
    mappedBy = "branchMerge",
    cascade = [CascadeType.ALL],
  )
  var changes: MutableList<BranchMergeChange> = mutableListOf()

  val isRevisionValid: Boolean
    get() = sourceRevision == sourceBranch.revision && targetRevision == targetBranch.revision

  val isResolved: Boolean
    get() = changes.none { !it.excluded && !it.isResolved }

  val isReadyToMerge: Boolean
    get() = isRevisionValid && isResolved

  val isSelective: Boolean
    get() = changes.any { it.excluded } || filters != BranchMergeFilters()

  val isUpdate: Boolean
    get() = targetBranch.originBranch?.id == sourceBranch.id

  val childBranch: Branch
    get() {
      if (isUpdate) return targetBranch
      return sourceBranch
    }

  val originBranch: Branch
    get() {
      if (isUpdate) return sourceBranch
      return targetBranch
    }

  fun sourceKeyIdOf(snapshot: KeySnapshot): Long {
    if (isUpdate) return snapshot.originalKeyId
    return snapshot.branchKeyId
  }

  fun targetKeyIdOf(snapshot: KeySnapshot): Long {
    if (isUpdate) return snapshot.branchKeyId
    return snapshot.originalKeyId
  }

  val isMerged: Boolean
    get() = mergedAt != null

  fun markMerged(at: Date) {
    changes.clear()
    mergedAt = at
  }
}
