package io.tolgee.ee.component.gitIntegration

import io.tolgee.formats.ExportFormat
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper

data class GitFormatGuess(
  val format: ExportFormat,
  val structureDelimiter: Char?,
)

/** Tells which of the JSON formats a translation file of a repository is written in. */
object GitFormatGuesser {
  val DEFAULT = GitFormatGuess(ExportFormat.JSON, '.')
  private const val MAX_FILE_LENGTH = 1_000_000
  private const val I18NEXT = "i18next"
  private val DEPENDENCY_FIELDS = listOf("dependencies", "devDependencies", "peerDependencies")
  private val objectMapper = jacksonObjectMapper()

  /** [packageJson] is the `package.json` nearest to the translation file, when there is one. */
  fun guess(
    content: String?,
    packageJson: String?,
  ): GitFormatGuess {
    val root = parseObject(content) ?: return DEFAULT
    val structured = root.properties().any { it.value.isObject }
    val delimiter = '.'.takeIf { structured }
    if (dependsOnI18next(packageJson) ||
      hasPluralPair(root)
    ) {
      return GitFormatGuess(ExportFormat.JSON_I18NEXT, delimiter)
    }
    return GitFormatGuess(ExportFormat.JSON, delimiter)
  }

  private fun parseObject(content: String?): JsonNode? {
    if (content == null || content.length > MAX_FILE_LENGTH) return null
    return runCatching { objectMapper.readTree(content) }.getOrNull()?.takeIf { it.isObject }
  }

  private fun dependsOnI18next(packageJson: String?): Boolean {
    val root = parseObject(packageJson) ?: return false
    return DEPENDENCY_FIELDS.any { field ->
      root
        .get(field)
        ?.propertyNames()
        .orEmpty()
        .any { I18NEXT in it }
    }
  }

  private fun hasPluralPair(node: JsonNode): Boolean {
    val names = node.propertyNames()
    val hasPair = names.any { it.endsWith("_one") && (it.removeSuffix("_one") + "_other") in names }
    return hasPair || node.properties().any { it.value.isObject && hasPluralPair(it.value) }
  }
}
