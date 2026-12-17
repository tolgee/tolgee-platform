package io.tolgee.service.notification.work

import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.batch.BatchJobChunkExecutionQueue
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.batch.data.BatchJobType
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Duration
import java.util.Date

class NotificationWaitTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var runner: NotificationWorkRunner

  @Autowired
  lateinit var sweeper: NotificationWorkSweeper

  private val notificationsProperties get() = tolgeeProperties.notifications

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @Autowired
  lateinit var batchJobChunkExecutionQueue: BatchJobChunkExecutionQueue

  private var originalPageSize = 0
  private var originalBudget = 0L

  @BeforeEach
  fun setup() {
    originalPageSize = notificationsProperties.pageSize
    originalBudget = notificationsProperties.runBudgetInMs
    jdbcTemplate.update("delete from notification_pending_item")
    setForcedDate(Date(T0))
    testData = WorkNotificationsTestData()
  }

  @AfterEach
  fun cleanup() {
    notificationsProperties.pageSize = originalPageSize
    notificationsProperties.runBudgetInMs = originalBudget
    batchJobChunkExecutionQueue.clear()
    batchJobConcurrentLauncher.pause = false
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @ParameterizedTest
  @EnumSource(
    BatchJobType::class,
    names = [
      "AUTO_TRANSLATE", "MACHINE_TRANSLATE", "PRE_TRANSLATE_BT_TM", "COPY_TRANSLATIONS", "CLEAR_TRANSLATIONS",
      "SET_TRANSLATIONS_STATE", "DELETE_KEYS", "HARD_DELETE_KEYS", "RESTORE_KEYS", "AI_REVIEW_DEMOTION",
      "QA_CHECK", "AI_REVIEW",
    ],
  )
  fun `waits for each wait job type`(type: BatchJobType) {
    val job = testData.addJob(type)
    save()
    setTargetOnCartTotalDe(job, type)
    val itemId = addTranslationItem(testData.cartTotalDe)

    run()

    item(itemId)!!.waitingForJobId.assert.isEqualTo(job.id)
    item(itemId)!!.recheckAfter.assert.isEqualTo(Date(T0 + FOUR_HOURS))
  }

  @ParameterizedTest
  @EnumSource(
    BatchJobType::class,
    names = [
      "AUTO_TRANSLATE", "MACHINE_TRANSLATE", "PRE_TRANSLATE_BT_TM", "QA_CHECK", "COPY_TRANSLATIONS",
      "CLEAR_TRANSLATIONS", "SET_TRANSLATIONS_STATE", "AI_REVIEW_DEMOTION",
    ],
  )
  fun `a new key does not wait for a job that changes only its translations`(type: BatchJobType) {
    val job = testData.addJob(type)
    save()
    setTargetOnKey(job, type, testData.cartPay.self.id)
    val itemId = addNewKeyItem()

    run()

    item(itemId).assert.isNull()
  }

  @ParameterizedTest
  @EnumSource(BatchJobType::class, names = ["DELETE_KEYS", "HARD_DELETE_KEYS", "RESTORE_KEYS"])
  fun `a new key waits for a job that deletes or restores it`(type: BatchJobType) {
    val job = testData.addJob(type)
    save()
    setTargetOnKey(job, type, testData.cartPay.self.id)
    val itemId = addNewKeyItem()

    run()

    item(itemId)!!.waitingForJobId.assert.isEqualTo(job.id)
  }

  @Test
  fun `unrelated key does not wait also for AI_REVIEW translation ids that equal key ids`() {
    val aiReview = testData.addJob(BatchJobType.AI_REVIEW)
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    setTarget(aiReview, "[${testData.cartTotal.self.id}]")
    setTarget(clear, "[${testData.cartPay.self.id}]")
    val itemId = addTranslationItem(testData.cartTotalDe)

    run()

    item(itemId).assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `edit during CLEAR_TRANSLATIONS is counted after the job by the resulting state`() {
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    projectSupplier = { testData.project }
    setTarget(clear, "[${testData.cartTotal.self.id}]")
    performProjectAuthPut(
      "translations",
      SetTranslationsWithKeyDto(key = "cart.total", translations = mapOf("de" to "Neu")),
    ).andIsOk

    run()
    items()
      .single()
      .waitingForJobId.assert
      .isEqualTo(clear.id)

    setStatus(clear, BatchJobStatus.SUCCESS)
    run()
    items().assert.isEmpty()
  }

  @Test
  fun `a comment item waits neither for a job nor for QA on its key`() {
    val autoTranslate = testData.addJob(BatchJobType.AUTO_TRANSLATE)
    val comment = testData.addComment(testData.cartTotalDe, "Is this formal enough?")
    save()
    setTargetOnCartTotalDe(autoTranslate, BatchJobType.AUTO_TRANSLATE)
    jdbcTemplate.update("update translation set qa_checks_stale = true where id = ?", testData.cartTotalDe.self.id)
    insertItem(
      "COMMENT_ADDED",
      comment.self.id,
      testData.cartTotal.self.id,
      testData.german.self.id,
      Date(T0),
      null,
    )

    run()

    items().assert.isEmpty()
  }

  @Test
  fun `tag and namespace jobs do not hold items`() {
    val tag = testData.addJob(BatchJobType.TAG_KEYS)
    val namespace = testData.addJob(BatchJobType.SET_KEYS_NAMESPACE)
    save()
    setTarget(tag, "[${testData.cartTotal.self.id}]")
    setTarget(namespace, "[${testData.cartTotal.self.id}]")
    addTranslationItem(testData.cartTotalDe)

    run()

    items().assert.isEmpty()
  }

  @Test
  fun `a job whose target cannot be read holds nothing, and the other jobs still hold their items`() {
    val unreadable = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    setTarget(unreadable, """[{"keyId": ${testData.cartTotal.self.id}}]""")
    setTarget(clear, "[${testData.cartPay.self.id}]")
    addTranslationItem(testData.cartTotalDe)
    val heldId = addTranslationItem(testData.cartPayDe)

    run()

    items().map { it.id }.assert.containsExactly(heldId)
    item(heldId)!!.waitingForJobId.assert.isEqualTo(clear.id)
  }

  @Test
  fun `run skips unfinished-job items and future rechecks`() {
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    val waitingId = addTranslationItem(testData.cartTotalDe, recheckAfter = null, waitingForJobId = clear.id)
    val futureAt = Date(T0 + Duration.ofMinutes(5).toMillis())
    val futureId = addTranslationItem(testData.cartPayDe, recheckAfter = futureAt)
    val dueId = addTranslationItem(testData.cartEmptyDe)

    run()

    item(waitingId)!!.waitingForJobId.assert.isEqualTo(clear.id)
    item(futureId)!!.recheckAfter.assert.isEqualTo(futureAt)
    item(dueId).assert.isNull()
  }

  @Test
  fun `finished waiting job lets the item be counted`() {
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    addTranslationItem(testData.cartTotalDe, recheckAfter = null, waitingForJobId = clear.id)
    setStatus(clear, BatchJobStatus.SUCCESS)

    sweeper.sweep()

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      items().assert.isEmpty()
    }
  }

  @Test
  fun `sweeper starts a project with only due items and not one with only future items`() {
    batchJobConcurrentLauncher.pause = true
    save()
    val itemId = addTranslationItem(testData.cartTotalDe, recheckAfter = Date(T0 + 60_000))

    sweeper.sweep()
    workJobCount().assert.isEqualTo(0)

    jdbcTemplate.update("update notification_pending_item set recheck_after = ? where id = ?", Timestamp(T0), itemId)
    sweeper.sweep()
    workJobCount().assert.isEqualTo(1)
  }

  @Test
  fun `deleted waiting job row releases the item`() {
    save()
    addTranslationItem(testData.cartTotalDe, recheckAfter = null, waitingForJobId = -1)

    run()

    items().assert.isEmpty()
  }

  @Test
  fun `cancelled and failed jobs release items`() {
    val cancelled = testData.addJob(BatchJobType.MACHINE_TRANSLATE, BatchJobStatus.CANCELLED)
    val failed = testData.addJob(BatchJobType.AUTO_TRANSLATE, BatchJobStatus.FAILED)
    save()
    addTranslationItem(testData.cartTotalDe, recheckAfter = null, waitingForJobId = cancelled.id)
    addTranslationItem(testData.cartPayDe, recheckAfter = null, waitingForJobId = failed.id)

    run()

    items().assert.isEmpty()
  }

  @Test
  fun `QA_CHECK and AI_REVIEW waits end with the job`() {
    val qa = testData.addJob(BatchJobType.QA_CHECK)
    val aiReview = testData.addJob(BatchJobType.AI_REVIEW)
    save()
    setTargetOnCartTotalDe(qa, BatchJobType.QA_CHECK)
    setTarget(aiReview, "[${testData.cartPayDe.self.id}]")
    val qaItem = addTranslationItem(testData.cartTotalDe)
    val aiItem = addTranslationItem(testData.cartPayDe)

    run()
    item(qaItem)!!.waitingForJobId.assert.isEqualTo(qa.id)
    item(aiItem)!!.waitingForJobId.assert.isEqualTo(aiReview.id)

    setStatus(qa, BatchJobStatus.SUCCESS)
    setStatus(aiReview, BatchJobStatus.SUCCESS)
    run()
    items().assert.isEmpty()
  }

  @Test
  fun `stale translation with QA off does not wait`() {
    save()
    staleCount().assert.isGreaterThan(0)
    addTranslationItem(testData.cartTotalDe)

    run()

    items().assert.isEmpty()
  }

  @Test
  fun `items left after a budget stop are counted later and waiting items get a later recheck`() {
    listOf(testData.cartTotalDe, testData.cartTotalFr, testData.cartEmptyDe, testData.cartPayDe)
      .forEach { testData.addPendingAiReview(it) }
    save()
    notificationsProperties.pageSize = 2
    notificationsProperties.runBudgetInMs = 0
    listOf(testData.cartTotalDe, testData.cartTotalFr, testData.cartEmptyDe, testData.cartPayDe)
      .forEach { addTranslationItem(it) }
    val readyId = addNewKeyItem()

    run()
    item(readyId).assert.isNotNull()

    repeat(2) { run() }
    item(readyId).assert.isNull()
    items().assert.hasSize(4)
    items().forEach {
      it.recheckAfter!!
        .after(Date(T0))
        .assert
        .isTrue()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `new items left after a budget stop are counted with no new change`() {
    save()
    projectSupplier = { testData.project }
    notificationsProperties.pageSize = 2
    notificationsProperties.runBudgetInMs = 0
    performProjectAuthPost(
      "keys",
      mapOf("name" to "big.key", "translations" to mapOf("en" to "Big", "de" to "Groß", "fr" to "Grand")),
    ).andIsCreated

    run()
    pendingRevisionCount().assert.isEqualTo(1)

    repeat(10) { run() }
    pendingRevisionCount().assert.isEqualTo(0)
    items().assert.isEmpty()
  }

  @Test
  fun `flag that never clears is counted after 4 hours`() {
    testData.addPendingAiReview(testData.cartTotalDe)
    save()
    val itemId = addTranslationItem(testData.cartTotalDe)

    run()
    item(itemId)!!.flagWaitSince.assert.isEqualTo(Date(T0))
    item(itemId)!!.recheckAfter.assert.isEqualTo(Date(T0 + Duration.ofMinutes(1).toMillis()))

    setForcedDate(Date(T0 + Duration.ofMinutes(239).toMillis()))
    run()
    item(itemId)!!.recheckAfter.assert.isEqualTo(Date(T0 + FOUR_HOURS))

    setForcedDate(Date(T0 + FOUR_HOURS))
    run()
    item(itemId).assert.isNull()
  }

  @Test
  fun `a job wait ends after 4 hours and the later flag wait gets its own 4 hours`() {
    testData.addPendingAiReview(testData.cartTotalDe)
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    setTarget(clear, "[${testData.cartTotal.self.id}]")
    val itemId = addTranslationItem(testData.cartTotalDe)

    run()
    item(itemId)!!.waitingForJobId.assert.isEqualTo(clear.id)
    item(itemId)!!.recheckAfter.assert.isEqualTo(Date(T0 + FOUR_HOURS))

    setForcedDate(Date(T0 + FOUR_HOURS - 1))
    run()
    item(itemId)!!.waitingForJobId.assert.isEqualTo(clear.id)

    val jobWaitEnd = T0 + FOUR_HOURS
    setForcedDate(Date(jobWaitEnd))
    run()
    item(itemId)!!.waitingForJobId.assert.isNull()
    item(itemId)!!.flagWaitSince.assert.isEqualTo(Date(jobWaitEnd))

    setForcedDate(Date(jobWaitEnd + FOUR_HOURS))
    jdbcTemplate.update("update notification_pending_item set recheck_after = ? where id = ?", Timestamp(T0), itemId)
    run()
    item(itemId).assert.isNull()
  }

  @Test
  fun `overdue gauge counts flag waits only`() {
    batchJobConcurrentLauncher.pause = true
    val clear = testData.addJob(BatchJobType.CLEAR_TRANSLATIONS)
    save()
    addTranslationItem(testData.cartTotalDe, recheckAfter = null, waitingForJobId = clear.id)

    sweeper.sweep()
    overdueAge().assert.isEqualTo(0.0)

    addTranslationItem(testData.cartPayDe, recheckAfter = Date(T0 - 90_000))
    sweeper.sweep()
    overdueAge().assert.isEqualTo(90.0)
  }

  data class ItemRow(
    val id: Long,
    val waitingForJobId: Long?,
    val recheckAfter: Date?,
    val flagWaitSince: Date?,
  )

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
  }

  private fun run() {
    executeInNewTransaction { runner.run(testData.project.id) }
  }

  private fun setTargetOnCartTotalDe(
    job: BatchJob,
    type: BatchJobType,
  ) = setTargetOnKey(job, type, testData.cartTotal.self.id)

  private fun setTargetOnKey(
    job: BatchJob,
    type: BatchJobType,
    keyId: Long,
  ) {
    val languageId = testData.german.self.id
    when (type) {
      BatchJobType.AUTO_TRANSLATE, BatchJobType.QA_CHECK ->
        setTarget(job, """[{"keyId": $keyId, "languageId": $languageId}]""")
      BatchJobType.MACHINE_TRANSLATE, BatchJobType.PRE_TRANSLATE_BT_TM ->
        jdbcTemplate.update(
          "update tolgee_batch_job set target_product = cast(? as jsonb) where id = ?",
          """{"keyIds": [$keyId], "languageIds": [$languageId], "order": "KEY_MAJOR"}""",
          job.id,
        )
      BatchJobType.AI_REVIEW -> setTarget(job, "[${testData.cartTotalDe.self.id}]")
      else -> setTarget(job, "[$keyId]")
    }
  }

  private fun setTarget(
    job: BatchJob,
    target: String,
  ) {
    jdbcTemplate.update("update tolgee_batch_job set target = cast(? as jsonb) where id = ?", target, job.id)
  }

  private fun setStatus(
    job: BatchJob,
    status: BatchJobStatus,
  ) {
    jdbcTemplate.update("update tolgee_batch_job set status = ? where id = ?", status.name, job.id)
  }

  private fun addTranslationItem(
    translation: TranslationBuilder,
    recheckAfter: Date? = Date(T0),
    waitingForJobId: Long? = null,
  ): Long =
    insertItem(
      "TRANSLATIONS_TO_CHECK",
      translation.self.id,
      translation.self.key.id,
      translation.self.language.id,
      recheckAfter,
      waitingForJobId,
    )

  private fun addNewKeyItem(): Long {
    val keyId = testData.cartPay.self.id
    return insertItem("NEW_KEYS", keyId, keyId, 0, Date(T0), null)
  }

  private fun insertItem(
    type: String,
    itemId: Long,
    keyId: Long,
    languageId: Long,
    recheckAfter: Date?,
    waitingForJobId: Long?,
  ): Long =
    jdbcTemplate.queryForObject(
      """
      insert into notification_pending_item
        (project_id, type, item_id, key_id, language_id, waiting_for_job_id, recheck_after, created_at)
      values (?, ?, ?, ?, ?, ?, ?, ?)
      returning id
      """,
      Long::class.java,
      testData.project.id,
      type,
      itemId,
      keyId,
      languageId,
      waitingForJobId,
      recheckAfter?.let { Timestamp(it.time) },
      Timestamp(T0),
    )!!

  private fun items(): List<ItemRow> =
    jdbcTemplate.query(
      """
      select id, waiting_for_job_id, recheck_after, flag_wait_since
      from notification_pending_item where project_id = ? order by id
      """,
      { rs, _ ->
        ItemRow(
          rs.getLong("id"),
          rs.getObject("waiting_for_job_id") as Long?,
          rs.getTimestamp("recheck_after")?.let { Date(it.time) },
          rs.getTimestamp("flag_wait_since")?.let { Date(it.time) },
        )
      },
      testData.project.id,
    )

  private fun item(id: Long): ItemRow? = items().find { it.id == id }

  private fun staleCount(): Int =
    jdbcTemplate.queryForObject(
      "select count(*) from translation where id = ? and qa_checks_stale",
      Int::class.java,
      testData.cartTotalDe.self.id,
    )!!

  private fun pendingRevisionCount(): Int =
    jdbcTemplate.queryForObject(
      "select count(*) from notification_pending_revision where project_id = ?",
      Int::class.java,
      testData.project.id,
    )!!

  private fun workJobCount(): Int =
    jdbcTemplate.queryForObject(
      "select count(*) from tolgee_batch_job where project_id = ? and type = 'NOTIFICATION_WORK'",
      Int::class.java,
      testData.project.id,
    )!!

  private fun overdueAge(): Double =
    meterRegistry
      .get("tolgee.notifications.items.overdue.max.age.seconds")
      .gauge()
      .value()

  companion object {
    private const val T0 = 1_800_000_000_000
    private val FOUR_HOURS = Duration.ofHours(4).toMillis()
  }
}
