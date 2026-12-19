package io.tolgee.service.notification.work

import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.batch.BatchJobChunkExecutionQueue
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.batch.data.BatchJobType
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.time.Duration
import java.util.Date

class NotificationWorkSweeperTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var sweeper: NotificationWorkSweeper

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var batchJobChunkExecutionQueue: BatchJobChunkExecutionQueue

  @Autowired
  lateinit var projectHardDeletingService: ProjectHardDeletingService

  @BeforeEach
  fun setup() {
    batchJobConcurrentLauncher.pause = true
    jdbcTemplate.update("delete from notification_pending_revision")
    setForcedDate(Date(1_800_000_000_000))
    testData = WorkNotificationsTestData()
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    batchJobChunkExecutionQueue.clear()
    batchJobConcurrentLauncher.pause = false
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `40 changes within 30 s start one job`() {
    save()
    repeat(40) {
      change("v$it")
      moveCurrentDate(Duration.ofMillis(500))
    }
    val last = Date(currentDateProvider.date.time - 500)

    setForcedDate(Date(last.time + 29_000))
    sweeper.sweep()
    workJobCount().assert.isEqualTo(0)

    setForcedDate(Date(last.time + 30_000))
    sweeper.sweep()
    workJobCount().assert.isEqualTo(1)

    sweeper.sweep()
    workJobCount().assert.isEqualTo(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change every 10 s still starts the job after 1 min`() {
    save()
    repeat(6) {
      change("v$it")
      sweeper.sweep()
      workJobCount().assert.isEqualTo(0)
      moveCurrentDate(Duration.ofSeconds(10))
    }

    change("v6")
    sweeper.sweep()
    workJobCount().assert.isEqualTo(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `no job starts within 10 min after a failed run`() {
    testData.addFailedHiddenJob(BatchJobType.NOTIFICATION_WORK)
    save()
    val failedAt = currentDateProvider.date
    change("v1")
    moveCurrentDate(Duration.ofMinutes(1))

    sweeper.sweep()
    workJobCount().assert.isEqualTo(0)

    setForcedDate(Date(failedAt.time + Duration.ofMinutes(10).plusSeconds(1).toMillis()))
    sweeper.sweep()
    workJobCount().assert.isEqualTo(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the gauge shows the age of the oldest pending row, and 0 when there is none`() {
    save()
    sweeper.sweep()
    oldestPendingAge().assert.isEqualTo(0.0)

    change("v1")
    moveCurrentDate(Duration.ofSeconds(45))
    sweeper.sweep()
    oldestPendingAge().assert.isEqualTo(45.0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a failed NOTIFICATION_WORK job is not in the current jobs, a failed hidden job of another type is`() {
    testData.addFailedHiddenJob(BatchJobType.NOTIFICATION_WORK)
    testData.addFailedHiddenJob(BatchJobType.AI_REVIEW_DEMOTION)
    save()

    performProjectAuthGet("current-batch-jobs").andIsOk.andAssertThatJson {
      node("_embedded.batchJobs").isArray.hasSize(1)
      node("_embedded.batchJobs[0].type").isEqualTo("AI_REVIEW_DEMOTION")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a hard-deleted project loses its pending rows and starts no job`() {
    save()
    change("v1")
    val projectId = testData.project.id

    executeInNewTransaction { projectHardDeletingService.hardDeleteProject(projectService.get(projectId)) }
    moveCurrentDate(Duration.ofMinutes(5))
    sweeper.sweep()

    jdbcTemplate
      .queryForObject(
        "select count(*) from notification_pending_revision where project_id = ?",
        Int::class.java,
        projectId,
      ).assert
      .isEqualTo(0)
    workJobCount(projectId).assert.isEqualTo(0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the backlog size gauge shows the pending changes`() {
    save()
    projectSupplier = { testData.project }
    change("v1")
    change("v2")

    sweeper.sweep()

    meterRegistry
      .get("tolgee.notifications.pending.revisions")
      .gauge()
      .value()
      .assert
      .isEqualTo(2.0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `moving the test clock back pulls pending times from the future to the new time`() {
    save()
    projectSupplier = { testData.project }
    val now = currentDateProvider.date
    moveCurrentDate(Duration.ofDays(1))
    change("tomorrow")

    setForcedDate(now)

    jdbcTemplate
      .queryForList(
        "select created_at from notification_pending_revision where project_id = ?",
        java.sql.Timestamp::class.java,
        testData.project.id,
      ).map { it!!.time }
      .assert
      .containsExactly(now.time)
  }

  @Test
  fun `moving the test clock back leaves an empty flag wait empty`() {
    save()
    val now = currentDateProvider.date
    val tomorrow = java.sql.Timestamp(now.time + Duration.ofDays(1).toMillis())
    jdbcTemplate.update(
      "insert into notification_pending_item (project_id, type, item_id, key_id, language_id, author_id, " +
        "recheck_after, created_at) values (?, 'NEW_KEYS', ?, ?, 0, ?, ?, ?)",
      testData.project.id,
      testData.cartTotal.self.id,
      testData.cartTotal.self.id,
      testData.anna.id,
      tomorrow,
      tomorrow,
    )

    setForcedDate(now)

    jdbcTemplate
      .queryForObject(
        "select flag_wait_since from notification_pending_item where item_id = ?",
        java.sql.Timestamp::class.java,
        testData.cartTotal.self.id,
      ).assert
      .isNull()
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
  }

  private fun change(text: String) {
    performProjectAuthPut(
      "translations",
      SetTranslationsWithKeyDto(key = "cart.total", translations = mapOf("de" to text)),
    ).andIsOk
  }

  private fun workJobCount(projectId: Long = testData.project.id): Int =
    jdbcTemplate.queryForObject(
      "select count(*) from tolgee_batch_job where project_id = ? and type = 'NOTIFICATION_WORK' and status <> 'FAILED'",
      Int::class.java,
      projectId,
    )!!

  private fun oldestPendingAge(): Double =
    meterRegistry
      .get("tolgee.notifications.pending.oldest.age.seconds")
      .gauge()
      .value()
}
