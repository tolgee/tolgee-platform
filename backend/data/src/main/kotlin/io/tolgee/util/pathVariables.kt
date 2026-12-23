package io.tolgee.util

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.servlet.HandlerMapping
import org.springframework.web.util.UriTemplate

fun HttpServletRequest.pathVariableValuesInPatternOrder(): List<String> {
  val pattern = getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) as String? ?: return emptyList()
  val variables = getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) as Map<*, *>
  return UriTemplate(pattern).variableNames.mapNotNull { variables[it] as String? }
}
