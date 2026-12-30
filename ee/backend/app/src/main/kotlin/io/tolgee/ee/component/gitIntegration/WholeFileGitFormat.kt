package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message

class GitFileEntry(
  val id: String,
  /** From the comment directly above the entry to its end. */
  val start: Int,
  val end: Int,
  val raw: String,
  /** The entry without the comment, with every run of whitespace as one space. */
  val value: String,
)

/** A file as its entries, found without changing a character of it. */
interface GitFileEntriesInterface {
  val entries: List<GitFileEntry>

  /**
   * The file with each of [kept] right after the entry of this file named by its anchor, or before
   * every entry when the anchor is null. They come from [from], which may declare what they use.
   */
  fun withKept(
    kept: List<KeptEntry>,
    from: GitFileEntriesInterface,
  ): String

  fun without(removed: List<GitFileEntry>): String
}

/** An entry of the repository's file that the export does not have, and the exported entry it followed there. */
class KeptEntry(
  val entry: GitFileEntry,
  val anchorId: String?,
)

/**
 * A format whose file is written as exported. The entries of the repository's file that the
 * export does not have stay where they were, after the entry they followed, copied as they are.
 */
abstract class WholeFileGitFormat : GitFileFormatInterface {
  /** Null for a text that is not a file of the format. */
  protected abstract fun read(text: String): GitFileEntriesInterface?

  override fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile {
    val written = requireNotNull(read(exported)) { "The exported file cannot be read" }
    if (existing == null) return GitMergedFile(exported, changedKeys = 0, addedKeys = written.entries.size)
    val before = read(existing) ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID)
    val beforeById = before.entries.associateBy { it.id }
    val writtenIds = written.entries.map { it.id }.toSet()
    return GitMergedFile(
      content = written.withKept(keptEntries(before, writtenIds), before),
      changedKeys = written.entries.count { entry -> beforeById[entry.id]?.let { it.value != entry.value } == true },
      addedKeys = written.entries.count { it.id !in beforeById },
    )
  }

  private fun keptEntries(
    before: GitFileEntriesInterface,
    writtenIds: Set<String>,
  ): List<KeptEntry> {
    var anchorId: String? = null
    return before.entries.mapNotNull { entry ->
      if (entry.id in writtenIds) anchorId = entry.id
      KeptEntry(entry, anchorId).takeIf { entry.id !in writtenIds }
    }
  }

  override fun keepExisting(
    exported: String,
    reference: String,
  ): String? = keepExisting(exported, reference, null)

  override fun keepExisting(
    exported: String,
    reference: String,
    companionReference: String?,
  ): String? {
    val own = idsOf(reference) ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID)
    val wanted = own + companionReference?.let { idsOfCompanion(it) }.orEmpty()
    val written = read(exported) ?: return exported
    if (written.entries.none { it.id in wanted }) return null
    return written.without(written.entries.filter { it.id !in wanted })
  }

  override fun withoutKeysOf(
    content: String,
    companion: String,
  ): String {
    val moved = idsOf(companion) ?: return content
    val file = read(content) ?: return content
    return file.without(file.entries.filter { it.id in moved })
  }

  override fun keyNames(content: String): Set<String> = idsOf(content).orEmpty().map { nameOf(it) }.toSet()

  protected open fun nameOf(id: String): String = id

  private fun idsOfCompanion(text: String): Set<String> =
    idsOf(text) ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID, isInCompanion = true)

  private fun idsOf(text: String): Set<String>? =
    read(text)
      ?.entries
      ?.map { it.id }
      ?.toSet()
}
