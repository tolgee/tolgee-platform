package io.tolgee.service.notification.summary

import io.tolgee.AbstractSpringTest
import io.tolgee.batch.BatchJobChunkExecutionQueue
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.work.WorkNotificationWriter
import io.tolgee.service.notification.work.WorkRun
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Instant
import java.util.Date

class SummarySchedulerTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var summaryScheduler: SummaryScheduler

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var batchJobChunkExecutionQueue: BatchJobChunkExecutionQueue

  @Autowired
  lateinit var workNotificationWriter: WorkNotificationWriter

  @BeforeEach
  fun setup() {
    batchJobConcurrentLauncher.pause = true
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    batchJobChunkExecutionQueue.clear()
    jdbcTemplate.update(
      "delete from tolgee_batch_job_chunk_execution where batch_job_id in " +
        "(select id from tolgee_batch_job where type = 'NOTIFICATION_EMAIL')",
    )
    jdbcTemplate.update("delete from tolgee_batch_job where type = 'NOTIFICATION_EMAIL'")
    batchJobConcurrentLauncher.pause = false
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a user with a counter and no next time gets it calculated, then the summary at the next 8 00 UTC`() {
    counter(testData.anna.id, 3)
    at("2027-03-01T07:00:00Z")
    summaryScheduler.startDueSummaries()
    nextSummaryAt(testData.anna.id).assert.isEqualTo(Instant.parse("2027-03-01T08:00:00Z"))
    emailJobTargets().assert.isEmpty()

    at("2027-03-01T08:00:30Z")
    summaryScheduler.startDueSummaries()
    emailJobTargets().assert.containsExactly(testData.anna.id)
    nextSummaryAt(testData.anna.id).assert.isEqualTo(Instant.parse("2027-03-02T08:00:00Z"))

    summaryScheduler.startDueSummaries()
    emailJobTargets().assert.containsExactly(testData.anna.id)
  }

  @Test
  fun `a person with nothing for a week gets the summary at their next time, not at once`() {
    counter(testData.anna.id, 3)
    setNextSummaryAt(testData.anna.id, "2027-02-22T08:00:00Z")
    at("2027-03-01T14:37:00Z")

    summaryScheduler.startDueSummaries()

    emailJobTargets().assert.isEmpty()
    nextSummaryAt(testData.anna.id).assert.isEqualTo(Instant.parse("2027-03-02T08:00:00Z"))
  }

  @Test
  fun `an item that arrives after an empty slot waits for the next slot`() {
    setNextSummaryAt(testData.anna.id, "2027-03-01T08:00:00Z")
    at("2027-03-01T08:40:00Z")
    val run = WorkRun(testData.project.id, Date.from(Instant.parse("2027-03-01T08:40:00Z")))
    run.addSummary(testData.anna.id, NotificationType.NEW_KEYS, null)
    executeInNewTransaction { workNotificationWriter.write(run) }

    summaryScheduler.startDueSummaries()

    emailJobTargets().assert.isEmpty()
    nextSummaryAt(testData.anna.id).assert.isEqualTo(Instant.parse("2027-03-02T08:00:00Z"))
  }

  @Test
  fun `new work after a slot where work was already waiting keeps that slot`() {
    counter(testData.anna.id, 3)
    setNextSummaryAt(testData.anna.id, "2027-03-01T08:00:00Z")
    at("2027-03-01T08:00:20Z")
    val run = WorkRun(testData.project.id, Date.from(Instant.parse("2027-03-01T08:00:20Z")))
    run.addSummary(testData.anna.id, NotificationType.NEW_KEYS, null)
    executeInNewTransaction { workNotificationWriter.write(run) }

    summaryScheduler.startDueSummaries()

    emailJobTargets().assert.containsExactly(testData.anna.id)
    nextSummaryAt(testData.anna.id).assert.isEqualTo(Instant.parse("2027-03-02T08:00:00Z"))
  }

  @Test
  fun `people with no counter are not touched`() {
    counter(testData.anna.id, 0)
    at("2027-03-01T08:00:30Z")

    summaryScheduler.startDueSummaries()

    emailJobTargets().assert.isEmpty()
    nextSummaryAt(testData.anna.id).assert.isNull()
    nextSummaryAt(testData.tom.self.id).assert.isNull()
  }

  @Test
  fun `every due person is handled in one check, over several pages`() {
    summaryScheduler.pageSize = 1
    listOf(testData.anna.id, testData.tom.self.id).forEach {
      counter(it, 1)
      setNextSummaryAt(it, "2027-03-01T08:00:00Z")
    }
    at("2027-03-01T08:00:30Z")

    summaryScheduler.startDueSummaries()

    emailJobTargets().assert.containsExactlyInAnyOrder(testData.anna.id, testData.tom.self.id)
    summaryScheduler.pageSize = SummaryScheduler.PAGE_SIZE
  }

  private fun at(iso: String) = setForcedDate(Date.from(Instant.parse(iso)))

  private fun counter(
    userId: Long,
    number: Int,
  ) {
    jdbcTemplate.update(
      "insert into notification_summary_counter (user_id, project_id, type, number, since) values (?, ?, 'NEW_KEYS', ?, ?)",
      userId,
      testData.project.id,
      number,
      Timestamp.from(Instant.parse("2027-02-01T00:00:00Z")),
    )
  }

  private fun setNextSummaryAt(
    userId: Long,
    iso: String,
  ) {
    jdbcTemplate.update(
      "update user_account set next_summary_at = ? where id = ?",
      Timestamp.from(Instant.parse(iso)),
      userId,
    )
  }

  private fun nextSummaryAt(userId: Long): Instant? =
    jdbcTemplate
      .queryForObject("select next_summary_at from user_account where id = ?", Timestamp::class.java, userId)
      ?.toInstant()

  private fun emailJobTargets(): List<Long?> =
    jdbcTemplate
      .queryForList(
        "select (t ->> 'userId')::bigint from tolgee_batch_job j, jsonb_array_elements(j.target) t " +
          "where j.type = 'NOTIFICATION_EMAIL'",
        Long::class.java,
      )
}
