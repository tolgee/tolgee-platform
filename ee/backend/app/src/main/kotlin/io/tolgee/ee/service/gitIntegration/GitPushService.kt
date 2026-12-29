package io.tolgee.ee.service.gitIntegration

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.constants.Message
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitCommitInfo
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
import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitPauseChange
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushKeys
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.model.notifications.NotificationType
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.util.Logging
import io.tolgee.util.PathSecurity
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.time.Duration
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

@Service
class GitPushService(
  private val planner: GitPushPlanner,
  private val tracker: GitPullRequestTracker,
  private val gitProvider: GitProviderInterface,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val schedulingService: GitPushSchedulingService,
  private val translationFilesService: GitTranslationFilesService,
  private val currentDateProvider: CurrentDateProvider,
  private val lockingProvider: LockingProvider,
  private val transactionManager: PlatformTransactionManager,
  private val entityManager: EntityManager,
  private val alertService: GitAlertService,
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
   * Asks the provider now about every open pull request of the project, not when its check is due,
   * and about every branch that is up to date: someone may have changed its files in Git. A branch
   * that is being pushed or checked is left out: that run asks the provider itself. [thorough]
   * also plans a branch whose Git branch did not move, which finds a change in Tolgee that nothing
   * noticed.
   */
  fun checkBranches(
    projectId: Long,
    thorough: Boolean = false,
  ) {
    branchMappingRepository.findCheckedIdsByProjectId(projectId).forEach { id ->
      lockingProvider.tryWithLocking(lockName(id), waitTime = Duration.ZERO) { tracker.checkLocked(id) }
    }
    branchMappingRepository.findSettledIdsByProjectId(projectId).forEach { id ->
      lockingProvider.tryWithLocking(lockName(id), waitTime = Duration.ZERO) { lookAtGitBranchLocked(id, thorough) }
    }
  }

  /**
   * The caller holds the branch's push lock. A failure that a push would meet too is stored on the
   * branch, because no push is due that could show it.
   */
  private fun lookAtGitBranchLocked(
    branchMappingId: Long,
    thorough: Boolean,
  ) {
    val job = load(branchMappingId) ?: return
    try {
      val tip = gitProvider.getBranchTip(job.repo, job.gitBranch)
      if (!thorough && isLookedAt(job, tip)) return
      val plan = planner.plan(job.request)
      val replacesEdits = job.syncedCommitSha?.let { planner.replacesGitEdits(plan, job.repo, it) }
      storeLook(job, plan, replacesEdits)
      lookedAtTips[branchMappingId] = lookOf(job, plan.targetTip)
    } catch (e: GitProviderException) {
      if (e.messageCode != Message.GIT_PROVIDER_REQUEST_FAILED) storeLookFailure(job, e)
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error("Look at the Git branch of branch mapping $branchMappingId failed unexpectedly", e)
    }
  }

  /** True when planning the branch again would find what the last look found. */
  private fun isLookedAt(
    job: PushJob,
    tip: String,
  ): Boolean {
    if (job.failing) return false
    if (job.changedInGit) return lookedAtTips[job.mappingId] == lookOf(job, tip)
    val synced = job.syncedCommitSha ?: return false
    if (synced == tip) return true
    val changed = gitProvider.compare(job.repo, synced, tip).changedPaths ?: return false
    if (changed.any { it.startsWith(job.request.folder) }) return false
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(job.mappingId) ?: return@executeInNewTransaction
      mapping.syncedCommitSha = tip
      branchMappingRepository.save(mapping)
    }
    return true
  }

  /** What a paused branch is planned from: its tip in Git and the last change in Tolgee. */
  private fun lookOf(
    job: PushJob,
    tip: String,
  ) = "$tip@${job.lastChangeAt?.time}"

  private fun storeLook(
    job: PushJob,
    plan: GitPushPlan,
    replacesEdits: Boolean?,
  ) {
    var alert: GitAlert? = null
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(job.mappingId) ?: return@executeInNewTransaction
      val wasPaused = mapping.changedInGit
      val isPaused = isPausedByGitEdits(mapping, plan, replacesEdits)
      if (isPaused && !wasPaused) alert = GitAlert(mapping, NotificationType.GIT_UPDATES_PAUSED)
      mapping.changedInGit = false
      mapping.clearFailure()
      if (plan.files.isEmpty()) mapping.syncedCommitSha = plan.targetTip
      if (isPaused) holdForGitEdits(mapping)
      val hasChangesToPush = plan.files.isNotEmpty() || (wasPaused && mapping.pendingSince != null)
      if (!isPaused && hasChangesToPush) schedulingService.planWaiting(mapping)
      branchMappingRepository.save(mapping)
    }
    alert?.let { alertService.alert(it) }
  }

  private fun isPausedByGitEdits(
    mapping: GitBranchMapping,
    plan: GitPushPlan,
    replacesEdits: Boolean?,
  ): Boolean {
    if (plan.files.isEmpty()) return false
    val hasSyncedCommit = replacesEdits != null
    if (hasSyncedCommit) return replacesEdits
    val nothingWaitsInTolgee = mapping.pendingSince == null
    return mapping.changedInGit || nothingWaitsInTolgee
  }

  private fun storeLookFailure(
    job: PushJob,
    failure: GitProviderException,
  ) {
    var alert: GitAlert? = null
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(job.mappingId) ?: return@executeInNewTransaction
      alert = storeFailure(mapping, Outcome.Failed(failure.messageCode, failure.detail, null), currentDateProvider.date)
      branchMappingRepository.save(mapping)
    }
    alert?.let { alertService.alert(it) }
  }

  private fun holdForGitEdits(mapping: GitBranchMapping) {
    mapping.changedInGit = true
    // Left due, the checker would come back every minute and be held again.
    mapping.nextPushAt = null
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
    if (job.pushMethod == GitPushMethod.COMMIT) return null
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

  /**
   * Switches how the branch is pushed, after waiting for a push of it that is running. A branch
   * that is committed to from now on gives up its open pull request.
   */
  fun switchMethod(
    branchMappingId: Long,
    method: GitPushMethod,
  ): GitBranchMapping {
    lockingProvider.withLocking(lockName(branchMappingId)) {
      val job = load(branchMappingId) ?: throw NotFoundException()
      if (job.pushMethod == method) return@withLocking
      if (method == GitPushMethod.COMMIT) closePullRequest(job)
      executeInNewTransaction(transactionManager) {
        val mapping = schedulingService.findLocked(branchMappingId) ?: return@executeInNewTransaction
        val waited = mapping.pendingSince != null
        mapping.switchTo(method)
        when (method) {
          GitPushMethod.PULL_REQUEST, GitPushMethod.PULL_REQUEST_AUTO_MERGE -> planPullRequest(mapping, waited)
          GitPushMethod.COMMIT -> schedulingService.planFirstCommit(mapping)
        }
        if (method == GitPushMethod.PULL_REQUEST_AUTO_MERGE && mapping.pullRequestState?.isOpen == true) {
          mapping.nextCheckAt = currentDateProvider.date
        }
        branchMappingRepository.save(mapping)
      }
    }
    return executeInNewTransaction(transactionManager, readOnly = true) {
      findFresh(branchMappingId) ?: throw NotFoundException()
    }
  }

  /**
   * A branch that was never pushed gets its first pull request the way a new one does. One that
   * was is pushed again only when changes wait: nothing else is new for it.
   */
  private fun planPullRequest(
    mapping: GitBranchMapping,
    waited: Boolean,
  ) {
    if (mapping.connection.pushSchedule == GitPushSchedule.MANUAL) return
    if (mapping.lastPushedAt == null) {
      mapping.nextPushAt = currentDateProvider.date
      return
    }
    if (waited) schedulingService.planWaiting(mapping)
  }

  private fun closePullRequest(job: PushJob) {
    try {
      val open = gitProvider.findOpenPullRequest(job.repo, job.headBranch, job.gitBranch)
      open?.let { gitProvider.closePullRequest(job.repo, it.number) }
      gitProvider.deleteBranchIfExists(job.repo, job.headBranch)
    } catch (e: GitProviderException) {
      throw BadRequestException(e.messageCode, listOfNotNull(e.detail))
    }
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
            repo = repoOf(connection),
            gitBranch = mapping.gitBranch,
            projectId = connection.project.id,
            exportParams =
              ExportParams().apply {
                copyPropsFrom(connection)
                filterBranch = mapping.branch?.name
              },
            folder = folderOf(connection.fileStructureTemplate.orEmpty()),
            renamedFiles = translationFilesService.renamedFiles(connection),
            baseFiles =
              connection
                .takeIf { it.pushKeys == GitPushKeys.EXISTING }
                ?.let { translationFilesService.baseFiles(it) },
          ),
        headBranch = pushBranchName(mapping),
        pushMethod = mapping.pushMethod,
        commitMessage = connection.commitMessage,
        lastChangeAt = mapping.lastChangeAt,
        pullRequestNumber = mapping.pullRequestNumber,
        pullRequestUrl = mapping.pullRequestUrl,
        pullRequestState = mapping.pullRequestState,
        pushedCommitSha = mapping.pushedCommitSha,
        checkedTargetSha = mapping.checkedTargetSha,
        syncedCommitSha = mapping.syncedCommitSha,
        changedInGit = mapping.changedInGit,
        failing = mapping.lastError != null,
        confirmed = confirmed,
        byHand = byHand,
        rebuilds = byHand && mapping.mergeBlocker == GitMergeBlocker.BEHIND,
      )
    }
  }

  /**
   * In a web request the repository hands out the row as the request's session first saw it. A
   * change stored meanwhile would be invisible, and writing the stale row back would undo it.
   */
  private fun findFresh(branchMappingId: Long): GitBranchMapping? {
    val mapping = branchMappingRepository.findWithConnectionById(branchMappingId) ?: return null
    entityManager.refresh(mapping)
    return mapping
  }

  private fun run(job: PushJob): Outcome {
    val progress = Progress()
    if (job.changedInGit && !job.replacesEdits) return Outcome.StaysPaused
    try {
      if (job.pushMethod == GitPushMethod.COMMIT) return commitChanges(job)
      return pushChanges(job, progress)
    } catch (e: GitProviderException) {
      return Outcome.Failed(e.messageCode, e.detail, progress.moved)
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error("Git push of branch mapping ${job.mappingId} failed unexpectedly", e)
      return Outcome.Failed(Message.GIT_PROVIDER_REQUEST_FAILED, null, progress.moved)
    }
  }

  /** One commit on top of the target branch. When someone pushed in between, it is built again on the new tip. */
  private fun commitChanges(job: PushJob): Outcome {
    repeat(COMMIT_ATTEMPTS) {
      val plan = planner.plan(job.request)
      val changes = plan.files
      if (changes.isEmpty()) return Outcome.NothingToPush(plan.targetTip)
      if (replacesGitEdits(job, plan)) return Outcome.ChangedInGit
      commitToTarget(job, plan.targetTip, changes)?.let { return Outcome.Committed(it) }
    }
    throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "The branch keeps changing")
  }

  /**
   * Returns null when someone pushed to the branch in between. The provider does not say why it
   * refused a commit, so it is asked whether the branch is protected.
   */
  private fun commitToTarget(
    job: PushJob,
    tip: String,
    changes: List<GitPlannedFile>,
  ): String? {
    val files = contentsOf(changes)
    try {
      val newPaths = newPathsOf(changes)
      return gitProvider.pushCommit(job.repo, job.gitBranch, tip, files, newPaths, job.commitMessage, expectedTip = tip)
    } catch (e: GitProviderException) {
      landedCommit(job.repo, job.gitBranch, parent = tip, expectedTip = tip, files)?.let { return it }
      val isProtected = runCatching { gitProvider.isBranchProtected(job.repo, job.gitBranch) }.getOrDefault(false)
      if (!isProtected) throw e
      throw GitProviderException(Message.GIT_BRANCH_PROTECTED, null)
    }
  }

  /**
   * The provider can put the commit on the branch and still report a failure, for example on a
   * timeout. A tip that sits on [parent], was not there before and holds the [files] is that
   * commit. Without the look at the files, a commit a person pushed at that moment would count as it.
   */
  private fun landedCommit(
    repo: GitRepositoryRef,
    branch: String,
    parent: String,
    expectedTip: String?,
    files: Map<String, String>,
  ): String? {
    val tip = runCatching { gitProvider.findBranchTip(repo, branch) }.getOrNull() ?: return null
    if (tip == expectedTip || tip == parent) return null
    val isThatCommit =
      runCatching {
        gitProvider.getCommit(repo, tip).parentShas == listOf(parent) &&
          gitProvider.getFiles(repo, files.keys, tip) == files
      }.getOrDefault(false)
    return tip.takeIf { isThatCommit }
  }

  private fun pushChanges(
    job: PushJob,
    progress: Progress,
    mayLookAgain: Boolean = true,
  ): Outcome {
    val current = currentPullRequest(job)
    current.storedPullRequestEnd?.let { end ->
      val leftClosed = tracker.storeEndedAndRemoveMergedBranch(job.mappingId, end)
      if (leftClosed && !job.byHand) return Outcome.LeftClosed
    }
    val open = current.open
    if (open != null && isHeld(open.decision.state, job.confirmed)) return Outcome.Held(open)

    val plan = planner.plan(job.request)
    val tip = plan.targetTip
    val changes = plan.files
    if (changes.isEmpty()) {
      // The open pull request may be the one that brings the base language file.
      if (open != null && plan.waitsForBaseFile) return Outcome.Held(open)
      open?.let { gitProvider.closePullRequest(job.repo, it.pullRequest.number) }
      return Outcome.NothingToPush(tip)
    }
    if (replacesGitEdits(job, plan)) return Outcome.ChangedInGit

    val changed = changes.sumOf { it.changedKeys + it.addedKeys }
    val head = headToKeep(job)
    if (open == null && head != null && isSomeoneElses(job, head)) return Outcome.ChangedInGit
    if (open != null && head != null) {
      if (head.sha != open.decision.pushedCommitSha) return lookAgain(job, progress, mayLookAgain)
      if (!job.replacesEdits && planner.editedInMerge(plan, job.repo, head)) return Outcome.ChangedInGit
      if (isAlreadyThere(job, plan, head, open.decision.targetChanged)) {
        return Outcome.AlreadyCurrent(open, changed, judgedTarget(head, plan, open.decision), tip)
      }
    }
    val commit =
      commitToHead(job, tip, changes, expectedTip = head?.sha, progress)
        ?: return lookAgain(job, progress, mayLookAgain)

    val description = describe(changes, planner.deletedKeysKept(plan, job.request))
    if (open == null) {
      val opened = gitProvider.openPullRequest(job.repo, job.headBranch, job.gitBranch, job.commitMessage, description)
      return Outcome.Pushed(opened, changed, commit, tip)
    }
    gitProvider.updatePullRequestBody(job.repo, open.pullRequest.number, description)
    return Outcome.Pushed(open.pullRequest, changed, commit, tip)
  }

  /**
   * The synced commit is read now, not when the push began: this push may just have recorded the
   * merge of the pull request that brought it.
   */
  private fun replacesGitEdits(
    job: PushJob,
    plan: GitPushPlan,
  ): Boolean {
    if (job.replacesEdits) return false
    val synced =
      executeInNewTransaction(transactionManager, readOnly = true) { findFresh(job.mappingId)?.syncedCommitSha }
    return planner.replacesGitEdits(plan, job.repo, synced)
  }

  /** The tip of the Tolgee branch, or null when the push may replace whatever is there. */
  private fun headToKeep(job: PushJob): GitCommitInfo? {
    if (job.confirmed == GitPushConfirmation.REPLACE_COMMITS) return null
    val headTip = gitProvider.findBranchTip(job.repo, job.headBranch) ?: return null
    return gitProvider.getCommit(job.repo, headTip)
  }

  /** Without a pull request, the branch can still hold Tolgee's commit, for example after opening it failed. */
  private fun isSomeoneElses(
    job: PushJob,
    head: GitCommitInfo,
  ): Boolean {
    val pushed = job.pushedCommitSha ?: return false
    return head.sha != pushed
  }

  /** Moving the branch now could replace a commit that a person has just added. */
  private fun lookAgain(
    job: PushJob,
    progress: Progress,
    mayLookAgain: Boolean,
  ): Outcome {
    if (!mayLookAgain) {
      throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "The branch of the pull request keeps changing")
    }
    return pushChanges(job, progress, mayLookAgain = false)
  }

  /**
   * Returns null when the Tolgee branch no longer points at [expectedTip], and then changes
   * nothing. A commit that landed although the provider reported a failure is remembered: the next
   * push would read it as a person's and pause.
   */
  private fun commitToHead(
    job: PushJob,
    targetTip: String,
    changes: List<GitPlannedFile>,
    expectedTip: String?,
    progress: Progress,
  ): String? {
    val files = contentsOf(changes)
    val newPaths = newPathsOf(changes)
    val commit =
      try {
        gitProvider.pushCommit(job.repo, job.headBranch, targetTip, files, newPaths, job.commitMessage, expectedTip)
      } catch (e: Exception) {
        landedCommit(job.repo, job.headBranch, targetTip, expectedTip, files)?.let {
          progress.moved = Moved(it, targetTip)
        }
        throw e
      }
    if (commit != null) progress.moved = Moved(commit, targetTip)
    return commit
  }

  private fun contentsOf(changes: List<GitPlannedFile>) = changes.associate { it.path to it.after }

  private fun newPathsOf(changes: List<GitPlannedFile>) = changes.filter { it.before == null }.map { it.path }.toSet()

  private fun currentPullRequest(job: PushJob): CurrentPullRequest {
    val listed = gitProvider.findOpenPullRequest(job.repo, job.headBranch, job.gitBranch)
    val storedNumber = job.pullRequestNumber.takeIf { job.pullRequestState?.isOpen == true }
    val storedNotListed =
      storedNumber?.takeIf { it != listed?.number }?.let { GitPullRequest(it, job.pullRequestUrl.orEmpty()) }
    val decisions = listOfNotNull(listed, storedNotListed).map { it to decide(job, it.number) }
    return CurrentPullRequest(
      open = decisions.firstNotNullOfOrNull { (pullRequest, decision) -> openOf(job, pullRequest, decision) },
      storedPullRequestEnd =
        decisions.firstNotNullOfOrNull { (pullRequest, decision) ->
          (decision as? GitPullRequestDecision.Ended).takeIf { pullRequest.number == storedNumber }
        },
    )
  }

  private fun openOf(
    job: PushJob,
    pullRequest: GitPullRequest,
    decision: GitPullRequestDecision,
  ): OpenPullRequest? {
    return when (decision) {
      is GitPullRequestDecision.Ended -> null
      is GitPullRequestDecision.Open -> OpenPullRequest(pullRequest, decision)
      GitPullRequestDecision.HeadBranchGone -> OpenPullRequest(pullRequest, asStored(job))
    }
  }

  /** Nothing new is known about the pull request, so an approval or a pause that is stored still holds. */
  private fun asStored(job: PushJob): GitPullRequestDecision.Open {
    return GitPullRequestDecision.Open(
      state = job.pullRequestState?.takeIf { it.isOpen } ?: GitPullRequestState.OPEN,
      pushedCommitSha = job.pushedCommitSha,
      checkedTargetSha = job.checkedTargetSha,
      targetChanged = false,
    )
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
   * would rerun the repository's CI and can dismiss approvals for nothing.
   */
  private fun isAlreadyThere(
    job: PushJob,
    plan: GitPushPlan,
    head: GitCommitInfo,
    targetChanged: Boolean,
  ): Boolean {
    if ((targetChanged || job.rebuilds) && !head.sitsOn(plan.targetTip)) return false
    return !planner.differsFrom(plan, job.repo, head.sha) && !planner.changesOtherFiles(plan, job.repo, head)
  }

  private fun judgedTarget(
    head: GitCommitInfo,
    plan: GitPushPlan,
    decision: GitPullRequestDecision.Open,
  ): String {
    if (head.sitsOn(plan.targetTip)) return plan.targetTip
    return decision.checkedTargetSha ?: plan.targetTip
  }

  private fun GitCommitInfo.sitsOn(commit: String) = parentShas == listOf(commit)

  private fun store(
    job: PushJob,
    outcome: Outcome,
  ) {
    var announcement: GitPullRequestTracker.PauseAnnouncement? = null
    var alert: GitAlert? = null
    executeInNewTransaction(transactionManager) {
      val mapping = schedulingService.findLocked(job.mappingId) ?: return@executeInNewTransaction
      val now = currentDateProvider.date
      when (outcome) {
        is Outcome.Failed -> {
          alert = storeFailure(mapping, outcome, now)
        }

        is Outcome.Pushed -> {
          storeSuccess(mapping, job, outcome.pullRequest, outcome.changes, now)
          val change =
            mapping.storeOpenPullRequest(
              GitPullRequestState.OPEN,
              outcome.commit,
              outcome.targetTip,
              tracker.nextCheckAt(),
            )
          announcement = tracker.announcementOf(mapping, change)
          mapping.syncedCommitSha = outcome.targetTip
        }

        is Outcome.AlreadyCurrent -> {
          val decision = outcome.open.decision
          storeSuccess(mapping, job, outcome.open.pullRequest, outcome.changes, mapping.lastPushedAt ?: now)
          val change =
            mapping.storeOpenPullRequest(
              decision.state,
              decision.pushedCommitSha,
              outcome.checkedTargetSha,
              tracker.nextCheckAt(),
            )
          announcement = tracker.announcementOf(mapping, change)
          mapping.syncedCommitSha = outcome.targetTip
        }

        is Outcome.NothingToPush -> {
          storeSuccess(mapping, job, null, 0, now)
          mapping.syncedCommitSha = outcome.targetTip
        }

        is Outcome.Committed -> {
          storeSuccess(mapping, job, null, 0, now)
          mapping.pushedCommitSha = outcome.commit
          mapping.syncedCommitSha = outcome.commit
        }

        Outcome.ChangedInGit -> {
          if (!mapping.changedInGit) alert = GitAlert(mapping, NotificationType.GIT_UPDATES_PAUSED)
          holdForGitEdits(mapping)
          mapping.clearFailure()
        }

        Outcome.StaysPaused -> {
          mapping.nextPushAt = null
        }

        is Outcome.Held -> {
          announcement = tracker.announcementOf(mapping, storeHeld(mapping, outcome.open))
        }

        Outcome.LeftClosed -> {
          return@executeInNewTransaction
        }
      }
      branchMappingRepository.save(mapping)
    }
    announcement?.let { tracker.announce(it) }
    alert?.let { alertService.alert(it) }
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
      mapping.linkPullRequest(pullRequest?.number, pullRequest?.url)
    }
    if (pullRequest == null) {
      mapping.nextCheckAt = null
      if (mapping.pullRequestState != GitPullRequestState.MERGED) mapping.pullRequestState = null
    }
    mapping.lastPushedAt = pushedAt
    // A push starts the checks again, so what blocked the merge before is not known any more.
    mapping.mergeBlocker = null
    mapping.changedInGit = false
    mapping.clearFailure()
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

  private fun storeHeld(
    mapping: GitBranchMapping,
    held: OpenPullRequest,
  ): GitPauseChange? {
    mapping.linkPullRequest(held.pullRequest.number, held.pullRequest.url)
    val decision = held.decision
    val change =
      mapping.storeOpenPullRequest(
        decision.state,
        decision.pushedCommitSha,
        decision.checkedTargetSha,
        tracker.nextCheckAt(),
      )
    // Left due, the checker would come back every minute and be held again.
    mapping.nextPushAt = null
    mapping.clearFailure()
    return change
  }

  /** Returns the alert to send when this failure is the one people are to hear of. */
  private fun storeFailure(
    mapping: GitBranchMapping,
    failure: Outcome.Failed,
    now: Date,
  ): GitAlert? {
    mapping.lastError = failure.message
    mapping.lastErrorDetail = failure.detail
    mapping.lastFailedAt = now
    mapping.failedAttempts += 1
    mapping.nextPushAt = retryFor(mapping, now)
    failure.moved?.let {
      mapping.pushedCommitSha = it.commit
      mapping.checkedTargetSha = it.targetTip
    }
    if (mapping.failureAlerted || !GitAlertService.isWorthAnAlert(mapping)) return null
    mapping.failureAlerted = true
    return GitAlert(mapping, NotificationType.GIT_PUSH_FAILING)
  }

  private fun retryFor(
    mapping: GitBranchMapping,
    now: Date,
  ): Date? {
    if (mapping.connection.pushSchedule == GitPushSchedule.MANUAL) return null
    return GitPushTiming.retryAt(now, mapping.failedAttempts)
  }

  private fun describe(
    changes: List<GitPlannedFile>,
    deletedKeys: List<String>,
  ): String {
    val lines = changes.joinToString("\n") { "- `${it.path}`: ${it.changedKeys} changed, ${it.addedKeys} added" }
    val summary = "Translations updated by Tolgee.\n\n$lines\n"
    if (deletedKeys.isEmpty()) return summary
    val listed = deletedKeys.take(MAX_LISTED_KEYS).joinToString("\n") { "- `${it.replace('`', '\'')}`" }
    val more = (deletedKeys.size - MAX_LISTED_KEYS).takeIf { it > 0 }?.let { "\n- and $it more" }.orEmpty()
    return summary +
      "\nThese keys were deleted in Tolgee and are still in the files. Tolgee never removes keys from the files, " +
      "so remove them when the code no longer uses them.\n\n$listed$more\n"
  }

  private class PushJob(
    val mappingId: Long,
    val request: GitPushRequest,
    val headBranch: String,
    val pushMethod: GitPushMethod,
    val commitMessage: String,
    val lastChangeAt: Date?,
    val pullRequestNumber: Int?,
    val pullRequestUrl: String?,
    val pullRequestState: GitPullRequestState?,
    val pushedCommitSha: String?,
    val checkedTargetSha: String?,
    val syncedCommitSha: String?,
    val changedInGit: Boolean,
    val failing: Boolean,
    val confirmed: GitPushConfirmation?,
    val byHand: Boolean,
    /** The pull request is built again on the target's tip, also when its files come out the same. */
    val rebuilds: Boolean,
  ) {
    val repo get() = request.repo
    val gitBranch get() = request.gitBranch
    val replacesEdits get() = confirmed == GitPushConfirmation.REPLACE_COMMITS
  }

  private class Progress {
    var moved: Moved? = null
  }

  private class Moved(
    val commit: String,
    val targetTip: String,
  )

  private class OpenPullRequest(
    val pullRequest: GitPullRequest,
    val decision: GitPullRequestDecision.Open,
  )

  private class CurrentPullRequest(
    val open: OpenPullRequest?,
    val storedPullRequestEnd: GitPullRequestDecision.Ended?,
  )

  private sealed class Outcome {
    class Pushed(
      val pullRequest: GitPullRequest,
      val changes: Int,
      val commit: String,
      val targetTip: String,
    ) : Outcome()

    class AlreadyCurrent(
      val open: OpenPullRequest,
      val changes: Int,
      val checkedTargetSha: String,
      val targetTip: String,
    ) : Outcome()

    /** The Git branch at [targetTip] holds what Tolgee would write. */
    class NothingToPush(
      val targetTip: String,
    ) : Outcome()

    /** Someone changed the translation files in Git and the push would replace that. Nothing was pushed. */
    object ChangedInGit : Outcome()

    /** The branch is paused for such a change already, so the provider was not asked. */
    object StaysPaused : Outcome()

    /** A commit on the target branch itself, with no pull request. */
    class Committed(
      val commit: String,
    ) : Outcome()

    class Held(
      val open: OpenPullRequest,
    ) : Outcome()

    /** A person closed the pull request and nothing changed since. Already stored. */
    object LeftClosed : Outcome()

    class Failed(
      val message: Message,
      val detail: String?,
      val moved: Moved?,
    ) : Outcome()
  }

  /**
   * What a paused branch was last planned from. Kept in memory only: a lost entry costs one more
   * look, and a paused branch has no stored commit that could stand for it.
   */
  private val lookedAtTips = ConcurrentHashMap<Long, String>()

  companion object {
    private const val COMMIT_ATTEMPTS = 3
    private const val MAX_LISTED_KEYS = 50

    fun lockName(branchMappingId: Long): String = "git_push_$branchMappingId"

    fun pushBranchName(
      projectId: Long,
      gitBranch: String,
      headNumber: Int = 0,
    ): String {
      if (headNumber == 0) return "tolgee/$projectId/$gitBranch"
      return "tolgee/$projectId-$headNumber/$gitBranch"
    }

    fun pushBranchName(mapping: GitBranchMapping): String {
      val connection = mapping.connection
      return pushBranchName(connection.project.id, mapping.gitBranch, connection.headNumber)
    }

    fun repoOf(connection: GitRepositoryConnection): GitRepositoryRef {
      val access = connection.accessToken?.let { GitLabConnectService.accessOf(it) }
      return GitRepositoryRef(
        connection.installationId,
        connection.repositoryFullName,
        connection.provider,
        access,
        connection.repositoryId,
      )
    }

    private val PUSH_BRANCH = Regex("tolgee/\\d+(-\\d+)?/.+")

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
