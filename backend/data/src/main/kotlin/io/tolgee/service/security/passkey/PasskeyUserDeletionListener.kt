package io.tolgee.service.security.passkey

import io.tolgee.events.user.OnUserDeleted
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
class PasskeyUserDeletionListener(
  private val passkeyService: PasskeyService,
) {
  @EventListener
  fun onUserDeleted(event: OnUserDeleted) {
    passkeyService.deleteAllForUser(event.userAccount.id)
  }
}
