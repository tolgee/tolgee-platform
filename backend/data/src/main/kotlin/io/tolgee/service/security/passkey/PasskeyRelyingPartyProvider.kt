package io.tolgee.service.security.passkey

import io.tolgee.component.FrontendUrlProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.DisabledFunctionalityException
import io.tolgee.util.Logging
import io.tolgee.util.logger
import jakarta.annotation.PostConstruct
import org.springframework.stereotype.Component
import java.net.URI

data class PasskeyRelyingParty(
  val id: String,
  val origin: String,
)

/**
 * Built from `tolgee.front-end-url` only, never from the request: the RP ID and the expected origin are what make a
 * passkey assertion unusable on any other site, so a caller must not be able to choose them.
 */
@Component
class PasskeyRelyingPartyProvider(
  private val frontendUrlProvider: FrontendUrlProvider,
  private val tolgeeProperties: TolgeeProperties,
) : Logging {
  @PostConstruct
  fun warnWhenUnavailable() {
    if (fromFrontEndUrl() != null) return
    logger.warn(
      "Passkeys are disabled: tolgee.front-end-url must be an https URL with a domain name, or http://localhost",
    )
  }

  val isAvailable: Boolean
    get() = find() != null

  fun get(): PasskeyRelyingParty = find() ?: throw DisabledFunctionalityException(Message.PASSKEYS_NOT_AVAILABLE)

  fun find(): PasskeyRelyingParty? {
    val authentication = tolgeeProperties.authentication
    if (!authentication.enabled || !authentication.nativeEnabled) return null
    return fromFrontEndUrl()
  }

  private fun fromFrontEndUrl(): PasskeyRelyingParty? {
    val url = frontendUrlProvider.stableUrl?.trim() ?: return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    val host = uri.host?.lowercase() ?: return null
    if (!isSecureContext(scheme, host)) return null
    if (isIpLiteral(host)) return null
    return PasskeyRelyingParty(id = host, origin = "$scheme://$host${portSuffix(scheme, uri.port)}")
  }

  private fun portSuffix(
    scheme: String,
    port: Int,
  ): String {
    if (port == -1 || port == DEFAULT_PORTS[scheme]) return ""
    return ":$port"
  }

  private fun isSecureContext(
    scheme: String,
    host: String,
  ): Boolean {
    if (scheme == "https") return true
    return scheme == "http" && host == LOCALHOST
  }

  private fun isIpLiteral(host: String): Boolean = host.startsWith("[") || IPV4_REGEX.matches(host)

  companion object {
    private const val LOCALHOST = "localhost"
    private val DEFAULT_PORTS = mapOf("https" to 443, "http" to 80)
    private val IPV4_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
  }
}
