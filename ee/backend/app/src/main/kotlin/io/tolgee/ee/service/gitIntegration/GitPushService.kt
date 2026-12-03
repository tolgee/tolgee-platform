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
import io.tolgee.ee.component.gitIntegration.JsonFilePatcher
import io.tolgee.ee.component.gitIntegration.JsonPatchException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.service.export.ExportService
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
  private val exportService: ExportService,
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
        repo = GitRepositoryRef(connection.installationId, connection.repositoryFullName),
        gitBranch = mapping.gitBranch,
        headBranch = pushBranchName(connection.project.id, mapping.gitBranch),
        projectId = connection.project.id,
        exportParams =
          ExportParams().apply {
            copyPropsFrom(connection)
            filterBranch = mapping.branch?.name
          },
        folder = folderOf(connection.fileStructureTemplate.orEmpty()),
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
    val exported = export(job)
    val tip = gitProvider.getBranchTip(job.repo, job.gitBranch)
    val changes = exported.mapNotNull { (path, content) -> changeFor(job.repo, tip, path, content) }
    val open = gitProvider.findOpenPullRequest(job.repo, job.headBranch, job.gitBranch)
    if (changes.isEmpty()) {
      open?.let { gitProvider.closePullRequest(job.repo, it.number) }
      return Outcome.NothingToPush
    }

    val commit = gitProvider.commitFiles(job.repo, tip, changes.associate { it.path to it.content }, job.commitMessage)
    if (open != null && isAlreadyThere(job, tip, commit)) return Outcome.AlreadyCurrent(open)
    gitProvider.setBranch(job.repo, job.headBranch, commit)

    val description = describe(changes)
    if (open == null) {
      return Outcome.Pushed(
        gitProvider.openPullRequest(job.repo, job.headBranch, job.gitBranch, job.commitMessage, description),
      )
    }
    gitProvider.updatePullRequestBody(job.repo, open.number, description)
    return Outcome.Pushed(open)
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
        is Outcome.Pushed -> storeSuccess(mapping, job, outcome.pullRequest, now)
        is Outcome.AlreadyCurrent -> storeSuccess(mapping, job, outcome.pullRequest, mapping.lastPushedAt ?: now)
        Outcome.NothingToPush -> storeSuccess(mapping, job, null, now)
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
    pushedAt: Date?,
  ) {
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

  private fun export(job: PushJob): Map<String, String> {
    return executeInNewTransaction(transactionManager, readOnly = true) {
      exportService
        .export(job.projectId, job.exportParams)
        .entries
        .associate { (path, stream) ->
          val relative = path.trimStart('/')
          if (!relative.startsWith(job.folder)) throw GitProviderException(Message.GIT_FILE_PATH_INVALID, relative)
          relative to stream.use { it.readBytes().toString(Charsets.UTF_8) }
        }
    }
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

  private fun changeFor(
    repo: GitRepositoryRef,
    tip: String,
    path: String,
    exported: String,
  ): FileChange? {
    val existing = gitProvider.getFile(repo, path, tip)
    try {
      if (existing == null) {
        return FileChange(path, exported, changedKeys = 0, addedKeys = JsonFilePatcher.patch("{}", exported).addedKeys)
      }
      val patched = JsonFilePatcher.patch(existing, exported)
      if (patched.content == existing) return null
      return FileChange(path, patched.content, patched.changedKeys, patched.addedKeys)
    } catch (e: JsonPatchException) {
      throw GitProviderException(e.reason.toMessage(), path)
    }
  }

  private fun JsonPatchException.Reason.toMessage(): Message {
    return when (this) {
      JsonPatchException.Reason.INVALID_JSON -> Message.GIT_REPOSITORY_FILE_INVALID
      JsonPatchException.Reason.STRUCTURE_CONFLICT -> Message.GIT_REPOSITORY_FILE_CONFLICT
    }
  }

  private fun describe(changes: List<FileChange>): String {
    val lines = changes.joinToString("\n") { "- `${it.path}`: ${it.changedKeys} changed, ${it.addedKeys} added" }
    return "Translations updated by Tolgee.\n\n$lines\n"
  }

  private class FileChange(
    val path: String,
    val content: String,
    val changedKeys: Int,
    val addedKeys: Int,
  )

  private class PushJob(
    val mappingId: Long,
    val repo: GitRepositoryRef,
    val gitBranch: String,
    val headBranch: String,
    val projectId: Long,
    val exportParams: ExportParams,
    val folder: String,
    val commitMessage: String,
    val lastChangeAt: Date?,
  )

  private sealed class Outcome {
    class Pushed(
      val pullRequest: GitPullRequest,
    ) : Outcome()

    class AlreadyCurrent(
      val pullRequest: GitPullRequest,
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
