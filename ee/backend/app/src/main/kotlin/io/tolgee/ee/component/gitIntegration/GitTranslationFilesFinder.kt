package io.tolgee.ee.component.gitIntegration

import io.tolgee.service.export.ExportFilePathPlaceholder
import io.tolgee.service.export.ExportFilePathProvider
import java.util.Locale

class GitFilesProject(
  val languageTags: List<String>,
  val baseLanguageTag: String,
  /** The default namespace is the empty string. */
  val namespaces: List<String>,
) {
  /** The export refuses a path without the namespace when the keys live in more than one. */
  val needsNamespace get() = namespaces.size > 1
}

enum class GitPathProblem {
  EMPTY,
  NO_LANGUAGE,
  AMBIGUOUS,
  NEEDS_NAMESPACE,
  WRONG_EXTENSION,
  INVALID,
}

class GitPathReading(
  val template: String?,
  val problem: GitPathProblem?,
  /** The language the path named, in lower case with dashes. Null for a folder or a typed pattern. */
  val language: String? = null,
)

class GitFilesPlace(
  val template: String,
  val files: List<String>,
  /** A file of the place that is in the repository: the base language's, when it is there. */
  val examplePath: String,
)

class GitFilesCount(
  val found: Int,
  val new: Int,
  /** The first file found, or else the file the push creates for the base language. */
  val examplePath: String,
  /** A file of the same layout whose name the push will not write. Set only when nothing was found. */
  val otherNameExample: String?,
  val languages: List<String>,
)

class GitPathSuggestion(
  val path: String,
  val folder: Boolean,
  val languageCount: Int,
)

object GitTranslationFilesFinder {
  const val MAX_PLACES = 5
  const val MAX_SUGGESTIONS = 20
  private const val MAX_PATH_LENGTH = 255
  private val LANGUAGE_TAG = ExportFilePathPlaceholder.LANGUAGE_TAG.placeholder
  private const val FLUTTER_EXTENSION = "arb"
  private val SNAKE_LANGUAGE_TAG = ExportFilePathPlaceholder.SNAKE_LANGUAGE_TAG.placeholder
  private val NAMESPACE = ExportFilePathPlaceholder.NAMESPACE.placeholder

  /**
   * With the extension as a placeholder the export leaves the namespace out cleanly for keys
   * without one (`locales/en.json`). Written out, their file would be named `.json`.
   */
  private val NAMESPACE_FILE = "$NAMESPACE.${ExportFilePathPlaceholder.EXTENSION.placeholder}"
  private val LANGUAGE_PLACEHOLDERS =
    listOf(LANGUAGE_TAG, SNAKE_LANGUAGE_TAG, ExportFilePathPlaceholder.ANDROID_LANGUAGE_TAG.placeholder)
  private const val ANDROID_EXTENSION = "xml"
  private const val ANDROID_BASE_FOLDER = "values"
  private val ANDROID_FOLDER = "$ANDROID_BASE_FOLDER-${ExportFilePathPlaceholder.ANDROID_LANGUAGE_TAG.placeholder}"
  private val ANDROID_LANGUAGE_FOLDER = Regex("$ANDROID_BASE_FOLDER-([a-z]{2,3})(?:-r([A-Z]{2}))?")
  private const val ANDROID_FILE_START = "strings"
  private const val APPLE_EXTENSION = AppleStringsGitFileFormat.STRINGS
  private const val APPLE_FOLDER_END = ".lproj"
  private const val APPLE_FILE = "Localizable"

  /** One file of this kind holds every language, so its path names none. */
  private const val CATALOG_EXTENSION = XcstringsGitFileFormat.EXTENSION

