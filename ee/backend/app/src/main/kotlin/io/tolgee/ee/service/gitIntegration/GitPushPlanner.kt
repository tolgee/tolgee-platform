package io.tolgee.ee.service.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.JsonFilePatcher
import io.tolgee.ee.component.gitIntegration.JsonPatchException
import io.tolgee.service.export.ExportService
import io.tolgee.util.executeInNewTransaction
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager

class GitPushRequest(
  val repo: GitRepositoryRef,
  val gitBranch: String,
  val projectId: Long,
  val exportParams: ExportParams,
  /** The folder of the path template, with a trailing slash. Every exported file has to be in it. */
  val folder: String,
)

class GitPlannedFile(
  val path: String,
  /** What the branch it is compared with holds, null for a file that is not there yet. */
  val before: String?,
  val after: String,
  val changedKeys: Int,
  val addedKeys: Int,
)

class GitPushPlan(
  val targetTip: String,
  /** The files that differ from the branch they are compared with. */
  val files: List<GitPlannedFile>,
  /** Every exported file as the push would leave it, also the ones that do not change. */
  val afterByPath: Map<String, String>,
)

/** Works out what a push would change, and changes nothing. */
@Service
class GitPushPlanner(
  private val exportService: ExportService,
  private val gitProvider: GitProviderInterface,
  private val transactionManager: PlatformTransactionManager,
) {
  fun plan(request: GitPushRequest): GitPushPlan {
    val exported = export(request)
    val tip = gitProvider.getBranchTip(request.repo, request.gitBranch)
    val files = exported.map { (path, content) -> planFile(request.repo, tip, path, content) }
    return GitPushPlan(
      targetTip = tip,
      files = files.filter { it.before != it.after },
      afterByPath = files.associate { it.path to it.after },
    )
  }

  /** The files of the plan compared with [tip] in place of the target branch. */
  fun filesComparedWith(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    tip: String,
  ): List<GitPlannedFile> {
    return plan.afterByPath.mapNotNull { (path, after) -> compare(path, gitProvider.getFile(repo, path, tip), after) }
  }

  fun differsFrom(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    tip: String,
  ): Boolean = plan.afterByPath.any { (path, after) -> gitProvider.getFile(repo, path, tip) != after }

  private fun compare(
    path: String,
    before: String?,
    after: String,
  ): GitPlannedFile? {
    if (before == after) return null
    try {
      val counts = JsonFilePatcher.patch(before ?: "{}", after)
      return GitPlannedFile(path, before, after, counts.changedKeys, counts.addedKeys)
    } catch (e: JsonPatchException) {
      throw GitProviderException(e.reason.toMessage(), path)
    }
  }

  private fun export(request: GitPushRequest): Map<String, String> {
    return executeInNewTransaction(transactionManager, readOnly = true) {
      exportService
        .export(request.projectId, request.exportParams, keepArrayPositions = true)
        .entries
        .associate { (path, stream) ->
          val relative = path.trimStart('/')
          if (!relative.startsWith(request.folder)) {
            throw GitProviderException(Message.GIT_FILE_PATH_INVALID, relative)
          }
          relative to stream.use { it.readBytes().toString(Charsets.UTF_8) }
        }.toSortedMap()
    }
  }

  private fun planFile(
    repo: GitRepositoryRef,
    tip: String,
    path: String,
    exported: String,
  ): GitPlannedFile {
    val existing = gitProvider.getFile(repo, path, tip)
    try {
      if (existing == null) {
        return GitPlannedFile(path, null, exported, 0, JsonFilePatcher.patch("{}", exported).addedKeys)
      }
      val patched = JsonFilePatcher.patch(existing, exported)
      return GitPlannedFile(path, existing, patched.content, patched.changedKeys, patched.addedKeys)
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
}
