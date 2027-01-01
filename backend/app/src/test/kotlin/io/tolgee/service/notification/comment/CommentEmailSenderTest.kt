package io.tolgee.service.notification.comment

import com.posthog.server.PostHog
import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.AbstractSpringTest
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.config.TestEmailConfiguration
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.fixtures.EmailTestUtil
import io.tolgee.fixtures.assertPostHogEventReported
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.notifications.NotificationType
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate

@Import(TestEmailConfiguration::class)
class CommentEmailSenderTest : AbstractSpringTest() {
  private lateinit var testData: CommentMentionsTestData

  @Autowired
  lateinit var commentEmailSender: CommentEmailSender

  @Autowired
  lateinit var emailTestUtil: EmailTestUtil

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var postHog: PostHog

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @BeforeEach
  fun setup() {
    batchJobConcurrentLauncher.pause = true
    emailTestUtil.initMocks()
    testData = CommentMentionsTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    jdbcTemplate.update(
      "delete from tolgee_batch_job_chunk_execution where batch_job_id in " +
        "(select id from tolgee_batch_job where type = 'NOTIFICATION_EMAIL')",
    )
    jdbcTemplate.update("delete from tolgee_batch_job where type = 'NOTIFICATION_EMAIL'")
    batchJobConcurrentLauncher.pause = false
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a mention email names the author and the key, shows the text with names and links to the thread`() {
    val tom = testData.tom.self
    val commentId = comment("@[user:${tom.id}] is <this> formal enough? @[user:999999999]")

    commentEmailSender.send(NotificationEmailTarget.comment(tom.id, commentId, NotificationType.COMMENT_MENTION))

    emailTestUtil.verifyEmailSent()
    emailTestUtil.assertEmailTo.isEqualTo(tom.username)
    val content = emailTestUtil.singleEmailContent
    content.assert.contains("<b>Anna Owner</b> mentioned you in a comment on key <b>greeting</b> (English):")
    emailTestUtil.messageArgumentCaptor.firstValue.subject.assert
      .isEqualTo("Anna Owner mentioned you in a comment")
    content.assert.contains("@Tom Novak is &lt;this&gt; formal enough?")
    content.assert.doesNotContain("999999999")
    content.assert.contains(
      "https://dummy-url.com/projects/${testData.project.id}/translations/single" +
        "?id=${testData.greeting.self.id}&amp;languages=en&amp;comments=en",
    )
  }

  @Test
  fun `a stored token of someone outside the project is not shown as a name`() {
    val tom = testData.tom.self
    val commentId = comment("hi")
    jdbcTemplate.update(
      "update translation_comment set text = ? where id = ?",
      "@[user:${testData.zed.self.id}] hi",
      commentId,
    )

    commentEmailSender.send(NotificationEmailTarget.comment(tom.id, commentId, NotificationType.COMMENT_MENTION))

    emailTestUtil.singleEmailContent.assert.doesNotContain("Zed Stranger")
  }

  @Test
  fun `a reply email says it is a reply`() {
    val commentId = comment("Thanks")

    commentEmailSender.send(
      NotificationEmailTarget.comment(testData.tom.self.id, commentId, NotificationType.COMMENT_REPLY),
    )

    emailTestUtil.singleEmailContent.assert.contains("<b>Anna Owner</b> replied in a comment thread on key")
    emailTestUtil.messageArgumentCaptor.firstValue.subject.assert
      .isEqualTo("Anna Owner replied in a comment thread")
  }

  @Test
  fun `without a configured frontend url no email is sent`() {
    val commentId = comment("Thanks")
    val frontEndUrl = tolgeeProperties.frontEndUrl
    tolgeeProperties.frontEndUrl = null
    try {
      commentEmailSender.send(
        NotificationEmailTarget.comment(testData.tom.self.id, commentId, NotificationType.COMMENT_REPLY),
      )
    } finally {
      tolgeeProperties.frontEndUrl = frontEndUrl
    }

    emailTestUtil.verifyTimesEmailSent(0)
  }

  @Test
  fun `the email job sends the mention email`() {
    batchJobConcurrentLauncher.pause = false

    comment("@[user:${testData.tom.self.id}] please check")

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      emailTestUtil.messageArgumentCaptor.allValues
        .single()
        .subject
        .assert
        .isEqualTo("Anna Owner mentioned you in a comment")
    }
    emailTestUtil.assertEmailTo.isEqualTo(testData.tom.self.username)
  }

  @Test
  fun `a user whose username is not an email address gets no email`() {
    val tom = testData.tom.self
    jdbcTemplate.update("update user_account set username = 'tom' where id = ?", tom.id)
    val commentId = comment("@[user:${tom.id}] hi")

    commentEmailSender.send(NotificationEmailTarget.comment(tom.id, commentId, NotificationType.COMMENT_MENTION))

    emailTestUtil.verifyTimesEmailSent(0)
  }

  @Test
  fun `an email to a non-ASCII address is counted as skipped, not as sent`() {
    val tom = testData.tom.self
    tom.username = "łukasz@example.com"
    jdbcTemplate.update("update user_account set username = ? where id = ?", tom.username, tom.id)
    val before = counterCount("tolgee.notifications.email", "kind", "COMMENT_MENTION", "outcome", "skipped")
    val commentId = comment("@[user:${tom.id}] hi")

    commentEmailSender.send(NotificationEmailTarget.comment(tom.id, commentId, NotificationType.COMMENT_MENTION))

    emailTestUtil.verifyTimesEmailSent(0)
    counterCount("tolgee.notifications.email", "kind", "COMMENT_MENTION", "outcome", "skipped")
      .assert
      .isEqualTo(before + 1)
  }

  @Test
  fun `a sent mention email is reported, counted and its link says it came from an email`() {
    val tom = testData.tom.self
    val before = counterCount("tolgee.notifications.email", "kind", "COMMENT_MENTION", "outcome", "sent")
    val commentId = comment("@[user:${tom.id}] hi")

    commentEmailSender.send(NotificationEmailTarget.comment(tom.id, commentId, NotificationType.COMMENT_MENTION))

    emailTestUtil.singleEmailContent.assert.contains("notificationSource=email&amp;notificationType=COMMENT_MENTION")
    assertPostHogEventReported(postHog, "NOTIFICATION_EMAIL_SENT") {
      it["emailKind"].assert.isEqualTo("COMMENT_MENTION")
      it["notificationTypes"].assert.isEqualTo(listOf("COMMENT_MENTION"))
    }
    counterCount("tolgee.notifications.email", "kind", "COMMENT_MENTION", "outcome", "sent")
      .assert
      .isEqualTo(before + 1)
  }

  @Test
  fun `a deleted comment sends nothing`() {
    val commentId = comment("Thanks")
    jdbcTemplate.update("delete from translation_comment where id = ?", commentId)

    commentEmailSender.send(
      NotificationEmailTarget.comment(testData.tom.self.id, commentId, NotificationType.COMMENT_REPLY),
    )

    emailTestUtil.verifyTimesEmailSent(0)
  }

  private fun comment(text: String): Long =
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService
        .create(TranslationCommentDto(text, TranslationCommentState.NEEDS_RESOLUTION), translation, testData.user)
        .id
    }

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
