package io.tolgee.ee.service.prompt

import com.github.jknack.handlebars.Context
import com.github.jknack.handlebars.Handlebars
import com.github.jknack.handlebars.Helper
import com.github.jknack.handlebars.context.MapValueResolver
import tools.jackson.module.kotlin.jacksonObjectMapper

object PromptHandlebarsHelper {
  const val ESCAPE_JSON = "escapeJson"

  private val objectMapper = jacksonObjectMapper()

  /**
   * Marks a value that already went through JSON escaping, so [escapeJson] returns it as is. Some
   * variables (`source.translation` and friends) are escaped when collected, and escaping them
   * a second time would emit `\\"` where the template author expects `\"`.
   */
  class JsonEscapedString(
    escaped: String,
  ) : Handlebars.SafeString(escaped)

  /** Built-in helpers that reach outside the prompt variables: the server's classpath and log. */
  private val DISABLED_HELPERS = listOf("i18n", "i18nJs", "embedded", "precompile", "log")

  private val handlebars = createHandlebars()

  /**
   * Templates are user-written. The default Handlebars resolvers also call public methods of the
   * values, so the context has to be limited to map lookups.
   */
  fun render(
    template: String,
    variables: Map<String, Any?>,
  ): String {
    val context = Context.newBuilder(variables).resolver(MapValueResolver.INSTANCE).build()
    return handlebars.compileInline(template).apply(context)
  }

  fun toRenderable(value: Any?): Any? {
    if (value is JsonEscapedString) return value
    if (value is String) return Handlebars.SafeString(value)
    return value
  }

  fun escapeJson(value: Any?): JsonEscapedString {
    if (value is JsonEscapedString) return value
    if (!isScalar(value)) return JsonEscapedString("")
    return JsonEscapedString(escapeJsonString(value))
  }

  /**
   * A bare `{{escapeJson}}` hands the helper the whole variable context. Stringifying that would
   * evaluate every lazy variable (glossary, translation memory, screenshots) and dump the map.
   */
  private fun isScalar(value: Any?): Boolean = value is CharSequence || value is Number || value is Boolean

  private fun escapeJsonString(value: Any?): String =
    objectMapper.writeValueAsString(value.toString()).removeSurrounding("\"")

  private fun createHandlebars(): Handlebars {
    val handlebars = Handlebars()
    DISABLED_HELPERS.forEach { handlebars.registerHelper(it, Helper<Any?> { _, _ -> "" }) }
    return handlebars.registerHelper(ESCAPE_JSON, Helper<Any?> { value, _ -> escapeJson(value) })
  }
}
