package io.tolgee.ee.service.gitIntegration

import com.github.benmanes.caffeine.cache.Caffeine
import io.tolgee.constants.Message
import io.tolgee.ee.component.gitIntegration.GitFileFormatInterface
import io.tolgee.ee.component.gitIntegration.GitFileFormats
import io.tolgee.ee.component.gitIntegration.GitFilesCount
import io.tolgee.ee.component.gitIntegration.GitFilesProject
import io.tolgee.ee.component.gitIntegration.GitFormatGuess
import io.tolgee.ee.component.gitIntegration.GitFormatGuesser
import io.tolgee.ee.component.gitIntegration.GitPathProblem
import io.tolgee.ee.component.gitIntegration.GitPathSuggestion
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitProviderInterface
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.GitTranslationFilesFinder
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.ExportFormat
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.service.key.NamespaceService
import io.tolgee.service.language.LanguageService
import org.springframework.stereotype.Service
import java.util.concurrent.TimeUnit

class GitFoundPlace(
  val examplePath: String,
  val format: GitFormatGuess,
  val count: GitFilesCount,
)

class GitFoundPlaces(
  val places: List<GitFoundPlace>,
  /** The path to start with when no place was found. */
  val defaultPath: String,
  /** False when the files of the repository could not be listed, so nothing was looked for. */
  val listed: Boolean,
)

enum class GitPathStatus {
  FOUND,
  NEW,
  OTHER_NAMES,
  EMPTY,
  NO_LANGUAGE,
  AMBIGUOUS,
  NEEDS_NAMESPACE,
  WRONG_EXTENSION,
  INVALID,
  CANNOT_LIST,
}

class GitPathCheck(
  val status: GitPathStatus,
  val count: GitFilesCount? = null,
  val format: GitFormatGuess? = null,
)

/**
 * Answers where the translation files of a repository are. A repository whose files cannot be
 * listed is not an error here: connecting must stay possible, with the path used as typed.
 */
