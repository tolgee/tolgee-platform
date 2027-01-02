package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.constants.Message
import io.tolgee.dtos.request.UserMfaRecoveryRequestDto
import io.tolgee.dtos.request.UserTotpDisableRequestDto
import io.tolgee.dtos.request.UserTotpEnableRequestDto
import io.tolgee.dtos.response.TotpSetupResponse
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.BypassEmailVerification
import io.tolgee.security.authentication.JwtService
import io.tolgee.security.payload.JwtAuthenticationResponse
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.security.MfaService
import jakarta.validation.Valid
import org.apache.commons.codec.binary.Base32
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/user/mfa")
@Tag(name = "User Multi-Factor Authentication")
class UserMfaController(
  private val authenticationFacade: AuthenticationFacade,
  private val mfaService: MfaService,
  private val jwtService: JwtService,
) {
  private val base32 = Base32()

  private fun totpKeyFrom(
    setupToken: String,
    userId: Long,
  ): ByteArray {
    val ticket =
      try {
        jwtService.validateTicket(setupToken, JwtService.TicketType.TOTP_SETUP)
      } catch (e: AuthenticationException) {
        // a 401 would log the user out
        throw BadRequestException(e.tolgeeMessage ?: Message.INVALID_JWT_TOKEN)
      }
    val totpKey = ticket.data?.get(TOTP_KEY_TICKET_FIELD)
    if (ticket.userAccount.id != userId || totpKey == null) {
      throw BadRequestException(Message.INVALID_JWT_TOKEN)
    }
    return base32.decode(totpKey)
  }

  @PostMapping("/totp/setup")
  @Operation(
    summary = "Start TOTP setup",
    description = "Generates a TOTP secret. Pass the returned setup token to the Enable TOTP endpoint.",
  )
  @RateLimited(limit = 10, refillDurationInMs = 900_000)
  fun setUpTotp(): TotpSetupResponse {
    val user = authenticationFacade.authenticatedUserEntity
    val totpKey = base32.encodeToString(mfaService.generateTotpKey(user)).lowercase()
    return TotpSetupResponse(
      totpKey = totpKey,
      setupToken =
        jwtService.emitTicket(
          user.id,
          JwtService.TicketType.TOTP_SETUP,
          TOTP_SETUP_EXPIRATION_MS,
          mapOf(TOTP_KEY_TICKET_FIELD to totpKey),
        ),
    )
  }

  @PutMapping("/totp")
  @Operation(
    summary = "Enable TOTP",
    description = "Enables TOTP-based two-factor authentication. Invalidates all previous sessions upon success.",
  )
  @RateLimited(limit = 10, refillDurationInMs = 900_000, bucketName = "credentials", isAuthentication = true)
  fun enableMfa(
    @RequestBody @Valid
    dto: UserTotpEnableRequestDto,
  ): JwtAuthenticationResponse {
    val user = authenticationFacade.authenticatedUserEntity
    mfaService.enableTotpFor(user, dto, totpKeyFrom(dto.setupToken, user.id))
    return JwtAuthenticationResponse(
      jwtService.emitTokenRefreshForCurrentUser(isSuper = true),
    )
  }

  @DeleteMapping("/totp")
  @Operation(
    summary = "Disable TOTP",
    description = "Disables TOTP-based two-factor authentication. Invalidates all previous sessions upon success.",
  )
  @BypassEmailVerification
  @RateLimited(limit = 10, refillDurationInMs = 900_000, bucketName = "credentials", isAuthentication = true)
  fun disableMfa(
    @RequestBody @Valid
    dto: UserTotpDisableRequestDto,
  ): JwtAuthenticationResponse {
    mfaService.disableTotpFor(authenticationFacade.authenticatedUserEntity, dto)
    return JwtAuthenticationResponse(
      jwtService.emitTokenRefreshForCurrentUser(isSuper = true),
    )
  }

  @PutMapping("/recovery")
  @Operation(summary = "Regenerate Codes", description = "Regenerates multi-factor authentication recovery codes")
  @RateLimited(limit = 10, refillDurationInMs = 900_000, bucketName = "credentials", isAuthentication = true)
  fun regenerateRecoveryCodes(
    @RequestBody @Valid
    dto: UserMfaRecoveryRequestDto,
  ): List<String> {
    return mfaService.regenerateRecoveryCodes(authenticationFacade.authenticatedUserEntity, dto)
  }

  companion object {
    private const val TOTP_SETUP_EXPIRATION_MS = 60 * 60 * 1000L
    private const val TOTP_KEY_TICKET_FIELD = "totpKey"
  }
}
