package io.tolgee.api.v2.controllers.branching

import io.tolgee.api.mcp.McpFacade
import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.DryRunMergeBranchRequest
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.enums.BranchKeyMergeChangeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface BranchesFacade : McpFacade {
  fun getBranches(
    pageable: Pageable,
    search: String?,
    literalSearch: Boolean = false,
  ): Page<Branch>

  fun createBranch(
    name: String,
    originBranchId: Long,
  ): Branch

  fun getActiveBranch(name: String): Branch

  fun deleteBranch(branchId: Long)

  fun createMerge(request: DryRunMergeBranchRequest): BranchMerge

  fun getMerge(mergeId: Long): BranchMergeView

  fun refreshMerge(mergeId: Long): BranchMergeView

  fun getMergeChanges(
    mergeId: Long,
    type: BranchKeyMergeChangeType?,
    pageable: Pageable,
  ): Page<BranchMergeChangeView>

  fun resolveMergeConflict(
    mergeId: Long,
    request: ResolveBranchMergeConflictRequest,
  )

  fun resolveAllMergeConflicts(
    mergeId: Long,
    request: ResolveAllBranchMergeConflictsRequest,
  )

  fun applyMerge(
    mergeId: Long,
    deleteBranch: Boolean,
  )
}
