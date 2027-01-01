package io.tolgee.configuration.sort

import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import org.springframework.core.MethodParameter
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.data.web.SortDefault
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer

/**
 * Refuses to sort by a property the endpoint does not allow, see [AllowedSort].
 */
class SortGuardArgumentResolver(
  private val delegate: HandlerMethodArgumentResolver,
) : HandlerMethodArgumentResolver {
  override fun supportsParameter(parameter: MethodParameter) = delegate.supportsParameter(parameter)

  override fun resolveArgument(
    parameter: MethodParameter,
    mavContainer: ModelAndViewContainer?,
    webRequest: NativeWebRequest,
    binderFactory: WebDataBinderFactory?,
  ): Any? {
    val argument = delegate.resolveArgument(parameter, mavContainer, webRequest, binderFactory)
    if (!parameter.hasParameterAnnotation(EndpointHandlesSort::class.java)) {
      checkSort(argument, parameter)
    }
    return argument
  }

  private fun checkSort(
    argument: Any?,
    parameter: MethodParameter,
  ) {
    val sort = (argument as? Pageable)?.sort ?: argument as? Sort ?: return
    val allowed = allowedProperties(parameter)
    val refused = sort.map { it.property }.filter { it !in allowed }.toList()
    if (refused.isNotEmpty()) {
      throw BadRequestException(Message.UNKNOWN_SORT_PROPERTY, refused)
    }
  }

  private fun allowedProperties(parameter: MethodParameter): Set<String> =
    parameter.parameterAnnotations.flatMapTo(mutableSetOf("id")) { it.sortProperties() }

  private fun Annotation.sortProperties(): List<String> =
    when (this) {
      is AllowedSort -> properties.toList()
      is SortDefault -> value.toList() + sort
      is SortDefault.SortDefaults -> value.flatMap { it.sortProperties() }
      is PageableDefault -> sort.toList()
      else -> emptyList()
    }
}
