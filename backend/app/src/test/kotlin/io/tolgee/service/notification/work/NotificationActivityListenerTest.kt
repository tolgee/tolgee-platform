package io.tolgee.service.notification.work

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.batch.BatchJobService
import io.tolgee.batch.processors.SetTranslationsStateChunkProcessor
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean

class NotificationActivityListenerTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var batchJobService: BatchJobService

  @Autowired
  @MockitoSpyBean
  lateinit var setTranslationsStateChunkProcessor: SetTranslationsStateChunkProcessor

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a rolled-back change leaves nothing`() {
    runCatching {
      executeInNewTransaction {
        translationService.setForKey(keyService.get(testData.cartTotal.self.id), mapOf("de" to "Gesamt"))
        throw IllegalStateException("roll back")
      }
    }

    pendingRevisionIds().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change of other entities writes nothing`() {
    performProjectAuthPut("keys/${testData.cartTotal.self.id}/tags", mapOf("name" to "checkout")).andIsOk

    pendingRevisionIds().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a batch job writes one row for the merged revision and none for its chunks`() {
    doReturn(1).whenever(setTranslationsStateChunkProcessor).getChunkSize(any(), any())
    val keyIds = listOf(testData.cartTotal, testData.cartEmpty, testData.cartPay).map { it.self.id }

    performProjectAuthPost(
      "start-batch-job/set-translation-state",
      mapOf("keyIds" to keyIds, "languageIds" to listOf(testData.german.self.id), "state" to "REVIEWED"),
    ).andIsOk

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      val job = batchJobService.getAllByProjectId(testData.project.id).single()
      job.status.assert.isEqualTo(BatchJobStatus.SUCCESS)
      job.totalChunks.assert.isEqualTo(3)
      pendingRevisionIds().assert.containsExactly(mergedRevisionId(job.id))
    }
  }

  private fun pendingRevisionIds(): List<Long?> =
    jdbcTemplate.queryForList(
      "select revision_id from notification_pending_revision where project_id = ?",
      Long::class.java,
      testData.project.id,
    )

  private fun mergedRevisionId(jobId: Long): Long =
    jdbcTemplate.queryForObject(
      "select id from activity_revision where batch_job_id = ?",
      Long::class.java,
      jobId,
    )!!
}
