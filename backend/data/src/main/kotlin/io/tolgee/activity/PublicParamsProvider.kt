package io.tolgee.activity

import io.tolgee.activity.projectActivity.BranchScope

interface PublicParamsProvider {
  fun provide(
    revisionIds: List<Long>,
    branchScope: BranchScope,
  ): Map<Long, Any?>
}
