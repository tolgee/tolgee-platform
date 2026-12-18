package io.tolgee.service.notification.comment

import io.tolgee.AbstractSpringTest
import io.tolgee.activity.data.ActivityType
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.component.ActivityHolderProvider
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.security.ProjectHolder
import io.tolgee.testing.ContextRecreatingTest
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.context.SecurityContextHolder

@ContextRecreatingTest
@SpringBootTest(properties = ["tolgee.cache.enabled=true"])
class MentionEmailLimitsTest : AbstractSpringTest() {
  private lateinit var testData: CommentMentionsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var activityHolderProvider: ActivityHolderProvider

  @Autowired
  lateinit var projectHolder: ProjectHolder

  @BeforeEach
  fun setup() {
    batchJobConcurrentLauncher.pause = true
    testData = CommentMentionsTestData(true)
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    tolgeeProperties.notifications.mentionEmailsPerAuthorPerHour = 50
    tolgeeProperties.notifications.mentionEmailsPerRecipientPerHour = 20
    jdbcTemplate.update(
      "delete from tolgee_batch_job_chunk_execution where batch_job_id in " +
        "(select id from tolgee_batch_job where type = 'NOTIFICATION_EMAIL')",
    )
    jdbcTemplate.update("delete from tolgee_batch_job where type = 'NOTIFICATION_EMAIL'")
    batchJobConcurrentLauncher.pause = false
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `mention emails stop at the author limit and the bell notifications stay`() {
    tolgeeProperties.notifications.mentionEmailsPerAuthorPerHour = 1
    comment(testData.user, "${mention(testData.tom.self)} and ${mention(testData.vera.self)}, hello")

    notifiedUserIds().assert.containsExactlyInAnyOrder(testData.tom.self.id, testData.vera.self.id)
    emailUserIds().assert.hasSize(1)
  }

  @Test
  fun `a limit of zero sends no mention email`() {
    tolgeeProperties.notifications.mentionEmailsPerAuthorPerHour = 0
    comment(testData.user, "${mention(testData.tom.self)} hello")

    notifiedUserIds().assert.containsExactly(testData.tom.self.id)
    emailUserIds().assert.isEmpty()
  }

  @Test
  fun `mention emails stop at the recipient limit`() {
    tolgeeProperties.notifications.mentionEmailsPerRecipientPerHour = 1
    comment(testData.user, "${mention(testData.tom.self)} hello")
    comment(testData.vera.self, "${mention(testData.tom.self)} hello again")

    notifiedUserIds().filter { it == testData.tom.self.id }.assert.hasSize(2)
    emailUserIds().filter { it == testData.tom.self.id }.assert.hasSize(1)
  }

  private fun mention(user: UserAccount) = "@[user:${user.id}]"

  private fun comment(
    author: UserAccount,
    text: String,
  ) {
    SecurityContextHolder.clearContext()
    executeInNewTransaction {
      projectHolder.project = ProjectDto.fromEntity(testData.project)
      val activityHolder = activityHolderProvider.getActivityHolder()
      activityHolder.activity = ActivityType.TRANSLATION_COMMENT_ADD
      activityHolder.activityRevision.authorId = author.id
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService
        .create(TranslationCommentDto(text, TranslationCommentState.NEEDS_RESOLUTION), translation, author)
    }
  }

  private fun notifiedUserIds(): List<Long?> =
    jdbcTemplate.queryForList(
      "select user_id from notification where project_id = ? and type = 'COMMENT_MENTION'",
      Long::class.java,
      testData.project.id,
    )

  private fun emailUserIds(): List<Long?> =
    jdbcTemplate.queryForList(
      "select (t ->> 'userId')::bigint from tolgee_batch_job j, jsonb_array_elements(j.target) t " +
        "where j.type = 'NOTIFICATION_EMAIL'",
      Long::class.java,
    )
}
