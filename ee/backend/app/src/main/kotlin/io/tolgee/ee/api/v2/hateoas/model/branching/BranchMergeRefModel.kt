package io.tolgee.ee.api.v2.hateoas.model.branching

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.branching.BranchMergeFilters
import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation

@Suppress("unused")
@Relation(itemRelation = "branchMerge")
open class BranchMergeRefModel(
  @Schema(description = "Branch merge ID")
  val id: Long,
  @Schema(description = "Source branch name")
  val sourceBranchName: String,
  @Schema(description = "Target branch name")
  val targetBranchName: String,
  @Schema(description = "Current filters of this merge session")
  val filters: BranchMergeFilters,
  @Schema(description = "Date of merge. If null, merge was not applied yet")
  val mergedAt: Long? = null,
) : RepresentationModel<BranchMergeRefModel>()