  /**
   * Where the namespace is the file name, the keys without a namespace go to the file the platform
   * expects. The export would give them a file without a name.
   */
  private val DEFAULT_FILES =
    mapOf(ANDROID_EXTENSION to ANDROID_FILE_START, APPLE_EXTENSION to APPLE_FILE, CATALOG_EXTENSION to APPLE_FILE)
  private val NAMESPACE_AS_FILE = Regex("(^|/)" + Regex.escape(ExportFilePathPlaceholder.NAMESPACE.placeholder) + "\\.")
  private val EXTENSION = ExportFilePathPlaceholder.EXTENSION.placeholder
  private val LANGUAGE_SHAPE = Regex("[a-zA-Z]{2}([-_][a-zA-Z]{4})?([-_]([a-zA-Z]{2}|\\d{3}))?")
  private val ISO_LANGUAGES = Locale.getISOLanguages().toSet()
  private val SEPARATORS = Regex("(?<=[-_.])|(?=[-_.])")
  private val TRANSLATION_FOLDERS =
    setOf("locales", "locale", "i18n", "lang", "langs", "languages", "translations", "messages", "l10n", "intl")
  private val LEFT_OUT_FOLDERS =
    setOf(
      "node_modules",
      "vendor",
      "dist",
      "build",
      "out",
      "coverage",
      "test",
      "tests",
      "__tests__",
      "__mocks__",
      "fixtures",
      "e2e",
      "examples",
      "example",
      "docs",
      "doc",
    )

  fun read(
    path: String,
    project: GitFilesProject,
    extension: String,
  ): GitPathReading {
    val isPlurals = extension == APPLE_EXTENSION && path.trim().endsWith(".${AppleStringsGitFileFormat.STRINGSDICT}")
    val typed = path.trim().let { it.takeIf { !isPlurals } ?: it.removeSuffix("dict") }
    if (typed.isEmpty()) return GitPathReading(null, GitPathProblem.EMPTY)
    if ('\\' in typed || typed.any { it.isISOControl() }) return GitPathReading(null, GitPathProblem.INVALID)
    val reading = withFlutterLanguage(toTemplate(typed, project, extension), typed, extension)
    val template = reading.template ?: return reading
    if (project.needsNamespace && NAMESPACE !in template) return GitPathReading(null, GitPathProblem.NEEDS_NAMESPACE)
    if (!isValid(template, extension)) return GitPathReading(null, GitPathProblem.INVALID)
    return reading
  }

  /**
   * Flutter names a region with an underscore, `app_pt_BR.arb`. A path of a language without a
   * region does not show which separator is used, so the underscore is taken.
   */
  private fun withFlutterLanguage(
    reading: GitPathReading,
    typed: String,
    extension: String,
  ): GitPathReading {
    val template = reading.template ?: return reading
    if (extension != FLUTTER_EXTENSION || hasPlaceholder(typed)) return reading
    if (reading.language?.contains('-') == true) return reading
    return GitPathReading(template.replace(LANGUAGE_TAG, SNAKE_LANGUAGE_TAG), reading.problem, reading.language)
  }

  /**
   * The files by their pattern. A Flutter file of a language without a region does not show which
   * separators are used, so it belongs to the pattern of the files next to it that do.
   */
  private fun byTemplate(
    readings: List<Pair<String, GitPathReading>>,
  ): Map<String, List<Pair<String, GitPathReading>>> {
    val ofRegions =
      readings
        .filter { (path, reading) -> extensionOf(path) == FLUTTER_EXTENSION && reading.language!!.contains('-') }
        .map { (_, reading) -> reading.template!! }
        .distinct()
    return readings.groupBy { (path, reading) ->
      val template = reading.template!!
      if (extensionOf(path) != FLUTTER_EXTENSION || template in ofRegions) return@groupBy template
      ofRegions.firstOrNull { withOneSeparator(it) == withOneSeparator(template) } ?: template
    }
  }

  private fun withOneSeparator(template: String) = template.replace(SNAKE_LANGUAGE_TAG, LANGUAGE_TAG)

  /** The places that hold translation files, best first. */
  fun findPlaces(
    files: List<String>,
    project: GitFilesProject,
    extensions: Collection<String>,
  ): List<GitFilesPlace> {
    val readings =
      files
        .filter { extensionOf(it) in extensions && !isLeftOut(it) && isOffered(it) }
        .map { it to read(it, project, extensionOf(it)) }
        .filter { (_, reading) -> reading.template != null && reading.language != null }
    val existing = files.toSet()
    val places =
      byTemplate(readings)
        .filter { (template, found) -> isPlace(template, found.map { it.second.language!! }, project) }
        .map { (template, found) ->
          val extension = extensionOf(found.first().first)
          Candidate(template, found, expectedPaths(template, project, extension), existing, project)
        }.sortedWith(PLACE_ORDER)
        .map { GitFilesPlace(it.template, it.files, it.example) }
    return (catalogs(files, project, extensions) + places).take(MAX_PLACES)
  }

