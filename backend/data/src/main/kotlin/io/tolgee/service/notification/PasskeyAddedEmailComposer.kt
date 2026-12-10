package io.tolgee.service.notification

import io.tolgee.component.FrontendUrlProvider
import io.tolgee.model.notifications.Notification
import io.tolgee.util.I18n
import org.springframework.stereotype.Component

@Component
class PasskeyAddedEmailComposer(
  private val frontendUrlProvider: FrontendUrlProvider,
  private val i18n: I18n,
) : EmailComposer {
  override fun composeEmail(notification: Notification): String =
    """
      |${passkeyAddedMessage()}
      |<br/><br/>
      |${notYouMessage()}
    """.trimMargin()

  private fun passkeyAddedMessage() = i18n.translate("notifications.email.passkey-added")

  private fun notYouMessage() =
    i18n.translate("notifications.email.passkey-added-not-you", frontendUrlProvider.getAccountSecurityUrl())
}
