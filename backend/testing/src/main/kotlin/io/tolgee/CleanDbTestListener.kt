package io.tolgee

import io.tolgee.batch.BatchJobChunkExecutionQueue
import io.tolgee.batch.BatchJobConcurrentLauncher
import kotlinx.coroutines.TimeoutCancellationException
import org.postgresql.util.PSQLException
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationContext
import org.springframework.test.context.TestContext
import org.springframework.test.context.TestExecutionListener
import java.sql.BatchUpdateException
import java.sql.ResultSet
import java.sql.Statement
import javax.sql.DataSource
import kotlin.system.measureTimeMillis

class CleanDbTestListener : TestExecutionListener {
  private val logger = LoggerFactory.getLogger(this::class.java)
  private val ignoredTables =
    listOf(
      "mt_credits_price",
      "databasechangelog",
      "databasechangeloglock",
    )

  companion object {
    @Volatile
    private var cachedTables: List<String>? = null

    @Volatile
    private var nonEmptyCheckQuery: String? = null
  }

  override fun beforeTestMethod(testContext: TestContext) {
    if (!shouldClenBeforeClass(testContext)) {
      cleanWithRetries(testContext)
    }
  }

  private fun cleanWithRetries(testContext: TestContext) {
    logger.info("Cleaning DB")

    val appContext: ApplicationContext = testContext.applicationContext
    val batchJobConcurrentLauncher = appContext.getBean(BatchJobConcurrentLauncher::class.java)
    val batchJobQueue = appContext.getBean(BatchJobChunkExecutionQueue::class.java)

    batchJobConcurrentLauncher.pause = true
    batchJobQueue.clear()

    val time =
      measureTimeMillis {
        var i = 0
        while (true) {
          try {
            doClean(testContext)
            break
          } catch (e: Exception) {
            when (e) {
              is PSQLException, is TimeoutCancellationException, is BatchUpdateException -> {
                if (i > 5) {
                  throw e
                }
              }

              else -> {
                throw e
              }
            }
            logger.info(
              "Failed to clean DB, retrying in 1s. Attempt ${i + 1}, " +
                "error: ${e.message}, " +
                "stacktrace: ${e.stackTraceToString()}",
            )
            i++
          }
        }
      }

    batchJobConcurrentLauncher.pause = false
    logger.info("DB cleaned in ${time}ms")
  }

  private fun doClean(testContext: TestContext) {
    val appContext: ApplicationContext = testContext.applicationContext
    val ds: DataSource = appContext.getBean(DataSource::class.java)

    ds.connection.use { conn ->
      conn.autoCommit = false
      val stmt = conn.createStatement()
      try {
        val allTables = getAllTables(stmt)
        stmt.execute("SET LOCAL statement_timeout = 5000")
        // Without the lock, rows that a leftover async task commits during the cleanup would leak into the next test.
        stmt.execute("LOCK TABLE ${allTables.joinToString(",")} IN EXCLUSIVE MODE")
        val nonEmptyTables = getNonEmptyTables(stmt, allTables)

        if (nonEmptyTables.isNotEmpty()) {
          // DELETE, because TRUNCATE ... CASCADE rewrites the files of nearly every table and index: about 200ms per test.
          // The replica role skips foreign key checks, so the order of the tables does not matter.
          stmt.execute("SET LOCAL session_replication_role = replica")
          stmt.execute(nonEmptyTables.joinToString(";") { "DELETE FROM $it" })
        }
        conn.commit()
      } catch (e: Exception) {
        if (e is InterruptedException) {
          stmt.cancel()
        }
        conn.rollback()
        throw e
      }
    }
  }

  private fun getAllTables(stmt: Statement): List<String> {
    cachedTables?.let { return it }

    val ignoredTablesString = ignoredTables.joinToString(", ") { "'$it'" }
    val rs: ResultSet =
      stmt.executeQuery(
        "SELECT table_schema, table_name" +
          " FROM information_schema.tables" +
          " WHERE table_catalog = 'postgres' and (table_schema in ('public', 'billing', 'ee'))" +
          "   and table_name not in ($ignoredTablesString)",
      )
    val tables: MutableList<String> = ArrayList()
    while (rs.next()) {
      tables.add(rs.getString(1) + "." + rs.getString(2))
    }

    cachedTables = tables
    nonEmptyCheckQuery = buildNonEmptyCheckQuery(tables)
    return tables
  }

  private fun buildNonEmptyCheckQuery(tables: List<String>): String {
    return tables.joinToString(" UNION ALL ") { table ->
      "SELECT '$table' AS t WHERE EXISTS (SELECT 1 FROM $table)"
    }
  }

  private fun getNonEmptyTables(
    stmt: Statement,
    allTables: List<String>,
  ): List<String> {
    val query = nonEmptyCheckQuery ?: buildNonEmptyCheckQuery(allTables)
    val rs = stmt.executeQuery(query)
    val result = mutableListOf<String>()
    while (rs.next()) {
      result.add(rs.getString(1))
    }
    return result
  }

  @Throws(Exception::class)
  override fun afterTestMethod(testContext: TestContext) {
  }

  @Throws(Exception::class)
  override fun afterTestClass(testContext: TestContext) {
  }

  @Throws(Exception::class)
  override fun beforeTestClass(testContext: TestContext) {
    if (shouldClenBeforeClass(testContext)) {
      cleanWithRetries(testContext)
    }
  }

  private fun shouldClenBeforeClass(testContext: TestContext) =
    testContext.testClass.isAnnotationPresent(CleanDbBeforeClass::class.java)

  @Throws(Exception::class)
  override fun prepareTestInstance(testContext: TestContext) {
  }
}
