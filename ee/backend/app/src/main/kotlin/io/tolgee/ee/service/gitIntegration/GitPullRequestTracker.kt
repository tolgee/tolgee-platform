package io.tolgee.ee.service.gitIntegration

import io.sentry.Sentry
import io.tolgee.activity.ActivityService
import io.tolgee.activity.SystemActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.FrontendUrlProvider
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision
import io.tolgee.ee.component.gitIntegration.GitPullRequestFacts
import io.tolgee.ee.component.gitIntegration.GitPullRequestRules
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.model.enums.SystemActor
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitPauseChange
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.model.notifications.NotificationType
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.util.I18n
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.time.Duration
import java.util.Date

@Service
class GitPullRequestTracker(
  private val gitProvider: GitProviderInterface,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val transactionManager: PlatformTransactionManager,
  private val schedulingService: GitPushSchedulingService,
  private val currentDateProvider: CurrentDateProvider,
  private val activityService: ActivityService,
  private val frontendUrlProvider: FrontendUrlProvider,
  private val i18n: I18n,
  private val alertService: GitAlertService,
) : Logging {
  /**
   * The caller holds the branch's push lock. A failure is not stored on the branch: a push finds
   * it and shows it.
   */
  fun checkLocked(branchMappingId: Long) {
    val check = load(branchMappingId) ?: return
    try {
      val decision = decide(check.repo, check.number, check.headBranch, check.gitBranch, check.facts)
      store(branchMappingId, mergedWhenReady(check, decision))
    } catch (e: GitProviderException) {
      storeNextCheck(branchMappingId)
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error("Check of the pull request of branch mapping $branchMappingId failed unexpectedly", e)
      storeNextCheck(branchMappingId)
    }
  }

  /** Asks the provider, so the caller must not have a transaction open. */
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
   * An auto-merge pull request is merged as soon as the provider lets it. One a person committed
   * to is left alone, like every other update of it. After the merge it is read again, so it ends
   * the way a pull request does that a person merged.
   */
  private fun mergedWhenReady(
    check: Check,
    decision: GitPullRequestDecision,
  ): GitPullRequestDecision {
    if (!check.autoMerge || decision !is GitPullRequestDecision.Open) return decision
    val headSha = decision.pushedCommitSha
    if (decision.state == GitPullRequestState.PAUSED || headSha == null) return decision
    val blocker =
      try {
        mergeBlockerOf(check, headSha)
      } catch (e: GitProviderException) {
        // What the look found about the pull request is kept, and the next look asks again.
        return decision
      }
    if (blocker != null) return decision.copy(mergeBlocker = blocker)
    try {
      gitProvider.mergePullRequest(check.repo, check.number, headSha)
    } catch (e: GitProviderException) {
      // The provider called it mergeable and refuses all the same, for example for a token that may not merge.
      return decision.copy(mergeBlocker = GitMergeBlocker.OTHER)
    }
    val after = decide(check.repo, check.number, check.headBranch, check.gitBranch, check.facts)
    if (after is GitPullRequestDecision.Merged) return after.copy(rebuildWaits = decision.targetChanged)
    return after
  }

  private fun mergeBlockerOf(
    check: Check,
    headSha: String,
  ): GitMergeBlocker? {
    if (isJustPushed(check)) return GitMergeBlocker.CHECKS_RUNNING
    if (!holdsOnlyWhatWasPushed(check, headSha)) return GitMergeBlocker.OTHER_CHANGES
    return gitProvider.findMergeBlocker(check.repo, check.number)
  }

  /**
   * Right after a push the provider has not started the checks yet and calls the pull request
   * mergeable. Checks that are not required would then never be waited for.
   */
  private fun isJustPushed(check: Check): Boolean {
    val pushedAt = check.lastPushedAt ?: return false
    return currentDateProvider.date.time - pushedAt.time < MERGE_GRACE.toMillis()
  }

  /**
   * The tip can be a merge commit that "Update branch" put on the commit Tolgee pushed. Its
   * parents say nothing about its content, and a person can make such a commit by hand. So it
   * may differ from the target it merged only in the files of Tolgee's commit, as they are there.
   * A merge is checked at every look, also once it is stored as the pushed commit.
   */
  private fun holdsOnlyWhatWasPushed(
    check: Check,
    headSha: String,
  ): Boolean {
    val pushed = check.facts.pushedCommitSha ?: return false
    val repo = check.repo
    val parents = gitProvider.getCommit(repo, headSha).parentShas
    if (parents.size < 2) return headSha == pushed
    if (parents.size != 2) return false
    val own = parents[0]
    if (own != pushed && headSha != pushed) return false
    val builtOn = gitProvider.getCommit(repo, own).parentShas.singleOrNull() ?: return false
    val ownPaths = gitProvider.compare(repo, builtOn, own).changedPaths ?: return false
    val broughtPaths = gitProvider.compare(repo, parents[1], headSha).changedPaths ?: return false
    if (!ownPaths.containsAll(broughtPaths)) return false
    return gitProvider.getFiles(repo, broughtPaths, headSha) == gitProvider.getFiles(repo, broughtPaths, own)
  }

  /**
   * Returns true when a person closed the pull request and nothing changed in Tolgee since, so
   * what waited was dropped. The caller holds the branch's push lock and has no transaction open.
   */
  fun storeEndedAndRemoveMergedBranch(
    branchMappingId: Long,
    decision: GitPullRequestDecision.Ended,
  ): Boolean {
    val ownCommit = (decision as? GitPullRequestDecision.Merged)?.let { ownCommitOf(branchMappingId) }
    val stored =
      executeInNewTransaction(transactionManager) {
        val mapping = findLockedOpen(branchMappingId) ?: return@executeInNewTransaction null
        val stored =
          when (decision) {
            is GitPullRequestDecision.Merged -> storeMerged(mapping, decision, ownCommit)
            is GitPullRequestDecision.Closed -> storeClosed(mapping, decision)
          }
        mapping.nextCheckAt = null
        branchMappingRepository.save(mapping)
        stored.merged?.let { activityService.storeSystemActivity(it.activity) }
        stored
      } ?: return false
    stored.merged?.let { removeBranch(it) }
    return stored.leftClosed
  }

  /**
   * The commit Tolgee itself pushed to the pull request. "Update branch" puts a merge commit on
   * top of it, which holds what the target branch held then, also an edit of a translation file.
   * So that commit cannot stand for the files as Tolgee left them.
   */
  private fun ownCommitOf(branchMappingId: Long): String? {
    val (repo, pushed) =
      executeInNewTransaction(transactionManager, readOnly = true) {
        val mapping = branchMappingRepository.findWithConnectionById(branchMappingId)
        mapping?.pushedCommitSha?.let { GitPushService.repoOf(mapping.connection) to it }
      } ?: return null
    var commit = pushed
    try {
      repeat(MAX_UPDATE_MERGES) {
        val parents = gitProvider.getCommit(repo, commit).parentShas
        if (parents.size < 2) return commit
        commit = parents.first()
      }
    } catch (e: GitProviderException) {
      return pushed
    }
    return commit
  }

  fun nextCheckAt() = Date(currentDateProvider.date.time + CHECK_INTERVAL.toMillis())

  private fun storeMerged(
    mapping: GitBranchMapping,
    decision: GitPullRequestDecision.Merged,
    ownCommit: String?,
  ): StoredEnd {
    mapping.pullRequestState = GitPullRequestState.MERGED
    mapping.pullRequestMergedAt = decision.mergedAt
    (ownCommit ?: mapping.pushedCommitSha)?.let { mapping.syncedCommitSha = it }
    if (decision.rebuildWaits || mapping.pendingSince != null) schedulingService.planWaiting(mapping)
    return StoredEnd(leftClosed = false, merged = mergedOf(mapping))
  }

  private fun storeClosed(
    mapping: GitBranchMapping,
    decision: GitPullRequestDecision.Closed,
  ): StoredEnd {
    mapping.pullRequestState = GitPullRequestState.CLOSED
    val changedSince = decision.closedAt != null && mapping.lastChangeAt?.after(decision.closedAt) == true
    if (changedSince) return StoredEnd(leftClosed = false, merged = null)
    mapping.pendingSince = null
    mapping.nextPushAt = null
    mapping.clearFailure()
    return StoredEnd(leftClosed = true, merged = null)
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
        repo = GitPushService.repoOf(connection),
        number = number,
        headBranch = GitPushService.pushBranchName(mapping),
        gitBranch = mapping.gitBranch,
        autoMerge = mapping.pushMethod == GitPushMethod.PULL_REQUEST_AUTO_MERGE,
        lastPushedAt = mapping.lastPushedAt,
        facts =
          GitPullRequestFacts(
            pushedCommitSha = mapping.pushedCommitSha,
            checkedTargetSha = mapping.checkedTargetSha,
            folder = GitPushService.folderOf(connection.fileStructureTemplate.orEmpty()),
            pushWaits = mapping.pendingSince != null,
          ),
      )
    }
  }

  private fun store(
    branchMappingId: Long,
    decision: GitPullRequestDecision,
  ) {
    when (decision) {
      is GitPullRequestDecision.Ended -> storeEndedAndRemoveMergedBranch(branchMappingId, decision)
      GitPullRequestDecision.HeadBranchGone -> storeNextCheck(branchMappingId)
      is GitPullRequestDecision.Open -> storeOpen(branchMappingId, decision)?.let { announce(it) }
    }
  }

  /** Returns what to announce when the pull request was paused or resumed with this call. */
  private fun storeOpen(
    branchMappingId: Long,
    decision: GitPullRequestDecision.Open,
  ): PauseAnnouncement? {
    return executeInNewTransaction(transactionManager) {
      val mapping = findLockedOpen(branchMappingId) ?: return@executeInNewTransaction null
      val previous = mapping.pullRequestState
      val change =
        mapping.storeOpenPullRequest(decision.state, decision.pushedCommitSha, decision.checkedTargetSha, nextCheckAt())
      mapping.mergeBlocker = decision.mergeBlocker
      if (hasSomethingToPlan(mapping, previous, decision)) schedulingService.planWaiting(mapping)
      branchMappingRepository.save(mapping)
      announcementOf(mapping, change)
    }
  }

  fun announcementOf(
    mapping: GitBranchMapping,
    change: GitPauseChange?,
  ): PauseAnnouncement? {
    if (change == null) return null
    val number = mapping.pullRequestNumber ?: return null
    val connection = mapping.connection
    return PauseAnnouncement(
      change,
      mapping.id,
      GitPushService.repoOf(connection),
      number,
      mapping.pauseCommentId,
      connection.project.id,
      GitAlert(mapping, NotificationType.GIT_UPDATES_PAUSED),
    )
  }

  /** Asks the provider, so the caller must not have a transaction open. */
  fun announce(announcement: PauseAnnouncement) {
    try {
      comment(announcement)
    } catch (e: Exception) {
      val number = announcement.number
      logger.warn("Could not comment on the pull request $number of project ${announcement.projectId}", e)
    }
    if (announcement.change == GitPauseChange.PAUSED) alertService.alert(announcement.alert)
  }

  /** One comment per pull request says whether its pushes are paused now. */
  private fun comment(announcement: PauseAnnouncement) {
    val text = textOf(announcement)
    val isUpdated =
      announcement.commentId?.let { gitProvider.updateComment(announcement.repo, announcement.number, it, text) }
    if (isUpdated == true || announcement.change == GitPauseChange.RESUMED) return
    val commentId = gitProvider.commentOnPullRequest(announcement.repo, announcement.number, text)
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(announcement.branchMappingId) ?: return@executeInNewTransaction
      if (mapping.pullRequestNumber != announcement.number) return@executeInNewTransaction
      mapping.pauseCommentId = commentId
      branchMappingRepository.save(mapping)
    }
  }

  private fun textOf(announcement: PauseAnnouncement): String {
    val provider = announcement.repo.provider
    if (announcement.change == GitPauseChange.RESUMED) {
      return i18n.translate("git-integration.resume-comment.$provider")
    }
    val gitTabText = i18n.translate("git-integration.pause-comment.git-tab")
    val gitTab =
      frontendUrlProvider.stableUrl
        ?.trimEnd('/')
        ?.let { "[$gitTabText]($it/projects/${announcement.projectId}/developer/git)" }
        ?: gitTabText
    return i18n.translate("git-integration.pause-comment.$provider", gitTab)
  }

  /** Never moves a push that is planned already: that would push a busy target branch's update out forever. */
  private fun hasSomethingToPlan(
    mapping: GitBranchMapping,
    previous: GitPullRequestState?,
    decision: GitPullRequestDecision.Open,
  ): Boolean {
    if (decision.state != GitPullRequestState.OPEN || mapping.nextPushAt != null) return false
    if (decision.targetChanged && mapping.pendingSince == null) return true
    return previous != GitPullRequestState.OPEN && mapping.pendingSince != null
  }

  private fun storeNextCheck(branchMappingId: Long) {
    executeInNewTransaction(transactionManager) {
      val mapping = findLockedOpen(branchMappingId) ?: return@executeInNewTransaction
      mapping.nextCheckAt = nextCheckAt()
      branchMappingRepository.save(mapping)
    }
  }

  private fun findLockedOpen(branchMappingId: Long): GitBranchMapping? {
    return schedulingService.findLocked(branchMappingId)?.takeIf { it.pullRequestState?.isOpen == true }
  }

  private fun mergedOf(mapping: GitBranchMapping): MergedPullRequest {
    val connection = mapping.connection
    return MergedPullRequest(
      repo = GitPushService.repoOf(connection),
      headBranch = GitPushService.pushBranchName(mapping),
      activity =
        SystemActivity(
          type = ActivityType.GIT_PULL_REQUEST_MERGED,
          actor = SystemActor.GIT_INTEGRATION,
          projectId = connection.project.id,
          organizationId = connection.project.organizationOwner.id,
          meta =
            mutableMapOf(
              "provider" to connection.provider.name,
              "repository" to connection.repositoryFullName,
              "branch" to mapping.gitBranch,
              "number" to mapping.pullRequestNumber,
              "url" to mapping.pullRequestUrl,
              "count" to mapping.pullRequestChanges,
            ),
          entityClass = GitRepositoryConnection::class,
          entityId = connection.id,
          branchId = mapping.branch?.id,
        ),
    )
  }

  private fun removeBranch(merged: MergedPullRequest) {
    try {
      gitProvider.deleteBranchIfExists(merged.repo, merged.headBranch)
    } catch (e: Exception) {
      logger.warn("Could not remove the branch ${merged.headBranch} after its pull request was merged", e)
    }
  }

  private class StoredEnd(
    val leftClosed: Boolean,
    val merged: MergedPullRequest?,
  )

  private class MergedPullRequest(
    val repo: GitRepositoryRef,
    val headBranch: String,
    val activity: SystemActivity,
  )

  class PauseAnnouncement(
    val change: GitPauseChange,
    val branchMappingId: Long,
    val repo: GitRepositoryRef,
    val number: Int,
    val commentId: Long?,
    val projectId: Long,
    val alert: GitAlert,
  )

  private class Check(
    val repo: GitRepositoryRef,
    val number: Int,
    val headBranch: String,
    val gitBranch: String,
    val autoMerge: Boolean,
    val lastPushedAt: Date?,
    val facts: GitPullRequestFacts,
  )

  companion object {
    private const val MAX_UPDATE_MERGES = 20
    private val CHECK_INTERVAL: Duration = Duration.ofMinutes(5)
    private val MERGE_GRACE: Duration = Duration.ofMinutes(2)
  }
}
