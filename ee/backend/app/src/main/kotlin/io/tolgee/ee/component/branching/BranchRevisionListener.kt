package io.tolgee.ee.component.branching

import io.tolgee.events.OnProjectActivityEvent
import io.tolgee.model.Screenshot
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.qa.TranslationQaIssue
import io.tolgee.model.translation.TranslationComment
import jakarta.persistence.EntityManager
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

@Service
class BranchRevisionListener(
  private val entityManager: EntityManager,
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

    entityManager
      .createQuery("update Branch b set b.revision = b.revision + 1 where b.id in :ids")
      .setParameter("ids", branchIds)
      .executeUpdate()
  }

  companion object {
    private val NOT_INVALIDATING_MERGE =
      setOf(TranslationComment::class, TranslationSuggestion::class, TranslationQaIssue::class, Screenshot::class)
  }
}
