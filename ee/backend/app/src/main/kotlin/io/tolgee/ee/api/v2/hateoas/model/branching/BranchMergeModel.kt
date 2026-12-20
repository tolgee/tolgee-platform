package io.tolgee.ee.api.v2.hateoas.model.branching

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.branching.BranchMergeFilters
import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation

@Suppress("unused")
@Relation(itemRelation = "branchMerge", collectionRelation = "branchMerges")
open class BranchMergeModel(
  @Schema(description = "Branch merge id")
  val id: Long,
  @Schema(description = "Source branch id")
  val sourceBranchId: Long,
  @Schema(description = "Source branch name")
  val sourceBranchName: String,
  @Schema(description = "Target branch id")
  val targetBranchId: Long,
  @Schema(description = "Target branch name")
  val targetBranchName: String,
  @Schema(description = "The target branch is the source's child, so this session updates it from its origin")
  val isUpdate: Boolean,
  @Schema(
    description =
      "Whether applying can delete the source branch. The origin of an update, default and protected branches " +
        "and branches with child branches are always kept",
  )
  val canDeleteSourceBranch: Boolean,
  @Schema(description = "Is merge outdated. If true, it means, that either source or target branch data were changed")
  val outdated: Boolean,
  @Schema(description = "Key additions count")
  val keyAdditionsCount: Int,
  @Schema(description = "Key deletions count")
  val keyDeletionsCount: Int,
  @Schema(description = "Key updates count")
  val keyModificationsCount: Int,
  @Schema(description = "Key unresoled conflicts count")
  val keyUnresolvedConflictsCount: Int,
  @Schema(description = "Key resolved conflicts count")
  val keyResolvedConflictsCount: Int,
  @Schema(description = "Count of changes excluded from the merge")
  val keyExcludedCount: Int,
  @Schema(description = "Excluded key additions count")
  val keyExcludedAdditionsCount: Int,
  @Schema(description = "Excluded key deletions count")
  val keyExcludedDeletionsCount: Int,
  @Schema(description = "Excluded key updates count")
  val keyExcludedModificationsCount: Int,
  @Schema(description = "Excluded key conflicts count, resolved or not")
  val keyExcludedConflictsCount: Int,
  @Schema(description = "Uncompleted tasks count on source branch")
  val uncompletedTasksCount: Int,
  @Schema(description = "Whether a filter is set or a change is excluded")
  val isSelective: Boolean,
  @Schema(description = "Current filters of this merge session")
  val filters: BranchMergeFilters,
  @Schema(
    description =
      "Grows by one with every refresh and every change of the filters, exclusions or resolutions of this " +
        "session. Send it when applying the merge",
  )
  val previewVersion: Long,
  @Schema(description = "Date of merge. If null, merge was not applied yet")
  val mergedAt: Long? = null,
) : RepresentationModel<BranchMergeModel>()
