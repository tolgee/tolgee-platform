package io.tolgee.service.branching

import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeConflictView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.DryRunMergeBranchRequest
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.dtos.request.branching.SetBranchMergeChangesExcludedRequest
import io.tolgee.model.UserAccount
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.repository.branching.BranchRepositoryOss
import io.tolgee.repository.branching.KeyMetaSnapshotRepository
import io.tolgee.repository.branching.KeySnapshotRepositoryOss
import io.tolgee.repository.branching.TranslationSnapshotRepository
import io.tolgee.repository.contentDelivery.ContentDeliveryConfigRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class BranchServiceOssStub(
  branchRepository: BranchRepositoryOss,
  branchMergeService: BranchMergeService,
  contentDeliveryConfigRepository: ContentDeliveryConfigRepository,
  keySnapshotRepository: KeySnapshotRepositoryOss,
  translationSnapshotRepository: TranslationSnapshotRepository,
  keyMetaSnapshotRepository: KeyMetaSnapshotRepository,
) : AbstractBranchService(
    branchRepository,
    branchMergeService,
    contentDeliveryConfigRepository,
    keySnapshotRepository,
    translationSnapshotRepository,
    keyMetaSnapshotRepository,
  ) {
  override fun getBranches(
    projectId: Long,
    page: Pageable,
    search: String?,
    literalSearch: Boolean,
  ): Page<Branch> {
    return Page.empty()
  }

  override fun renameBranch(
    projectId: Long,
    branchId: Long,
    name: String,
  ): Branch {
    throw UnsupportedOperationException()
  }

  override fun setProtected(
    projectId: Long,
    branchId: Long,
    isProtected: Boolean,
  ): Branch {
    throw UnsupportedOperationException()
  }

  override fun createBranch(
    projectId: Long,
    name: String,
    originBranchId: Long,
    author: UserAccount,
    isProtected: Boolean,
  ): Branch {
    throw UnsupportedOperationException()
  }

  override fun deleteBranch(
    projectId: Long,
    branchId: Long,
  ) {
    throw UnsupportedOperationException()
  }

  override fun dryRunMerge(
    projectId: Long,
    request: DryRunMergeBranchRequest,
  ): BranchMerge {
    throw UnsupportedOperationException()
  }

  override fun getBranchMergeView(
    projectId: Long,
    mergeId: Long,
  ): BranchMergeView {
    throw UnsupportedOperationException()
  }

  override fun refreshMerge(
    projectId: Long,
    mergeId: Long,
    filters: BranchMergeFilters?,
  ): BranchMergeView {
    throw UnsupportedOperationException()
  }

  override fun getBranchMerges(
    projectId: Long,
    pageable: Pageable,
  ): Page<BranchMergeView> {
    return Page.empty()
  }

  override fun getBranchMergeConflicts(
    projectId: Long,
    branchMergeId: Long,
    pageable: Pageable,
  ): Page<BranchMergeConflictView> {
    throw UnsupportedOperationException()
  }

  override fun getBranchMergeChanges(
    projectId: Long,
    branchMergeId: Long,
    type: BranchKeyMergeChangeType?,
    pageable: Pageable,
  ): Page<BranchMergeChangeView> {
    return Page.empty()
  }

  override fun getBranchMergeChange(
    projectId: Long,
    branchMergeId: Long,
    changeId: Long,
  ): BranchMergeChangeView {
    throw UnsupportedOperationException()
  }

  override fun resolveConflict(
    projectId: Long,
    mergeId: Long,
    request: ResolveBranchMergeConflictRequest,
  ) {
    throw UnsupportedOperationException()
  }

  override fun resolveAllConflicts(
    projectId: Long,
    mergeId: Long,
    request: ResolveAllBranchMergeConflictsRequest,
  ) {
    throw UnsupportedOperationException()
  }

  override fun setChangesExcluded(
    projectId: Long,
    mergeId: Long,
    request: SetBranchMergeChangesExcludedRequest,
  ) {
    throw UnsupportedOperationException()
  }

  override fun applyMerge(
    projectId: Long,
    mergeId: Long,
    deleteBranch: Boolean?,
    previewVersion: Long?,
  ) {
    throw UnsupportedOperationException()
  }

  override fun deleteMerge(
    projectId: Long,
    mergeId: Long,
  ) {
    throw UnsupportedOperationException()
  }

  override fun enableBranchingOnProject(projectId: Long) {
    throw UnsupportedOperationException()
  }
}
