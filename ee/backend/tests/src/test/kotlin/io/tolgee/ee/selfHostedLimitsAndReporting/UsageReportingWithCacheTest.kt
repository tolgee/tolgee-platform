package io.tolgee.ee.selfHostedLimitsAndReporting

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Caches
import io.tolgee.ee.repository.EeSubscriptionRepository
import io.tolgee.ee.service.eeSubscription.EeSubscriptionServiceImpl
import io.tolgee.ee.service.eeSubscription.usageReporting.UsageReportingService
import io.tolgee.ee.service.eeSubscription.usageReporting.UsageToReportService
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.time.Duration

@SpringBootTest(properties = ["tolgee.cache.enabled=true"])
class UsageReportingWithCacheTest : AbstractSpringTest() {
  @Autowired
  private lateinit var usageToReportService: UsageToReportService

  @Autowired
  private lateinit var usageReportingService: UsageReportingService

  @Autowired
  private lateinit var eeSubscriptionServiceImpl: EeSubscriptionServiceImpl

  @Autowired
  private lateinit var eeSubscriptionRepository: EeSubscriptionRepository

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    eeSubscriptionRepository.deleteAll()
  }

  @Test
  fun `reports usage stored while another thread was caching the previous figure`() {
    eeSubscriptionServiceImpl.save(SelfHostedSubscriptionFixture.activeSubscription())
    usageToReportService.delete()
    val readBeforeStore = usageToReportService.findOrCreateUsageToReport()
    usageToReportService.storeCurrentUsage(keys = 5, seats = null)
    cacheManager.getCache(Caches.EE_LAST_REPORTED_USAGE)!!.put(1, readBeforeStore)

    currentDateProvider.move(Duration.ofDays(1))
    usageReportingService.reportIfNeeded()

    lastReportedKeys().assert.isEqualTo(5)
  }

  private fun lastReportedKeys(): Long =
    entityManager
      .createQuery("select lru.lastReportedKeys from UsageToReport lru", Long::class.javaObjectType)
      .singleResult
}
