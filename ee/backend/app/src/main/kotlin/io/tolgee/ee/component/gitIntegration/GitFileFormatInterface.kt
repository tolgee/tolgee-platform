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

  /** [exported] cut down to the keys [reference] has, or null when nothing is left. */
  fun keepExisting(
    exported: String,
    reference: String,
  ): String?
}

object GitFileFormats {
  private val JSON_FORMATS = setOf(ExportFormat.JSON, ExportFormat.JSON_TOLGEE, ExportFormat.JSON_I18NEXT)
  private val BY_EXTENSION = mapOf(ExportFormat.FLUTTER_ARB.extension to ExportFormat.FLUTTER_ARB)

  /** The extensions of the files that are looked at in a repository, JSON first. */
  val extensions: List<String> = listOf(ExportFormat.JSON.extension) + BY_EXTENSION.keys

  fun isJson(format: ExportFormat) = format in JSON_FORMATS

  fun isSupported(format: ExportFormat) = isJson(format) || format in BY_EXTENSION.values

  fun of(format: ExportFormat): GitFileFormatInterface {
    if (format == ExportFormat.FLUTTER_ARB) return ArbGitFileFormat
    return JsonGitFileFormat(pluralForms = format == ExportFormat.JSON_I18NEXT)
  }

  /** Null for a JSON file: which of the JSON formats it is shows only in its content. */
  fun byExtension(path: String): ExportFormat? = BY_EXTENSION[path.substringAfterLast('.')]
}
