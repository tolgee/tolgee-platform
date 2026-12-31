package io.tolgee.testing

import io.tolgee.AbstractSpringTest
import io.tolgee.CleanDbTestListener
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.TestContext
import java.util.concurrent.CompletableFuture
import javax.sql.DataSource

class CleanDbTestListenerTest : AbstractSpringTest() {
  @Autowired
  private lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  private lateinit var dataSource: DataSource

  @Test
  fun `removes a row whose transaction was still open when the cleanup started`() {
    val cleanup =
      dataSource.connection.use { writer ->
        writer.autoCommit = false
        writer.createStatement().use {
          it.execute("set local session_replication_role = replica")
          it.execute("insert into tag (id, created_at, updated_at) values (1, now(), now())")
        }
        val cleanup = CompletableFuture.runAsync { clean() }
        waitForNotThrowing(timeout = 4000, pollTime = 20) {
          assertThat(count("pg_locks where not granted and locktype = 'relation'")).isGreaterThan(0)
        }
        writer.commit()
        cleanup
      }

    cleanup.join()
    assertThat(count("tag")).isEqualTo(0)
  }

  private fun clean() {
    val testContext =
      mock<TestContext> {
        on { applicationContext } doReturn applicationContext
        on { testClass } doReturn this@CleanDbTestListenerTest::class.java
      }
    CleanDbTestListener().beforeTestMethod(testContext)
  }

  private fun count(from: String): Long = jdbcTemplate.queryForObject("select count(*) from $from", Long::class.java)!!
}
