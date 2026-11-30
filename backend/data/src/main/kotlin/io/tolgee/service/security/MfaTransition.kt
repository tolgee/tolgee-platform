package io.tolgee.service.security

import io.tolgee.model.notifications.NotificationType

enum class MfaMethod(
  val addedWhileMfaOnNotification: NotificationType,
) {
  TOTP(NotificationType.MFA_ENABLED),
  PASSKEY(NotificationType.PASSKEY_ADDED),
}

sealed interface MfaTransition {
  data class TurnedOn(
    val recoveryCodes: List<String>,
  ) : MfaTransition

  data object TurnedOff : MfaTransition

  data object Unchanged : MfaTransition
}
