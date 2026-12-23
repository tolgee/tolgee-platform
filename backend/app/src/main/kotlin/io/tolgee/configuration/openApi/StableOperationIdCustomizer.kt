package io.tolgee.configuration.openApi

import io.swagger.v3.core.util.PathUtils
import io.swagger.v3.oas.models.OpenAPI
import org.springdoc.core.customizers.GlobalOpenApiCustomizer
import org.springdoc.core.utils.Constants.GLOBAL_OPEN_API_CUSTOMIZER
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.stereotype.Component
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.mvc.method.RequestMappingInfo
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import java.lang.reflect.AnnotatedElement

/**
 * Replaces springdoc's `OperationIdCustomizer`.
 * Public docs page URLs are built from these ids, so a changed `_N` suffix moves a page.
 *
 * shortcut: copies springdoc's handler sort to keep the `_N` ids from before `PathPattern`; remove it once
 * public operations with shared method names get explicit `@Operation(operationId = ...)` and the docs have redirects.
 */
@Component(GLOBAL_OPEN_API_CUSTOMIZER)
class StableOperationIdCustomizer(
  @Qualifier("requestMappingHandlerMapping")
  private val handlerMapping: RequestMappingHandlerMapping,
) : GlobalOpenApiCustomizer {
  override fun customise(openApi: OpenAPI) {
    val pathOrder = pathsInLegacySpringdocOrder()
    val counts = mutableMapOf<String, Int>()
    openApi.paths
      .orEmpty()
      .entries
      .sortedBy { (path, _) -> pathOrder[path] ?: Int.MAX_VALUE }
      .flatMap { (_, item) -> with(item) { listOf(get, post, put, delete, patch, head, options, trace) } }
      .filterNotNull()
      .forEach { operation ->
        val id = operation.operationId ?: return@forEach
        val seen = counts[id] ?: 0
        counts[id] = seen + 1
        if (seen > 0) operation.operationId = "${id}_$seen"
      }
  }

  private fun pathsInLegacySpringdocOrder(): Map<String, Int> {
    val order = mutableMapOf<String, Int>()
    handlerMapping.handlerMethods
      .map { (info, handler) -> info to declaredPatterns(info, handler) }
      .sortedByDescending { (info, patterns) -> legacySpringdocSortKey(info, patterns) }
      .forEach { (_, patterns) ->
        patterns.forEach { order.putIfAbsent(PathUtils.parsePath(it, mutableMapOf()), order.size) }
      }
    return order
  }

  /**
   * Springdoc's `OpenApiResource.calculatePath` sorts handlers by `RequestMappingInfo.toString()`. This rebuilds that
   * string with the patterns in declared order, as `AntPathMatcher` listed them.
   */
  private fun legacySpringdocSortKey(
    info: RequestMappingInfo,
    declaredPatterns: List<String>,
  ) = info.toString().replace(info.pathPatternsCondition.toString(), declaredPatterns.joinToString(" || ", "[", "]"))

  private fun declaredPatterns(
    info: RequestMappingInfo,
    handler: HandlerMethod,
  ): List<String> {
    val declared = mappedPaths(handler.beanType).flatMap { type -> mappedPaths(handler.method).map { join(type, it) } }
    return info.patternValues.sortedBy { declared.indexOf(it).takeIf { index -> index >= 0 } ?: declared.size }
  }

  private fun mappedPaths(element: AnnotatedElement) =
    AnnotatedElementUtils
      .findMergedAnnotation(element, RequestMapping::class.java)
      ?.path
      .orEmpty()
      .ifEmpty { arrayOf("") }

  private fun join(
    typePath: String,
    methodPath: String,
  ) = "/" + listOf(typePath, methodPath).map { it.trim('/') }.filter { it.isNotEmpty() }.joinToString("/")
}
