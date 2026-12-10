package io.tolgee.ee.component.gitIntegration

import io.sentry.Sentry
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.component.enabledFeaturesProvider.EnabledFeaturesProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Feature
import io.tolgee.ee.service.gitIntegration.GitPullRequestTracker
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.repository.gitIntegration.GitDueBranch
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.event.EventListener
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import org.springframework.stereotype.Component
import java.time.Duration

@Configuration
class GitPushExecutorConfiguration {
  @Bean(GitPushScheduler.EXECUTOR)
  fun gitPushExecutor(): ThreadPoolTaskExecutor {
    return ThreadPoolTaskExecutor().apply {
      corePoolSize = 2
      maxPoolSize = 2
      queueCapacity = 100
      setThreadNamePrefix("git-push-")
    }
  }
}

@Component
class GitPushScheduler(
  private val schedulingService: GitPushSchedulingService,
  private val gitPushService: GitPushService,
  private val pullRequestTracker: GitPullRequestTracker,
  private val lockingProvider: LockingProvider,
  private val enabledFeaturesProvider: EnabledFeaturesProvider,
  private val tolgeeProperties: TolgeeProperties,
  private val schedulingManager: SchedulingManager,
  @Qualifier(EXECUTOR)
  private val executor: ThreadPoolTaskExecutor,
) : Logging {
  @EventListener(ApplicationReadyEvent::class)
  fun schedule() {
    schedulingManager.scheduleWithFixedDelay(::run, PERIOD)
  }

  fun run() {
    reporting("Could not look for due Git pushes") {
      schedulingService.findDueIds(freeSlots()).forEach { id -> executor.execute { pushDue(id) } }
    }
    reporting("Could not look for due checks of Git pull requests") {
      // A check is due for every open pull request, again and again. Left half of the room, a
      // backlog of checks never keeps a due push out of the queue.
      schedulingService.findDueCheckIds(freeSlots() / 2).forEach { id -> executor.execute { checkDue(id) } }
    }
  }

  /** What is due beyond this waits for the next pass: a full queue rejects the task. */
  private fun freeSlots() = executor.threadPoolExecutor.queue.remainingCapacity()

  fun checkDue(branchMappingId: Long) {
    reporting("Check of the pull request of branch mapping $branchMappingId failed") {
      ifBranchIsFree(branchMappingId) { checkUnderLock(branchMappingId) }
    }
  }

  private fun checkUnderLock(branchMappingId: Long) {
    val due = schedulingService.findDueCheck(branchMappingId) ?: return
    if (!isAllowed(due)) {
      schedulingService.postponeCheck(branchMappingId)
      return
    }
    pullRequestTracker.checkLocked(branchMappingId)
  }

  /**
   * Pushes one branch if nobody else is pushing it. Whether it is still due is checked under the
   * lock, because the same branch can be handed over twice before its first push finishes.
   */
  fun pushDue(branchMappingId: Long) {
    reporting("Git push of branch mapping $branchMappingId failed") {
      ifBranchIsFree(branchMappingId) { pushUnderLock(branchMappingId) }
    }
  }

  /**
   * Does nothing when the branch is being pushed or checked right now. No lease: a lock that
   * expires under a long push lets a second push move the branch, and the first one then puts
   * older files back.
   */
  private fun ifBranchIsFree(
    branchMappingId: Long,
    block: () -> Unit,
  ) {
    lockingProvider.tryWithLocking(GitPushService.lockName(branchMappingId), waitTime = Duration.ZERO, block)
  }

  private fun pushUnderLock(branchMappingId: Long) {
    val due = schedulingService.findDue(branchMappingId) ?: return
    if (!isAllowed(due)) {
      schedulingService.postpone(branchMappingId)
      return
    }
    gitPushService.pushLocked(branchMappingId)
  }

  private fun isAllowed(due: GitDueBranch): Boolean {
    val needsGitHubApp = due.provider == GitProvider.GITHUB
    if (needsGitHubApp && !tolgeeProperties.git.github.isConfigured()) return false
    return enabledFeaturesProvider.isFeatureEnabled(due.organizationId, Feature.GIT_INTEGRATION)
  }

  /** A failure must not stop the pass or the schedule; the branch stays due and is tried again. */
  private fun reporting(
    message: String,
    block: () -> Unit,
  ) {
    try {
      block()
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error(message, e)
    }
  }

  companion object {
    const val EXECUTOR = "gitPushExecutor"
    private val PERIOD: Duration = Duration.ofMinutes(1)
  }
}
