package io.tolgee.controllers.internal

import io.tolgee.AbstractSpringTest
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.component.CurrentDateProvider
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.summary.SummaryScheduleService
import io.tolgee.service.notification.summary.SummaryScheduler
import io.tolgee.service.notification.work.NotificationPendingRepository
import io.tolgee.service.notification.work.NotificationWorkRunner
import io.tolgee.service.notification.work.WorkNotificationActivityService
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Instant
import java.util.Date

class NotificationsTestControllerTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData
  private lateinit var controller: NotificationsTestController

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var workNotificationActivityService: WorkNotificationActivityService

  @Autowired
  lateinit var summaryScheduler: SummaryScheduler

  @Autowired
  lateinit var summaryScheduleService: SummaryScheduleService

  @Autowired
  lateinit var dateProvider: CurrentDateProvider

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var notificationPendingRepository: NotificationPendingRepository

  @Autowired
  lateinit var notificationWorkRunner: NotificationWorkRunner

  @BeforeEach
  fun setup() {
    batchJobConcurrentLauncher.pause = true
    controller =
      NotificationsTestController(
        workNotificationActivityService,
        summaryScheduler,
        summaryScheduleService,
        dateProvider,
        userAccountService,
        notificationPendingRepository,
        notificationWorkRunner,
      )
    testData = WorkNotificationsTestData()
    testData.addWorkNotification(testData.eva, NotificationType.NEW_KEYS, Date())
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
    dateProvider.forcedDate = null
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `end current notifications closes the open work notifications`() {
    controller.endCurrent(testData.eva.self.id)

    jdbcTemplate
      .queryForObject(
        "select count(*) from notification where user_id = ? and ended_at is null",
        Long::class.java,
        testData.eva.self.id,
      ).assert
      .isEqualTo(0L)
  }

  @Test
  fun `process now counts due work at once, also with a frozen test clock`() {
    dateProvider.forcedDate = Date.from(Instant.parse("2026-12-09T10:00:00Z"))
    jdbcTemplate.update(
      "insert into notification_pending_item (project_id, type, item_id, key_id, language_id, author_id, " +
        "recheck_after, created_at) values (?, 'NEW_KEYS', ?, ?, 0, ?, ?, ?)",
      testData.project.id,
      testData.cartPay.self.id,
      testData.cartPay.self.id,
      testData.anna.id,
      Timestamp(dateProvider.date.time),
      Timestamp(dateProvider.date.time),
    )

    controller.processNow()

    jdbcTemplate
      .queryForObject(
        "select count(*) from notification_pending_item where project_id = ?",
        Long::class.java,
        testData.project.id,
      ).assert
      .isEqualTo(0L)
    jdbcTemplate
      .queryForObject(
        "select number from notification where user_id = ? and type = 'NEW_KEYS' and ended_at is null",
        Int::class.java,
        testData.eva.self.id,
      ).assert
      .isEqualTo(2)
  }

  @Test
  fun `jump to next summary moves the clock to the user's next summary time and sends it`() {
    dateProvider.forcedDate = Date.from(Instant.parse("2026-12-09T10:00:00Z"))
    executeInNewTransaction {
      userPreferencesService.setTimeZone("Europe/Prague", onlyIfEmpty = false, userAccount = testData.anna)
    }
    jdbcTemplate.update(
      "insert into notification_summary_counter (user_id, project_id, type, number, since) values (?, ?, 'NEW_KEYS', 2, ?)",
      testData.anna.id,
      testData.project.id,
      Timestamp(dateProvider.date.time),
    )

    controller.jumpToNextSummary(testData.anna.id)

    dateProvider.date.assert.isEqualTo(Date.from(Instant.parse("2026-12-10T07:00:00Z")))

    jdbcTemplate
      .queryForList(
        "select (t ->> 'userId')::bigint from tolgee_batch_job j, jsonb_array_elements(j.target) t " +
          "where j.type = 'NOTIFICATION_EMAIL'",
        Long::class.java,
      ).assert
      .containsExactly(testData.anna.id)
  }
}