  private fun catalogs(
    files: List<String>,
    project: GitFilesProject,
    extensions: Collection<String>,
  ): List<GitFilesPlace> {
    if (CATALOG_EXTENSION !in extensions || project.needsNamespace) return emptyList()
    return files
      .filter { extensionOf(it) == CATALOG_EXTENSION && !isLeftOut(it) }
      .sorted()
      .map { GitFilesPlace(it, listOf(it), it) }
  }

  fun extensionOf(path: String) = path.substringAfterLast('.')

  fun count(
    template: String,
    files: Collection<String>,
    project: GitFilesProject,
    extension: String,
  ): GitFilesCount {
    val existing = files.toSet()
    val all = expectedPaths(template, project, extension)
    val expected = all.takeIf { extension != CATALOG_EXTENSION } ?: all.distinctBy { (_, path) -> path }
    val found = expected.filter { (_, path) -> path in existing }
    val example = found.firstOrNull()?.second ?: baseLanguagePath(template, project, extension)
    return GitFilesCount(
      found = found.size,
      new = expected.size - found.size,
      examplePath = example,
      otherNameExample = otherNameExample(template, existing, project, extension, found.isEmpty()),
      languages =
        found
          .map { it.first }
          .distinct()
          .takeIf { extension != CATALOG_EXTENSION }
          .orEmpty(),
    )
  }

  /**
   * The path a person would enter for the pattern: the base language's file, when reading it gives
   * the pattern back. A pattern written by hand may not come back, and is then shown itself.
   */
  fun pathOf(
    template: String,
    project: GitFilesProject,
    extension: String,
  ): String {
    val file = baseLanguagePath(template, project, extension)
    if (read(file, project, extension).template == template) return file
    return template
  }

  /** Every file a push writes for the pattern, with the base language's file of the same namespace. */
  fun baseFiles(
    template: String,
    project: GitFilesProject,
    extension: String,
  ): Map<String, String> {
    return namespacesOf(template, project)
      .flatMap { namespace ->
        val baseFile = pathFor(template, extension, namespace, project.baseLanguageTag, project)
        project.languageTags.map { pathFor(template, extension, namespace, it, project) to baseFile }
      }.toMap()
  }

  /**
   * The files the export names differently from the repository, with their path in the repository.
   * Android keeps the base language in `values`, and the export writes it to `values-en`.
   */
  fun renamedFiles(
    template: String,
    project: GitFilesProject,
    extension: String,
  ): Map<String, String> {
    val provider = ExportFilePathProvider(template, extension)
    return namespacesOf(template, project)
      .flatMap { namespace ->
        project.languageTags.map { tag ->
          provider.getFilePath(namespace, tag) to pathFor(template, extension, namespace, tag, project)
        }
      }.filter { (exported, written) -> exported != written }
      .toMap()
  }

  /** True for a file that can hold translations at all, so the list of a repository stays short. */
  fun isTranslationFile(path: String): Boolean {
    if (extensionOf(path) != ANDROID_EXTENSION) return true
    val folder = path.substringBeforeLast('/', "").substringAfterLast('/')
    return folder == ANDROID_BASE_FOLDER || ANDROID_LANGUAGE_FOLDER.matches(folder)
  }

  private fun isOffered(path: String): Boolean {
    return extensionOf(path) != ANDROID_EXTENSION || path.substringAfterLast('/').startsWith(ANDROID_FILE_START)
  }

  private fun namespacesOf(
    template: String,
    project: GitFilesProject,
  ) = project.namespaces.takeIf { NAMESPACE in template } ?: listOf("")

  private fun pathFor(
    template: String,
    extension: String,
    namespace: String,
    languageTag: String,
    project: GitFilesProject,
  ): String {
    val ofLanguage =
      template.takeIf { languageTag != project.baseLanguageTag }
        ?: template.replace("$ANDROID_FOLDER/", "$ANDROID_BASE_FOLDER/")
    val file = DEFAULT_FILES[extension].takeIf { namespace.isEmpty() }
    val named = file?.let { ofLanguage.replace(NAMESPACE_AS_FILE, "$1$it.") } ?: ofLanguage
    return ExportFilePathProvider(named, extension).getFilePath(namespace, languageTag)
  }

