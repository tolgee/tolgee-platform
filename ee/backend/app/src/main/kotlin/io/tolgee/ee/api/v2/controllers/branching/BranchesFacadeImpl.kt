package io.tolgee.ee.api.v2.controllers.branching

import io.tolgee.api.mcp.checkValid
import io.tolgee.api.v2.controllers.branching.BranchesFacade
import io.tolgee.constants.Feature
import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.DryRunMergeBranchRequest
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.ee.api.v2.hateoas.model.branching.CreateBranchModel
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.branching.BranchService
import io.tolgee.service.project.ProjectFeatureGuard
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class BranchesFacadeImpl(
  private val branchService: BranchService,
  private val projectHolder: ProjectHolder,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val authenticationFacade: AuthenticationFacade,
  private val validator: Validator,
) : BranchesFacade {
  override fun getBranches(
    pageable: Pageable,
    search: String?,
    literalSearch: Boolean,
  ): Page<Branch> {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.getBranches(projectHolder.project.id, pageable, search, literalSearch)
  }

  override fun createBranch(
    name: String,
    originBranchId: Long,
  ): Branch {
    validator.checkValid(CreateBranchModel(name, originBranchId))
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.createBranch(
      projectHolder.project.id,
      name,
      originBranchId,
      authenticationFacade.authenticatedUserEntity,
    )
  }

  override fun getActiveBranch(name: String): Branch {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.getActiveBranch(projectHolder.project.id, name)
  }

  override fun deleteBranch(branchId: Long) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.deleteBranch(projectHolder.project.id, branchId)
  }

  override fun createMerge(request: DryRunMergeBranchRequest): BranchMerge {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.dryRunMerge(projectHolder.project.id, request)
  }

  override fun getMerge(mergeId: Long): BranchMergeView {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.getBranchMergeView(projectHolder.project.id, mergeId)
  }

  override fun refreshMerge(mergeId: Long): BranchMergeView {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.refreshMerge(projectHolder.project.id, mergeId)
  }

  override fun getMergeChanges(
    mergeId: Long,
    type: BranchKeyMergeChangeType?,
    pageable: Pageable,
  ): Page<BranchMergeChangeView> {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    return branchService.getBranchMergeChanges(projectHolder.project.id, mergeId, type, pageable)
  }

  override fun resolveMergeConflict(
    mergeId: Long,
    request: ResolveBranchMergeConflictRequest,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.resolveConflict(projectHolder.project.id, mergeId, request)
  }

  override fun resolveAllMergeConflicts(
    mergeId: Long,
    request: ResolveAllBranchMergeConflictsRequest,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.resolveAllConflicts(projectHolder.project.id, mergeId, request)
  }

  override fun applyMerge(
    mergeId: Long,
    deleteBranch: Boolean,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.applyMerge(projectHolder.project.id, mergeId, deleteBranch)
  }
}
