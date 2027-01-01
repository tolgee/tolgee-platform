package io.tolgee.component.secretsProxy

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.enums.LlmProviderType
import org.springframework.stereotype.Component
import java.net.URI

@Component
class SecretsProxy(
  private val tolgeeProperties: TolgeeProperties,
) {
  private val proxy get() = tolgeeProperties.secretsProxy

  val enabled: Boolean get() = !proxy.url.isNullOrBlank()

  val secret: String
    get() = checkNotNull(proxy.secret) { "tolgee.secrets-proxy.secret must be set when the secrets proxy is used" }

  private val base: String
    get() {
      val url = proxy.url?.takeIf { it.isNotBlank() }
      return checkNotNull(url) { "tolgee.secrets-proxy.url must be set when the secrets proxy is used" }.trimEnd('/')
    }

  fun routeUrl(route: String): String = "$base/$route"

  fun llmRouteUrl(type: LlmProviderType): String =
    routeUrl(checkNotNull(LLM_ROUTES[type]) { "LLM provider type $type cannot use the secrets proxy" })

  fun matches(url: String): Boolean {
    if (!enabled) return false
    val proxyUri = parse(base) ?: return false
    val uri = parse(url) ?: return false
    if (uri.userInfo != null || hasDotSegment(uri)) return false
    return uri.scheme.equals(proxyUri.scheme, ignoreCase = true) &&
      uri.host.equals(proxyUri.host, ignoreCase = true) &&
      port(uri) == port(proxyUri) &&
      (path(uri) == path(proxyUri) || path(uri).startsWith(path(proxyUri) + "/"))
  }

  fun isValidUrl(url: String): Boolean {
    val uri = parse(url) ?: return false
    if (uri.scheme.lowercase() !in setOf("http", "https")) return false
    return uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null && !hasDotSegment(uri)
  }

  private fun parse(url: String): URI? =
    try {
      URI(url).takeIf { it.scheme != null && it.host != null }
    } catch (e: java.net.URISyntaxException) {
      null
    }

  private fun hasDotSegment(uri: URI) =
    uri.rawPath
      .replace("%2e", ".", ignoreCase = true)
      .split('/')
      .any { it == "." || it == ".." }

  private fun path(uri: URI) = uri.rawPath.trimEnd('/')

  private fun port(uri: URI): Int {
    if (uri.port != -1) return uri.port
    if (uri.scheme.equals("https", ignoreCase = true)) return 443
    return 80
  }

  companion object {
    const val HEADER = "X-Tolgee-Proxy-Secret"
    const val ROUTE_OPENAI = "openai"
    const val ROUTE_AZURE_OPENAI = "azure-openai"
    const val ROUTE_ANTHROPIC = "anthropic"
    const val ROUTE_GOOGLE_AI = "google-ai"
    const val ROUTE_DEEPL = "deepl"
    const val ROUTE_GOOGLE_TRANSLATE = "google-translate"
    const val ROUTE_AZURE_TRANSLATE = "azure-translate"
    const val ROUTE_AWS_TRANSLATE = "aws-translate"
    val LLM_ROUTES =
      mapOf(
        LlmProviderType.OPENAI to ROUTE_OPENAI,
        LlmProviderType.OPENAI_AZURE to ROUTE_AZURE_OPENAI,
        LlmProviderType.ANTHROPIC to ROUTE_ANTHROPIC,
        LlmProviderType.GOOGLE_AI to ROUTE_GOOGLE_AI,
      )
  }
}
