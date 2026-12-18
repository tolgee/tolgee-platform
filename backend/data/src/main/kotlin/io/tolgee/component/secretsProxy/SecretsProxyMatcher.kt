package io.tolgee.component.secretsProxy

import io.tolgee.configuration.tolgee.TolgeeProperties
import org.springframework.stereotype.Component
import java.net.URI

@Component
class SecretsProxyMatcher(
  private val tolgeeProperties: TolgeeProperties,
) {
  private val proxy get() = tolgeeProperties.secretsProxy

  val enabled: Boolean get() = !proxy.url.isNullOrBlank()

  val secret: String get() = proxy.secret ?: ""

  private val base: String get() = proxy.url!!.trimEnd('/')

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

  fun routeUrl(route: String): String = "$base/$route"

  fun routeOf(url: String): String? {
    if (!matches(url)) return null
    val rest = path(parse(url)!!).removePrefix(path(parse(base)!!)).trimStart('/')
    return rest.substringBefore('/').ifEmpty { null }
  }

  fun isValidUrl(url: String) = parse(url) != null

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
  }
}
