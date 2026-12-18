package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper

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

  override fun keyNames(content: String): Set<String> {
    val root = runCatching { objectMapper.readTree(content.removePrefix(BOM)) }.getOrNull() ?: return emptySet()
    val names = mutableSetOf<String>()
    collectNames(root, null, names)
    if (!pluralForms) return names
    return names + names.map { it.replace(PLURAL_SUFFIX, "") }
  }

  private fun collectNames(
    node: JsonNode,
    path: String?,
    names: MutableSet<String>,
  ) {
    if (node.isObject) {
      node.properties().forEach { (name, child) -> collectNames(child, path?.let { "$it.$name" } ?: name, names) }
      return
    }
    if (node.isArray) {
      node.forEachIndexed { index, child -> collectNames(child, "$path[$index]", names) }
      return
    }
    path?.let { names.add(it) }
  }

  private fun JsonPatchException.Reason.toMessage(): Message {
    return when (this) {
      JsonPatchException.Reason.INVALID_JSON -> Message.GIT_REPOSITORY_FILE_INVALID
      JsonPatchException.Reason.STRUCTURE_CONFLICT -> Message.GIT_REPOSITORY_FILE_CONFLICT
    }
  }

  companion object {
    private const val BOM = "\uFEFF"
    private val objectMapper = jacksonObjectMapper()
    private val PLURAL_SUFFIX = Regex("_(zero|one|two|few|many|other)$")
  }
}