  /**
   * One of the files themselves, so that reading it gives their pattern again: the base language's
   * when it is there, and a file a push writes before a file with another name.
   */
  private fun exampleOf(
    found: List<Pair<String, GitPathReading>>,
    written: Collection<String>,
    project: GitFilesProject,
  ): String {
    val base = normalize(project.baseLanguageTag)
    return found
      .sortedWith(
        compareByDescending<Pair<String, GitPathReading>> { it.second.language == base }
          .thenByDescending { it.first in written }
          .thenBy { it.first },
      ).first()
      .first
  }

  fun suggest(
    typed: String,
    files: List<String>,
    folders: List<String>,
    project: GitFilesProject,
    extension: String,
  ): List<GitPathSuggestion> {
    if (hasPlaceholder(typed)) return emptyList()
    val folder = typed.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
    val start = typed.substring(folder.length).lowercase()
    val foundFiles = suggestedFiles(folder, start, files, project, extension)
    val foundFolders =
      folders
        .filter { isSuggestedFolder(it, folder, start, project) && "$it/" != typed }
        .sorted()
        .map { GitPathSuggestion("$it/", folder = true, languageCount = 0) }
    return (foundFiles + foundFolders).take(MAX_SUGGESTIONS)
  }

  private fun suggestedFiles(
    folder: String,
    start: String,
    files: List<String>,
    project: GitFilesProject,
    extension: String,
  ): List<GitPathSuggestion> {
    val here =
      files.filter { file ->
        val rest = file.removePrefix(folder).split('/')
        val isHere = rest.size == 1 || (rest.size == 2 && isLanguageFolder(rest[0], project, extension))
        file.startsWith(folder) && isHere && file.endsWith(".$extension") && rest[0].lowercase().startsWith(start)
      }
    return here
      .map { it to read(it, project, extension) }
      .filter { (_, reading) -> reading.template != null }
      .filter { (_, reading) -> reading.language != null || extension == CATALOG_EXTENSION }
      .groupBy { (_, reading) -> reading.template!! }
      .map { (template, found) ->
        GitPathSuggestion(
          path = exampleOf(found, expectedPaths(template, project, extension).map { it.second }, project),
          folder = false,
          languageCount = found.mapNotNull { it.second.language }.distinct().size,
        )
      }.sortedBy { it.path }
  }

  private fun isSuggestedFolder(
    path: String,
    folder: String,
    start: String,
    project: GitFilesProject,
  ): Boolean {
    val name = path.substringAfterLast('/')
    if (isOfProject(name, project) || !name.lowercase().startsWith(start)) return false
    val isChild = path.startsWith(folder) && '/' !in path.removePrefix(folder)
    return isChild || (folder.isEmpty() && start.isNotEmpty())
  }

  private fun toTemplate(
    typed: String,
    project: GitFilesProject,
    extension: String,
  ): GitPathReading {
    if (hasPlaceholder(typed)) return GitPathReading(ofBothAppleFiles(typed, extension), null)
    val segments = typed.trimEnd('/').split('/')
    val isAppleFolder = extension == APPLE_EXTENSION && segments.last().endsWith(APPLE_FOLDER_END)
    val isFolder = typed.endsWith('/') || '.' !in segments.last() || isAppleFolder
    if (isFolder) return folder(segments, project, extension)
    if (segments.last().substringAfterLast('.') !=
      extension
    ) {
      return GitPathReading(null, GitPathProblem.WRONG_EXTENSION)
    }
    if (extension == CATALOG_EXTENSION) return GitPathReading(typed, null)
    val pieces = segments.mapIndexed { index, segment -> piecesOf(segment, isFile = index == segments.lastIndex) }
    val languages = languagesIn(pieces, project)
    if (languages.isEmpty()) return GitPathReading(null, GitPathProblem.NO_LANGUAGE)
    val language = languages.singleOrNull() ?: return GitPathReading(null, GitPathProblem.AMBIGUOUS)
    val matches = matchesIn(pieces, project).filter { it.language == language }
    val replaced = pieces.mapIndexed { index, piece -> replaceLanguage(piece, matches.filter { it.segment == index }) }
    val template = withNamespace(replaced, segments, matches, project).joinToString("/")
    return GitPathReading(ofBothAppleFiles(template, extension), null, language)
  }

