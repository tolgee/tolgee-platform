package io.tolgee.service.notification.work

import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import java.time.Duration

class NotificationWorkRunnerTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var runner: NotificationWorkRunner

  @Autowired
  @MockitoSpyBean
  lateinit var expander: NotificationRevisionExpander

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  @Autowired
  lateinit var sweeper: NotificationWorkSweeper

  private val notificationsProperties get() = tolgeeProperties.notifications

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    jdbcTemplate.update(
      "delete from tolgee_batch_job_chunk_execution where batch_job_id in " +
        "(select id from tolgee_batch_job where type = 'NOTIFICATION_WORK')",
    )
    jdbcTemplate.update("delete from tolgee_batch_job where type = 'NOTIFICATION_WORK'")
    clearForcedDate()
    Mockito.reset(expander)
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a busy lock ends the run with no work`() {
    change("v1")
    change("v2")

    executeInNewTransaction {
      entityManager
        .createNativeQuery("select pg_try_advisory_xact_lock(hashtextextended(:key, 0))")
        .setParameter("key", "${NotificationWorkRunner.PROJECT_LOCK_PREFIX}${testData.project.id}")
        .singleResult
      executeInNewTransaction { runner.run(testData.project.id) }
      pendingRevisionIds().assert.hasSize(2)
    }

    executeInNewTransaction { runner.run(testData.project.id) }
    pendingRevisionIds().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a run of a soft-deleted project drops its pending rows`() {
    change("v1")
    executeInNewTransaction { projectService.softDeleteAllInOrganization(testData.project.organizationOwner.id) }

    executeInNewTransaction { runner.run(testData.project.id) }

    pendingRevisionIds().assert.isEmpty()
    pendingItemCount().assert.isEqualTo(0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a pending revision that throws is dropped and the next one is processed`() {
    change("v1")
    change("v2")
    val dropped = droppedCount("revision")
    val failingRevisionId = pendingRevisionIds().minOf { it!! }
    doThrow(IllegalStateException("broken revision")).whenever(expander).expandFreshRevisionsWithinBudget(any(), any())
    doThrow(IllegalStateException("broken revision"))
      .whenever(expander)
      .expandRevisionWithinBudget(argThat { revisionId == failingRevisionId }, any())

    executeInNewTransaction { runner.run(testData.project.id) }

    pendingRevisionIds().assert.isEmpty()
    pendingItemCount().assert.isEqualTo(0L)
    toCheckNotificationCount().assert.isGreaterThan(0L)
    droppedCount("revision").assert.isEqualTo(dropped + 1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `revisions finished before a group error are not expanded again one by one`() {
    change("v1")
    change("v2")
    doAnswer {
      it.callRealMethod()
      throw IllegalStateException("error after the expansion")
    }.whenever(expander).expandFreshRevisionsWithinBudget(any(), any())

    executeInNewTransaction { runner.run(testData.project.id) }

    verify(expander, never()).expandRevisionWithinBudget(any(), any())
    pendingRevisionIds().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an SQL error fails the run's job once and keeps the pending revision`() {
    change("v1")
    doAnswer { jdbcTemplate.execute("select * from no_such_table") }
      .whenever(expander)
      .expandFreshRevisionsWithinBudget(any(), any())
    moveCurrentDate(Duration.ofSeconds(31))

    sweeper.sweep()

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      jdbcTemplate
        .queryForList(
          "select status from tolgee_batch_job where project_id = ? and type = 'NOTIFICATION_WORK'",
          String::class.java,
          testData.project.id,
        ).assert
        .containsExactly("FAILED")
    }
    pendingRevisionIds().assert.hasSize(1)
    jdbcTemplate
      .queryForObject(
        "select count(*) from tolgee_batch_job_chunk_execution e join tolgee_batch_job j on j.id = e.batch_job_id " +
          "where j.project_id = ? and j.type = 'NOTIFICATION_WORK'",
        Long::class.java,
        testData.project.id,
      ).assert
      .isEqualTo(1L)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a run that expands everything in its first unit still processes one due page`() {
    change("v1")
    val budget = notificationsProperties.runBudgetInMs
    notificationsProperties.runBudgetInMs = 0
    try {
      executeInNewTransaction { runner.run(testData.project.id) }
    } finally {
      notificationsProperties.runBudgetInMs = budget
    }

    pendingRevisionIds().assert.isEmpty()
    pendingItemCount().assert.isEqualTo(0L)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an unfinished expansion still counts what it expanded`() {
    change("v1")
    change("v2")
    val budget = notificationsProperties.runBudgetInMs
    val pageSize = notificationsProperties.pageSize
    notificationsProperties.runBudgetInMs = 0
    notificationsProperties.pageSize = 1
    try {
      executeInNewTransaction { runner.run(testData.project.id) }
    } finally {
      notificationsProperties.runBudgetInMs = budget
      notificationsProperties.pageSize = pageSize
    }
    pendingRevisionIds().assert.isNotEmpty()
    pendingItemCount().assert.isEqualTo(0L)
    toCheckNotificationCount().assert.isGreaterThan(0L)

    executeInNewTransaction { runner.run(testData.project.id) }

    pendingRevisionIds().assert.isEmpty()
    pendingItemCount().assert.isEqualTo(0L)
  }

  private fun pendingItemCount(): Long =
    jdbcTemplate.queryForObject(
      "select count(*) from notification_pending_item where project_id = ?",
      Long::class.java,
      testData.project.id,
    )!!

  private fun change(text: String) {
    performProjectAuthPut(
      "translations",
      SetTranslationsWithKeyDto(key = "cart.total", translations = mapOf("de" to text)),
    ).andIsOk
  }

  private fun toCheckNotificationCount(): Long =
    jdbcTemplate.queryForObject(
      "select count(*) from notification where project_id = ? and type = 'TRANSLATIONS_TO_CHECK'",
      Long::class.java,
      testData.project.id,
    )!!

  private fun pendingRevisionIds(): List<Long?> =
    jdbcTemplate.queryForList(
      "select revision_id from notification_pending_revision where project_id = ?",
      Long::class.java,
      testData.project.id,
    )

  private fun droppedCount(stage: String): Double =
    meterRegistry
      .find("tolgee.notifications.work.dropped")
      .tags("stage", stage)
      .counter()
      ?.count() ?: 0.0
}
