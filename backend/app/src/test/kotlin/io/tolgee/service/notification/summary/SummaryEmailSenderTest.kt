package io.tolgee.service.notification.summary

import com.posthog.server.PostHog
import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.AbstractSpringTest
import io.tolgee.batch.BatchJobService
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.NotificationEmailRequest
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.config.TestEmailConfiguration
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.fixtures.EmailTestUtil
import io.tolgee.fixtures.assertPostHogEventReported
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.notification.work.NotificationWorkRunner
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import jakarta.mail.internet.MimeMessage
import org.eclipse.angus.mail.smtp.SMTPSendFailedException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mail.MailSendException
import java.sql.Timestamp
import java.time.Duration
import java.time.Instant
import java.util.Date
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

@Import(TestEmailConfiguration::class)
class SummaryEmailSenderTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var batchJobService: BatchJobService

  @Autowired
  lateinit var postHog: PostHog

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  @Autowired
  lateinit var summaryEmailSender: SummaryEmailSender

  @Autowired
  lateinit var emailTestUtil: EmailTestUtil

  @Autowired
  lateinit var runner: NotificationWorkRunner

  @Autowired
  lateinit var notificationSettingsService: NotificationSettingsService

  @Autowired
  lateinit var summaryUnsubscribeService: SummaryUnsubscribeService

  private val readAt = Instant.parse("2027-03-01T08:00:30Z")

  @BeforeEach
  fun setup() {
    emailTestUtil.initMocks()
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    setForcedDate(Date.from(readAt))
  }

  @AfterEach
  fun cleanup() {
    jdbcTemplate.update(
      "delete from tolgee_batch_job_chunk_execution where batch_job_id in " +
        "(select id from tolgee_batch_job where type = 'NOTIFICATION_EMAIL')",
    )
    jdbcTemplate.update("delete from tolgee_batch_job where type = 'NOTIFICATION_EMAIL'")
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a user whose username is not an email address gets no summary`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    jdbcTemplate.update("update user_account set username = 'admin' where id = ?", testData.anna.id)

    send(testData.anna.id)

    emailTestUtil.verifyTimesEmailSent(0)
  }

  @Test
  fun `a sent summary is reported, counted and its links say they came from an email`() {
    val before = counterCount("tolgee.notifications.email", "kind", "SUMMARY", "outcome", "sent")
    counter(testData.anna.id, "NEW_KEYS", 3)
    counter(testData.anna.id, "TRANSLATIONS_TO_CHECK", 2)

    send(testData.anna.id)

    emailTo(testData.anna.username).assert.contains("notificationSource=email&amp;notificationType=NEW_KEYS")
    assertPostHogEventReported(postHog, "NOTIFICATION_EMAIL_SENT") {
      it["emailKind"].assert.isEqualTo("SUMMARY")
      it["frequency"].assert.isEqualTo("DAILY")
      it["notificationTypes"].assert.isEqualTo(listOf("NEW_KEYS", "TRANSLATIONS_TO_CHECK"))
    }
    counterCount("tolgee.notifications.email", "kind", "SUMMARY", "outcome", "sent").assert.isEqualTo(before + 1)
  }

  @Test
  fun `a summary has one-click unsubscribe headers whose link stops this person's summary`() {
    counter(testData.anna.id, "NEW_KEYS", 3)

    send(testData.anna.id)

    val email = emailTestUtil.findEmail(testData.anna.username)!!
    email.getHeader("List-Unsubscribe-Post")[0].assert.isEqualTo("List-Unsubscribe=One-Click")
    val link = email.getHeader("List-Unsubscribe")[0]
    link.assert.contains("/api/public/notifications/summary-unsubscribe?token=")
    summaryUnsubscribeService.unsubscribe(
      link.substringAfter("token=").removeSuffix(">"),
      reason = null,
      otherText = null,
    )
    userAccountService
      .get(testData.anna.id)
      .summaryFrequency.assert
      .isEqualTo(SummaryFrequency.OFF)
  }

  @Test
  fun `the summary text has an unsubscribe link to the page that stops this person's summary`() {
    counter(testData.anna.id, "NEW_KEYS", 3)

    send(testData.anna.id)

    val link = Regex("""href="([^"]*/unsubscribe/summary\?token=[^"]+)"""").find(emailTo(testData.anna.username))
    link.assert.isNotNull
    summaryUnsubscribeService.unsubscribe(
      link!!.groupValues[1].substringAfter("token="),
      reason = null,
      otherText = null,
    )
    userAccountService
      .get(testData.anna.id)
      .summaryFrequency.assert
      .isEqualTo(SummaryFrequency.OFF)
  }

  @Test
  fun `the unsubscribe link uses the back-end url when it is set`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    val previous = tolgeeProperties.backEndUrl
    tolgeeProperties.backEndUrl = "https://api.example.com"
    try {
      send(testData.anna.id)
    } finally {
      tolgeeProperties.backEndUrl = previous
    }

    emailTestUtil
      .findEmail(testData.anna.username)!!
      .getHeader("List-Unsubscribe")[0]
      .assert
      .startsWith("<https://api.example.com/api/public/notifications/summary-unsubscribe?token=")
  }

  @Test
  fun `a line with only one reason shows the reason without a number`() {
    counter(testData.anna.id, "TRANSLATIONS_TO_CHECK", 6, """{"OUTDATED": 6}""")

    send(testData.anna.id)

    val anna = emailTo(testData.anna.username)
    anna.assert.contains("6 strings to check")
    anna.assert.contains("outdated")
    anna.assert.doesNotContain("6 outdated")
  }

  @Test
  fun `a reason that covers only part of the line keeps its number`() {
    counter(testData.anna.id, "TRANSLATIONS_TO_CHECK", 14, """{"OUTDATED": 6}""")

    send(testData.anna.id)

    emailTo(testData.anna.username).assert.contains("6 outdated")
  }

  @Test
  fun `the summary includes only people who turned the email on`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    counter(testData.anna.id, "TRANSLATIONS_TO_CHECK", 14, """{"OUTDATED": 6, "QA_ISSUE": 8}""")
    counter(testData.tom.self.id, "TRANSLATIONS_TO_CHECK", 2)
    counter(testData.eva.self.id, "TRANSLATIONS_TO_CHECK", 4)
    emailOn(testData.eva.self)

    send(testData.anna.id)
    send(testData.tom.self.id)
    send(testData.eva.self.id)

    emailTestUtil.verifyTimesEmailSent(2)
    val anna = emailTo(testData.anna.username)
    anna.assert.contains(testData.project.name)
    anna.assert.contains("3 new keys")
    anna.assert.contains("14 strings to check")
    anna.assert.contains("6 outdated")
    anna.assert.contains("8 QA issues")
    anna.assert.contains("https://dummy-url.com/projects/${testData.project.id}/translations?")
    anna.assert.contains("summaryFrom=")
    anna.assert.contains("languages=en&amp;")
    anna.assert.contains("summaryType=TRANSLATIONS_TO_CHECK")
    anna.assert.doesNotContain("filters=")
    emailTo(testData.eva.self.username).assert.contains("4 strings to check")
    numbersOf(testData.anna.id).assert.containsExactly(0, 0)
    sinceOf(testData.anna.id).assert.containsOnly(readAt)
    numbersOf(testData.tom.self.id).assert.isEmpty()
  }

  @Test
  fun `the summary counts new comments and links to the commented keys`() {
    counter(testData.anna.id, "COMMENT_ADDED", 4)

    send(testData.anna.id)

    val anna = emailTo(testData.anna.username)
    anna.assert.contains("4 new comments")
    anna.assert.contains("summaryType=COMMENT_ADDED")
    numbersOf(testData.anna.id).assert.containsExactly(0)
  }

  @Test
  fun `a soft-deleted project sends no summary and loses its counters`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    executeInNewTransaction { projectService.softDeleteAllInOrganization(testData.project.organizationOwner.id) }

    send(testData.anna.id)

    emailTestUtil.verifyTimesEmailSent(0)
    numbersOf(testData.anna.id).assert.isEmpty()
  }

  @Test
  fun `an empty summary is not sent`() {
    counter(testData.anna.id, "NEW_KEYS", 0)

    send(testData.anna.id)

    emailTestUtil.verifyTimesEmailSent(0)
  }

  @Test
  fun `counters of a project that left the summary are deleted and don't come back`() {
    counter(testData.tom.self.id, "TRANSLATIONS_TO_CHECK", 2)
    send(testData.tom.self.id)
    numbersOf(testData.tom.self.id).assert.isEmpty()

    newKeyByJana()
    executeInNewTransaction { runner.run(testData.project.id) }

    numbersOf(testData.tom.self.id).assert.isEmpty()
    numbersOf(testData.anna.id).assert.containsExactly(1)
  }

  @Test
  fun `a retry does not reset twice`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    doThrow(MailSendException("down")).whenever(emailTestUtil.javaMailSender).send(any<MimeMessage>())
    assertThrows<MailSendException> { send(testData.anna.id) }
    numbersOf(testData.anna.id).assert.containsExactly(3)

    emailTestUtil.initMocks()
    send(testData.anna.id)
    send(testData.anna.id)

    emailTestUtil.verifyTimesEmailSent(1)
    numbersOf(testData.anna.id).assert.containsExactly(0)
  }

  @Test
  fun `a summary the smtp server refuses for now counts as throttled, not failed`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    refuseEmailsWithThrottling()
    val failedBefore = summaryEmailCount("failed")
    val throttledBefore = summaryEmailCount("throttled")

    assertThrows<MailSendException> { send(testData.anna.id) }

    summaryEmailCount("failed").assert.isEqualTo(failedBefore)
    summaryEmailCount("throttled").assert.isEqualTo(throttledBefore + 1)
  }

  @Test
  fun `a summary the smtp server refuses for good counts as failed`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    doThrow(MailSendException("down")).whenever(emailTestUtil.javaMailSender).send(any<MimeMessage>())
    val failedBefore = summaryEmailCount("failed")
    val throttledBefore = summaryEmailCount("throttled")

    assertThrows<MailSendException> { send(testData.anna.id) }

    summaryEmailCount("failed").assert.isEqualTo(failedBefore + 1)
    summaryEmailCount("throttled").assert.isEqualTo(throttledBefore)
  }

  @Test
  fun `a summary the smtp server refuses for now is sent by a later retry of the job`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    refuseEmailsWithThrottling()
    val throttledBefore = summaryEmailCount("throttled")

    executeInNewTransaction {
      batchJobService.startJob(
        request = NotificationEmailRequest(listOf(NotificationEmailTarget.summary(testData.anna.id))),
        type = BatchJobType.NOTIFICATION_EMAIL,
        isHidden = true,
      )
    }
    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      summaryEmailCount("throttled").assert.isEqualTo(throttledBefore + 1)
    }
    acceptEmailsAgain()

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      moveCurrentDate(Duration.ofMinutes(10))
      emailTo(testData.anna.username).assert.contains("NEW_KEYS")
    }
  }

  @Test
  fun `a count that commits while the email is built stays for the next summary`() {
    counter(testData.anna.id, "NEW_KEYS", 5)
    doAnswer {
      executeInNewTransaction {
        jdbcTemplate.update(
          "update notification_summary_counter set number = number + 2 where user_id = ?",
          testData.anna.id,
        )
      }
    }.whenever(emailTestUtil.javaMailSender).send(any<MimeMessage>())

    send(testData.anna.id)

    numbersOf(testData.anna.id).assert.containsExactly(2)
  }

  @Test
  fun `a counter replaced while the email is built does not go below zero`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    doAnswer {
      executeInNewTransaction {
        jdbcTemplate.update("delete from notification_summary_counter where user_id = ?", testData.anna.id)
        counter(testData.anna.id, "NEW_KEYS", 1)
      }
    }.whenever(emailTestUtil.javaMailSender).send(any<MimeMessage>())

    send(testData.anna.id)

    numbersOf(testData.anna.id).assert.containsExactly(0)
  }

  @Test
  fun `a summary waits until a running work run of the project commits`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    val locked = CountDownLatch(1)
    val release = CountDownLatch(1)
    val run =
      thread {
        executeInNewTransaction {
          jdbcTemplate.queryForObject(
            "select pg_try_advisory_xact_lock(hashtextextended(?, 0))",
            Boolean::class.java,
            "${NotificationWorkRunner.PROJECT_LOCK_PREFIX}${testData.project.id}",
          )
          locked.countDown()
          release.await()
        }
      }
    locked.await()

    val summary = thread { send(testData.anna.id) }
    try {
      summary.join(1000)
      summary.isAlive.assert.isTrue()
      emailTestUtil.verifyTimesEmailSent(0)
    } finally {
      release.countDown()
      run.join(10_000)
      summary.join(10_000)
    }
    emailTestUtil.verifyTimesEmailSent(1)
  }

  @Test
  fun `a notification email job sends the summary and the comment email of its targets`() {
    counter(testData.anna.id, "NEW_KEYS", 3)
    val tom = testData.tom.self
    val commentId =
      executeInNewTransaction {
        translationCommentService
          .create(
            TranslationCommentDto("Is this formal enough?", TranslationCommentState.NEEDS_RESOLUTION),
            translationService.get(testData.project.id, testData.cartTotalDe.self.id),
            testData.anna,
          ).id
      }

    executeInNewTransaction {
      batchJobService.startJob(
        request =
          NotificationEmailRequest(
            listOf(
              NotificationEmailTarget.summary(testData.anna.id),
              NotificationEmailTarget.comment(tom.id, commentId, NotificationType.COMMENT_REPLY),
            ),
          ),
        type = BatchJobType.NOTIFICATION_EMAIL,
        isHidden = true,
      )
    }

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      emailTo(testData.anna.username).assert.contains("NEW_KEYS")
      emailTestUtil.findEmail(tom.username).assert.isNotNull()
    }
  }

  private fun send(userId: Long) = executeInNewTransaction { summaryEmailSender.send(userId) }

  private fun emailTo(username: String): String = emailTestUtil.emailToString(emailTestUtil.findEmail(username)!!)

  private fun counter(
    userId: Long,
    type: String,
    number: Int,
    reasons: String? = null,
  ) {
    jdbcTemplate.update(
      "insert into notification_summary_counter (user_id, project_id, type, number, reason_counts, since) " +
        "values (?, ?, ?, ?, cast(? as jsonb), ?)",
      userId,
      testData.project.id,
      type,
      number,
      reasons,
      Timestamp.from(Instant.parse("2027-02-28T08:00:00Z")),
    )
  }

  private fun emailOn(user: UserAccount) {
    executeInNewTransaction {
      notificationSettingsService.save(
        user,
        NotificationTypeGroup.TRANSLATIONS_TO_CHECK,
        NotificationChannel.EMAIL,
        true,
      )
    }
  }

  private fun newKeyByJana() {
    val now = Timestamp(currentDateProvider.date.time)
    jdbcTemplate.update(
      """
      insert into notification_pending_item
        (project_id, type, item_id, key_id, language_id, cleared, author_id, recheck_after, created_at)
      values (?, 'NEW_KEYS', ?, ?, 0, false, ?, ?, ?)
      """,
      testData.project.id,
      testData.cartEmpty.self.id,
      testData.cartEmpty.self.id,
      testData.jana.self.id,
      now,
      now,
    )
  }

  private fun numbersOf(userId: Long): List<Int?> =
    jdbcTemplate.queryForList(
      "select number from notification_summary_counter where user_id = ? order by type",
      Int::class.java,
      userId,
    )

  private fun sinceOf(userId: Long): List<Instant> =
    jdbcTemplate
      .queryForList("select since from notification_summary_counter where user_id = ?", Timestamp::class.java, userId)
      .map { it!!.toInstant() }

  private fun refuseEmailsWithThrottling() {
    val throttled = SMTPSendFailedException("DATA", 454, "454 Throttling failure", null, null, null, null)
    doThrow(MailSendException(mapOf<Any, Exception>("message" to throttled)))
      .whenever(emailTestUtil.javaMailSender)
      .send(any<MimeMessage>())
  }

  private fun acceptEmailsAgain() = emailTestUtil.initMocks()

  private fun summaryEmailCount(outcome: String) =
    counterCount("tolgee.notifications.email", "kind", "SUMMARY", "outcome", outcome)

  private fun counterCount(
    name: String,
    vararg tags: String,
  ): Double =
    meterRegistry
      .find(name)
      .tags(*tags)
      .counter()
      ?.count() ?: 0.0
}
