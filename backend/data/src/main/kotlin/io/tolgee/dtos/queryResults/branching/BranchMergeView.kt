package io.tolgee.dtos.queryResults.branching

import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeFilters
import java.util.Date

data class BranchMergeView(
  val id: Long,
  val sourceBranch: Branch,
  val targetBranch: Branch,
  val mergedAt: Date?,
  val revisionsMatch: Boolean,
  val keyAdditionsCount: Long,
  val keyDeletionsCount: Long,
  val keyModificationsCount: Long,
  val keyUnresolvedConflictsCount: Long,
  val keyResolvedConflictsCount: Long,
  val keyExcludedCount: Long,
  val keyExcludedAdditionsCount: Long,
  val keyExcludedDeletionsCount: Long,
  val keyExcludedModificationsCount: Long,
  val keyExcludedConflictsCount: Long,
  val uncompletedTasksCount: Long,
  val filters: BranchMergeFilters,
  val sourceHasChildren: Boolean,
  val previewVersion: Long,
) {
  val isUpdate: Boolean
    get() = BranchMerge.isUpdate(sourceBranch, targetBranch)

  val canDeleteSourceBranch: Boolean
    get() = !isUpdate && !sourceBranch.isDefault && !sourceBranch.isProtected && !sourceHasChildren

  val isSelective: Boolean
    get() = keyExcludedCount > 0 || filters != BranchMergeFilters()
}
