package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message

class JsonGitFileFormat(
  private val pluralForms: Boolean,
) : GitFileFormatInterface {
  override fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile {
    try {
      val patched = JsonFilePatcher.patch(existing ?: "{}", exported)
      if (existing == null) return GitMergedFile(exported, 0, patched.addedKeys)
      return GitMergedFile(patched.content, patched.changedKeys, patched.addedKeys)
    } catch (e: JsonPatchException) {
      throw GitFileMergeException(e.reason.toMessage())
    }
  }

  override fun keepExisting(
    exported: String,
    reference: String,
  ): String? = JsonKeyFilter.keep(exported, reference, pluralForms)

  private fun JsonPatchException.Reason.toMessage(): Message {
    return when (this) {
      JsonPatchException.Reason.INVALID_JSON -> Message.GIT_REPOSITORY_FILE_INVALID
      JsonPatchException.Reason.STRUCTURE_CONFLICT -> Message.GIT_REPOSITORY_FILE_CONFLICT
    }
  }
}
