package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitPullRequest
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.JsonFilePatcher
import io.tolgee.ee.component.gitIntegration.JsonPatchException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.service.export.ExportService
import io.tolgee.util.PathSecurity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class GitPushService(
  private val exportService: ExportService,
  private val gitProvider: GitProviderInterface,
  private val branchMappingRepository: GitBranchMappingRepository,
  private val currentDateProvider: CurrentDateProvider,
) {
  // ponytail: the calls to the provider run inside the database transaction. Fine for a push a
  // person starts; move them out when pushes run on their own.

  /**
   * Brings the Git branch up to date through a pull request. A failure the user can act on is
   * stored on the mapping and returned, not thrown.
   */
  @Transactional
  fun push(branchMappingId: Long): GitBranchMapping {
    val mapping = branchMappingRepository.findById(branchMappingId).orElseThrow { NotFoundException() }
    try {
      val pullRequest = pushChanges(mapping)
      mapping.pullRequestNumber = pullRequest?.number
      mapping.pullRequestUrl = pullRequest?.url
      mapping.lastPushedAt = currentDateProvider.date
      mapping.lastError = null
      mapping.lastErrorDetail = null
    } catch (e: GitProviderException) {
      mapping.lastError = e.messageCode
      mapping.lastErrorDetail = e.detail
    }
    return branchMappingRepository.save(mapping)
  }

  private fun pushChanges(mapping: GitBranchMapping): GitPullRequest? {
    val connection = mapping.connection
    val repo = GitRepositoryRef(connection.installationId, connection.repositoryFullName)
    val exported = export(mapping)
    val tip = gitProvider.getBranchTip(repo, mapping.gitBranch)
    val changes = exported.mapNotNull { (path, content) -> changeFor(repo, tip, path, content) }
    if (changes.isEmpty()) return null

    val commit =
      gitProvider.commitFiles(repo, tip, changes.associate { it.path to it.content }, connection.commitMessage)
    val head = headBranch(mapping)
    gitProvider.setBranch(repo, head, commit)

    val description = describe(changes)
    val open = gitProvider.findOpenPullRequest(repo, head, mapping.gitBranch)
    if (open == null) {
      return gitProvider.openPullRequest(repo, head, mapping.gitBranch, connection.commitMessage, description)
    }
    gitProvider.updatePullRequestBody(repo, open.number, description)
    return open
  }

  private fun export(mapping: GitBranchMapping): Map<String, String> {
    val params =
      ExportParams().apply {
        copyPropsFrom(mapping.connection)
        filterBranch = mapping.branch?.name
      }
    val folder = folderOf(mapping.connection.fileStructureTemplate.orEmpty())
    return exportService
      .export(mapping.connection.project.id, params)
      .entries
      .associate { (path, stream) ->
        val relative = path.trimStart('/')
        if (!relative.startsWith(folder)) throw GitProviderException(Message.GIT_FILE_PATH_INVALID, relative)
        relative to stream.use { it.readBytes().toString(Charsets.UTF_8) }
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

  private fun headBranch(mapping: GitBranchMapping): String {
    return "tolgee/${mapping.connection.project.id}/${mapping.gitBranch}"
  }

  private class FileChange(
    val path: String,
    val content: String,
    val changedKeys: Int,
    val addedKeys: Int,
  )
}
