package io.tolgee.batch

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.BatchJobsTestData
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.repository.BatchJobRepository
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import java.time.Duration
import java.util.Date

class BatchJobDebounceTest : AbstractSpringTest() {
  private lateinit var testData: BatchJobsTestData
  private lateinit var util: BatchJobTestUtil

  @Autowired
  @MockitoSpyBean
  lateinit var batchJobRepository: BatchJobRepository

  @Autowired
  lateinit var batchJobService: BatchJobService

  @Autowired
  lateinit var cachingBatchJobService: CachingBatchJobService

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var batchJobChunkExecutionQueue: BatchJobChunkExecutionQueue

  @BeforeEach
  fun setup() {
    batchJobConcurrentLauncher.pause = true
    testData = BatchJobsTestData()
    testDataService.saveTestData(testData.root)
    util = BatchJobTestUtil(applicationContext, testData)
    setForcedDate(Date(1687237928000))
  }

  @AfterEach
  fun teardown() {
    Mockito.reset(batchJobRepository)
    batchJobChunkExecutionQueue.clear()
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `job that becomes RUNNING while being debounced stays RUNNING`() {
    val first = util.runDebouncedJob()
    doAnswer { invocation ->
      val found = findPendingJob(invocation.getArgument(0))
      found?.let { job -> executeInNewTransaction { cachingBatchJobService.setRunningState(job.id) } }
      found
    }.whenever(batchJobRepository).findBatchJobByDebouncingKey(any())

    val second = util.runDebouncedJob()

    batchJobService
      .getJobDto(first.id)
      .status.assert
      .isEqualTo(BatchJobStatus.RUNNING)
    second.id.assert.isNotEqualTo(first.id)
  }

  private fun findPendingJob(debouncingKey: String): BatchJob? =
    entityManager
      .createQuery(
        "from BatchJob j where j.debouncingKey = :key and j.status = :status order by j.id desc",
        BatchJob::class.java,
      ).setParameter("key", debouncingKey)
      .setParameter("status", BatchJobStatus.PENDING)
      .setMaxResults(1)
      .resultList
      .firstOrNull()

  @Test
  fun `debouncing a pending job moves its last event and refreshes the cached job`() {
    val first = util.runDebouncedJob()
    cachingBatchJobService.findJobDto(first.id)
    moveCurrentDate(Duration.ofSeconds(5))

    val second = util.runDebouncedJob()

    second.id.assert.isEqualTo(first.id)
    cachingBatchJobService
      .findJobDto(first.id)!!
      .lastDebouncingEvent.assert
      .isEqualTo(currentDateProvider.date.time)
  }
}
