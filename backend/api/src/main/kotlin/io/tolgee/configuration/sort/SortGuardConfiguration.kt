package io.tolgee.configuration.sort

import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.data.web.PageableHandlerMethodArgumentResolver
import org.springframework.data.web.SortHandlerMethodArgumentResolver
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * The first resolver that supports a parameter wins, so the guards have to be registered before Spring Data adds its own.
 */
@Configuration
@Order(Ordered.HIGHEST_PRECEDENCE)
class SortGuardConfiguration(
  private val pageableResolver: ObjectProvider<PageableHandlerMethodArgumentResolver>,
  private val sortResolver: ObjectProvider<SortHandlerMethodArgumentResolver>,
) : WebMvcConfigurer {
  override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
    resolvers.add(SortGuardArgumentResolver(pageableResolver.getObject()))
    resolvers.add(SortGuardArgumentResolver(sortResolver.getObject()))
  }
}
