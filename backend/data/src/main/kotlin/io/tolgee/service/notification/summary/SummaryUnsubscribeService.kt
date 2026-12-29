package io.tolgee.service.notification.summary

import io.tolgee.component.BackendUrlProvider
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.model.notifications.SummaryUnsubscribeReason
import io.tolgee.security.authentication.JwtService
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.security.UserAccountService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration

@Service
class SummaryUnsubscribeService(
  private val jwtService: JwtService,
  private val userAccountService: UserAccountService,
  private val notificationSettingsService: NotificationSettingsService,
  private val backendUrlProvider: BackendUrlProvider,
) {
  fun createToken(userId: Long): String =
    jwtService.emitTicket(userId, JwtService.TicketType.SUMMARY_UNSUBSCRIBE, TOKEN_VALIDITY.toMillis())

  /** RFC 8058: mail clients show their own "Unsubscribe" button and POST to this link with one click. */
  fun createEmailHeaders(
    token: String,
    frontendUrl: String,
  ): Map<String, String> {
    val apiUrl = backendUrlProvider.stableUrl ?: frontendUrl
    return mapOf(
      "List-Unsubscribe" to "<$apiUrl$PATH?token=$token>",
      "List-Unsubscribe-Post" to "List-Unsubscribe=One-Click",
    )
  }

  @Transactional
  fun unsubscribe(
    token: String,
    reason: SummaryUnsubscribeReason?,
    otherText: String?,
  ) {
    val userId = jwtService.validateTicket(token, JwtService.TicketType.SUMMARY_UNSUBSCRIBE).userAccount.id
    val answer =
      buildMap {
        reason?.let { put("reason", it.name) }
        otherText?.let { put("otherText", it) }
      }
    notificationSettingsService.changeSummaryFrequency(
      userAccountService.get(userId),
      SummaryFrequency.OFF,
      setBy = "UNSUBSCRIBE_LINK",
      eventData = answer,
    )
  }

  companion object {
    const val PATH = "/api/public/notifications/summary-unsubscribe"
    private val TOKEN_VALIDITY = Duration.ofDays(30)
  }
}
