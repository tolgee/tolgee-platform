package io.tolgee.ee.service.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitCommitInfo
import io.tolgee.ee.component.gitIntegration.GitFileFormatInterface
import io.tolgee.ee.component.gitIntegration.GitFileFormats
import io.tolgee.ee.component.gitIntegration.GitFileMergeException
import io.tolgee.ee.component.gitIntegration.GitMergedFile
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.wasEditedInGit
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.ExportFormat
import io.tolgee.service.export.ExportFilePathPlaceholder
import io.tolgee.service.export.ExportService
import io.tolgee.service.key.KeyService
import io.tolgee.service.key.NamespaceService
import io.tolgee.service.language.LanguageService
import io.tolgee.util.executeInNewTransaction
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.io.InputStream

class GitPushRequest(
  val repo: GitRepositoryRef,
  val gitBranch: String,
  val projectId: Long,
  val exportParams: ExportParams,
  /** The folder of the path template, with a trailing slash. Every exported file has to be in it. */
  val folder: String,
  /** The files the export names differently from the repository, with their path in the repository. */
  val renamedFiles: Map<String, String> = emptyMap(),
  /**
   * Set when only keys the repository already has are pushed: for every file of the export, the
   * base language's file whose keys decide.
   */
  val baseFiles: Map<String, String>? = null,
)

class GitPlannedFile(
  val path: String,
  /** What the branch it is compared with holds, null for a file that is not there yet. */
  val before: String?,
  val after: String,
  val changedKeys: Int,
  val addedKeys: Int,
  /** What Tolgee exports for the file, null for a file that only loses keys to its companion. */
  val exported: String? = null,
)

class GitPushPlan(
  val targetTip: String,
  /** The files that differ from the branch they are compared with. */
  val files: List<GitPlannedFile>,
  /** Every exported file as the push would leave it, also the ones that do not change. */
  val afterByPath: Map<String, String>,
  /**
   * Files were left out because only existing keys are pushed and the target branch has no base
   * language file for them yet.
   */
  val waitsForBaseFile: Boolean = false,
  val format: GitFileFormatInterface,
  /** Every file as Tolgee exports it, before it is merged with the repository's file. */
  val exportedByPath: Map<String, String> = emptyMap(),
  /** [exportedByPath] cut down to the keys this push writes. */
  val pushedByPath: Map<String, String> = emptyMap(),
)

