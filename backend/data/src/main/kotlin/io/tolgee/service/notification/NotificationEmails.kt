package io.tolgee.service.notification

import io.tolgee.EmailOutcome
import org.apache.commons.lang3.StringUtils
import org.apache.commons.lang3.exception.ExceptionUtils
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException
import org.eclipse.angus.mail.smtp.SMTPSendFailedException
import org.hibernate.validator.internal.constraintvalidators.bv.EmailValidator
import org.springframework.mail.MailSendException

object NotificationEmails {
  private val EMAIL_VALIDATOR = EmailValidator()

  /** RFC 5321 calls 4yz replies "transient negative completion": the same email can succeed later. */
  private val SMTP_TRANSIENT_FAILURE_CODES = 400..499

  /** Self-hosted instances start with a user named "admin", and mail to such a name would fail and be retried. */
  fun canReceiveEmail(username: String) =
    EMAIL_VALIDATOR.isValid(username, null) && StringUtils.isAsciiPrintable(username)

  fun findTemporaryFailure(e: Throwable): Throwable? {
    val causes = ExceptionUtils.getThrowableList(e)
    val messageFailures =
      causes
        .filterIsInstance<MailSendException>()
        .flatMap { it.messageExceptions.toList() }
        .flatMap { ExceptionUtils.getThrowableList(it) }
    return (causes + messageFailures).firstOrNull { smtpReplyCode(it) in SMTP_TRANSIENT_FAILURE_CODES }
  }

  fun failureOutcome(e: Throwable): EmailOutcome {
    if (findTemporaryFailure(e) != null) return EmailOutcome.THROTTLED
    return EmailOutcome.FAILED
  }

  private fun smtpReplyCode(e: Throwable): Int? =
    when (e) {
      is SMTPSendFailedException -> e.returnCode
      is SMTPAddressFailedException -> e.returnCode
      else -> null
    }

  const val MISSING_FRONTEND_URL = "tolgee.front-end-url is not set, so notification emails cannot link to Tolgee"
}
