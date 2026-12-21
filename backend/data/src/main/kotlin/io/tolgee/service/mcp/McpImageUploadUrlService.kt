package io.tolgee.service.mcp

import io.tolgee.component.BackendUrlProvider
import io.tolgee.component.FrontendUrlProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.UserAccount
import io.tolgee.security.authentication.JwtService
import io.tolgee.security.ratelimit.RateLimitPolicy
import io.tolgee.security.ratelimit.RateLimitService
import io.tolgee.service.security.UserAccountService
import org.springframework.stereotype.Service
import java.time.Duration

data class IssuedUploadUrl(
  val uploadUrl: String,
  val expiresInSeconds: Long,
)

@Service
class McpImageUploadUrlService(
  private val jwtService: JwtService,
  private val userAccountService: UserAccountService,
  private val backendUrlProvider: BackendUrlProvider,
  private val frontendUrlProvider: FrontendUrlProvider,
  private val tolgeeProperties: TolgeeProperties,
  private val rateLimitService: RateLimitService,
) {
  fun issueUploadUrl(userAccountId: Long): IssuedUploadUrl {
    val lifetimeMs = tolgeeProperties.mcp.imageUploadUrlExpirationMs
    val token =
      jwtService.emitTicket(
        userAccountId,
        JwtService.TicketType.IMG_UPLOAD,
        expiresAfter = lifetimeMs,
      )
    return IssuedUploadUrl(
      uploadUrl = "${backendUrl()}/v2/public/image-upload?token=$token",
      expiresInSeconds = lifetimeMs / 1000,
    )
  }

  private fun backendUrl(): String =
    (backendUrlProvider.stableUrl ?: frontendUrlProvider.requestDerivedUrl).trimEnd('/')

  fun consumeUploadSlot(userAccountId: Long) {
    if (!rateLimitService.shouldRateLimit(false)) return
    rateLimitService.consumeBucket(
      RateLimitPolicy(
        "mcp.image-upload::user.$userAccountId",
        tolgeeProperties.mcp.imageUploadUrlMaxUploads,
        Duration.ofMillis(tolgeeProperties.mcp.imageUploadUrlExpirationMs),
        false,
      ),
    )
  }

  fun resolveUserFromUploadToken(token: String): UserAccount {
    val auth = jwtService.validateTicket(token, JwtService.TicketType.IMG_UPLOAD)
    return userAccountService.get(auth.userAccount.id)
  }
}
