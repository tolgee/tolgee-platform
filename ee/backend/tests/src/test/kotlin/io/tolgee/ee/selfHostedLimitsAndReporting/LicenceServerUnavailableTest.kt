package io.tolgee.ee.selfHostedLimitsAndReporting

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.ee.EeLicensingMockRequestUtil
import io.tolgee.ee.repository.EeSubscriptionRepository
import io.tolgee.ee.service.eeSubscription.usageReporting.UsageReportingService
import io.tolgee.ee.service.eeSubscription.usageReporting.UsageToReportService
import io.tolgee.ee.stubs.TolgeeCloudLicencingClientStub
import io.tolgee.exceptions.BadRequestException
import io.tolgee.fixtures.HttpClientMocker
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import org.mockito.kotlin.KArgumentCaptor
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.RestTemplate
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@SpringBootTest
class LicenceServerUnavailableTest : AbstractSpringTest() {
  @Autowired
  private lateinit var usageToReportService: UsageToReportService

  @Autowired
  private lateinit var usageReportingService: UsageReportingService

  @Autowired
  private lateinit var eeSubscriptionRepository: EeSubscriptionRepository

  @Autowired
  private lateinit var tolgeeCloudLicencingClientStub: TolgeeCloudLicencingClientStub

  @MockitoBean
  @Autowired
  lateinit var restTemplate: RestTemplate

  private lateinit var testData: BaseTestData

  @BeforeEach
  fun setup() {
    usageToReportService.delete()
    eeSubscriptionRepository.save(
      SelfHostedSubscriptionFixture.activeSubscription {
        isPayAsYouGo = true
        includedKeys = 10
        includedSeats = 10
        keysLimit = 10
        seatsLimit = 10
      },
    )
    testData = BaseTestData()
    testDataService.saveTestData(testData.root)
    tolgeeCloudLicencingClientStub.enableReporting = true
  }

  @AfterEach
  fun cleanup() {
    tolgeeCloudLicencingClientStub.enableReporting = false
    currentDateProvider.forcedDate = null
    testDataService.cleanTestData(testData.root)
    userAccountService.findActive("unavailable@a.a")?.let { userAccountService.delete(it.id) }
    eeSubscriptionRepository.deleteAll()
    Mockito.reset(restTemplate)
  }

  @Test
  fun `key creation succeeds when the licence server answers 503`() {
    mockReportUsageFailingWith(serviceUnavailable()) {
      keyService.create(testData.project, "key1", null)
      allValues.assert.hasSize(1)
      keyService.find(testData.project.id, "key1", null).assert.isNotNull
    }
  }

  @Test
  fun `key creation succeeds when the licence server cannot be reached`() {
    mockReportUsageFailingWith(ResourceAccessException("Connect timed out")) {
      keyService.create(testData.project, "key1", null)
      allValues.assert.hasSize(1)
      keyService.find(testData.project.id, "key1", null).assert.isNotNull
    }
  }

  @Test
  fun `key creation succeeds when the licence server answers a redirect`() {
    val redirect = RestClientResponseException("Moved", HttpStatus.MOVED_PERMANENTLY, "Moved", null, null, null)
    mockReportUsageFailingWith(redirect) {
      keyService.create(testData.project, "key1", null)
      allValues.assert.hasSize(1)
      keyService.find(testData.project.id, "key1", null).assert.isNotNull
    }
  }

  @Test
  fun `user creation succeeds when the licence server answers 503`() {
    mockReportUsageFailingWith(serviceUnavailable()) {
      createUser()
      allValues.assert.hasSize(1)
      userAccountService.findActive("unavailable@a.a").assert.isNotNull
    }
  }

  @Test
  fun `does not call the licence server again within a minute of a failed report`() {
    mockReportUsageFailingWith(serviceUnavailable()) {
      keyService.create(testData.project, "key1", null)
      keyService.create(testData.project, "key2", null)
      allValues.assert.hasSize(1)
    }
  }

