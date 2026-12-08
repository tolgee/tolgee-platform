package io.tolgee.ee.service.gitIntegration

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision
import io.tolgee.ee.component.gitIntegration.GitPullRequestFacts
import io.tolgee.ee.component.gitIntegration.GitPullRequestRules
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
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
  private val entityManager: EntityManager,
  private val schedulingService: GitPushSchedulingService,
  private val currentDateProvider: CurrentDateProvider,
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

  private fun load(branchMappingId: Long): Check? {
    return executeInNewTransaction(transactionManager) {
      val mapping = findLocked(branchMappingId) ?: return@executeInNewTransaction null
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
            lastChangeAt = mapping.lastChangeAt,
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
      val mapping = findLocked(branchMappingId) ?: return@executeInNewTransaction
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
    if (decision.targetChanged) return mapping.pendingSince == null
    return previous != GitPullRequestState.OPEN && mapping.pendingSince != null
  }

  private fun storeNextCheck(branchMappingId: Long) {
    executeInNewTransaction(transactionManager) {
      val mapping = findLocked(branchMappingId) ?: return@executeInNewTransaction
      if (mapping.pullRequestState?.isOpen != true) return@executeInNewTransaction
      mapping.nextCheckAt = nextCheckAt()
      branchMappingRepository.save(mapping)
    }
  }

  private fun nextCheckAt() = Date(currentDateProvider.date.time + CHECK_INTERVAL.toMillis())

  private fun findLocked(branchMappingId: Long): GitBranchMapping? {
    val mapping = branchMappingRepository.findWithConnectionById(branchMappingId) ?: return null
    entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE)
    return mapping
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
   * does anything, so a check and a push that both notice it record it once.
   */
  fun storeEnded(
    branchMappingId: Long,
    decision: GitPullRequestDecision,
  ) {
    executeInNewTransaction(transactionManager) {
      val mapping = findLocked(branchMappingId) ?: return@executeInNewTransaction
      if (mapping.pullRequestState?.isOpen != true) return@executeInNewTransaction
      when (decision) {
        is GitPullRequestDecision.Merged -> {
          mapping.pullRequestState = GitPullRequestState.MERGED
          mapping.pullRequestMergedAt = decision.mergedAt
          if (mapping.pendingSince != null) schedulingService.planWaiting(mapping)
        }

        is GitPullRequestDecision.Closed -> {
          mapping.pullRequestState = GitPullRequestState.CLOSED
          if (!decision.keepPlannedPush) {
            mapping.pendingSince = null
            mapping.nextPushAt = null
          }
        }

        else -> return@executeInNewTransaction
      }
      mapping.nextCheckAt = null
      branchMappingRepository.save(mapping)
    }
  }

  private class Check(
    val repo: GitRepositoryRef,
    val number: Int,
    val headBranch: String,
    val gitBranch: String,
    val facts: GitPullRequestFacts,
  )

  companion object {
    val CHECK_INTERVAL: Duration = Duration.ofMinutes(5)
  }
}