  /** The export writes a `.strings` and a `.stringsdict` file for the pattern, so it must not name one of them. */
  private fun ofBothAppleFiles(
    template: String,
    extension: String,
  ): String {
    if (extension != APPLE_EXTENSION) return template
    return template.removeSuffix(".$APPLE_EXTENSION").removeSuffix(".$EXTENSION") + ".$EXTENSION"
  }

  /**
   * A typed folder. Only its own name can be a language, and only a language of the project:
   * folders are too often named like a language code (`ts`, `io`, `id`) to guess further.
   */
  private fun folder(
    segments: List<String>,
    project: GitFilesProject,
    extension: String,
  ): GitPathReading {
    val name = segments.last()
    val above = segments.dropLast(1).joinToString("") { "$it/" }
    if (extension == ANDROID_EXTENSION) return androidFolder(above, name, project)
    if (extension == APPLE_EXTENSION) return appleFolder(above, name, project)
    if (extension == CATALOG_EXTENSION) {
      val file = NAMESPACE.takeIf { project.needsNamespace } ?: APPLE_FILE
      return GitPathReading("$above$name/$file.$CATALOG_EXTENSION", null)
    }
    if (!isOfProject(name, project)) return withoutLanguage(above + name, project, extension)
    val language = above + placeholderOf(name)
    if (project.needsNamespace) return GitPathReading("$language/$NAMESPACE_FILE", null, normalize(name))
    return GitPathReading("$language.$extension", null, normalize(name))
  }

  /** A typed folder of Android resources: `res`, or one of its `values` folders. */
  private fun androidFolder(
    above: String,
    name: String,
    project: GitFilesProject,
  ): GitPathReading {
    val resources = above.takeIf { androidLanguageOf(name, project) != null } ?: "$above$name/"
    if (project.needsNamespace) return GitPathReading("$resources$ANDROID_FOLDER/$NAMESPACE_FILE", null)
    return GitPathReading("$resources$ANDROID_FOLDER/$ANDROID_FILE_START.$ANDROID_EXTENSION", null)
  }

  /** A typed folder of an Apple project: the folder of the `.lproj` folders, or one of them. */
  private fun appleFolder(
    above: String,
    name: String,
    project: GitFilesProject,
  ): GitPathReading {
    val tag = appleLanguageOf(name, project)
    val folder = above.takeIf { tag != null } ?: "$above$name/"
    val language = placeholderOf(tag ?: project.baseLanguageTag) + APPLE_FOLDER_END
    if (project.needsNamespace) return GitPathReading("$folder$language/$NAMESPACE_FILE", null)
    return GitPathReading("$folder$language/$APPLE_FILE.$EXTENSION", null)
  }

  private fun isLanguageFolder(
    name: String,
    project: GitFilesProject,
    extension: String,
  ): Boolean {
    if (extension == ANDROID_EXTENSION && androidLanguageOf(name, project) != null) return true
    if (extension == APPLE_EXTENSION && appleLanguageOf(name, project) != null) return true
    return languageOf(name, project) != null
  }

  /** The language of an `.lproj` folder, as it is written in the name. */
  private fun appleLanguageOf(
    folder: String,
    project: GitFilesProject,
  ): String? {
    if (!folder.endsWith(APPLE_FOLDER_END)) return null
    return folder.removeSuffix(APPLE_FOLDER_END).takeIf { languageOf(it, project) != null }
  }

  /** The language of a `values` folder, as a tag: `values` is the base language, `values-pt-rBR` is `pt-BR`. */
  private fun androidLanguageOf(
    folder: String,
    project: GitFilesProject,
  ): String? {
    if (folder == ANDROID_BASE_FOLDER) return project.baseLanguageTag
    val (language, region) = ANDROID_LANGUAGE_FOLDER.matchEntire(folder)?.destructured ?: return null
    val tag = language + region.takeIf { it.isNotEmpty() }?.let { "-$it" }.orEmpty()
    return tag.takeIf { languageOf(it, project) != null }
  }

  private fun withoutLanguage(
    folder: String,
    project: GitFilesProject,
    extension: String,
  ): GitPathReading {
    if (project.needsNamespace) return GitPathReading("$folder/$NAMESPACE/$LANGUAGE_TAG.$extension", null)
    return GitPathReading("$folder/$LANGUAGE_TAG.$extension", null)
  }