/** Works out what a push would change, and changes nothing. */
@Service
class GitPushPlanner(
  private val exportService: ExportService,
  private val gitProvider: GitProviderInterface,
  private val transactionManager: PlatformTransactionManager,
  private val keyService: KeyService,
  private val namespaceService: NamespaceService,
  private val languageService: LanguageService,
) {
  fun plan(request: GitPushRequest): GitPushPlan {
    val tip = gitProvider.getBranchTip(request.repo, request.gitBranch)
    val format = GitFileFormats.of(request.exportParams.format)
    val all = export(request)
    val baseFiles = baseFileContents(request, tip, format)
    val exported = existingKeysOnly(all, request, baseFiles, format)
    val missingBaseFiles =
      baseFiles
        .filter { (path, content) -> content == null && format.companionOf(path)?.let { baseFiles[it] } == null }
        .keys
    val paths = (exported.keys + exported.keys.mapNotNull { format.companionOf(it) }).distinct()
    val existing = gitProvider.getFiles(request.repo, paths, tip)
    val files =
      paths.mapNotNull { path ->
        planFile(existing[path], path, exported[path], format.companionOf(path)?.let { exported[it] }, format)
      }
    return GitPushPlan(
      targetTip = tip,
      files = files.filter { it.before != it.after },
      afterByPath = files.associate { it.path to it.after },
      waitsForBaseFile = all.keys.any { request.baseFiles?.get(it) in missingBaseFiles },
      format = format,
      exportedByPath = all,
      pushedByPath = exported,
    )
  }

  /** The keys deleted in Tolgee that the files of the plan still have. A push never removes a key. */
  fun deletedKeysKept(
    plan: GitPushPlan,
    request: GitPushRequest,
  ): List<String> {
    val trashed =
      executeInNewTransaction(transactionManager, readOnly = true) {
        keyService.findTrashedNames(request.projectId, request.exportParams.filterBranch)
      }
    if (trashed.isEmpty()) return emptyList()
    val inFiles =
      plan.afterByPath.flatMapTo(mutableSetOf()) { (path, after) ->
        comparableNames(listOf(after), plan.format) -
          comparableNames(listOfNotNull(plan.exportedByPath[path]), plan.format)
      }
    return trashed.filter { comparable(it) in inFiles }.distinct().sorted()
  }

  private fun comparableNames(
    files: Collection<String>,
    format: GitFileFormatInterface,
  ): Set<String> = files.flatMapTo(mutableSetOf()) { file -> format.keyNames(file).map { comparable(it) } }

  /** A format may write the parts of a key name with other characters: `a.b` is `a_b` in Android. */
  private fun comparable(name: String) = name.replace(NOT_A_LETTER_OR_DIGIT, "_")

  /** The files of the plan compared with [tip] in place of the target branch. */
  fun filesComparedWith(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    tip: String,
  ): List<GitPlannedFile> {
    val before = gitProvider.getFiles(repo, plan.afterByPath.keys, tip)
    return plan.afterByPath.mapNotNull { (path, after) -> compare(path, before[path], after, plan.format) }
  }

  fun differsFrom(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    tip: String,
  ): Boolean = gitProvider.getFiles(repo, plan.afterByPath.keys, tip) != plan.afterByPath

  /**
   * True when the commit Tolgee pushed changed a file the plan no longer writes: a language, a
   * namespace or a whole file left the push since. [head] is that commit, or the merge commit
   * "Update branch" put on top of it, whose first parent it is.
   */
  fun changesOtherFiles(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    head: GitCommitInfo,
  ): Boolean {
    val pushed = head.takeIf { it.parentShas.size < 2 } ?: gitProvider.getCommit(repo, head.parentShas.first())
    val parent = pushed.parentShas.firstOrNull() ?: return false
    val changed = gitProvider.compare(repo, parent, pushed.sha).changedPaths ?: return true
    return changed.any { it !in plan.afterByPath }
  }

  /**
   * True when the push would replace what someone changed in the translation files in Git since
   * [syncedSha]. Without that commit, or without the file in it, there is nothing to compare with.
   */
  fun replacesGitEdits(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    syncedSha: String?,
  ): Boolean {
    if (syncedSha == null || syncedSha == plan.targetTip) return false
    val changed = gitProvider.compare(repo, syncedSha, plan.targetTip).changedPaths
    // A renamed file is not listed under its old path by every provider.
    val candidates = plan.files.filter { changed == null || it.path in changed || it.before == null }
    val syncedFiles = gitProvider.getFiles(repo, candidates.map { it.path }, syncedSha)
    return candidates.any { wasEdited(plan, it.path, syncedFiles[it.path], it.before) }
  }

  /**
   * True when [head] is a merge into Tolgee's branch that changed a text Tolgee writes, for example
   * while solving a conflict. Its first parent is Tolgee's own commit.
   */
  fun editedInMerge(
    plan: GitPushPlan,
    repo: GitRepositoryRef,
    head: GitCommitInfo,
  ): Boolean {
    if (head.parentShas.size < 2) return false
    val paths = plan.pushedByPath.keys + plan.pushedByPath.keys.mapNotNull { plan.format.companionOf(it) }
    val own = gitProvider.getFiles(repo, paths, head.parentShas.first())
    val merged = gitProvider.getFiles(repo, paths, head.sha)
    return paths.any { wasEdited(plan, it, own[it], merged[it]) }
  }

  /** A key that moved to the companion file is in that file's export, so both exports are looked at. */
  private fun wasEdited(
    plan: GitPushPlan,
    path: String,
    synced: String?,
    current: String?,
  ): Boolean {
    if (synced.isNullOrBlank()) return false
    val companion = plan.format.companionOf(path)?.let { plan.pushedByPath[it] }
    return listOfNotNull(plan.pushedByPath[path], companion).any {
      plan.format.wasEditedInGit(synced, current?.ifBlank { null }, it)
    }
  }

  private fun compare(
    path: String,
    before: String?,
    after: String,
    format: GitFileFormatInterface,
  ): GitPlannedFile? {
    if (before == after) return null
    val counts = merge(format, path, before, after)
    return GitPlannedFile(path, before, after, counts.changedKeys, counts.addedKeys)
  }

  private fun export(request: GitPushRequest): Map<String, String> {
    return executeInNewTransaction(transactionManager, readOnly = true) {
      checkFilesStayInPlace(request)
      exportKeepingArrayPositions(request)
        .entries
        .associate { (path, stream) ->
          val relative = path.trimStart('/').let { request.renamedFiles[it] ?: it }
          if (!relative.startsWith(request.folder)) {
            throw GitProviderException(Message.GIT_FILE_PATH_INVALID, relative)
          }
          relative to stream.use { it.readBytes().toString(Charsets.UTF_8) }
        }.toSortedMap()
    }
  }

  private fun exportKeepingArrayPositions(request: GitPushRequest): Map<String, InputStream> {
    try {
      return exportService.export(request.projectId, request.exportParams, keepArrayPositions = true)
    } catch (e: BadRequestException) {
      if (e.tolgeeMessage != Message.GIT_ARRAY_TOO_SPARSE) throw e
      throw GitProviderException(Message.GIT_ARRAY_TOO_SPARSE, e.params?.firstOrNull()?.toString())
    }
  }

  /**
   * The export path is normalized, so a language tag or namespace like "../package" would put its file
   * outside the place the template gives it, for example over the repository's own package.json.
   */
  private fun checkFilesStayInPlace(request: GitPushRequest) {
    val leaving = placeholderValues(request).firstOrNull { leavesItsPlace(it) } ?: return
    throw GitProviderException(Message.GIT_FILE_PATH_INVALID, leaving)
  }

  private fun placeholderValues(request: GitPushRequest): Sequence<String> {
    val template =
      request.exportParams.fileStructureTemplate ?: request.exportParams.format.defaultFileStructureTemplate
    return languageTagsIn(template, request) + namespacesIn(template, request)
  }

  private fun languageTagsIn(
    template: String,
    request: GitPushRequest,
  ): Sequence<String> {
    if (LANGUAGE_PLACEHOLDERS.none { template.contains(it.placeholder) }) return emptySequence()
    val selected = request.exportParams.languages
    return languageService
      .getProjectLanguages(request.projectId)
      .asSequence()
      .map { it.tag }
      .filter { selected == null || it in selected }
  }

  private fun namespacesIn(
    template: String,
    request: GitPushRequest,
  ): Sequence<String> {
    if (!template.contains(ExportFilePathPlaceholder.NAMESPACE.placeholder)) return emptySequence()
    return namespaceService
      .getNamesWithActiveKeysInBranch(request.projectId, request.exportParams.filterBranch)
      .asSequence()
  }

  private fun leavesItsPlace(value: String): Boolean {
    if (value.startsWith("/") || value.startsWith("\\")) return true
    return value.split('/', '\\').any { it == ".." || it == "." }
  }

  private fun baseFileContents(
    request: GitPushRequest,
    tip: String,
    format: GitFileFormatInterface,
  ): Map<String, String?> {
    val bases = request.baseFiles?.values.orEmpty()
    val paths = (bases + bases.mapNotNull { format.companionOf(it) }).distinct()
    val contents = gitProvider.getFiles(request.repo, paths, tip)
    return paths.associateWith { contents[it]?.ifBlank { null } }
  }

  /** A file is left out when its base language file is not in the repository or shares no key with it. */
  private fun existingKeysOnly(
    exported: Map<String, String>,
    request: GitPushRequest,
    baseFileContents: Map<String, String?>,
    format: GitFileFormatInterface,
  ): Map<String, String> {
    val baseFiles = request.baseFiles ?: return exported
    return exported
      .mapNotNull { (path, content) ->
        val basePath =
          baseFiles[path]
            ?: format.companionOf(path)?.let { baseFiles[it] }?.let { format.companionOf(it) }
            ?: return@mapNotNull null
        val companionPath = format.companionOf(basePath)
        val base = baseFileContents[basePath]
        val companionBase = companionPath?.let { baseFileContents[it] }
        val reference = base ?: companionBase ?: return@mapNotNull null
        try {
          format.keepExisting(content, reference, companionBase.takeIf { base != null })?.let { path to it }
        } catch (e: GitFileMergeException) {
          val isInBase = base != null && !e.isInCompanion
          throw GitProviderException(e.messageCode, basePath.takeIf { isInBase } ?: companionPath)
        }
      }.toMap()
  }

  /**
   * A file the export writes, or the file that goes with one ([exported] is then null): it is
   * written again only when a key moved from it to [companion].
   */
  private fun planFile(
    existing: String?,
    path: String,
    exported: String?,
    companion: String?,
    format: GitFileFormatInterface,
  ): GitPlannedFile? {
    val content = existing?.ifBlank { null }
    val remaining = content?.let { text -> companion?.let { format.withoutKeysOf(text, it) } ?: text }
    if (exported == null) {
      if (remaining == null || remaining == existing) return null
      return GitPlannedFile(path, existing, remaining, changedKeys = 0, addedKeys = 0)
    }
    val merged = merge(format, path, remaining, exported)
    return GitPlannedFile(path, existing, merged.content, merged.changedKeys, merged.addedKeys, exported)
  }

  private fun merge(
    format: GitFileFormatInterface,
    path: String,
    existing: String?,
    exported: String,
  ): GitMergedFile {
    try {
      return format.merge(existing?.ifBlank { null }, exported)
    } catch (e: GitFileMergeException) {
      throw GitProviderException(e.messageCode, path)
    }
  }

  companion object {
    private val LANGUAGE_PLACEHOLDERS =
      listOf(
        ExportFilePathPlaceholder.LANGUAGE_TAG,
        ExportFilePathPlaceholder.ANDROID_LANGUAGE_TAG,
        ExportFilePathPlaceholder.SNAKE_LANGUAGE_TAG,
      )
    private val NOT_A_LETTER_OR_DIGIT = Regex("[^\\p{L}\\p{N}]+")
  }
}
