package io.tolgee.ee.component.gitIntegration

import tools.jackson.databind.node.ObjectNode
import tools.jackson.module.kotlin.jacksonObjectMapper

/**
 * A Flutter ARB file is a JSON object, so it is patched like one. Its entries that start with `@`
 * describe a text or the file and are not texts themselves, so they are written and not counted.
 */
object ArbGitFileFormat : GitFileFormatInterface {
  private const val METADATA_PREFIX = "@"
  private const val BOM = "\uFEFF"
  private val json = JsonGitFileFormat(pluralForms = false)
  private val objectMapper = jacksonObjectMapper()

  override fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile {
    val merged = json.merge(existing, exported)
    val texts = json.merge(existing, textsOf(exported))
    return GitMergedFile(merged.content, texts.changedKeys, texts.addedKeys)
  }

  override fun keepExisting(
    exported: String,
    reference: String,
  ): String? = json.keepExisting(exported, reference)?.takeIf { parse(textsOf(it))?.isEmpty == false }

  override fun keyNames(content: String): Set<String> =
    parse(content)
      ?.propertyNames()
      ?.filterNot { it.startsWith(METADATA_PREFIX) }
      ?.toSet()
      .orEmpty()

  private fun textsOf(exported: String): String {
    val root = parse(exported) ?: return exported
    val metadata = root.propertyNames().filter { it.startsWith(METADATA_PREFIX) }
    root.remove(metadata)
    return objectMapper.writeValueAsString(root)
  }

  private fun parse(json: String) =
    runCatching { objectMapper.readTree(json.removePrefix(BOM)) }.getOrNull() as? ObjectNode
}
