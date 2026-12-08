package io.tolgee.ee.service.gitIntegration

import io.sentry.Sentry
import io.tolgee.activity.ActivityService
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.CurrentDateProvider
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision
import io.tolgee.ee.component.gitIntegration.GitPullRequestFacts
import io.tolgee.ee.component.gitIntegration.GitPullRequestRules
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.enums.SystemActor
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.time.Duration
import java.util.Date

/** Reads what happened to a pull request on the provider and stores what it means. */
@Service
class GitPullRequestTracker(
  private val gitProvider: GitProviderInterface,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val transactionManager: PlatformTransactionManager,
  private val schedulingService: GitPushSchedulingService,
  private val currentDateProvider: CurrentDateProvider,
  private val activityService: ActivityService,
) : Logging {
  /**
   * Looks at the open pull request of a branch and stores what happened to it. The caller holds
   * the branch's push lock. Returns false when the branch has no open pull request. A failure is
   * not stored on the branch: a push finds it and shows it.
   */
  fun checkLocked(branchMappingId: Long): Boolean {
    val check = load(branchMappingId) ?: return false
    try {
      store(branchMappingId, decide(check.repo, check.number, check.headBranch, check.gitBranch, check.facts))
    } catch (e: GitProviderException) {
      storeNextCheck(branchMappingId)
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error("Check of the pull request of branch mapping $branchMappingId failed unexpectedly", e)
      storeNextCheck(branchMappingId)
    }
    return true
  }

  /** Asks the provider. The caller holds the branch's push lock and has no transaction open. */
  fun decide(
    repo: GitRepositoryRef,
    number: Int,
    head: String,
    base: String,
    facts: GitPullRequestFacts,
  ): GitPullRequestDecision {
    val status = gitProvider.getPullRequestStatus(repo, number, head, base)
    return GitPullRequestRules.decide(
      facts = facts,
      status = status,
      parentsOf = { sha -> gitProvider.getCommit(repo, sha).parentShas },
      compare = { from, to -> gitProvider.compare(repo, from, to) },
    )
  }

  /**
   * Stores that the pull request was merged or closed. Only the first call for a pull request
   * does anything, so a check and a push that both notice it record it once. The caller holds the
   * branch's push lock and has no transaction open.
   *
   * Returns true when a push stays planned. After a close that is only so for a change made after
   * the close, which is judged on the row as it is now: a change may have arrived while the
   * provider was asked.
   */
  fun storeEnded(
    branchMappingId: Long,
    decision: GitPullRequestDecision,
  ): Boolean {
    val ended =
      executeInNewTransaction(transactionManager) {
        val mapping = schedulingService.findLocked(branchMappingId) ?: return@executeInNewTransaction null
        if (mapping.pullRequestState?.isOpen != true) return@executeInNewTransaction null
        val result =
          when (decision) {
            is GitPullRequestDecision.Merged -> storeMerged(mapping, decision)
            is GitPullRequestDecision.Closed -> storeClosed(mapping, decision)
            else -> return@executeInNewTransaction null
          }
        mapping.nextCheckAt = null
        branchMappingRepository.save(mapping)
        result.merged?.let { recordMerge(it) }
        result
      } ?: return false
    ended.merged?.let { removeBranch(it) }
    return ended.pushStaysPlanned
  }

  fun nextCheckAt() = Date(currentDateProvider.date.time + CHECK_INTERVAL.toMillis())

  private fun storeMerged(
    mapping: GitBranchMapping,
    decision: GitPullRequestDecision.Merged,
  ): Ended {
    mapping.pullRequestState = GitPullRequestState.MERGED
    mapping.pullRequestMergedAt = decision.mergedAt
    if (mapping.pendingSince != null) schedulingService.planWaiting(mapping)
    return Ended(pushStaysPlanned = true, merged = mergedOf(mapping))
  }

  private fun storeClosed(
    mapping: GitBranchMapping,
    decision: GitPullRequestDecision.Closed,
  ): Ended {
    mapping.pullRequestState = GitPullRequestState.CLOSED
    val changedSince = decision.closedAt != null && mapping.lastChangeAt?.after(decision.closedAt) == true
    if (changedSince) return Ended(pushStaysPlanned = true, merged = null)
    mapping.pendingSince = null
    mapping.nextPushAt = null
    mapping.lastError = null
    mapping.lastErrorDetail = null
    mapping.lastFailedAt = null
    mapping.failedAttempts = 0
    return Ended(pushStaysPlanned = false, merged = null)
  }

  private fun load(branchMappingId: Long): Check? {
    return executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(branchMappingId) ?: return@executeInNewTransaction null
      val number = mapping.pullRequestNumber
      if (mapping.pullRequestState?.isOpen != true || number == null) {
        mapping.nextCheckAt = null
        branchMappingRepository.save(mapping)
        return@executeInNewTransaction null
      }
      val connection = mapping.connection
      Check(
        repo = GitRepositoryRef(connection.installationId, connection.repositoryFullName),
        number = number,
        headBranch = GitPushService.pushBranchName(connection.project.id, mapping.gitBranch),
        gitBranch = mapping.gitBranch,
        facts =
          GitPullRequestFacts(
            pushedCommitSha = mapping.pushedCommitSha,
            checkedTargetSha = mapping.checkedTargetSha,
            folder = GitPushService.folderOf(connection.fileStructureTemplate.orEmpty()),
          ),
      )
    }
  }

  private fun store(
    branchMappingId: Long,
    decision: GitPullRequestDecision,
  ) {
    if (decision !is GitPullRequestDecision.Open) {
      storeEnded(branchMappingId, decision)
      if (decision is GitPullRequestDecision.Unknown) storeNextCheck(branchMappingId)
      return
    }
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(branchMappingId) ?: return@executeInNewTransaction
      val previous = mapping.pullRequestState
      if (previous?.isOpen != true) return@executeInNewTransaction
      mapping.pullRequestState = decision.state
      mapping.pushedCommitSha = decision.pushedCommitSha
      mapping.checkedTargetSha = decision.checkedTargetSha
      mapping.nextCheckAt = nextCheckAt()
      if (hasSomethingToPlan(mapping, previous, decision)) schedulingService.planWaiting(mapping)
      branchMappingRepository.save(mapping)
    }
  }

  /** Never moves a push that is planned already: that would push a busy target branch's update out forever. */
  private fun hasSomethingToPlan(
    mapping: GitBranchMapping,
    previous: GitPullRequestState,
    decision: GitPullRequestDecision.Open,
  ): Boolean {
    if (decision.state != GitPullRequestState.OPEN || mapping.nextPushAt != null) return false
    if (decision.targetChanged && mapping.pendingSince == null) return true
    return previous != GitPullRequestState.OPEN && mapping.pendingSince != null
  }

  private fun storeNextCheck(branchMappingId: Long) {
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(branchMappingId) ?: return@executeInNewTransaction
      if (mapping.pullRequestState?.isOpen != true) return@executeInNewTransaction
      mapping.nextCheckAt = nextCheckAt()
      branchMappingRepository.save(mapping)
    }
  }

  private fun mergedOf(mapping: GitBranchMapping): MergedPullRequest {
    val connection = mapping.connection
    return MergedPullRequest(
      repo = GitRepositoryRef(connection.installationId, connection.repositoryFullName),
      headBranch = GitPushService.pushBranchName(connection.project.id, mapping.gitBranch),
      projectId = connection.project.id,
      organizationId = connection.project.organizationOwner.id,
      connectionId = connection.id,
      tolgeeBranchId = mapping.branch?.id,
      meta =
        mutableMapOf(
          "repository" to connection.repositoryFullName,
          "branch" to mapping.gitBranch,
          "number" to mapping.pullRequestNumber,
          "url" to mapping.pullRequestUrl,
          "count" to mapping.pullRequestChanges,
        ),
    )
  }

  /** Stored with the merge itself, so it is neither lost nor written twice. */
  private fun recordMerge(merged: MergedPullRequest) {
    val revision =
      ActivityRevision().apply {
        type = ActivityType.GIT_PULL_REQUEST_MERGED
        systemActor = SystemActor.GIT_INTEGRATION
        projectId = merged.projectId
        organizationId = merged.organizationId
        timestamp = currentDateProvider.date
        meta = merged.meta
      }
    // The project's activity lists only entries with a changed record, on the branch it belongs to.
    val connection =
      ActivityModifiedEntity(revision, GitRepositoryConnection::class.simpleName!!, merged.connectionId).apply {
        branchId = merged.tolgeeBranchId
      }
    activityService.storeActivityData(
      revision,
      mutableMapOf(GitRepositoryConnection::class to mutableMapOf(merged.connectionId to connection)),
    )
  }

  /** The provider may have removed the branch itself. A failure here must not undo the stored merge. */
  private fun removeBranch(merged: MergedPullRequest) {
    try {
      gitProvider.deleteBranch(merged.repo, merged.headBranch)
    } catch (e: Exception) {
      logger.warn("Could not remove the branch ${merged.headBranch} after its pull request was merged", e)
    }
  }

  private class Ended(
    val pushStaysPlanned: Boolean,
    val merged: MergedPullRequest?,
  )

  private class MergedPullRequest(
    val repo: GitRepositoryRef,
    val headBranch: String,
    val projectId: Long,
    val organizationId: Long,
    val connectionId: Long,
    val tolgeeBranchId: Long?,
    val meta: MutableMap<String, Any?>,
  )

  private class Check(
    val repo: GitRepositoryRef,
    val number: Int,
    val headBranch: String,
    val gitBranch: String,
    val facts: GitPullRequestFacts,
  )

  companion object {
    private val CHECK_INTERVAL: Duration = Duration.ofMinutes(5)
  }
}
