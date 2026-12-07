package io.tolgee.ee.service.gitIntegration

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.constants.Message
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequest
import io.tolgee.ee.component.gitIntegration.GitPushTiming
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.gitIntegration.GitBranchMapping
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
  fun push(branchMappingId: Long): GitBranchMapping {
    lockingProvider.withLocking(lockName(branchMappingId)) { pushLocked(branchMappingId) }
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
  fun pushLocked(branchMappingId: Long): Boolean {
    val job = load(branchMappingId) ?: return false
    store(job, run(job))
    return true
  }

  private fun load(branchMappingId: Long): PushJob? {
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
    try {
      return pushChanges(job)
    } catch (e: GitProviderException) {
      return Outcome.Failed(e.messageCode, e.detail)
    } catch (e: Exception) {
      Sentry.captureException(e)
      logger.error("Git push of branch mapping ${job.mappingId} failed unexpectedly", e)
      return Outcome.Failed(Message.GIT_PROVIDER_REQUEST_FAILED, null)
    }
  }

  private fun pushChanges(job: PushJob): Outcome {
    val plan = planner.plan(job.request)
    val tip = plan.targetTip
    val changes = plan.files
    val open = gitProvider.findOpenPullRequest(job.repo, job.headBranch, job.gitBranch)
    if (changes.isEmpty()) {
      open?.let { gitProvider.closePullRequest(job.repo, it.number) }
      return Outcome.NothingToPush
    }

    val commit = gitProvider.commitFiles(job.repo, tip, changes.associate { it.path to it.after }, job.commitMessage)
    val changed = changes.sumOf { it.changedKeys + it.addedKeys }
    if (open != null && isAlreadyThere(job, tip, commit)) return Outcome.AlreadyCurrent(open, changed)
    gitProvider.setBranch(job.repo, job.headBranch, commit)

    val description = describe(changes)
    if (open == null) {
      return Outcome.Pushed(
        gitProvider.openPullRequest(job.repo, job.headBranch, job.gitBranch, job.commitMessage, description),
        changed,
      )
    }
    gitProvider.updatePullRequestBody(job.repo, open.number, description)
    return Outcome.Pushed(open, changed)
  }

  /**
   * True when the Tolgee branch already holds the same files on top of the same target commit.
   * Moving it again would rerun the repository's CI and can dismiss approvals for nothing.
   */
  private fun isAlreadyThere(
    job: PushJob,
    targetTip: String,
    newCommit: String,
  ): Boolean {
    val headTip = gitProvider.findBranchTip(job.repo, job.headBranch) ?: return false
    val current = gitProvider.getCommit(job.repo, headTip)
    if (current.parentSha != targetTip) return false
    return current.treeSha == gitProvider.getCommit(job.repo, newCommit).treeSha
  }

  private fun store(
    job: PushJob,
    outcome: Outcome,
  ) {
    executeInNewTransaction(transactionManager) {
      val mapping = findFresh(job.mappingId, LockModeType.PESSIMISTIC_WRITE) ?: return@executeInNewTransaction
      val now = currentDateProvider.date
      when (outcome) {
        is Outcome.Failed -> storeFailure(mapping, outcome, now)
        is Outcome.Pushed -> storeSuccess(mapping, job, outcome.pullRequest, outcome.changes, now)
        is Outcome.AlreadyCurrent ->
          storeSuccess(mapping, job, outcome.pullRequest, outcome.changes, mapping.lastPushedAt ?: now)
        Outcome.NothingToPush -> storeSuccess(mapping, job, null, 0, now)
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
    mapping.pullRequestNumber = pullRequest?.number
    mapping.pullRequestUrl = pullRequest?.url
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

  /**
   * The folder named in the path template, with a trailing slash. A language tag or a namespace
   * is free text and may hold "..", so every exported file is checked against this folder.
   */
  private fun folderOf(template: String): String {
    val folder = PathSecurity.sanitizePath(template.substringBefore('{').substringBeforeLast('/', ""))
    if (folder.isEmpty()) return ""
    return "$folder/"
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
  ) {
    val repo get() = request.repo
    val gitBranch get() = request.gitBranch
  }

  private sealed class Outcome {
    class Pushed(
      val pullRequest: GitPullRequest,
      val changes: Int,
    ) : Outcome()

    class AlreadyCurrent(
      val pullRequest: GitPullRequest,
      val changes: Int,
    ) : Outcome()

    object NothingToPush : Outcome()

    class Failed(
      val message: Message,
      val detail: String?,
    ) : Outcome()
  }

  companion object {
    fun lockName(branchMappingId: Long): String = "git_push_$branchMappingId"

    fun pushBranchName(
      projectId: Long,
      gitBranch: String,
    ): String = "tolgee/$projectId/$gitBranch"

    private val PUSH_BRANCH = Regex("tolgee/\\d+/.+")

    /** True for a branch that some Tolgee project pushes its pull request from. */
    fun isPushBranch(name: String): Boolean = PUSH_BRANCH.matches(name)
  }
}
