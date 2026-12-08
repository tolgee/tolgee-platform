package io.tolgee.ee.service.gitIntegration

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.constants.Message
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequest
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision
import io.tolgee.ee.component.gitIntegration.GitPullRequestFacts
import io.tolgee.ee.component.gitIntegration.GitPushTiming
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushConfirmation
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.util.Logging
import io.tolgee.util.PathSecurity
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.util.Date

@Service
class GitPushService(
  private val planner: GitPushPlanner,
  private val tracker: GitPullRequestTracker,
  private val gitProvider: GitProviderInterface,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val currentDateProvider: CurrentDateProvider,
  private val lockingProvider: LockingProvider,
  private val transactionManager: PlatformTransactionManager,
  private val entityManager: EntityManager,
) : Logging {
  /**
   * Brings the Git branch up to date through a pull request, after waiting for a push of the same
   * branch that is already running. A failure the user can act on is stored on the mapping and
   * returned, not thrown.
   */
  fun push(
    branchMappingId: Long,
    confirmed: GitPushConfirmation? = null,
  ): GitBranchMapping {
    lockingProvider.withLocking(lockName(branchMappingId)) { pushLocked(branchMappingId, confirmed, byHand = true) }
    return executeInNewTransaction(transactionManager, readOnly = true) {
      findFresh(branchMappingId) ?: throw NotFoundException()
    }
  }

  /**
   * What a push would add to what the repository already has: compared with the open pull request
   * when there is one, otherwise with the target branch. It takes no lock and stores nothing, so it
   * may run while a push runs. A failure is thrown, not stored on the branch.
   */
  fun preview(branchMappingId: Long): List<GitPlannedFile> {
    val job = load(branchMappingId) ?: throw NotFoundException()
    try {
      val plan = planner.plan(job.request)
      return filesComparedWithPullRequest(job, plan) ?: plan.files
    } catch (e: GitProviderException) {
      throw BadRequestException(e.messageCode, listOfNotNull(e.detail))
    }
  }

  private fun filesComparedWithPullRequest(
    job: PushJob,
    plan: GitPushPlan,
  ): List<GitPlannedFile>? {
    gitProvider.findOpenPullRequest(job.repo, job.headBranch, job.gitBranch) ?: return null
    val pullRequestTip = gitProvider.findBranchTip(job.repo, job.headBranch) ?: return null
    return planner.filesComparedWith(plan, job.repo, pullRequestTip)
  }

  /**
   * The caller holds the branch's lock. No database transaction is open while the provider is
   * called. Returns false when the branch is no longer connected.
   */
  fun pushLocked(
    branchMappingId: Long,
    confirmed: GitPushConfirmation? = null,
    byHand: Boolean = false,
  ): Boolean {
    val job = load(branchMappingId, confirmed, byHand) ?: return false
    store(job, run(job))
    return true
  }

  private fun load(
    branchMappingId: Long,
    confirmed: GitPushConfirmation? = null,
    byHand: Boolean = false,
  ): PushJob? {
    return executeInNewTransaction(transactionManager, readOnly = true) {
      val mapping = findFresh(branchMappingId) ?: return@executeInNewTransaction null
      val connection = mapping.connection
      PushJob(
        mappingId = mapping.id,
        request =
          GitPushRequest(
            repo = GitRepositoryRef(connection.installationId, connection.repositoryFullName),
            gitBranch = mapping.gitBranch,
            projectId = connection.project.id,
            exportParams =
              ExportParams().apply {
                copyPropsFrom(connection)
                filterBranch = mapping.branch?.name
              },
            folder = folderOf(connection.fileStructureTemplate.orEmpty()),
          ),
        headBranch = pushBranchName(connection.project.id, mapping.gitBranch),
        commitMessage = connection.commitMessage,
        lastChangeAt = mapping.lastChangeAt,
        pullRequestNumber = mapping.pullRequestNumber,
        pullRequestUrl = mapping.pullRequestUrl,
        pullRequestState = mapping.pullRequestState,
        pushedCommitSha = mapping.pushedCommitSha,
        checkedTargetSha = mapping.checkedTargetSha,
        confirmed = confirmed,
        byHand = byHand,
      )
    }
  }

  /**
   * In a web request the repository hands out the row as the request's session first saw it. A
   * change stored meanwhile would be invisible, and writing the stale row back would undo it.
   */
  private fun findFresh(
    branchMappingId: Long,
    lockMode: LockModeType = LockModeType.NONE,
  ): GitBranchMapping? {
    val mapping = branchMappingRepository.findWithConnectionById(branchMappingId) ?: return null
    entityManager.refresh(mapping, lockMode)
    return mapping
  }

  private fun run(job: PushJob): Outcome {
    val progress = Progress()
    try {
      return pushChanges(job, progress)
    } catch (e: GitProviderException) {
      return Outcome.Failed(e.messageCode, e.detail, progress.movedTo)
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error("Git push of branch mapping ${job.mappingId} failed unexpectedly", e)
      return Outcome.Failed(Message.GIT_PROVIDER_REQUEST_FAILED, null, progress.movedTo)
    }
  }

  private fun pushChanges(
    job: PushJob,
    progress: Progress,
  ): Outcome {
    val current = currentPullRequest(job)
    if (current.leftClosed) return Outcome.LeftClosed
    val open = current.pullRequest
    val decision = current.decision as? GitPullRequestDecision.Open
    if (open != null && decision != null && isHeld(decision.state, job.confirmed)) return Outcome.Held(open, decision)

    val plan = planner.plan(job.request)
    val tip = plan.targetTip
    val changes = plan.files
    if (changes.isEmpty()) {
      open?.let { gitProvider.closePullRequest(job.repo, it.number) }
      return Outcome.NothingToPush
    }

    val commit = gitProvider.commitFiles(job.repo, tip, changes.associate { it.path to it.after }, job.commitMessage)
    val changed = changes.sumOf { it.changedKeys + it.addedKeys }
    val replacing = job.confirmed == GitPushConfirmation.REPLACE_COMMITS
    val targetChanged = decision?.targetChanged ?: false
    if (open != null && !replacing && isAlreadyThere(job, plan, commit, targetChanged)) {
      return Outcome.AlreadyCurrent(
        pullRequest = open,
        changes = changed,
        state = decision?.state ?: GitPullRequestState.OPEN,
        pushedCommitSha = decision?.pushedCommitSha ?: job.pushedCommitSha,
        // An approved pull request keeps the target tip it was judged against, so a change of
        // translation files there is still seen once the pull request is released.
        checkedTargetSha = decision?.checkedTargetSha ?: tip,
      )
    }
    moveBranch(job, commit, progress)

    val description = describe(changes)
    if (open == null) {
      val opened = gitProvider.openPullRequest(job.repo, job.headBranch, job.gitBranch, job.commitMessage, description)
      return Outcome.Pushed(opened, changed, commit, tip)
    }
    gitProvider.updatePullRequestBody(job.repo, open.number, description)
    return Outcome.Pushed(open, changed, commit, tip)
  }

  /**
   * The provider can apply the move and still report a failure, for example on a timeout. The
   * next push would then read its own commit as a person's and pause, so the tip is looked at.
   */
  private fun moveBranch(
    job: PushJob,
    commit: String,
    progress: Progress,
  ) {
    try {
      gitProvider.setBranch(job.repo, job.headBranch, commit)
    } catch (e: Exception) {
      val tip = runCatching { gitProvider.findBranchTip(job.repo, job.headBranch) }.getOrNull()
      if (tip == commit) progress.movedTo = commit
      throw e
    }
    progress.movedTo = commit
  }

  /**
   * The open pull request to work with and what is known about it. The provider is asked by
   * branch names, so a pull request that someone reopened is found again. A pull request this
   * branch has stored as open and that is not found that way was merged, closed, or moved to
   * another base branch: the first two are stored here, so they are recorded even if the push
   * fails, and the third is still the pull request to respect.
   */
  private fun currentPullRequest(job: PushJob): CurrentPullRequest {
    val listed = gitProvider.findOpenPullRequest(job.repo, job.headBranch, job.gitBranch)
    val storedNumber = job.pullRequestNumber.takeIf { job.pullRequestState?.isOpen == true }
    if (storedNumber == null || storedNumber == listed?.number) {
      return CurrentPullRequest(listed, listed?.let { decide(job, it.number) })
    }
    val decision = decide(job, storedNumber)
    if (decision is GitPullRequestDecision.Merged || decision is GitPullRequestDecision.Closed) {
      val pushStaysPlanned = tracker.storeEnded(job.mappingId, decision)
      val leftClosed = decision is GitPullRequestDecision.Closed && !pushStaysPlanned && !job.byHand
      return CurrentPullRequest(listed, listed?.let { decide(job, it.number) }, leftClosed)
    }
    if (listed != null) return CurrentPullRequest(listed, decide(job, listed.number))
    return CurrentPullRequest(GitPullRequest(storedNumber, job.pullRequestUrl.orEmpty()), decision)
  }

  private fun decide(
    job: PushJob,
    number: Int,
  ): GitPullRequestDecision {
    val facts = GitPullRequestFacts(job.pushedCommitSha, job.checkedTargetSha, job.request.folder)
    return tracker.decide(job.repo, number, job.headBranch, job.gitBranch, facts)
  }

  private fun isHeld(
    state: GitPullRequestState,
    confirmed: GitPushConfirmation?,
  ): Boolean {
    if (state == GitPullRequestState.PAUSED) return confirmed != GitPushConfirmation.REPLACE_COMMITS
    if (state == GitPullRequestState.APPROVED) return confirmed == null
    return false
  }

  /**
   * True when the Tolgee branch already holds the files this push would write. Moving it again
   * would rerun the repository's CI and can dismiss approvals for nothing. A branch that sits on
   * an older target commit is compared file by file, so a push to the target branch that did not
   * touch the translation files leaves the pull request alone. When it did touch them, the pull
   * request is rebuilt even if its files come out the same, because it would conflict otherwise.
   */
  private fun isAlreadyThere(
    job: PushJob,
    plan: GitPushPlan,
    newCommit: String,
    targetChanged: Boolean,
  ): Boolean {
    val headTip = gitProvider.findBranchTip(job.repo, job.headBranch) ?: return false
    val current = gitProvider.getCommit(job.repo, headTip)
    if (current.parentShas == listOf(plan.targetTip)) {
      return current.treeSha == gitProvider.getCommit(job.repo, newCommit).treeSha
    }
    if (targetChanged) return false
    return planner.filesComparedWith(plan, job.repo, headTip).isEmpty()
  }

  private fun store(
    job: PushJob,
    outcome: Outcome,
  ) {
    executeInNewTransaction(transactionManager) {
      val mapping = findFresh(job.mappingId, LockModeType.PESSIMISTIC_WRITE) ?: return@executeInNewTransaction
      val now = currentDateProvider.date
      when (outcome) {
        is Outcome.Failed -> {
          storeFailure(mapping, outcome, now)
        }

        is Outcome.Pushed -> {
          storeSuccess(mapping, job, outcome.pullRequest, outcome.changes, now)
          storeOpenPullRequest(mapping, GitPullRequestState.OPEN, outcome.commit, outcome.targetTip)
        }

        is Outcome.AlreadyCurrent -> {
          storeSuccess(mapping, job, outcome.pullRequest, outcome.changes, mapping.lastPushedAt ?: now)
          storeOpenPullRequest(mapping, outcome.state, outcome.pushedCommitSha, outcome.checkedTargetSha)
        }

        Outcome.NothingToPush -> {
          storeSuccess(mapping, job, null, 0, now)
        }

        is Outcome.Held -> {
          storeHeld(mapping, outcome)
        }

        Outcome.LeftClosed -> {
          return@executeInNewTransaction
        }
      }
      branchMappingRepository.save(mapping)
    }
  }

  private fun storeFailure(
    mapping: GitBranchMapping,
    failure: Outcome.Failed,
    now: Date,
  ) {
    mapping.lastError = failure.message
    mapping.lastErrorDetail = failure.detail
    mapping.lastFailedAt = now
    mapping.failedAttempts += 1
    mapping.nextPushAt = retryFor(mapping, now)
    failure.movedTo?.let { mapping.pushedCommitSha = it }
  }

  private fun storeOpenPullRequest(
    mapping: GitBranchMapping,
    state: GitPullRequestState,
    pushedCommitSha: String?,
    checkedTargetSha: String,
  ) {
    mapping.pullRequestState = state
    mapping.pullRequestMergedAt = null
    mapping.pushedCommitSha = pushedCommitSha
    mapping.checkedTargetSha = checkedTargetSha
    mapping.nextCheckAt = tracker.nextCheckAt()
  }

  /** Nothing was pushed. What waits keeps waiting, and no push is planned until the state changes. */
  private fun storeHeld(
    mapping: GitBranchMapping,
    held: Outcome.Held,
  ) {
    mapping.pullRequestNumber = held.pullRequest.number
    mapping.pullRequestUrl = held.pullRequest.url
    mapping.pullRequestState = held.decision.state
    mapping.pushedCommitSha = held.decision.pushedCommitSha
    mapping.checkedTargetSha = held.decision.checkedTargetSha
    mapping.nextCheckAt = tracker.nextCheckAt()
    mapping.nextPushAt = null
    mapping.lastError = null
    mapping.lastErrorDetail = null
    mapping.lastFailedAt = null
    mapping.failedAttempts = 0
  }

  private fun retryFor(
    mapping: GitBranchMapping,
    now: Date,
  ): Date? {
    if (mapping.connection.pushSchedule == GitPushSchedule.MANUAL) return null
    return GitPushTiming.retryAt(now, mapping.failedAttempts)
  }

  private fun storeSuccess(
    mapping: GitBranchMapping,
    job: PushJob,
    pullRequest: GitPullRequest?,
    pullRequestChanges: Int,
    pushedAt: Date?,
  ) {
    mapping.pullRequestChanges = pullRequestChanges
    // A merged pull request keeps its number, so the row can still link to it.
    if (pullRequest != null || mapping.pullRequestState != GitPullRequestState.MERGED) {
      mapping.pullRequestNumber = pullRequest?.number
      mapping.pullRequestUrl = pullRequest?.url
    }
    if (pullRequest == null) {
      mapping.nextCheckAt = null
      if (mapping.pullRequestState != GitPullRequestState.MERGED) mapping.pullRequestState = null
    }
    mapping.lastPushedAt = pushedAt
    mapping.lastError = null
    mapping.lastErrorDetail = null
    mapping.lastFailedAt = null
    mapping.failedAttempts = 0
    val changedDuringPush = mapping.lastChangeAt?.takeIf { it.time != job.lastChangeAt?.time }
    mapping.pendingSince = changedDuringPush
    mapping.nextPushAt = changedDuringPush?.let { nextPushAfter(mapping, it) }
  }

  private fun nextPushAfter(
    mapping: GitBranchMapping,
    change: Date,
  ): Date? {
    return GitPushTiming.nextPushAt(
      now = change,
      schedule = mapping.connection.pushSchedule,
      pendingSince = change,
      lastPushedAt = mapping.lastPushedAt,
      lastFailedAt = null,
      failedAttempts = 0,
    )
  }

  private fun describe(changes: List<GitPlannedFile>): String {
    val lines = changes.joinToString("\n") { "- `${it.path}`: ${it.changedKeys} changed, ${it.addedKeys} added" }
    return "Translations updated by Tolgee.\n\n$lines\n"
  }

  private class PushJob(
    val mappingId: Long,
    val request: GitPushRequest,
    val headBranch: String,
    val commitMessage: String,
    val lastChangeAt: Date?,
    val pullRequestNumber: Int?,
    val pullRequestUrl: String?,
    val pullRequestState: GitPullRequestState?,
    val pushedCommitSha: String?,
    val checkedTargetSha: String?,
    val confirmed: GitPushConfirmation?,
    val byHand: Boolean,
  ) {
    val repo get() = request.repo
    val gitBranch get() = request.gitBranch
  }

  /** Set once the push has moved the branch, so a failure after that still knows the commit. */
  private class Progress {
    var movedTo: String? = null
  }

  private class CurrentPullRequest(
    val pullRequest: GitPullRequest?,
    val decision: GitPullRequestDecision?,
    /** A person closed the stored pull request and no push stays planned. */
    val leftClosed: Boolean = false,
  )

  private sealed class Outcome {
    class Pushed(
      val pullRequest: GitPullRequest,
      val changes: Int,
      val commit: String,
      val targetTip: String,
    ) : Outcome()

    class AlreadyCurrent(
      val pullRequest: GitPullRequest,
      val changes: Int,
      val state: GitPullRequestState,
      val pushedCommitSha: String?,
      val checkedTargetSha: String,
    ) : Outcome()

    object NothingToPush : Outcome()

    /** The pull request is approved or paused, and the push was not confirmed for that. */
    class Held(
      val pullRequest: GitPullRequest,
      val decision: GitPullRequestDecision.Open,
    ) : Outcome()

    /** A person closed the pull request and nothing changed since. Already stored. */
    object LeftClosed : Outcome()

    class Failed(
      val message: Message,
      val detail: String?,
      val movedTo: String?,
    ) : Outcome()
  }

  companion object {
    fun lockName(branchMappingId: Long): String = "git_push_$branchMappingId"

    fun pushBranchName(
      projectId: Long,
      gitBranch: String,
    ): String = "tolgee/$projectId/$gitBranch"

    private val PUSH_BRANCH = Regex("tolgee/\\d+/.+")

    /**
     * The folder named in the path template, with a trailing slash. A language tag or a namespace
     * is free text and may hold "..", so every exported file is checked against this folder.
     */
    fun folderOf(template: String): String {
      val folder = PathSecurity.sanitizePath(template.substringBefore('{').substringBeforeLast('/', ""))
      if (folder.isEmpty()) return ""
      return "$folder/"
    }

    /** True for a branch that some Tolgee project pushes its pull request from. */
    fun isPushBranch(name: String): Boolean = PUSH_BRANCH.matches(name)
  }
}
