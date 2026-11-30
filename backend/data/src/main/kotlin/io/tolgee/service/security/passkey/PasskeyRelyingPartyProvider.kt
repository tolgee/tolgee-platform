package io.tolgee.service.security.passkey

import io.tolgee.component.FrontendUrlProvider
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
) : Logging {
  @PostConstruct
  fun warnWhenUnavailable() {
    if (find() != null) return
    logger.warn("Passkeys are disabled: tolgee.front-end-url is not set to a valid http(s) URL")
  }

  val isAvailable: Boolean
    get() = find() != null

  fun get(): PasskeyRelyingParty = find() ?: throw DisabledFunctionalityException(Message.PASSKEYS_NOT_AVAILABLE)

  fun find(): PasskeyRelyingParty? {
    val url = frontendUrlProvider.stableUrl?.trim() ?: return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "https" && scheme != "http") return null
    val host = uri.host?.lowercase() ?: return null
    val port = uri.port.takeIf { it != -1 }?.let { ":$it" } ?: ""
    return PasskeyRelyingParty(id = host, origin = "$scheme://$host$port")
  }
}
