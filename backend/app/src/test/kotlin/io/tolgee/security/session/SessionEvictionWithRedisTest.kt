package io.tolgee.security.session

import io.tolgee.AbstractSpringTest
import io.tolgee.fixtures.RedisRunner
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.security.authentication.SessionEvictPublisher
import io.tolgee.security.authentication.UserSessionHotCache
import io.tolgee.testing.ContextRecreatingTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.util.TestPropertyValues
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.ContextConfiguration

@ContextRecreatingTest
@SpringBootTest(
  properties = [
    "tolgee.cache.use-redis=true",
    "tolgee.cache.enabled=true",
  ],
)
@ContextConfiguration(initializers = [SessionEvictionWithRedisTest.Companion.Initializer::class])
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SessionEvictionWithRedisTest : AbstractSpringTest() {
  companion object {
    val redisRunner = RedisRunner()

    @AfterAll
    @JvmStatic
    fun cleanup() {
      redisRunner.stop()
    }

    class Initializer : ApplicationContextInitializer<ConfigurableApplicationContext> {
      override fun initialize(configurableApplicationContext: ConfigurableApplicationContext) {
        redisRunner.run()
        TestPropertyValues
          .of("spring.data.redis.port=${RedisRunner.port}")
          .applyTo(configurableApplicationContext)
      }
    }
  }

  @Autowired
  private lateinit var sessionEvictPublisher: SessionEvictPublisher

  @Test
  fun `an eviction published over redis drops the cached session on every instance`() {
    val deviceId = "redis-evicted-device"
    userSessionHotCache.get(deviceId) {
      UserSessionHotCache.Entry(
        userAccountId = 1,
        actingUserAccountId = null,
        revoked = false,
        expiresAt = Long.MAX_VALUE,
        superExpiresAt = null,
        lastUsedWrittenAt = 0,
      )
    }

    sessionEvictPublisher.publish(deviceId)

    waitForNotThrowing(timeout = 10_000) {
      userSessionHotCache.get(deviceId) { null }.assert.isNull()
    }
  }
}
