package io.tolgee.service.dataImport

import io.tolgee.activity.PublicParamsProvider
import io.tolgee.activity.projectActivity.BranchScope
import io.tolgee.repository.activity.ActivityRevisionRepository
import org.springframework.stereotype.Component

@Component
class ImportActivityParamsProvider(
  private val activityRevisionRepository: ActivityRevisionRepository,
) : PublicParamsProvider {
  override fun provide(
    revisionIds: List<Long>,
    branchScope: BranchScope,
  ): Map<Long, Any?> =
    activityRevisionRepository
      .getImportedKeyAndTranslationCounts(
        revisionIds = revisionIds,
        branchId = (branchScope as? BranchScope.Single)?.branchId,
        allActiveBranches = branchScope == BranchScope.AllActive,
      ).associate { (revisionId, keyCount, translationCount) ->
        // the names are parameters of the translated activity titles stored in Tolgee
        revisionId as Long to mapOf("KeyCount" to keyCount, "TranslationCount" to translationCount)
      }
}
