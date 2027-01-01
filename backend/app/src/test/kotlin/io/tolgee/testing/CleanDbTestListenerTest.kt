package io.tolgee.testing

import io.tolgee.AbstractSpringTest
import io.tolgee.CleanDbTestListener
import io.tolgee.fixtures.waitFor
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.TestContext
import org.springframework.test.jdbc.JdbcTestUtils.countRowsInTable
import org.springframework.test.jdbc.JdbcTestUtils.countRowsInTableWhere
import java.sql.Connection
import java.util.concurrent.CompletableFuture
import javax.sql.DataSource

class CleanDbTestListenerTest : AbstractSpringTest() {
  @Autowired
  private lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  private lateinit var dataSource: DataSource

  @Test
  fun `removes a row whose transaction was still open when the cleanup started`() {
    dataSource.connection.use { writer ->
      writer.autoCommit = false
      writer.createStatement().use {
        it.execute("insert into tag (id, created_at, updated_at) values (1, now(), now())")
      }
      val cleanup = CompletableFuture.runAsync { clean() }
      waitUntilCleanupIsBlocked()
      writer.commit()
      cleanup.join()
    }

    assertThat(countRowsInTable(jdbcTemplate, "tag")).isEqualTo(0)
  }

  @Test
  fun `leaves a table as TRUNCATE would`() {
    jdbcTemplate.execute("insert into tag (id, created_at, updated_at) values (1, now(), now())")

    clean()

    assertThat(tagTableSize()).isEqualTo(0)
    assertThat(tagRowCountStatistic()).isEqualTo(-1)
  }

  @Test
  fun `leaves no space of deleted rows when another transaction may still see them`() {
    jdbcTemplate.execute("insert into tag (id, created_at, updated_at) values (1, now(), now())")

    dataSource.connection.use { reader ->
      reader.autoCommit = false
      reader.transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ
      reader.createStatement().use { it.execute("select 1") }
      clean()
      reader.rollback()
    }

    assertThat(tagTableSize()).isEqualTo(0)
  }

  private fun tagTableSize() = jdbcTemplate.queryForObject("select pg_relation_size('tag')", Long::class.java)

  private fun tagRowCountStatistic() =
    jdbcTemplate.queryForObject("select reltuples from pg_class where oid = 'tag'::regclass", Int::class.java)

  private fun waitUntilCleanupIsBlocked() {
    waitFor(timeout = 4000, pollTime = 20) {
      countRowsInTableWhere(
        jdbcTemplate,
        "pg_locks",
        "not granted and relation = 'tag'::regclass and mode = 'ExclusiveLock'",
      ) > 0
    }
  }

  private fun clean() {
    val testContext =
      mock<TestContext> {
        on { applicationContext } doReturn applicationContext
        on { testClass } doReturn this@CleanDbTestListenerTest::class.java
      }
    CleanDbTestListener().beforeTestMethod(testContext)
  }
}
