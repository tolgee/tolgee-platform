package io.tolgee.security.rateLimits

import io.tolgee.constants.Caches
import io.tolgee.development.testDataBuilder.data.CommunityGuestTestData
import io.tolgee.development.testDataBuilder.data.TranslationsTestData
import io.tolgee.fixtures.EmailTestUtil
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsRateLimited
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.fixtures.ignoreSpringBugAndContinue
import io.tolgee.fixtures.ignoreTestOnSpringBug
import io.tolgee.security.ratelimit.RateLimitedException
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.ContextRecreatingTest
import jakarta.servlet.http.HttpServletRequest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@AutoConfigureMockMvc
@ContextRecreatingTest
@SpringBootTest(
  properties = [
    "tolgee.cache.enabled=true",
    "tolgee.rate-limits.ip-request-limit=10",
    "tolgee.rate-limits.ip-request-window=10000",
    "tolgee.rate-limits.user-request-limit=15",
    "tolgee.rate-limits.user-request-window=10000",
    "tolgee.rate-limits.email-verification-request-limit=5",
    "tolgee.rate-limits.email-verification-request-window=10000",
    "tolgee.rate-limits.export-request-limit=5",
    "tolgee.rate-limits.export-request-window=10000",
    "tolgee.rate-limits.activity-request-limit=3",
    "tolgee.rate-limits.activity-request-window=10000",
    "tolgee.rate-limits.max-strikes-before-block=3",
    "tolgee.rate-limits.strike-reset-window-ms=10000",
  ],
)
class RateLimitsTest : AuthorizedControllerTest() {
  companion object {
    private const val CALLBACK_URL = "dummyCallbackUrl"
  }

  @Autowired
  private lateinit var emailTestUtil: EmailTestUtil

  @BeforeEach
  fun clearCache() {
    cacheManager.getCache(Caches.RATE_LIMITS)?.clear()
  }

  @Test
  fun `email verification request limit works`() {
    val createUser = dbPopulator.createUserIfNotExists(initialUsername)
    val mockedRequest = Mockito.mock<HttpServletRequest>()
    whenever(mockedRequest.remoteAddr).thenAnswer { "0.0.0.0" }

    (0..4).forEach { _ ->
      emailVerificationService.resendEmailVerification(createUser, mockedRequest, newEmail = "newEmail@gmail.com")
    }
    assertThrows<RateLimitedException> {
      emailVerificationService.resendEmailVerification(createUser, mockedRequest, newEmail = "newEmail@gmail.com")
    }
  }

  @Test
  fun `cancelling an email change of an unverified account counts towards the email verification request limit`() {
    val mockedRequest = Mockito.mock<HttpServletRequest>()
    whenever(mockedRequest.remoteAddr).thenAnswer { "0.0.0.0" }
    val userId = dbPopulator.createUserIfNotExists(initialUsername).id
    emailTestUtil.initMocks()
    tolgeeProperties.authentication.needsEmailVerification = true
    try {
      executeInNewTransaction { emailVerificationService.createForUser(userAccountService.get(userId), CALLBACK_URL) }
      val changeAndCancelEmail = {
        executeInNewTransaction {
          val user = userAccountService.get(userId)
          emailVerificationService.createForUser(user, CALLBACK_URL, "newEmail@gmail.com")
          emailVerificationService.cancelEmailChange(user, mockedRequest, CALLBACK_URL)
        }
      }

      (0..4).forEach { _ -> changeAndCancelEmail() }

      assertThrows<RateLimitedException> { changeAndCancelEmail() }
    } finally {
      tolgeeProperties.authentication.needsEmailVerification = false
    }
  }

  @Test
  fun `ip request limit works`() {
    (1..10).forEach { _ ->
      performGet("/api/public/configuration").andIsOk
    }
    performGet("/api/public/configuration").andIsRateLimited
  }

  @Test
  fun `activity and community endpoints limit a guest per IP address and a signed-in user per account`() {
    val testData = CommunityGuestTestData()
    testDataService.saveTestData(testData.root)
    try {
      val activity = "/v2/projects/${testData.publicProject.id}/activity"
      (1..3).forEach { _ -> performGet(activity).andIsOk }
      performGet(activity).andIsRateLimited
      mvc.perform(get(activity).with { it.apply { remoteAddr = "10.0.0.2" } }).andIsOk
      userAccount = testData.bob
      performAuthGet(activity).andIsOk
      listOf(
        "/v2/users/${testData.bob.id}/community-profile",
        "/v2/projects/${testData.publicProject.id}/community/contributors",
        "/v2/projects/${testData.publicProject.id}/community/activity",
      ).forEach { limited ->
        clearCache()
        (1..3).forEach { _ -> performAuthGet(limited).andIsOk }
        performAuthGet(limited).andIsRateLimited
      }
    } finally {
      testDataService.cleanTestData(testData.root)
    }
  }

  @Test
  fun `user request limit works`() {
    (1..15).forEach { _ ->
      performAuthGet("/v2/projects").andIsOk
    }
    performAuthGet("/v2/projects").andIsRateLimited
  }

  @Test
  fun `limits auth endpoints`() {
    (1..5).forEach { _ ->
      performPost("/api/public/generatetoken?bla", mapOf("username" to "a", "password" to "p")).andIsUnauthorized
    }
    performPost("/api/public/generatetoken?bla", mapOf("username" to "a", "password" to "p")).andIsRateLimited
  }

  @Test
  fun `limits the export`() {
    val projectTestData = TranslationsTestData()
    testDataService.saveTestData(projectTestData.root)
    loginAsUser(projectTestData.user.username)
    (1..5).forEach { _ ->
      // ignore spring bug here, because we're not interested in result, and rateLimit will still be updated
      ignoreSpringBugAndContinue {
        performAuthGet("/v2/projects/${projectTestData.project.id}/export").andIsOk
      }
    }
    ignoreTestOnSpringBug {
      performAuthGet("/v2/projects/${projectTestData.project.id}/export").andIsRateLimited
    }
  }

  @Test
  fun `connection dropped after exceeding max strikes`() {
    // Use up the IP limit (10 requests)
    (1..10).forEach { _ ->
      performGet("/api/public/configuration").andIsOk
    }
    // First 3 violations get normal 429 responses (max strikes = 3)
    (1..3).forEach { _ ->
      performGet("/api/public/configuration").andIsRateLimited
    }
    // 4th violation should result in connection drop (status 444)
    performGet("/api/public/configuration")
      .andExpect(status().`is`(444))
  }
}
