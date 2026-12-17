package io.tolgee.ee.component.branching

import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.events.OnProjectActivityEvent
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.qa.TranslationQaIssue
import io.tolgee.model.translation.TranslationComment
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

@Service
class BranchRevisionListener(
  private val branchRepository: BranchRepository,
) {
  @EventListener
  fun onActivity(event: OnProjectActivityEvent) {
    val branchIds =
      event.modifiedEntities
        .filterKeys { it !in NOT_INVALIDATING_MERGE }
        .values
        .flatMap { it.values }
        .mapNotNull { it.branchId }
        .toSet()

    if (branchIds.isEmpty()) return

    branchRepository.incrementRevisions(branchIds)
  }

  companion object {
    private val NOT_INVALIDATING_MERGE =
      setOf(TranslationComment::class, TranslationSuggestion::class, TranslationQaIssue::class)
  }
}
