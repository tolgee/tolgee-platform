package io.tolgee.model.branching

import io.tolgee.activity.annotation.ActivityEntityDescribingPaths
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.model.EntityWithId
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.key.Key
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
import org.hibernate.annotations.ColumnDefault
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

  /** Grows with every refresh and change of the filters, exclusions and resolutions, so a client applies what it shows. */
  @Column(nullable = false)
  @ColumnDefault("0")
  var previewVersion: Long = 0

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

  val offeredChanges: List<BranchMergeChange>
    get() = changes.filter { !it.hiddenByFilters }

  val includedChanges: List<BranchMergeChange>
    get() = offeredChanges.filter { !it.excluded }

  val takesEverything: Boolean
    get() = includedChanges.size == changes.size

  val isResolved: Boolean
    get() = includedChanges.all { it.isResolved }

  val isReadyToMerge: Boolean
    get() = isRevisionValid && isResolved

  val isUpdate: Boolean
    get() = isUpdate(sourceBranch, targetBranch)

  val childBranch: Branch
    get() {
      if (isUpdate) return targetBranch
      return sourceBranch
    }

  fun originKeyIdOf(
    sourceKey: Key,
    targetKey: Key,
  ): Long {
    if (isUpdate) return sourceKey.id
    return targetKey.id
  }

  fun childKeyIdOf(
    sourceKey: Key,
    targetKey: Key,
  ): Long {
    if (isUpdate) return targetKey.id
    return sourceKey.id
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

  fun markPreviewChanged() {
    previewVersion++
  }

  fun markMerged(at: Date) {
    changes.clear()
    mergedAt = at
  }

  companion object {
    fun isUpdate(
      sourceBranch: Branch,
      targetBranch: Branch,
    ): Boolean = targetBranch.originBranch?.id == sourceBranch.id
  }
}
