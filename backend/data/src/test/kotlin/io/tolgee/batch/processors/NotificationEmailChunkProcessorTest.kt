package io.tolgee.batch.processors

import io.tolgee.batch.ChunkItemFailedException
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.constants.Message
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.comment.CommentEmailSender
import io.tolgee.service.notification.summary.SummaryEmailSender
import io.tolgee.testing.assert
import jakarta.mail.SendFailedException
import jakarta.mail.internet.InternetAddress
import org.apache.commons.lang3.exception.ExceptionUtils
import org.assertj.core.api.Assertions.catchThrowable
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException
import org.eclipse.angus.mail.smtp.SMTPSendFailedException
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.mail.MailSendException
import kotlin.coroutines.EmptyCoroutineContext

class NotificationEmailChunkProcessorTest {
  private val summaryEmailSender = mock<SummaryEmailSender>()
  private val commentEmailSender = mock<CommentEmailSender>()
  private val processor = NotificationEmailChunkProcessor(summaryEmailSender, commentEmailSender, mock())

  @Test
  fun `a temporary smtp failure is retried later with a growing random wait`() {
    doThrow(mailFailure(smtpFailure(454))).whenever(summaryEmailSender).send(1L)

    val thrown = processSummaryOf(1L)

    thrown.assert.isInstanceOf(ChunkItemFailedException::class.java)
    thrown as ChunkItemFailedException
    thrown.tolgeeMessage.assert.isEqualTo(Message.EMAIL_SENDING_TEMPORARILY_FAILED)
    thrown.delayInMs.assert.isBetween(1000, 5000)
    thrown.increaseFactor.assert.isEqualTo(2)
    thrown.maxRetries.assert.isEqualTo(8)
  }

  @Test
  fun `all temporary failures share one retry count, apart from permanent smtp failures`() {
    doThrow(mailFailure(smtpFailure(454))).whenever(summaryEmailSender).send(1L)
    doThrow(mailFailure(SendFailedException("Invalid Addresses", recipientRefusal(450))))
      .whenever(summaryEmailSender)
      .send(2L)

    val dataRefusalKey = ExceptionUtils.getRootCause(processSummaryOf(1L)).javaClass
    val recipientRefusalKey = ExceptionUtils.getRootCause(processSummaryOf(2L)).javaClass

    recipientRefusalKey.assert.isEqualTo(dataRefusalKey)
    dataRefusalKey.assert.isNotEqualTo(SMTPSendFailedException::class.java)
  }

  @Test
  fun `the smtp error stays in the stack trace of a temporary failure`() {
    val throttled = smtpFailure(454)
    doThrow(mailFailure(throttled)).whenever(summaryEmailSender).send(1L)

    val suppressed = processSummaryOf(1L).cause!!.suppressed.toList()

    suppressed.assert.containsExactly(throttled)
  }

  @Test
  fun `a temporary smtp failure found in the cause chain is retried later`() {
    doThrow(RuntimeException("wrapped", smtpFailure(454))).whenever(summaryEmailSender).send(1L)

    processSummaryOf(1L).assert.isInstanceOf(ChunkItemFailedException::class.java)
  }

  @Test
  fun `a temporary refusal of the recipient is retried later`() {
    doThrow(mailFailure(SendFailedException("Invalid Addresses", recipientRefusal(450))))
      .whenever(summaryEmailSender)
      .send(1L)

    processSummaryOf(1L).assert.isInstanceOf(ChunkItemFailedException::class.java)
  }

  @Test
  fun `a temporary smtp failure of a comment email is retried later too`() {
    doThrow(mailFailure(smtpFailure(454))).whenever(commentEmailSender).send(any())

    val thrown =
      catchThrowable {
        processor.process(
          mock(),
          listOf(NotificationEmailTarget.comment(1L, 2L, NotificationType.COMMENT_MENTION)),
          EmptyCoroutineContext,
        )
      }

    thrown.assert.isInstanceOf(ChunkItemFailedException::class.java)
  }

  @Test
  fun `a permanent smtp failure keeps the default retries`() {
    val failure = mailFailure(smtpFailure(550))
    doThrow(failure).whenever(summaryEmailSender).send(1L)

    processSummaryOf(1L).assert.isSameAs(failure)
  }

  @Test
  fun `a 500 reply in the cause chain is permanent`() {
    val failure = RuntimeException("wrapped", smtpFailure(500))
    doThrow(failure).whenever(summaryEmailSender).send(1L)

    processSummaryOf(1L).assert.isSameAs(failure)
  }

  private fun processSummaryOf(userId: Long): Throwable =
    catchThrowable { processor.process(mock(), listOf(NotificationEmailTarget.summary(userId)), EmptyCoroutineContext) }

  private fun smtpFailure(code: Int) =
    SMTPSendFailedException("DATA", code, "$code smtp failure", null, null, null, null)

  private fun recipientRefusal(code: Int) =
    SMTPAddressFailedException(InternetAddress("anna@example.com"), "RCPT", code, "$code greylisted")

  private fun mailFailure(messageFailure: Exception) =
    MailSendException(
      mapOf<Any, Exception>("message" to messageFailure),
    )
}
