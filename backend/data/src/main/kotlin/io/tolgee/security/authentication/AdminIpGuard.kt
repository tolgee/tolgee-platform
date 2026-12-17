package io.tolgee.security.authentication

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.isSupporterOrAdmin
import io.tolgee.exceptions.PermissionException
import io.tolgee.security.ClientIpResolver
import io.tolgee.util.Logging
import io.tolgee.util.isInAnyIpRange
import io.tolgee.util.logger
import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Component

/** Every entry point which turns a credential into a [TolgeeAuthentication] must pass it through [restrict]. */
@Component
class AdminIpGuard(
  private val tolgeeProperties: TolgeeProperties,
  private val clientIpResolver: ClientIpResolver,
) : Logging {
  private val properties get() = tolgeeProperties.authentication.adminAccess

  fun restrict(
    authentication: TolgeeAuthentication,
    request: HttpServletRequest,
  ): TolgeeAuthentication = restrict(authentication, clientIpResolver.resolve(request))

  fun restrict(
    authentication: TolgeeAuthentication,
    clientIp: String?,
  ): TolgeeAuthentication {
    if (isAllowed(clientIp)) return authentication

    val actor = authentication.actingAsUserAccount
    if (actor != null) {
      logger.warn(
        "Admin access blocked: user#{} impersonating user#{} from {}",
        actor.id,
        authentication.principal.id,
        clientIp,
      )
      throw blockedException()
    }

    if (!authentication.principal.isSupporterOrAdmin()) return authentication
    return authentication.withSuspendedServerRole()
  }

  fun refuseSuspendedServerRole(
    authentication: Authentication?,
    request: HttpServletRequest,
  ) {
    if (authentication !is TolgeeAuthentication || !authentication.isServerRoleSuspended) return
    logger.warn(
      "Admin access blocked: user#{} requesting {} {} from {}",
      authentication.principal.id,
      request.method,
      request.requestURI,
      clientIpResolver.resolve(request),
    )
    throw blockedException()
  }

  private fun isAllowed(clientIp: String?): Boolean {
    if (properties.allowedIps.isEmpty()) return true
    return clientIp != null && isInAnyIpRange(clientIp, properties.allowedIps)
  }

  private fun blockedException() =
    PermissionException(Message.ADMIN_ACCESS_NOT_ALLOWED_FROM_IP, properties.blockedMessage?.let { listOf(it) })
}