@Service
class GitTranslationFilesService(
  private val gitProvider: GitProviderInterface,
  private val lookupService: GitRepositoryLookupService,
  private val languageService: LanguageService,
  private val namespaceService: NamespaceService,
) {
  private val fileLists =
    Caffeine
      .newBuilder()
      .maximumSize(MAX_KEPT_LISTS)
      .expireAfterWrite(KEPT_MINUTES, TimeUnit.MINUTES)
      .build<Pair<GitRepositoryKey, String>, FileList>()

  private val formats =
    Caffeine
      .newBuilder()
      .maximumSize(MAX_KEPT_FORMATS)
      .expireAfterWrite(KEPT_MINUTES, TimeUnit.MINUTES)
      .build<Triple<GitRepositoryKey, String, String>, GitFormatGuess>()

  fun places(
    projectId: Long,
    repository: GitRepositoryKey,
    branch: String,
  ): GitFoundPlaces {
    val project = projectFacts(projectId)
    val defaultPath = defaultPath(project)
    val source =
      source(projectId, repository, branch) ?: return GitFoundPlaces(emptyList(), defaultPath, listed = false)
    val places =
      GitTranslationFilesFinder.findPlaces(source.list.files, project, GitFileFormats.extensions).map { place ->
        val extension = GitTranslationFilesFinder.extensionOf(place.examplePath)
        GitFoundPlace(
          examplePath = place.examplePath,
          format = source.format(place.examplePath),
          count = GitTranslationFilesFinder.count(place.template, source.list.files, project, extension),
        )
      }
    return GitFoundPlaces(places, defaultPath, listed = true)
  }

  private fun defaultPath(project: GitFilesProject): String {
    if (project.needsNamespace) return "$DEFAULT_FOLDER/"
    return "$DEFAULT_FOLDER/${project.baseLanguageTag}.$EXTENSION"
  }

  fun check(
    projectId: Long,
    repository: GitRepositoryKey,
    branch: String,
    path: String,
    format: ExportFormat,
  ): GitPathCheck {
    val project = projectFacts(projectId)
    val reading = GitTranslationFilesFinder.read(path, project, GitFileFormats.extensionOf(format))
    val template = reading.template ?: return GitPathCheck(STATUS_OF_PROBLEM.getValue(reading.problem!!))
    val source = source(projectId, repository, branch) ?: return GitPathCheck(GitPathStatus.CANNOT_LIST)
    val count =
      GitTranslationFilesFinder.count(
        template,
        source.list.files,
        project,
        GitFileFormats.extensionOf(format),
      )
    if (count.found > 0) return GitPathCheck(GitPathStatus.FOUND, count, source.format(count.examplePath))
    if (count.otherNameExample != null) return GitPathCheck(GitPathStatus.OTHER_NAMES, count)
    return GitPathCheck(GitPathStatus.NEW, count)
  }

  fun suggestions(
    projectId: Long,
    repository: GitRepositoryKey,
    branch: String,
    path: String,
  ): List<GitPathSuggestion> {
    val source = source(projectId, repository, branch) ?: return emptyList()
    val project = projectFacts(projectId)
    return GitFileFormats.extensions
      .flatMap { GitTranslationFilesFinder.suggest(path, source.list.files, source.list.folders, project, it) }
      .distinctBy { it.path }
      .sortedBy { it.folder }
      .take(GitTranslationFilesFinder.MAX_SUGGESTIONS)
  }

  /** The pattern a connection stores for the path a person entered. */
  fun templateFor(
    projectId: Long,
    path: String,
    format: ExportFormat,
  ): String {
    return GitTranslationFilesFinder.read(path, projectFacts(projectId), GitFileFormats.extensionOf(format)).template
      ?: throw BadRequestException(Message.GIT_FILE_PATH_INVALID)
  }

  /** The translation files of a connection as a person would enter them. */
  fun pathOf(connection: GitRepositoryConnection): String {
    val template = connection.fileStructureTemplate.orEmpty()
    return GitTranslationFilesFinder.pathOf(
      template,
      projectFacts(connection.project.id),
      GitFileFormats.extensionOf(connection.format),
    )
  }

  /** Every file a push of the connection writes, with the base language's file of the same namespace. */
  fun baseFiles(connection: GitRepositoryConnection): Map<String, String> {
    val template = connection.fileStructureTemplate.orEmpty()
    val project = projectFacts(connection.project.id)
    val format = GitFileFormats.of(connection.format)
    return GitTranslationFilesFinder
      .baseFiles(template, project, GitFileFormats.extensionOf(connection.format))
      .withCompanions(format)
  }

  /** A file that goes with another is written with it, and its base language's file is the one that goes with the other's. */
  private fun Map<String, String>.withCompanions(format: GitFileFormatInterface): Map<String, String> {
    val companions =
      mapNotNull { (file, baseFile) ->
        val companion = format.companionOf(file) ?: return@mapNotNull null
        companion to (format.companionOf(baseFile) ?: baseFile)
      }
    return this + companions
  }

  /** The files of a connection that the export names differently from the repository. */
  fun renamedFiles(connection: GitRepositoryConnection): Map<String, String> {
    val template = connection.fileStructureTemplate.orEmpty()
    val project = projectFacts(connection.project.id)
    return GitTranslationFilesFinder
      .renamedFiles(template, project, GitFileFormats.extensionOf(connection.format))
      .withCompanions(GitFileFormats.of(connection.format))
  }

  /** Every file a push writes for the pattern. */
  fun writtenFiles(
    projectId: Long,
    template: String,
    format: ExportFormat,
  ): Set<String> {
    return GitTranslationFilesFinder
      .baseFiles(template, projectFacts(projectId), GitFileFormats.extensionOf(format))
      .withCompanions(GitFileFormats.of(format))
      .keys
  }

  private fun projectFacts(projectId: Long): GitFilesProject {
    val languages = languageService.getProjectLanguages(projectId)
    val namespaces = namespaceService.getAllWithActiveKeysInProject(projectId).map { it.name }
    val defaultNamespace = listOf("").filter { namespaceService.isDefaultUsed(projectId) }
    return GitFilesProject(
      languageTags = languages.sortedByDescending { it.base }.map { it.tag },
      baseLanguageTag = languages.firstOrNull { it.base }?.tag ?: languages.first().tag,
      namespaces = (defaultNamespace + namespaces).ifEmpty { listOf("") },
    )
  }

  private fun source(
    projectId: Long,
    repository: GitRepositoryKey,
    branch: String,
  ): Source? {
    val found = lookupService.get(projectId, repository)
    val repo = found.repo
    try {
      val commit = gitProvider.getBranchTip(repo, branch)
      val list = fileLists.get(found.key to commit) { readFileList(repo, commit) }
      if (!list.complete) return null
      return Source(found.key, repo, commit, list)
    } catch (e: GitProviderException) {
      return null
    }
  }

  private fun readFileList(
    repo: GitRepositoryRef,
    commit: String,
  ): FileList {
    val listed = gitProvider.listFiles(repo, commit)
    if (listed.truncated) return FileList(emptyList(), emptyList(), emptyList(), complete = false)
    val folders =
      listed.paths
        .flatMap { path -> path.split('/').dropLast(1).runningReduce { folder, name -> "$folder/$name" } }
        .distinct()
    return FileList(
      files =
        listed.paths.map { it.asStringsPath() }.distinct().filter {
          GitTranslationFilesFinder.extensionOf(it) in GitFileFormats.extensions &&
            GitTranslationFilesFinder.isTranslationFile(it) &&
            !it.isPackageFile()
        },
      packageFiles = listed.paths.filter { it.isPackageFile() },
      folders = folders,
      complete = true,
    )
  }

  private fun String.isPackageFile() = substringAfterLast('/') == PACKAGE_FILE

  /** The `.strings` path stands for both Apple files of a language, also when only the `.stringsdict` exists. */
  private fun String.asStringsPath(): String {
    if (!endsWith(".stringsdict")) return this
    return removeSuffix("dict")
  }

  /** A guess that could not be made is not kept, so the next question asks the provider again. */
  private fun Source.format(path: String): GitFormatGuess {
    GitFileFormats.byExtension(path)?.let { return GitFormatGuess(it, structureDelimiter = null) }
    try {
      return formats.get(Triple(key, commit, path)) {
        GitFormatGuesser.guess(gitProvider.getFile(repo, path, commit), nearestPackageFile(path))
      }
    } catch (e: GitProviderException) {
      return GitFormatGuesser.DEFAULT
    }
  }

  private fun Source.nearestPackageFile(path: String): String? {
    val folders = path.split('/').dropLast(1).runningFold("") { folder, name -> "$folder$name/" }
    val nearest = folders.reversed().map { it + PACKAGE_FILE }.firstOrNull { it in list.packageFiles } ?: return null
    return gitProvider.getFile(repo, nearest, commit)
  }

  private class Source(
    val key: GitRepositoryKey,
    val repo: GitRepositoryRef,
    val commit: String,
    val list: FileList,
  )

  private class FileList(
    val files: List<String>,
    val packageFiles: List<String>,
    val folders: List<String>,
    val complete: Boolean,
  )

  companion object {
    private val EXTENSION = ExportFormat.JSON.extension
    private const val PACKAGE_FILE = "package.json"
    private const val DEFAULT_FOLDER = "i18n"
    private const val KEPT_MINUTES = 5L
    private const val MAX_KEPT_LISTS = 50L
    private const val MAX_KEPT_FORMATS = 500L
    private val STATUS_OF_PROBLEM =
      mapOf(
        GitPathProblem.EMPTY to GitPathStatus.EMPTY,
        GitPathProblem.NO_LANGUAGE to GitPathStatus.NO_LANGUAGE,
        GitPathProblem.AMBIGUOUS to GitPathStatus.AMBIGUOUS,
        GitPathProblem.NEEDS_NAMESPACE to GitPathStatus.NEEDS_NAMESPACE,
        GitPathProblem.WRONG_EXTENSION to GitPathStatus.WRONG_EXTENSION,
        GitPathProblem.INVALID to GitPathStatus.INVALID,
      )
  }
}
