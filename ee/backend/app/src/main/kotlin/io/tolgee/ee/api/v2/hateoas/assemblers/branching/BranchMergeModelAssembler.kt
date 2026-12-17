package io.tolgee.ee.api.v2.hateoas.assemblers.branching

import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.ee.api.v2.hateoas.model.branching.BranchMergeModel
import org.springframework.hateoas.server.RepresentationModelAssembler
import org.springframework.stereotype.Component

@Component
class BranchMergeModelAssembler : RepresentationModelAssembler<BranchMergeView, BranchMergeModel> {
  override fun toModel(entity: BranchMergeView): BranchMergeModel {
    return BranchMergeModel(
      id = entity.id,
      sourceBranchId = entity.sourceBranch.id,
      sourceBranchName = entity.sourceBranch.name,
      targetBranchId = entity.targetBranch.id,
      targetBranchName = entity.targetBranch.name,
      isUpdate = entity.isUpdate,
      canDeleteSourceBranch = entity.canDeleteSourceBranch,
      outdated = !entity.revisionsMatch,
      keyAdditionsCount = entity.keyAdditionsCount.toInt(),
      keyDeletionsCount = entity.keyDeletionsCount.toInt(),
      keyModificationsCount = entity.keyModificationsCount.toInt(),
      keyUnresolvedConflictsCount = entity.keyUnresolvedConflictsCount.toInt(),
      keyResolvedConflictsCount = entity.keyResolvedConflictsCount.toInt(),
      keyExcludedCount = entity.keyExcludedCount.toInt(),
      keyExcludedAdditionsCount = entity.keyExcludedAdditionsCount.toInt(),
      keyExcludedDeletionsCount = entity.keyExcludedDeletionsCount.toInt(),
      keyExcludedModificationsCount = entity.keyExcludedModificationsCount.toInt(),
      keyExcludedConflictsCount = entity.keyExcludedConflictsCount.toInt(),
      uncompletedTasksCount = entity.uncompletedTasksCount.toInt(),
      isSelective = entity.isSelective,
      filters = entity.filters,
      previewVersion = entity.previewVersion,
      mergedAt = entity.mergedAt?.time,
    )
  }
}
