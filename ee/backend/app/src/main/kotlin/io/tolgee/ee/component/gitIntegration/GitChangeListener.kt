package io.tolgee.ee.component.gitIntegration

import io.tolgee.activity.ActivityService
import io.tolgee.batch.events.OnBatchJobFinalized
import io.tolgee.component.automations.isTranslationDataModification
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.events.OnProjectActivityStoredEvent
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener

/**
 * Tells the Git integration that translation data of a project changed. It listens to the same
 * events as [io.tolgee.component.automations.AutomationActivityListener], with the same guards.
 */
@Component
class GitChangeListener(
  private val schedulingService: GitPushSchedulingService,
  private val activityService: ActivityService,
) : Logging {
  // After the commit: a push that starts before the change is committed would export the old
  // text and then clear what waits.
  @TransactionalEventListener(fallbackExecution = true)
  @Async("automationAsyncExecutor")
  fun listen(event: OnProjectActivityStoredEvent) {
    val revision = event.activityRevision
    val projectId = revision.projectId ?: return
    if (revision.modifiedEntities.isEmpty()) return
    if (revision.batchJobChunkExecution != null) return
    if (!revision.isTranslationDataModification()) return
    markChanged(projectId)
  }

  @TransactionalEventListener
  @Async("automationAsyncExecutor")
  fun listen(event: OnBatchJobFinalized) {
    val activityRevisionId = event.activityRevisionId ?: return
    val revision = activityService.findActivityRevisionInfo(activityRevisionId) ?: return
    if (revision.modifiedEntityCount == 0 || !revision.isTranslationModification) return
    markChanged(revision.projectId ?: return)
  }

  // ponytail: one indexed query per change in every project. Cache "this project has connections"
  // if it shows up in profiles.
  private fun markChanged(projectId: Long) {
    runCatching { schedulingService.markChanged(projectId) }
      .onFailure { logger.warn("Could not schedule the Git push of project $projectId", it) }
  }
}
