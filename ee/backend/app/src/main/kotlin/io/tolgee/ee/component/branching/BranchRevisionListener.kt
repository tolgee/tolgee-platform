package io.tolgee.ee.component.branching

import io.tolgee.activity.data.ActivityType
import io.tolgee.ee.repository.branching.BranchMergeRepository
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.events.OnProjectActivityEvent
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.branching.BranchVersionedEntity
import io.tolgee.model.key.Key
import io.tolgee.model.qa.TranslationQaIssue
import io.tolgee.model.translation.TranslationComment
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import kotlin.reflect.KClass
import kotlin.reflect.full.isSubclassOf

@Service
class BranchRevisionListener(
  private val branchRepository: BranchRepository,
  private val branchMergeRepository: BranchMergeRepository,
) {
  @EventListener
  fun onActivity(event: OnProjectActivityEvent) {
    val type = event.activityRevision.type
    if (type in MERGE_ACTIVITIES) return
    if (type == ActivityType.HARD_DELETE_LANGUAGE) {
      // Branches stay in sync, but a preview computed before the delete may still list the language's changes.
      event.activityRevision.projectId?.let { branchMergeRepository.markOpenMergesOutdated(it) }
      return
    }

    val content =
      event.modifiedEntities
        .filterKeys { it.isBranchContent && it !in NOT_INVALIDATING_MERGE }
        .values
        .flatMap { it.values }
    if (content.onlyRemovesTrashedKeys()) return

    val branchIds = content.mapNotNull { it.branchId }.toSet()

    if (branchIds.isEmpty()) return

    branchRepository.incrementRevisions(branchIds)
  }

  private fun List<ActivityModifiedEntity>.onlyRemovesTrashedKeys(): Boolean {
    val keyEntries = filter { it.entityClass == Key::class.simpleName }
    if (keyEntries.isEmpty()) return false
    return keyEntries.all { it.isRemovalFromTrash } && all { it.revisionType.isDel() }
  }

  private val ActivityModifiedEntity.isRemovalFromTrash: Boolean
    get() = modifications["deletedAt"]?.old != null

  private val KClass<*>.isBranchContent: Boolean
    get() = isSubclassOf(Key::class) || isSubclassOf(BranchVersionedEntity::class)

  companion object {
    // BranchMergeExecutor raises the revisions of merges and updates itself; BranchSyncState relies on the exact amount.
    private val MERGE_ACTIVITIES = setOf(ActivityType.BRANCH_MERGE, ActivityType.BRANCH_UPDATE)

    private val NOT_INVALIDATING_MERGE =
      setOf(TranslationComment::class, TranslationSuggestion::class, TranslationQaIssue::class)
  }
}
