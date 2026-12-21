package io.tolgee.service.notification

import org.hibernate.validator.internal.constraintvalidators.bv.EmailValidator

object NotificationEmails {
  private val EMAIL_VALIDATOR = EmailValidator()

  /** Self-hosted instances start with a user named "admin", and mail to such a name would fail and be retried. */
  fun hasEmailAddress(username: String) = EMAIL_VALIDATOR.isValid(username, null)

  const val MISSING_FRONTEND_URL = "tolgee.front-end-url is not set, so notification emails cannot link to Tolgee"
}