  private fun withNamespace(
    replaced: List<String>,
    segments: List<String>,
    matches: List<Match>,
    project: GitFilesProject,
  ): List<String> {
    if (!project.needsNamespace) return replaced
    val last = segments.lastIndex
    val languageInFile = matches.any { it.segment == last }
    if (!languageInFile) return replaced.dropLast(1) + NAMESPACE_FILE
    val above = last - 1
    val isNamespaceFolder = above >= 0 && matches.none { it.segment == above } && segments[above] in project.namespaces
    if (!isNamespaceFolder) return replaced
    return replaced.mapIndexed { index, segment -> segment.takeIf { index != above } ?: NAMESPACE }
  }

  /** A file name is cut at "-", "_" and "." with the separators kept, so it can be put together again. */
  private fun piecesOf(
    segment: String,
    isFile: Boolean,
  ): Pieces {
    if (!isFile) return Pieces(listOf(segment), "")
    val extension = "." + segment.substringAfterLast('.')
    return Pieces(segment.removeSuffix(extension).split(SEPARATORS).filter { it.isNotEmpty() }, extension)
  }

  /**
   * The languages a file path names. A language of the project wins over a name that only looks
   * like one, and among those the file name wins over a folder.
   */
  private fun languagesIn(
    pieces: List<Pieces>,
    project: GitFilesProject,
  ): List<String> {
    val matches = matchesIn(pieces, project)
    val wanted =
      matches.filter { it.ofProject }.ifEmpty {
        matches.filter { it.segment == pieces.lastIndex }.ifEmpty { matches }
      }
    return wanted.map { it.language }.distinct()
  }

  private fun matchesIn(
    pieces: List<Pieces>,
    project: GitFilesProject,
  ): List<Match> {
    val extension = pieces.last().extension.removePrefix(".")
    val all =
      pieces.flatMapIndexed { segment, segmentPieces ->
        val folder = segmentPieces.parts.singleOrNull()?.takeIf { segment < pieces.lastIndex }
        val tag = folder?.let { languageOfFolder(it, extension, project) }
        if (folder != null && tag != null) {
          return@flatMapIndexed listOf(Match(segment, 0..0, folder, normalize(tag), isOfProject(tag, project)))
        }
        matchesIn(segment, segmentPieces.parts, project)
      }
    return all.filter { match -> all.none { it.covers(match) } }
  }

  /** The language of a folder that names it in the way of a platform: `values-cs`, `cs.lproj`. */
  private fun languageOfFolder(
    folder: String,
    extension: String,
    project: GitFilesProject,
  ): String? {
    if (extension == ANDROID_EXTENSION) return androidLanguageOf(folder, project)
    if (extension == APPLE_EXTENSION) return appleLanguageOf(folder, project)
    return null
  }

  /** A tag can itself hold a separator ("pt_BR"), so runs of up to five pieces are tried. */
  private fun matchesIn(
    segment: Int,
    parts: List<String>,
    project: GitFilesProject,
  ): List<Match> {
    val runs =
      parts.indices.flatMap { from ->
        listOf(5, 3, 1).filter { from + it <= parts.size }.map { length -> from until from + length }
      }
    return runs.mapNotNull { run ->
      val text = parts.slice(run).joinToString("")
      val language = languageOf(text, project) ?: return@mapNotNull null
      Match(segment, run, text, language, isOfProject(text, project))
    }
  }

  private fun replaceLanguage(
    pieces: Pieces,
    matches: List<Match>,
  ): String {
    val parts =
      pieces.parts.indices.mapNotNull { index ->
        val match = matches.firstOrNull { index in it.run } ?: return@mapNotNull pieces.parts[index]
        placeholderOf(match.text).takeIf { index == match.run.first }
      }
    return parts.joinToString("") + pieces.extension
  }

  private fun placeholderOf(text: String): String {
    if (text == ANDROID_BASE_FOLDER || ANDROID_LANGUAGE_FOLDER.matches(text)) return ANDROID_FOLDER
    if (text.endsWith(APPLE_FOLDER_END)) return placeholderOf(text.removeSuffix(APPLE_FOLDER_END)) + APPLE_FOLDER_END
    if ('_' in text) return SNAKE_LANGUAGE_TAG
    return LANGUAGE_TAG
  }

  private fun languageOf(
    text: String,
    project: GitFilesProject,
  ): String? {
    val normalized = normalize(text)
    if (isOfProject(text, project)) return normalized
    if (!LANGUAGE_SHAPE.matches(text) || normalized.take(2) !in ISO_LANGUAGES) return null
    return normalized
  }

