package io.tolgee.ee.api.v2.controllers.branching

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.activity.RequestActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.api.v2.controllers.branching.BranchesFacade
import io.tolgee.configuration.sort.AllowedSort
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeConflictView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.ApplyBranchMergeRequest
import io.tolgee.dtos.request.branching.DryRunMergeBranchRequest
import io.tolgee.dtos.request.branching.RefreshBranchMergeRequest
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.dtos.request.branching.SetBranchMergeChangesExcludedRequest
import io.tolgee.ee.api.v2.hateoas.assemblers.branching.BranchMergeChangeModelAssembler
import io.tolgee.ee.api.v2.hateoas.assemblers.branching.BranchMergeConflictModelAssembler
import io.tolgee.ee.api.v2.hateoas.assemblers.branching.BranchMergeModelAssembler
import io.tolgee.ee.api.v2.hateoas.assemblers.branching.BranchMergeRefModelAssembler
import io.tolgee.ee.api.v2.hateoas.assemblers.branching.BranchModelAssembler
import io.tolgee.ee.api.v2.hateoas.model.branching.BranchMergeChangeModel
import io.tolgee.ee.api.v2.hateoas.model.branching.BranchMergeConflictModel
import io.tolgee.ee.api.v2.hateoas.model.branching.BranchMergeModel
import io.tolgee.ee.api.v2.hateoas.model.branching.BranchMergeRefModel
import io.tolgee.ee.api.v2.hateoas.model.branching.BranchModel
import io.tolgee.ee.api.v2.hateoas.model.branching.CreateBranchModel
import io.tolgee.ee.api.v2.hateoas.model.branching.RenameBranchModel
import io.tolgee.ee.api.v2.hateoas.model.branching.SetBranchProtectedModel
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiOrderExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.security.authorization.UseDefaultPermissions
import io.tolgee.service.branching.BranchService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.security.SecurityService
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.hateoas.PagedModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection", "SpringJavaInjectionPointsAutowiringInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/projects/{projectId:[0-9]+}/branches",
    "/v2/projects/branches",
  ],
)
@OpenApiOrderExtension(9)
@Tag(name = "Branches", description = "Branching operations")
class BranchController(
  private val branchService: BranchService,
  private val projectHolder: ProjectHolder,
  private val branchModelAssembler: BranchModelAssembler,
  private val pagedBranchResourceAssembler: PagedResourcesAssembler<Branch>,
  private val branchMergeModelAssembler: BranchMergeModelAssembler,
  private val pagedBranchMergeResourceAssembler: PagedResourcesAssembler<BranchMergeView>,
  private val branchMergeConflictModelAssembler: BranchMergeConflictModelAssembler,
  private val pagedBranchMergeConflictResourceAssembler: PagedResourcesAssembler<BranchMergeConflictView>,
  private val branchMergeChangeModelAssembler: BranchMergeChangeModelAssembler,
  private val pagedBranchMergeChangeResourceAssembler: PagedResourcesAssembler<BranchMergeChangeView>,
  private val branchMergeRefModelAssembler: BranchMergeRefModelAssembler,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val branchesFacade: BranchesFacade,
  private val securityService: SecurityService,
) {
  @PostMapping(value = [""])
  @Operation(summary = "Create branch")
  @RequestActivity(ActivityType.BRANCH_CREATE)
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @AllowApiAccess
  @OpenApiOrderExtension(2)
  fun create(
    @RequestBody @Valid branch: CreateBranchModel,
  ): BranchModel {
    val created = branchesFacade.createBranch(branch.name, branch.originBranchId, branch.isProtected)
    return branchModelAssembler.toModel(created)
  }

  @GetMapping(value = [""])
  @Operation(summary = "Get all branches")
  @AllowApiAccess
  @UseDefaultPermissions
  @OpenApiOrderExtension(1)
  fun all(
    @ParameterObject
    @AllowedSort("name", "createdAt")
    pageable: Pageable,
    @RequestParam("search", required = false)
    search: String?,
  ): PagedModel<BranchModel> {
    val branches = branchesFacade.getBranches(pageable, search)
    return pagedBranchResourceAssembler.toModel(branches, branchModelAssembler)
  }

  @GetMapping(value = ["/find"])
  @Operation(summary = "Get branch by name, or the default branch if name is not provided")
  @AllowApiAccess
  @UseDefaultPermissions
  @OpenApiOrderExtension(2)
  fun find(
    @RequestParam("name", required = false) name: String?,
  ): BranchModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val branch =
      branchService.getActiveOrDefault(projectHolder.project.id, name)
        ?: throw NotFoundException(Message.BRANCH_NOT_FOUND)
    return branchModelAssembler.toModel(branch)
  }

  @DeleteMapping(value = ["/{branchId}"])
  @Operation(summary = "Delete branch")
  @AllowApiAccess
  @RequestActivity(ActivityType.BRANCH_DELETE)
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(3)
  fun delete(
    @PathVariable branchId: Long,
  ) {
    branchesFacade.deleteBranch(branchId)
  }

  @PostMapping(value = ["/{branchId}"])
  @Operation(summary = "Rename branch")
  @AllowApiAccess
  @RequestActivity(ActivityType.BRANCH_RENAME)
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(3)
  fun rename(
    @PathVariable branchId: Long,
    @RequestBody @Valid rename: RenameBranchModel,
  ): BranchModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val branch = branchService.renameBranch(projectHolder.project.id, branchId, rename.name)
    return branchModelAssembler.toModel(branch)
  }

  @PostMapping(value = ["/{branchId}/protected"])
  @Operation(summary = "Set branch protected flag")
  @AllowApiAccess
  @RequestActivity(ActivityType.BRANCH_PROTECTION_CHANGE)
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(3)
  fun setProtected(
    @PathVariable branchId: Long,
    @RequestBody request: SetBranchProtectedModel,
  ): BranchModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    if (!request.isProtected) {
      securityService.checkProjectPermission(projectHolder.project.id, Scope.BRANCH_PROTECTED_MODIFY)
    }
    val branch = branchService.setProtected(projectHolder.project.id, branchId, request.isProtected)
    return branchModelAssembler.toModel(branch)
  }

  @GetMapping(value = ["/merge"])
  @Operation(summary = "Get branch merges")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(4)
  fun getBranchMerges(
    @ParameterObject
    @AllowedSort("mergedAt")
    pageable: Pageable,
  ): PagedModel<BranchMergeModel> {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val merges = branchService.getBranchMerges(projectHolder.project.id, pageable)
    return pagedBranchMergeResourceAssembler.toModel(merges, branchMergeModelAssembler)
  }

  @PostMapping(value = ["/merge/preview"])
  @Operation(summary = "Creates a merge, dry-runs source branch to target branch and return preview")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(5)
  fun dryRunMerge(
    @RequestBody @Valid request: DryRunMergeBranchRequest,
  ): BranchMergeRefModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val merge = branchService.dryRunMerge(projectHolder.project.id, request)
    return branchMergeRefModelAssembler.toModel(merge)
  }

  @GetMapping(value = ["/merge/{mergeId}/preview"])
  @Operation(summary = "Get branch merge session preview")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(6)
  fun getBranchMergeSessionPreview(
    @PathVariable mergeId: Long,
  ): BranchMergeModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val merge = branchService.getBranchMergeView(projectHolder.project.id, mergeId)
    return branchMergeModelAssembler.toModel(merge)
  }

  @PostMapping(value = ["/merge/{mergeId}/refresh"])
  @Operation(summary = "Refresh branch merge session preview")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(11)
  fun refreshBranchMerge(
    @PathVariable mergeId: Long,
    @RequestBody(required = false) @Valid request: RefreshBranchMergeRequest?,
  ): BranchMergeModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val merge = branchService.refreshMerge(projectHolder.project.id, mergeId, request?.filters)
    return branchMergeModelAssembler.toModel(merge)
  }

  @GetMapping(value = ["/merge/{mergeId}/conflicts"])
  @Operation(summary = "Get branch merge session conflicts")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(7)
  fun getBranchMergeSessionConflicts(
    @ParameterObject
    pageable: Pageable,
    @PathVariable mergeId: Long,
  ): PagedModel<BranchMergeConflictModel> {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val conflicts = branchService.getBranchMergeConflicts(projectHolder.project.id, mergeId, pageable)
    return pagedBranchMergeConflictResourceAssembler.toModel(conflicts, branchMergeConflictModelAssembler)
  }

  @GetMapping(value = ["/merge/{mergeId}/changes"])
  @Operation(summary = "Get branch merge session changes")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(7)
  fun getBranchMergeSessionChanges(
    @ParameterObject pageable: Pageable,
    @PathVariable mergeId: Long,
    @RequestParam(required = false) type: BranchKeyMergeChangeType?,
  ): PagedModel<BranchMergeChangeModel> {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val changes = branchService.getBranchMergeChanges(projectHolder.project.id, mergeId, type, pageable)
    return pagedBranchMergeChangeResourceAssembler.toModel(changes, branchMergeChangeModelAssembler)
  }

  @GetMapping(value = ["/merge/{mergeId}/changes/{changeId}"])
  @Operation(summary = "Get single branch merge session change")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(8)
  fun getBranchMergeSessionChange(
    @PathVariable mergeId: Long,
    @PathVariable changeId: Long,
  ): BranchMergeChangeModel {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val change = branchService.getBranchMergeChange(projectHolder.project.id, mergeId, changeId)
    return branchMergeChangeModelAssembler.toModel(change)
  }

  @PutMapping(value = ["/merge/{mergeId}/resolve"])
  @Operation(summary = "Resolve branch merge session conflicts")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(9)
  fun resolveConflict(
    @PathVariable mergeId: Long,
    @RequestBody request: ResolveBranchMergeConflictRequest,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.resolveConflict(projectHolder.project.id, mergeId, request)
  }

  @PutMapping(value = ["/merge/{mergeId}/resolve-all"])
  @Operation(summary = "Resolve all branch merge session conflicts")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(10)
  fun resolveAllConflicts(
    @PathVariable mergeId: Long,
    @RequestBody request: ResolveAllBranchMergeConflictsRequest,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.resolveAllConflicts(projectHolder.project.id, mergeId, request)
  }

  @PutMapping(value = ["/merge/{mergeId}/exclude"])
  @Operation(summary = "Exclude or include merge changes")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(10)
  fun setChangesExcluded(
    @PathVariable mergeId: Long,
    @RequestBody @Valid request: SetBranchMergeChangesExcludedRequest,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.setChangesExcluded(projectHolder.project.id, mergeId, request)
  }

  @DeleteMapping(value = ["/merge/{mergeId}"])
  @Operation(summary = "Delete branch merge session")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(11)
  fun deleteBranchMerge(
    @PathVariable mergeId: Long,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    branchService.deleteMerge(projectHolder.project.id, mergeId)
  }

  @PostMapping(value = ["/merge/{mergeId}/apply"])
  @Operation(summary = "Merge source branch to target branch")
  @AllowApiAccess
  @RequestActivity(ActivityType.BRANCH_MERGE)
  @RequiresProjectPermissions([Scope.BRANCH_MANAGEMENT])
  @OpenApiOrderExtension(12)
  fun merge(
    @PathVariable mergeId: Long,
    @RequestBody(required = false) request: ApplyBranchMergeRequest?,
  ) {
    projectFeatureGuard.checkEnabled(Feature.BRANCHING)
    val merge = branchService.getBranchMergeView(projectHolder.project.id, mergeId)
    securityService.checkBranchModify(merge.targetBranch, projectHolder.project.id)
    branchService.applyMerge(
      projectHolder.project.id,
      mergeId,
      request?.deleteBranch,
      request?.previewVersion,
    )
  }
}
