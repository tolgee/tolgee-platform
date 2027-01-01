package io.tolgee

import io.tolgee.batch.BatchJobChunkExecutionQueue
import io.tolgee.batch.BatchJobConcurrentLauncher
import org.postgresql.util.PSQLException
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationContext
import org.springframework.test.context.TestContext
import org.springframework.test.context.TestExecutionListener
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
  }

  override fun beforeTestMethod(testContext: TestContext) {
    if (!shouldCleanBeforeClass(testContext)) {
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
          } catch (e: PSQLException) {
            if (i > 5) {
              throw e
            }
            logger.info(
              "Failed to clean DB, retrying. Attempt ${i + 1}, " +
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
      val stmt = conn.createStatement()
      val allTables = getAllTables(stmt)
      val usedTables =
        inTransactionWithShortLockWaits(stmt) {
          stmt.execute("LOCK TABLE ${allTables.joinToString(",")} IN EXCLUSIVE MODE")
          getTablesOccupyingSpace(stmt, allTables).also { deleteIgnoringForeignKeys(stmt, it) }
        }
      leaveTablesAsTruncateWould(stmt, usedTables, allTables)
    }
  }

  private fun leaveTablesAsTruncateWould(
    stmt: Statement,
    usedTables: List<String>,
    allTables: List<String>,
  ) {
    if (usedTables.isNotEmpty()) {
      stmt.execute("VACUUM (SKIP_LOCKED) ${usedTables.joinToString(",")}")
    }
    truncateTablesStillOccupyingSpace(stmt, allTables)
    forgetRowCounts(stmt, allTables)
  }

  private fun truncateTablesStillOccupyingSpace(
    stmt: Statement,
    allTables: List<String>,
  ) {
    val tables = getTablesOccupyingSpace(stmt, allTables)
    if (tables.isEmpty()) {
      return
    }
    logger.info("Truncating tables that still occupy space after VACUUM: $tables")
    inTransactionWithShortLockWaits(stmt) {
      stmt.execute("TRUNCATE TABLE ${tables.joinToString(",")} CASCADE")
    }
  }

  private fun forgetRowCounts(
    stmt: Statement,
    allTables: List<String>,
  ) {
    val oids = allTables.joinToString(",") { "'$it'::regclass" }
    // VACUUM records 0 rows. A known count changes query plans, and with them the row order that tests rely on.
    stmt.execute("UPDATE pg_class SET reltuples = -1 WHERE reltuples <> -1 AND oid IN ($oids)")
  }

  private fun <T> inTransactionWithShortLockWaits(
    stmt: Statement,
    block: () -> T,
  ): T {
    stmt.connection.autoCommit = false
    stmt.execute("SET LOCAL statement_timeout = 5000")
    // Postgres cancels an autovacuum that blocks a lock only after this timeout, for each table. The default is 1s.
    stmt.execute("SET LOCAL deadlock_timeout = '50ms'")
    val result = block()
    stmt.connection.commit()
    stmt.connection.autoCommit = true
    return result
  }

  private fun deleteIgnoringForeignKeys(
    stmt: Statement,
    tables: List<String>,
  ) {
    if (tables.isEmpty()) {
      return
    }
    stmt.execute("SET LOCAL session_replication_role = replica")
    stmt.execute(tables.joinToString(";") { "DELETE FROM $it" })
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
    return tables
  }

  private fun getTablesOccupyingSpace(
    stmt: Statement,
    tables: List<String>,
  ): List<String> {
    val names = tables.joinToString(",") { "'$it'" }
    val rs = stmt.executeQuery("SELECT t FROM unnest(ARRAY[$names]) AS t WHERE pg_relation_size(t::regclass) > 0")
    val result = mutableListOf<String>()
    while (rs.next()) {
      result.add(rs.getString(1))
    }
    return result
  }

  override fun beforeTestClass(testContext: TestContext) {
    if (shouldCleanBeforeClass(testContext)) {
      cleanWithRetries(testContext)
    }
  }

  private fun shouldCleanBeforeClass(testContext: TestContext) =
    testContext.testClass.isAnnotationPresent(CleanDbBeforeClass::class.java)
}
