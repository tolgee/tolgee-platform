package io.tolgee.service.security

import io.tolgee.constants.Message
import io.tolgee.dtos.request.UserTotpEnableRequestDto
import io.tolgee.dtos.response.TotpSetupDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.UserAccount
import io.tolgee.security.authentication.JwtService
import org.apache.commons.codec.binary.Base32
import org.springframework.stereotype.Service

@Service
class TotpSetupService(
  private val mfaService: MfaService,
  private val jwtService: JwtService,
) {
  private val base32 = Base32()

  fun start(user: UserAccount): TotpSetupDto {
    val totpKey = base32.encodeToString(mfaService.generateTotpKey(user)).lowercase()
    return TotpSetupDto(
      totpKey = totpKey,
      setupToken =
        jwtService.emitTicket(
          user.id,
          JwtService.TicketType.TOTP_SETUP,
          SETUP_EXPIRATION_MS,
          mapOf(TOTP_KEY_TICKET_FIELD to totpKey),
        ),
    )
  }

  fun finish(
    user: UserAccount,
    dto: UserTotpEnableRequestDto,
  ) {
    mfaService.enableTotpFor(user, dto.password, dto.otp, totpKeyFrom(dto.setupToken, user))
  }

  private fun totpKeyFrom(
    setupToken: String,
    user: UserAccount,
  ): ByteArray {
    val ticket =
      try {
        jwtService.validateTicket(setupToken, JwtService.TicketType.TOTP_SETUP)
      } catch (e: AuthenticationException) {
        // a 401 would log the user out
        throw BadRequestException(setupFailure(e))
      }
    val totpKey = ticket.data?.get(TOTP_KEY_TICKET_FIELD)
    if (ticket.userAccount.id != user.id || totpKey == null) {
      throw BadRequestException(Message.INVALID_JWT_TOKEN)
    }
    return base32.decode(totpKey)
  }

  private fun setupFailure(e: AuthenticationException): Message {
    if (e.tolgeeMessage == Message.EXPIRED_JWT_TOKEN) {
      return Message.TOTP_SETUP_EXPIRED
    }
    return Message.INVALID_JWT_TOKEN
  }

  companion object {
    private const val SETUP_EXPIRATION_MS = 60 * 60 * 1000L
    private const val TOTP_KEY_TICKET_FIELD = "totpKey"
  }
}
