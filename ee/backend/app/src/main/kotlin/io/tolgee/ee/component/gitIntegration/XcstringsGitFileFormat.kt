package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import tools.jackson.module.kotlin.jacksonObjectMapper

/**
 * An Apple String Catalog. One file holds every language, so the export is merged into the
 * repository's file: for a key of the export its comment and the pushed languages are set, and
 * everything else stays, also the keys and the languages the export does not have.
 */
object XcstringsGitFileFormat : GitFileFormatInterface {
  const val EXTENSION = "xcstrings"
  private const val STRINGS = "strings"
  private const val LOCALIZATIONS = "localizations"
  private const val COMMENT = "comment"
  private const val STRING_UNIT = "stringUnit"
  private const val VARIATIONS = "variations"
  private const val PLURAL = "plural"
  private const val INDENT = "  "
  private val objectMapper = jacksonObjectMapper()
  private val DIGITS = Regex("\\d+")

  override fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile {
    val written = requireNotNull(parse(exported)) { "The exported file is not a JSON object" }
    val root = existing?.let { parse(it) ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID) }
    val merged = root?.deepCopy() ?: written.deepCopy().also { it.set(STRINGS, objectMapper.createObjectNode()) }
    val strings = merged.get(STRINGS) as? ObjectNode ?: objectMapper.createObjectNode().also { merged.set(STRINGS, it) }
    var changed = 0
    var added = 0
    stringsOf(written).forEach { (key, entry) ->
      val before = strings.get(key) as? ObjectNode
      val after = withExported(before, entry)
      if (before == null) added++
      if (before != null && before != after) changed++
      strings.set(key, after)
    }
    if (existing != null && changed + added == 0) return GitMergedFile(existing, 0, 0)
    return GitMergedFile(render(merged, ""), changed, added)
  }

  override fun keepExisting(
    exported: String,
    reference: String,
  ): String? {
    val wanted =
      parse(reference)?.let { stringsOf(it).keys } ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID)
    val written = parse(exported) ?: return exported
    val strings = written.get(STRINGS) as? ObjectNode ?: return null
    strings.remove(strings.propertyNames().filter { it !in wanted })
    if (strings.isEmpty) return null
    return objectMapper.writeValueAsString(written)
  }

  override fun keyNames(content: String): Set<String> = parse(content)?.let { stringsOf(it).keys }.orEmpty()

  private fun withExported(
    before: ObjectNode?,
    exported: JsonNode,
  ): ObjectNode {
    val entry = before?.deepCopy() ?: objectMapper.createObjectNode()
    exported.get(COMMENT)?.let { entry.set(COMMENT, it) }
    val languages = exported.get(LOCALIZATIONS) as? ObjectNode ?: return entry
    val localizations =
      entry.get(LOCALIZATIONS) as? ObjectNode ?: objectMapper.createObjectNode().also { entry.set(LOCALIZATIONS, it) }
    languages.properties().forEach { (language, value) ->
      localizations.set(language, withExportedLanguage(localizations.get(language), value))
    }
    return entry
  }

  /** The export writes only the text and its plural forms; substitutions and other variations stay. */
  private fun withExportedLanguage(
    before: JsonNode?,
    exported: JsonNode,
  ): JsonNode {
    if (before !is ObjectNode || exported !is ObjectNode) return exported
    val language = before.deepCopy()
    language.remove(STRING_UNIT)
    val variations = language.get(VARIATIONS) as? ObjectNode
    variations?.remove(PLURAL)
    exported.properties().forEach { (key, value) ->
      if (key == VARIATIONS && variations != null && value is ObjectNode) {
        variations.setAll(value)
      } else {
        language.set(key, value)
      }
    }
    if (variations != null && variations.isEmpty) language.remove(VARIATIONS)
    return language
  }

  private fun stringsOf(root: ObjectNode): Map<String, JsonNode> {
    val strings = root.get(STRINGS) as? ObjectNode ?: return emptyMap()
    return strings.properties().associate { it.key to it.value }
  }

  private fun parse(json: String) = runCatching { objectMapper.readTree(json) }.getOrNull() as? ObjectNode

  /**
   * The layout Xcode saves the file in, so that Xcode and a push do not rewrite it in turns: a
   * space on both sides of the colon, keys in Xcode's order, an empty object over three lines and
   * no line end after the last brace.
   */
  private fun render(
    node: JsonNode,
    indent: String,
  ): String {
    val inner = indent + INDENT
    if (node is ObjectNode) {
      val members =
        node.properties().sortedWith(compareBy(KEY_ORDER) { it.key }).joinToString(",\n") { (key, value) ->
          inner + objectMapper.writeValueAsString(key) + " : " + render(value, inner)
        }
      return "{\n$members\n$indent}"
    }
    if (node is ArrayNode) {
      return "[\n" + node.joinToString(",\n") { inner + render(it, inner) } + "\n$indent]"
    }
    return objectMapper.writeValueAsString(node)
  }

  /** Without a difference of case first, and a run of digits by its number: `item2` is before `item10`. */
  private val KEY_ORDER =
    Comparator<String> { first, second ->
      compareValuesBy(first, second, { padded(it.lowercase()) }, { padded(it) })
    }

  private fun padded(key: String) = DIGITS.replace(key) { it.value.padStart(20, '0') }
}
