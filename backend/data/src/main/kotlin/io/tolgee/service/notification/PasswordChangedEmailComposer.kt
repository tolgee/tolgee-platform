package io.tolgee.service.notification

import io.tolgee.component.FrontendUrlProvider
import io.tolgee.model.notifications.Notification
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.util.I18n
import org.springframework.stereotype.Component

@Component
class PasswordChangedEmailComposer(
  private val frontendUrlProvider: FrontendUrlProvider,
  private val i18n: I18n,
  private val userPasskeyRepository: UserPasskeyRepository,
) : EmailComposer {
  override fun composeEmail(notification: Notification): String =
    """
      |${passwordChangedMessage()}
      |<br/><br/>
      |${securitySettingsMessage(notification)}
    """.trimMargin()

  private fun passwordChangedMessage() = i18n.translate("notifications.email.password-changed")

  private fun securitySettingsMessage(notification: Notification): String {
    val accountSecurityUrl = frontendUrlProvider.getAccountSecurityUrl()
    if (userPasskeyRepository.countByUserAccountId(notification.user.id) > 0) {
      return i18n.translate("notifications.email.password-changed-review-passkeys", accountSecurityUrl)
    }
    return i18n.translate("notifications.email.security-settings-link", accountSecurityUrl)
  }
}
