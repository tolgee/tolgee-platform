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
    private var usedTablesQuery: String? = null

    @Volatile
    private var autovacuumDisabled = false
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
      disableAutovacuum(stmt)
      conn.autoCommit = false
      stmt.execute("SET LOCAL statement_timeout = 5000")
      stmt.execute("LOCK TABLE ${allTables.joinToString(",")} IN EXCLUSIVE MODE")
      val usedTables = getUsedTables(stmt, allTables)
      deleteIgnoringForeignKeys(stmt, usedTables)
      conn.commit()
      conn.autoCommit = true
      resetStorage(stmt, usedTables, allTables)
    }
  }

  /** An autovacuum that is working on a table blocks the cleanup lock for seconds. */
  private fun disableAutovacuum(stmt: Statement) {
    if (autovacuumDisabled) {
      return
    }
    stmt.execute("ALTER SYSTEM SET autovacuum = off")
    stmt.execute("SELECT pg_reload_conf()")
    autovacuumDisabled = true
  }

  /**
   * Leaves the tables as TRUNCATE would: no space of deleted rows to reuse and an unknown row count (-1). Both change
   * the order of rows in queries without ORDER BY, which tests rely on.
   */
  private fun resetStorage(
    stmt: Statement,
    usedTables: List<String>,
    allTables: List<String>,
  ) {
    if (usedTables.isEmpty()) {
      return
    }
    stmt.execute("VACUUM ${usedTables.joinToString(",")}")
    truncateWhatVacuumKept(stmt, allTables)
    val oids = allTables.joinToString(",") { "'$it'::regclass" }
    stmt.execute("UPDATE pg_class SET reltuples = -1 WHERE reltuples <> -1 AND oid IN ($oids)")
  }

  /** VACUUM keeps the space of rows that a transaction in another session may still see. */
  private fun truncateWhatVacuumKept(
    stmt: Statement,
    allTables: List<String>,
  ) {
    val keptTables = getUsedTables(stmt, allTables)
    if (keptTables.isEmpty()) {
      return
    }
    logger.info("Truncating tables that VACUUM did not empty: $keptTables")
    stmt.connection.autoCommit = false
    stmt.execute("SET LOCAL statement_timeout = 5000")
    stmt.execute("TRUNCATE TABLE ${keptTables.joinToString(",")} CASCADE")
    stmt.connection.commit()
    stmt.connection.autoCommit = true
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
    usedTablesQuery = buildUsedTablesQuery(tables)
    return tables
  }

  private fun buildUsedTablesQuery(tables: List<String>): String {
    return tables.joinToString(" UNION ALL ") { table ->
      "SELECT '$table' AS t WHERE pg_relation_size('$table') > 0"
    }
  }

  private fun getUsedTables(
    stmt: Statement,
    allTables: List<String>,
  ): List<String> {
    val query = usedTablesQuery ?: buildUsedTablesQuery(allTables)
    val rs = stmt.executeQuery(query)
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