  @Test
  fun `calls the licence server again once the minute is over`() {
    mockReportUsageFailingWith(serviceUnavailable()) {
      keyService.create(testData.project, "key1", null)
      currentDateProvider.move(Duration.ofSeconds(61))
      keyService.create(testData.project, "key2", null)
      allValues.assert.hasSize(2)
    }
  }

  @Test
  fun `only one writer waits on a hanging licence server, the others carry on`() {
    val release = CountDownLatch(1)
    mockReportUsageAccepted(answer = { release.await(20, TimeUnit.SECONDS) }) {
      val hangingWriter = thread { keyService.create(testData.project, "key1", null) }
      waitForNotThrowing(timeout = 10_000) { allValues.assert.hasSize(1) }

      keyService.create(testData.project, "key2", null)

      allValues.assert.hasSize(1)
      release.countDown()
      hangingWriter.join()
    }
  }

  @Test
  fun `the scheduled report does not call a licence server a writer is already waiting on`() {
    val release = CountDownLatch(1)
    mockReportUsageAccepted(answer = { release.await(20, TimeUnit.SECONDS) }) {
      val hangingWriter = thread { keyService.create(testData.project, "key1", null) }
      waitForNotThrowing(timeout = 10_000) { allValues.assert.hasSize(1) }

      currentDateProvider.move(Duration.ofDays(1))
      usageReportingService.reportIfNeeded()

      allValues.assert.hasSize(1)
      release.countDown()
      hangingWriter.join()
    }
  }

  @Test
  fun `reports the stored usage once the licence server is back`() {
    mockReportUsageFailingWith(serviceUnavailable()) {
      keyService.create(testData.project, "key1", null)
    }
    Mockito.reset(restTemplate)

    mockReportUsageAccepted {
      currentDateProvider.move(Duration.ofDays(1))
      usageReportingService.reportIfNeeded()
      assertKeys(1)
    }
  }

  @Test
  fun `key creation still fails when the licence server refuses it over the spending limit`() {
    val refusal =
      HttpClientErrorException.create(
        HttpStatus.BAD_REQUEST,
        "Mocked response",
        HttpHeaders(),
        """{"code": "${Message.KEYS_SPENDING_LIMIT_EXCEEDED.code}"}""".toByteArray(),
        null,
      )
    mockReportUsageFailingWith(refusal) {
      val thrown = assertThrows<Exception> { keyService.create(testData.project, "key1", null) }
      generateSequence<Throwable>(thrown) { it.cause }
        .filterIsInstance<BadRequestException>()
        .single()
        .code.assert
        .isEqualTo(Message.KEYS_SPENDING_LIMIT_EXCEEDED.code)
      keyService.find(testData.project.id, "key1", null).assert.isNull()
    }
  }

  private fun serviceUnavailable() = HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE)

  private fun mockReportUsageFailingWith(
    toThrow: Throwable,
    test: KArgumentCaptor<HttpEntity<*>>.() -> Unit,
  ) = mockReportUsage({ thenThrow(toThrow) }, test)

  private fun mockReportUsageAccepted(
    answer: () -> Unit = {},
    test: KArgumentCaptor<HttpEntity<*>>.() -> Unit,
  ) = mockReportUsage({ thenAnswer { answer() } }, test)

  private fun mockReportUsage(
    stub: HttpClientMocker.() -> Unit,
    test: KArgumentCaptor<HttpEntity<*>>.() -> Unit,
  ) {
    EeLicensingMockRequestUtil(restTemplate).mock {
      whenReq {
        this.method = { it == HttpMethod.POST }
        this.url = { it.contains("/v2/public/licensing/report-usage") }
      }
      stub()
      verify { captor.test() }
    }
  }

  private fun createUser(): UserAccount =
    userAccountService.createUserWithPassword(
      UserAccount(name = "Test", username = "unavailable@a.a"),
      rawPassword = "12345678",
    )

  private fun KArgumentCaptor<HttpEntity<*>>.assertKeys(keys: Long) {
    val data = objectMapper.readValue(lastValue.body as String, Map::class.java)
    data["keys"].toString().assert.isEqualTo(keys.toString())
  }
}
