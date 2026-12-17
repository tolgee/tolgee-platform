package io.tolgee.ee.api.v2.hateoas.assemblers.branching

import io.tolgee.ee.api.v2.hateoas.model.branching.BranchMergeRefModel
import io.tolgee.model.branching.BranchMerge
import org.springframework.hateoas.server.RepresentationModelAssembler
import org.springframework.stereotype.Component

@Component
class BranchMergeRefModelAssembler : RepresentationModelAssembler<BranchMerge, BranchMergeRefModel> {
  override fun toModel(entity: BranchMerge): BranchMergeRefModel {
    return BranchMergeRefModel(
      id = entity.id,
      sourceBranchName = entity.sourceBranch.name,
      targetBranchName = entity.targetBranch.name,
      filters = entity.filters,
      mergedAt = entity.mergedAt?.time,
    )
  }
}
