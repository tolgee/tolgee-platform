package io.tolgee.ee.notification

import io.tolgee.AbstractSpringTest
import io.tolgee.batch.data.BatchJobType
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.service.notification.work.NotificationWorkRunner
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.util.Date

class NotificationWaitEeTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var runner: NotificationWorkRunner

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.QA_CHECKS)
    setForcedDate(Date(T0))
    testData = WorkNotificationsTestData()
    testData.enableQa(qaOffLanguage = testData.french)
  }

  @AfterEach
  fun cleanup() {
    enabledFeaturesProvider.forceEnabled = null
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `stale translation with QA on waits, except in a language with QA off`() {
    testDataService.saveTestData(testData.root)
    val germanItem = addTranslationItem(testData.cartTotalDe)
    val frenchItem = addTranslationItem(testData.cartTotalFr)

    run()

    recheckAfter(germanItem).assert.isEqualTo(Date(T0 + 60_000))
    exists(frenchItem).assert.isFalse()
  }

  @Test
  fun `QA_CHECK ends while still stale - one look, later recheck, next item counted`() {
    val qa = testData.addJob(BatchJobType.QA_CHECK, BatchJobStatus.SUCCESS)
    testDataService.saveTestData(testData.root)
    val staleItem = addTranslationItem(testData.cartTotalDe, waitingForJobId = qa.id)
    val keyId = testData.cartPay.self.id
    val readyItem = insertItem("NEW_KEYS", keyId, keyId, 0, Date(T0), null)

    run()

    recheckAfter(staleItem).assert.isEqualTo(Date(T0 + 60_000))
    jdbcTemplate
      .queryForObject(
        "select waiting_for_job_id from notification_pending_item where id = ?",
        Long::class.java,
        staleItem,
      ).assert
      .isNull()
    exists(readyItem).assert.isFalse()
  }

  private fun run() {
    executeInNewTransaction { runner.run(testData.project.id) }
  }

  private fun addTranslationItem(
    translation: TranslationBuilder,
    waitingForJobId: Long? = null,
  ): Long =
    insertItem(
      "TRANSLATIONS_TO_CHECK",
      translation.self.id,
      translation.self.key.id,
      translation.self.language.id,
      Date(T0).takeIf { waitingForJobId == null },
      waitingForJobId,
    )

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

  private fun recheckAfter(itemId: Long): Date? =
    jdbcTemplate
      .queryForObject(
        "select recheck_after from notification_pending_item where id = ?",
        Timestamp::class.java,
        itemId,
      )?.let { Date(it.time) }

  private fun exists(itemId: Long): Boolean =
    jdbcTemplate.queryForObject(
      "select count(*) from notification_pending_item where id = ?",
      Int::class.java,
      itemId,
    )!! > 0

  companion object {
    private const val T0 = 1_800_000_000_000
  }
}