  private fun isOfProject(
    text: String,
    project: GitFilesProject,
  ) = project.languageTags.any { normalize(it) == normalize(text) }

  private fun normalize(tag: String) = tag.lowercase().replace('_', '-')

  private fun isPlace(
    template: String,
    languages: List<String>,
    project: GitFilesProject,
  ): Boolean {
    val distinct = languages.distinct()
    if (distinct.size > 1) return true
    val segments = template.split('/')
    val languageSegment = segments.indexOfFirst { segment -> LANGUAGE_PLACEHOLDERS.any { it in segment } }
    val languageIsFolder = languageSegment < segments.lastIndex
    val folderAbove = segments.getOrNull(languageSegment - 1)
    val isKnownFolder =
      folderAbove in TRANSLATION_FOLDERS || segments.getOrNull(languageSegment - 2) in TRANSLATION_FOLDERS
    return isOfProject(distinct.single(), project) && (languageIsFolder || isKnownFolder)
  }

  private fun expectedPaths(
    template: String,
    project: GitFilesProject,
    extension: String,
  ): List<Pair<String, String>> {
    val namespaces = namespacesOf(template, project)
    return project.languageTags.flatMap { tag ->
      namespaces.map { tag to pathFor(template, extension, it, tag, project) }
    }
  }

  private fun baseLanguagePath(
    template: String,
    project: GitFilesProject,
    extension: String,
  ): String {
    val namespace = project.namespaces.firstOrNull { it.isNotEmpty() && NAMESPACE in template }.orEmpty()
    return pathFor(template, extension, namespace, project.baseLanguageTag, project)
  }

  private fun otherNameExample(
    template: String,
    files: Set<String>,
    project: GitFilesProject,
    extension: String,
    nothingFound: Boolean,
  ): String? {
    if (!nothingFound) return null
    return files
      .filter { it.endsWith(".$extension") }
      .firstOrNull { read(it, project, extension).template == template }
      ?.substringAfterLast('/')
  }

  private fun isLeftOut(path: String): Boolean {
    return path.split('/').dropLast(1).any { it.lowercase() in LEFT_OUT_FOLDERS || it.startsWith(".") }
  }

  private fun hasPlaceholder(path: String) = ExportFilePathPlaceholder.entries.any { it.placeholder in path }

  /**
   * The pattern decides where a push writes in the repository, so it must stay inside the folder
   * the person named and must give every language its own file.
   */
  private fun isValid(
    template: String,
    extension: String,
  ): Boolean {
    val leavesItsFolder = template.startsWith("/") || '\\' in template || template.split('/').any { it == ".." }
    val namesLanguage = extension == CATALOG_EXTENSION || LANGUAGE_PLACEHOLDERS.any { it in template }
    return !leavesItsFolder && template.length <= MAX_PATH_LENGTH && namesLanguage
  }

  private class Candidate(
    val template: String,
    found: List<Pair<String, GitPathReading>>,
    val expected: List<Pair<String, String>>,
    existing: Set<String>,
    project: GitFilesProject,
  ) {
    val files = found.map { it.first }
    val example =
      exampleOf(
        found.filter { it.second.template == template }.ifEmpty { found },
        expected.map { it.second },
        project,
      )
    val matchedLanguages =
      expected
        .filter { it.second in existing }
        .map { it.first }
        .distinct()
        .size
    val hasBaseLanguage = found.any { it.second.language == normalize(project.baseLanguageTag) }
    val depth = template.count { it == '/' }
    val inKnownFolder = template.split('/').any { it in TRANSLATION_FOLDERS }
  }

  private val PLACE_ORDER =
    compareByDescending<Candidate> { it.matchedLanguages }
      .thenByDescending { it.hasBaseLanguage }
      .thenBy { it.depth }
      .thenByDescending { it.inKnownFolder }
      .thenBy { it.template }

  private class Pieces(
    val parts: List<String>,
    val extension: String,
  )

  private class Match(
    val segment: Int,
    val run: IntRange,
    val text: String,
    val language: String,
    val ofProject: Boolean,
  ) {
    fun covers(other: Match): Boolean {
      return segment == other.segment && run.first <= other.run.first && run.last >= other.run.last &&
        run.count() > other.run.count()
    }
  }
}
