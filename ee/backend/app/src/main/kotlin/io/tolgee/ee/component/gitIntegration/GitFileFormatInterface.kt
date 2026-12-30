package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.formats.ExportFormat

class GitMergedFile(
  val content: String,
  val changedKeys: Int,
  val addedKeys: Int,
)

/** The repository's file cannot be merged with what Tolgee exports. */
class GitFileMergeException(
  val messageCode: Message,
  val isInCompanion: Boolean = false,
) : RuntimeException(messageCode.name)

/** How the translation files of one format are written to a repository. */
interface GitFileFormatInterface {
  /**
   * The file a push writes: [exported] merged with [existing], the repository's file, which is
   * null when the repository has none. What the repository has and Tolgee does not is kept.
   */
  fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile

  /**
   * [exported] cut down to the keys [reference] has, or null when nothing is left. Throws
   * [GitFileMergeException] when [reference] cannot be read.
   */
  fun keepExisting(
    exported: String,
    reference: String,
  ): String?

  /** Like [keepExisting], for a format whose keys are split over a file and its [companionOf]: a key of either counts. */
  fun keepExisting(
    exported: String,
    reference: String,
    companionReference: String?,
  ): String? = keepExisting(exported, reference)

  /**
   * Another file that holds texts of the same language as the file at [path]. A key the export
   * writes to one of the two leaves the other.
   */
  fun companionOf(path: String): String? = null

  /** The names of the texts in [content], written as the format writes key names. Empty for a file it cannot read. */
  fun keyNames(content: String): Set<String>

  /** [content] without the entries whose key [companion] has. */
  fun withoutKeysOf(
    content: String,
    companion: String,
  ): String = content
}

/**
 * True when [current], the file on the Git branch, changed or lost an entry that [exported] writes,
 * compared with [synced], the file as Tolgee left it. Null stands for a file that is gone.
 */
fun GitFileFormatInterface.wasEditedInGit(
  synced: String,
  current: String?,
  exported: String,
): Boolean {
  // A file that cannot be read is nothing to compare with. When it is the current one, the push
  // fails on it by itself and says why.
  val left = runCatching { keepExisting(synced, exported) }.getOrNull() ?: return false
  if (current == null) return true
  val merged =
    runCatching { merge(current, left) }
      .getOrElse { return it is GitFileMergeException && it.messageCode == Message.GIT_REPOSITORY_FILE_CONFLICT }
  return merged.changedKeys + merged.addedKeys > 0
}

object GitFileFormats {
  private val JSON_FORMATS = setOf(ExportFormat.JSON, ExportFormat.JSON_TOLGEE, ExportFormat.JSON_I18NEXT)
  private val ANDROID_FORMATS = setOf(ExportFormat.ANDROID_XML, ExportFormat.COMPOSE_XML)
  private val OTHER_FORMATS =
    setOf(ExportFormat.FLUTTER_ARB, ExportFormat.APPLE_STRINGS_STRINGSDICT, ExportFormat.APPLE_XCSTRINGS)
  private const val COMPOSE_FOLDER = "composeResources"

  /** The extensions of the files that are looked at in a repository. */
  val extensions: List<String> =
    listOf(
      ExportFormat.JSON.extension,
      ExportFormat.FLUTTER_ARB.extension,
      ExportFormat.ANDROID_XML.extension,
      AppleStringsGitFileFormat.STRINGS,
      XcstringsGitFileFormat.EXTENSION,
    )

  fun isJson(format: ExportFormat) = format in JSON_FORMATS

  fun isSupported(format: ExportFormat) = isJson(format) || format in ANDROID_FORMATS || format in OTHER_FORMATS

  fun of(format: ExportFormat): GitFileFormatInterface {
    if (format == ExportFormat.FLUTTER_ARB) return ArbGitFileFormat
    if (format in ANDROID_FORMATS) return AndroidGitFileFormat
    if (format == ExportFormat.APPLE_STRINGS_STRINGSDICT) return AppleStringsGitFileFormat
    if (format == ExportFormat.APPLE_XCSTRINGS) return XcstringsGitFileFormat
    return JsonGitFileFormat(pluralForms = format == ExportFormat.JSON_I18NEXT)
  }

  /**
   * The extension the files of a format are looked for with. Apple's strings have two, and the
   * export names none: the `.strings` file stands for the pair.
   */
  fun extensionOf(format: ExportFormat) = format.extension.ifEmpty { AppleStringsGitFileFormat.STRINGS }

  /** Null for a JSON file: which of the JSON formats it is shows only in its content. */
  fun byExtension(path: String): ExportFormat? {
    val extension = path.substringAfterLast('.')
    if (extension == ExportFormat.FLUTTER_ARB.extension) return ExportFormat.FLUTTER_ARB
    if (extension == AppleStringsGitFileFormat.STRINGS) return ExportFormat.APPLE_STRINGS_STRINGSDICT
    if (extension == AppleStringsGitFileFormat.STRINGSDICT) return ExportFormat.APPLE_STRINGS_STRINGSDICT
    if (extension == XcstringsGitFileFormat.EXTENSION) return ExportFormat.APPLE_XCSTRINGS
    if (extension != ExportFormat.ANDROID_XML.extension) return null
    if (COMPOSE_FOLDER in path.split('/')) return ExportFormat.COMPOSE_XML
    return ExportFormat.ANDROID_XML
  }
}
