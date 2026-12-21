package io.tolgee.util

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.HandlerMapping

private val PATTERN_VARIABLE_NAME = """\{\*?([^}:]+)""".toRegex()

/** The values of the matched pattern's path variables, in the order they appear in the pattern. */
fun HttpServletRequest.pathVariableValuesInPatternOrder(): List<String> {
  val pattern = getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) as String? ?: return emptyList()
  val variables = getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) as Map<*, *>
  return PATTERN_VARIABLE_NAME
    .findAll(pattern)
    .mapNotNull { variables[it.groupValues[1]] as String? }
    .toList()
}
