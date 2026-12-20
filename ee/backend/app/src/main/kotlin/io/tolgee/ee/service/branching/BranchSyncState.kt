package io.tolgee.ee.service.branching

import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.model.branching.BranchMerge
import org.springframework.stereotype.Component

@Component
class BranchSyncState(
  private val branchRepository: BranchRepository,
) {
  fun markNothingToApply(merge: BranchMerge) {
    if (merge.isUpdate) {
      branchRepository.setOriginRevision(merge.targetBranch.id, merge.sourceRevision)
      return
    }
    branchRepository.setMergedRevision(merge.sourceBranch.id, merge.sourceRevision)
  }

  fun markApplied(
    merge: BranchMerge,
    keepsSourceBranch: Boolean,
    takesEverything: Boolean,
    revisionRaise: Int,
  ) {
    if (merge.isUpdate) {
      markUpdateApplied(merge, takesEverything, revisionRaise)
      return
    }
    if (keepsSourceBranch) markMergeApplied(merge, takesEverything, revisionRaise)
  }

  private fun markUpdateApplied(
    merge: BranchMerge,
    takesEverything: Boolean,
    revisionRaise: Int,
  ) {
    val child = merge.targetBranch
    if (takesEverything) branchRepository.setOriginRevision(child.id, merge.sourceRevision)
    val hadNothingToMerge = child.mergedRevision == merge.targetRevision
    if (hadNothingToMerge) branchRepository.setMergedRevision(child.id, merge.targetRevision + revisionRaise)
  }

  private fun markMergeApplied(
    merge: BranchMerge,
    takesEverything: Boolean,
    revisionRaise: Int,
  ) {
    val child = merge.sourceBranch
    if (takesEverything) branchRepository.setMergedRevision(child.id, merge.sourceRevision + revisionRaise)
    val wasUpToDate = child.originRevision == merge.targetRevision
    if (wasUpToDate) branchRepository.setOriginRevision(child.id, merge.targetRevision + revisionRaise)
  }
}
