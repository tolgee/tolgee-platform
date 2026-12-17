package io.tolgee.service.notification.work

import io.tolgee.batch.events.OnBatchJobFinalized
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.eventListeners.BypassableActivityListener
import io.tolgee.events.OnProjectActivityStoredEvent
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.model.translation.TranslationComment
import io.tolgee.repository.notification.NotificationPendingRepository
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
class NotificationActivityListener(
  private val notificationPendingRepository: NotificationPendingRepository,
  private val currentDateProvider: CurrentDateProvider,
) : BypassableActivityListener {
  @Volatile
  override var bypass = false

  @EventListener
  fun onActivityStored(event: OnProjectActivityStoredEvent) {
    if (bypass) return
    val revision = event.activityRevision
    val projectId = revision.projectId ?: return
    if (revision.batchJobChunkExecution != null) return
    if (revision.modifiedEntities.none { it.entityClass in WORK_ENTITY_CLASSES }) return
    notificationPendingRepository.insertPendingRevision(revision.id, projectId, currentDateProvider.date)
  }

  @EventListener
  fun onBatchJobFinalized(event: OnBatchJobFinalized) {
    if (bypass) return
    val revisionId = event.activityRevisionId ?: return
    val projectId = event.job.projectId ?: return
    notificationPendingRepository.insertPendingRevision(revisionId, projectId, currentDateProvider.date)
  }

  companion object {
    private val WORK_ENTITY_CLASSES =
      setOf(
        Key::class.simpleName,
        Translation::class.simpleName,
        TranslationSuggestion::class.simpleName,
        TranslationComment::class.simpleName,
      )
  }
}
