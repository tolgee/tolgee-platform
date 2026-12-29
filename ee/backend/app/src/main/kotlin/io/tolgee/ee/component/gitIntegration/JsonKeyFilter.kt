package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.formats.genericStructuredFile.out.CustomPrettyPrinter
import tools.jackson.databind.node.ObjectNode
import tools.jackson.module.kotlin.jacksonObjectMapper

/** Cuts an exported JSON translation file down to the keys another file already has. */
object JsonKeyFilter {
  private val PLURAL_KEY = Regex("(.*)_(zero|one|two|few|many|other)")
  private const val BOM = "\uFEFF"
  private val objectMapper = jacksonObjectMapper()
  private val writer = objectMapper.writer().with(CustomPrettyPrinter())

  /**
   * Returns [exported] with only the keys [reference] has, or null when nothing is left. With [pluralForms] a key such as `item_few` is kept when [reference] has the same key
   * in any plural form, because languages differ in the forms they have.
   */
  fun keep(
    exported: String,
    reference: String,
    pluralForms: Boolean,
  ): String? {
    val wanted = parse(reference) ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID)
    val root = parse(exported) ?: return exported
    keep(root, wanted, pluralForms)
    if (root.isEmpty) return null
    return writer.writeValueAsString(root)
  }

  private fun keep(
    node: ObjectNode,
    wanted: ObjectNode,
    pluralForms: Boolean,
  ) {
    node.propertyNames().toList().forEach { name ->
      val value = node.get(name)
      val other = wanted.get(name)
      if (value is ObjectNode && other is ObjectNode) keep(value, other, pluralForms)
      val isEmptied = value is ObjectNode && value.isEmpty
      val isWanted = other != null || (pluralForms && !value.isContainer && hasOtherForm(wanted, name))
      if (!isWanted || isEmptied) node.remove(name)
    }
  }

  private fun hasOtherForm(
    wanted: ObjectNode,
    name: String,
  ): Boolean {
    val key = PLURAL_KEY.matchEntire(name)?.groupValues?.get(1) ?: return false
    return wanted.propertyNames().any { PLURAL_KEY.matchEntire(it)?.groupValues?.get(1) == key }
  }

  private fun parse(json: String): ObjectNode? {
    return runCatching { objectMapper.readTree(json.removePrefix(BOM)) }.getOrNull() as? ObjectNode
  }
}
