package io.tolgee.ee.service.gitIntegration

import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision
import io.tolgee.ee.component.gitIntegration.GitPullRequestFacts
import io.tolgee.ee.component.gitIntegration.GitPullRequestRules
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.util.executeInNewTransaction
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.time.Duration

/** Reads what happened to a pull request on the provider and stores what it means. */
@Service
class GitPullRequestTracker(
  private val gitProvider: GitProviderInterface,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val transactionManager: PlatformTransactionManager,
  private val entityManager: EntityManager,
) {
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
      val mapping = branchMappingRepository.findWithConnectionById(branchMappingId) ?: return@executeInNewTransaction
      entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE)
      if (mapping.pullRequestState?.isOpen != true) return@executeInNewTransaction
      when (decision) {
        is GitPullRequestDecision.Merged -> {
          mapping.pullRequestState = GitPullRequestState.MERGED
          mapping.pullRequestMergedAt = decision.mergedAt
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

  companion object {
    val CHECK_INTERVAL: Duration = Duration.ofMinutes(5)
  }
}
