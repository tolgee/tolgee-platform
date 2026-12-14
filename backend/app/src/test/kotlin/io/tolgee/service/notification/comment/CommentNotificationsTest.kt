package io.tolgee.service.notification.comment

import io.tolgee.AbstractSpringTest
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.notification.ProjectNotificationRule
import io.tolgee.service.notification.summary.SummaryScheduleService
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate

class CommentNotificationsTest : AbstractSpringTest() {
  private lateinit var testData: CommentMentionsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var notificationSettingsService: NotificationSettingsService

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var summaryScheduleService: SummaryScheduleService

  private fun save(
    isPublic: Boolean = true,
    build: CommentMentionsTestData.() -> Unit = {},
  ) {
    batchJobConcurrentLauncher.pause = true
    testData = CommentMentionsTestData(isPublic)
    testData.build()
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
  fun `mention notifies the mentioned person`() {
    save()
    val commentId = comment(testData.user, "${mention(testData.tom.self)} is this formal enough?")

    notifications().assert.containsExactly(Row(testData.tom.self.id, "COMMENT_MENTION", testData.user.id, commentId))
    emailTargets().assert.containsExactly(EmailTarget(testData.tom.self.id, commentId, "COMMENT_MENTION"))
  }

  @Test
  fun `reply notifies thread participants`() {
    save()
    comment(testData.tom.self, "Looks fine, ${mention(testData.vera.self)} can you check?")
    clearNotifications()

    val reply = comment(testData.user, "Thanks!")

    notifications().assert.containsExactlyInAnyOrder(
      Row(testData.tom.self.id, "COMMENT_REPLY", testData.user.id, reply),
      Row(testData.vera.self.id, "COMMENT_REPLY", testData.user.id, reply),
    )
  }

  @Test
  fun `mentioned person without access gets nothing`() {
    save(isPublic = false)
    comment(testData.user, "${mention(testData.zed.self)} and ${mention(testData.clara.self)}, hello")

    mentionNotifications().assert.isEmpty()
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `email off sends no email`() {
    save()
    executeInNewTransaction {
      notificationSettingsService.save(
        testData.tom.self,
        NotificationTypeGroup.MENTIONS,
        NotificationChannel.EMAIL,
        false,
      )
    }
    comment(testData.user, "${mention(testData.tom.self)} hello")

    notifications().map { it.userId }.assert.containsExactly(testData.tom.self.id)
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `in a private project a viewer of another language and a disabled participant get nothing`() {
    lateinit var lena: UserAccount
    save(isPublic = false) {
      lena = addGermanOnlyViewer().self
      addDisabledThreadParticipant()
    }
    comment(testData.user, "${mention(lena)} yes, it is final")

    mentionNotifications().assert.isEmpty()
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `a mention added by an edit notifies only the new person`() {
    save()
    comment(testData.tom.self, "First")
    val commentId = comment(testData.user, "Hello")
    clearNotifications()

    executeInNewTransaction {
      val entity = translationCommentService.find(commentId)!!
      translationCommentService.update(
        TranslationCommentDto("Hello ${mention(testData.vera.self)}", TranslationCommentState.NEEDS_RESOLUTION),
        entity,
      )
    }

    notifications().assert.containsExactly(Row(testData.vera.self.id, "COMMENT_MENTION", testData.user.id, commentId))
  }

  @Test
  fun `project mute`() {
    save()
    executeInNewTransaction {
      notificationSettingsService.saveProjectSetting(
        testData.tom.self,
        testData.project,
        ProjectNotificationRule(muted = true, languageIds = null, overrides = emptyMap()),
      )
    }
    comment(testData.user, "${mention(testData.tom.self)} hello")

    notifications().assert.isEmpty()
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `participant also mentioned gets one`() {
    save()
    comment(testData.tom.self, "First")
    clearNotifications()

    val commentId = comment(testData.user, "${mention(testData.tom.self)} again")

    notifications().assert.containsExactly(Row(testData.tom.self.id, "COMMENT_MENTION", testData.user.id, commentId))
    emailTargets().assert.containsExactly(EmailTarget(testData.tom.self.id, commentId, "COMMENT_MENTION"))
  }

  @Test
  fun `comments off still notifies a mention`() {
    save()
    switchOff(testData.tom.self, NotificationTypeGroup.COMMENTS)

    val commentId = comment(testData.user, "${mention(testData.tom.self)} can you check?")

    notifications().assert.containsExactly(Row(testData.tom.self.id, "COMMENT_MENTION", testData.user.id, commentId))
    emailTargets().assert.containsExactly(EmailTarget(testData.tom.self.id, commentId, "COMMENT_MENTION"))
  }

  @Test
  fun `comments off still notifies a reply`() {
    save()
    comment(testData.tom.self, "First")
    switchOff(testData.tom.self, NotificationTypeGroup.COMMENTS)
    clearNotifications()

    val reply = comment(testData.user, "Thanks!")

    notifications().assert.containsExactly(Row(testData.tom.self.id, "COMMENT_REPLY", testData.user.id, reply))
    emailTargets().assert.containsExactly(EmailTarget(testData.tom.self.id, reply, "COMMENT_REPLY"))
  }

  @Test
  fun `a comment counts for the summary of the translators of its language, with no bell row or instant email`() {
    lateinit var gerd: UserAccount
    save { gerd = addGermanTranslator().self }
    listOf(testData.tom.self, gerd, testData.vera.self).forEach { summary(it, SummaryFrequency.DAILY, true) }

    comment(testData.user, "Is this formal enough?")

    summaryCounters().assert.containsExactly(testData.tom.self.id to 1)
    notifications().assert.isEmpty()
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `plain comments are counted for the summary`() {
    save()
    summary(testData.tom.self, SummaryFrequency.DAILY, commentEmails = true)

    comment(testData.user, "Is this formal enough?")
    comment(testData.user, "And this?")

    summaryCounters().assert.containsExactly(testData.tom.self.id to 2)
  }

  @Test
  fun `plain comments are not counted without comment emails`() {
    save()
    summary(testData.tom.self, SummaryFrequency.DAILY, commentEmails = false)

    comment(testData.user, "Is this formal enough?")

    summaryCounters().assert.isEmpty()
  }

  @Test
  fun `a comment after an empty summary slot waits for the next slot`() {
    save()
    summary(testData.tom.self, SummaryFrequency.DAILY, commentEmails = true)
    jdbcTemplate.update(
      "update user_account set next_summary_at = ? where id = ?",
      java.sql.Timestamp(currentDateProvider.date.time - 40 * 60 * 1000),
      testData.tom.self.id,
    )

    comment(testData.user, "Is this formal enough?")

    jdbcTemplate
      .queryForObject(
        "select next_summary_at from user_account where id = ?",
        java.sql.Timestamp::class.java,
        testData.tom.self.id,
      ).assert
      .isNull()
  }

  @Test
  fun `comments off stops plain comments`() {
    save()
    summary(testData.tom.self, SummaryFrequency.DAILY, commentEmails = true)
    switchOff(testData.tom.self, NotificationTypeGroup.COMMENTS)

    comment(testData.user, "Is this formal enough?")

    summaryCounters().assert.isEmpty()
    notifications().assert.isEmpty()
  }

  @Test
  fun `the project language setting narrows plain comments`() {
    save { addGermanTranslator() }
    summary(testData.tom.self, SummaryFrequency.DAILY, commentEmails = true)
    val german =
      testData.projectBuilder
        .getLanguageByTag("de")!!
        .self.id
    executeInNewTransaction {
      notificationSettingsService.saveProjectSetting(
        testData.tom.self,
        testData.project,
        ProjectNotificationRule(languageIds = listOf(german)),
      )
    }

    comment(testData.user, "Is this formal enough?")

    summaryCounters().assert.isEmpty()
  }

  @Test
  fun `mentions off turns a mention into a plain comment for a translator of the language`() {
    save()
    summary(testData.tom.self, SummaryFrequency.DAILY, commentEmails = true)
    switchOff(testData.tom.self, NotificationTypeGroup.MENTIONS)

    comment(testData.user, "${mention(testData.tom.self)} hello")

    summaryCounters().assert.containsExactly(testData.tom.self.id to 1)
    notifications().assert.isEmpty()
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `mentions off sends nothing to a viewer`() {
    save()
    comment(testData.tom.self, "Looks fine, ${mention(testData.vera.self)} can you check?")
    switchOff(testData.vera.self, NotificationTypeGroup.MENTIONS)
    clearNotifications()

    comment(testData.user, "${mention(testData.vera.self)} thanks")

    notifications().map { it.userId }.assert.doesNotContain(testData.vera.self.id)
  }

  @Test
  fun `mentioning yourself sends nothing`() {
    save()
    comment(testData.user, "${mention(testData.user)} note to self")

    mentionNotifications().assert.isEmpty()
    emailTargets().assert.isEmpty()
  }

  @Test
  fun `community contributor in a public project gets it`() {
    save()
    val commentId = comment(testData.user, "${mention(testData.clara.self)} thanks for the suggestion")

    mentionNotifications().assert.containsExactly(
      Row(testData.clara.self.id, "COMMENT_MENTION", testData.user.id, commentId),
    )
  }

  @Test
  fun `mention of a deleted user still saves the comment`() {
    save()
    val commentId = comment(testData.user, "@[user:999999999] are you there?")

    jdbcTemplate
      .queryForObject("select count(*) from translation_comment where id = ?", Long::class.java, commentId)
      .assert
      .isEqualTo(1L)
    mentionNotifications().assert.isEmpty()
  }

  private fun mention(user: UserAccount) = "@[user:${user.id}]"

  private fun summary(
    user: UserAccount,
    frequency: SummaryFrequency,
    commentEmails: Boolean,
  ) {
    executeInNewTransaction {
      val entity = userAccountService.get(user.id)
      summaryScheduleService.setFrequency(entity, frequency)
      notificationSettingsService.save(entity, NotificationTypeGroup.COMMENTS, NotificationChannel.EMAIL, commentEmails)
    }
  }

  private fun summaryCounters(): List<Pair<Long, Int>> =
    jdbcTemplate.query(
      "select user_id, number from notification_summary_counter where project_id = ? and type = 'COMMENT_ADDED'",
      { rs, _ -> rs.getLong(1) to rs.getInt(2) },
      testData.project.id,
    )

  private fun switchOff(
    user: UserAccount,
    group: NotificationTypeGroup,
  ) {
    executeInNewTransaction {
      NotificationChannel.entries.forEach { notificationSettingsService.save(user, group, it, false) }
    }
  }

  private fun comment(
    author: UserAccount,
    text: String,
  ): Long =
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService
        .create(TranslationCommentDto(text, TranslationCommentState.NEEDS_RESOLUTION), translation, author)
        .id
    }

  private fun clearNotifications() {
    jdbcTemplate.update("delete from notification where project_id = ?", testData.project.id)
    jdbcTemplate.update(
      "delete from tolgee_batch_job_chunk_execution where batch_job_id in " +
        "(select id from tolgee_batch_job where type = 'NOTIFICATION_EMAIL')",
    )
    jdbcTemplate.update("delete from tolgee_batch_job where type = 'NOTIFICATION_EMAIL'")
  }

  private fun mentionNotifications() = notifications().filter { it.type != "COMMENT_ADDED" }

  private fun notifications(): List<Row> =
    jdbcTemplate.query(
      "select user_id, type, originating_user_id, linked_comment_id from notification where project_id = ?",
      { rs, _ -> Row(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getLong(4)) },
      testData.project.id,
    )

  private fun emailTargets(): List<EmailTarget> =
    jdbcTemplate.query(
      "select (t ->> 'userId')::bigint, (t ->> 'commentId')::bigint, t ->> 'type' " +
        "from tolgee_batch_job j, jsonb_array_elements(j.target) t where j.type = 'NOTIFICATION_EMAIL'",
    ) { rs, _ -> EmailTarget(rs.getLong(1), rs.getLong(2), rs.getString(3)) }

  data class Row(
    val userId: Long,
    val type: String,
    val originatingUserId: Long,
    val commentId: Long,
  )

  data class EmailTarget(
    val userId: Long,
    val commentId: Long,
    val type: String,
  )
}
