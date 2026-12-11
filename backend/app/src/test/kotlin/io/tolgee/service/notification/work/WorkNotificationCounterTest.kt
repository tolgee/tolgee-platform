package io.tolgee.service.notification.work

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.SystemActor
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationType.NEW_KEYS
import io.tolgee.model.notifications.NotificationType.TRANSLATIONS_TO_CHECK
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.notification.ProjectNotificationRule
import io.tolgee.service.notification.summary.SummaryScheduleService
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationListener
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.PayloadApplicationEvent
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import java.sql.Timestamp
import java.time.Duration

class WorkNotificationCounterTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  @MockitoSpyBean
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var runner: NotificationWorkRunner

  private val notificationsProperties get() = tolgeeProperties.notifications

  @Autowired
  lateinit var notificationSettingsService: NotificationSettingsService

  @Autowired
  lateinit var summaryScheduleService: SummaryScheduleService

  private val workEvents = mutableListOf<OnNotificationsChangedForUser>()

  private val workEventListener =
    ApplicationListener<PayloadApplicationEvent<*>> { event ->
      (event.payload as? OnNotificationsChangedForUser)?.takeIf { it.workNotificationsChanged }?.let {
        workEvents.add(
          it,
        )
      }
    }

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    setForcedDate()
    workEvents.clear()
    (applicationContext as ConfigurableApplicationContext).addApplicationListener(workEventListener)
    jdbcTemplate.update(
      "insert into notification_review_day (project_id, day, count) values (?, current_date, 10)",
      testData.project.id,
    )
  }

  @AfterEach
  fun cleanup() {
    notificationsProperties.pageSize = 500
    (applicationContext as ConfigurableApplicationContext).removeApplicationListener(workEventListener)
    clearForcedDate()
    Mockito.reset(jdbcTemplate)
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `the same author again does not count, a closed notification starts again`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)

    moveCurrentDate(Duration.ofMinutes(20))
    changed(testData.cartTotalDe, testData.tom)
    count()
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)

    moveCurrentDate(Duration.ofMinutes(100))
    close(testData.anna.id)
    moveCurrentDate(Duration.ofMinutes(60))
    changed(testData.cartTotalDe, testData.tom)
    count()
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    closedNumbersOf(testData.anna.id).assert.containsExactly(1)
  }

  @Test
  fun `own change then somebody else's gives the first author +1`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isNull()
    skippedUserOf(testData.cartTotalDe).assert.isEqualTo(testData.tom.self.id)

    changed(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.eva.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    skippedUserOf(testData.cartTotalDe).assert.isNull()
  }

  @Test
  fun `Tom, then Anna, then Tom gives Anna the item once`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    changedBy(testData.cartTotalDe, testData.anna.id)
    count()
    changed(testData.cartTotalDe, testData.tom)
    count()

    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  @Test
  fun `Tom, Tom, then Eva gives Tom +1`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    changed(testData.cartTotalDe, testData.tom)
    count()
    changed(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  @Test
  fun `own change after the notification closed, then somebody else's gives +1`() {
    changed(testData.cartTotalDe, testData.eva)
    count()
    close(testData.tom.self.id)
    moveCurrentDate(Duration.ofMinutes(1))
    changed(testData.cartTotalDe, testData.tom)
    count()
    changed(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    closedNumbersOf(testData.tom.self.id).assert.containsExactly(1)
  }

  @Test
  fun `two authors in one run both get +1`() {
    changed(testData.cartTotalDe, testData.tom)
    changed(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.eva.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  @Test
  fun `own change and a Tolgee AI change in one run, then somebody else's, gives no second +1`() {
    changed(testData.cartTotalDe, testData.tom)
    changedBy(testData.cartTotalDe, testData.tom.self.id, SystemActor.AI_TRANSLATOR)
    count()
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)

    changed(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  @Test
  fun `not reviewed first, then outdated, reaches edit-only translators once`() {
    changed(testData.cartTotalDe, testData.eva)
    count()
    numberOf(testData.jana.self.id, TRANSLATIONS_TO_CHECK).assert.isNull()

    jdbcTemplate.update("update translation set outdated = true where id = ?", testData.cartTotalDe.self.id)
    changed(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.jana.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    reasonsOf(testData.jana.self.id).assert.isEqualTo(mapOf("OUTDATED" to 1))
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    reasonsOf(testData.tom.self.id).assert.isEqualTo(mapOf("NOT_REVIEWED" to 1))
  }

  @Test
  fun `French cleared, then German cleared, gives the key to German-only people`() {
    cleared(testData.cartTotalFr, testData.tom)
    count()
    numberOf(testData.jana.self.id, NEW_KEYS).assert.isNull()
    numberOf(testData.marek.self.id, NEW_KEYS).assert.isEqualTo(1)

    cleared(testData.cartTotalDe, testData.eva)
    count()

    numberOf(testData.jana.self.id, NEW_KEYS).assert.isEqualTo(1)
    numberOf(testData.marek.self.id, NEW_KEYS).assert.isEqualTo(1)
    numberOf(testData.tom.self.id, NEW_KEYS).assert.isEqualTo(1)
  }

  @Test
  fun `two languages cleared in one run count the key once`() {
    cleared(testData.cartTotalFr, testData.tom)
    cleared(testData.cartTotalDe, testData.tom)
    count()

    numberOf(testData.marek.self.id, NEW_KEYS).assert.isEqualTo(1)
    numberOf(testData.jana.self.id, NEW_KEYS).assert.isEqualTo(1)
  }

  @Test
  fun `a second run of the same items changes nothing`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    changed(testData.cartTotalDe, testData.tom)
    count()

    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isNull()
  }

  @Test
  fun `a read notification becomes unread when its number grows`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    jdbcTemplate.update("update notification set seen = true where user_id = ?", testData.anna.id)

    changed(testData.cartEmptyDe, testData.tom)
    count()

    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(2)
    jdbcTemplate
      .queryForObject("select seen from notification where user_id = ?", Boolean::class.java, testData.anna.id)
      .assert
      .isFalse()
  }

  @Test
  fun `one event per changed person per run, whatever the number of pages`() {
    notificationsProperties.pageSize = 2
    addFiveItems()

    count()

    workEvents
      .map { it.userId }
      .assert
      .containsExactlyInAnyOrder(
        testData.anna.id,
        testData.eva.self.id,
        testData.jana.self.id,
        testData.marek.self.id,
      )
  }

  @Test
  fun `each person's row is written once per run, whatever the number of pages`() {
    notificationsProperties.pageSize = 2
    addFiveItems()
    Mockito.clearInvocations(jdbcTemplate)

    count()

    verify(jdbcTemplate).batchUpdate(
      argThat<String> { trimStart().startsWith("insert into notification (") },
      any<Collection<Any>>(),
      any(),
      any(),
    )
    numberOf(testData.eva.self.id, NEW_KEYS).assert.isEqualTo(3)
    numberOf(testData.eva.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(2)
  }

  @Test
  fun `the statement count does not grow with the page size`() {
    newKey(testData.cartTotal, testData.tom)
    newKey(testData.cartEmpty, testData.tom)
    val small = statementsOfOneRun()

    newKey(testData.cartPay, testData.tom)
    listOf(testData.cartTotalDe, testData.cartTotalFr, testData.cartEmptyDe, testData.cartPayDe)
      .forEach { changed(it, testData.tom) }
    val big = statementsOfOneRun()

    big.assert.isEqualTo(small)
    verify(jdbcTemplate, atLeast(1)).batchUpdate(any<String>(), any<Collection<Any>>(), any(), any())
  }

  @Test
  fun `an item that throws in Kotlin is dropped and the others are counted`() {
    jdbcTemplate.update("update translation set state = 99 where id = ?", testData.cartTotalDe.self.id)
    changed(testData.cartTotalDe, testData.tom)
    changed(testData.cartEmptyDe, testData.tom)

    count()

    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    pendingCount().assert.isEqualTo(0)
  }

  @Test
  fun `an item whose key was hard-deleted is dropped without an error`() {
    pending("NEW_KEYS", itemId = -1, keyId = -1, languageId = 0, authorId = testData.tom.self.id)
    newKey(testData.cartPay, testData.tom)

    count()

    numberOf(testData.anna.id, NEW_KEYS).assert.isEqualTo(1)
    pendingCount().assert.isEqualTo(0)
  }

  @Test
  fun `importer gets Tolgee AI translations but not their own keys`() {
    newKey(testData.cartTotal, testData.tom)
    changedBy(testData.cartTotalDe, testData.tom.self.id, SystemActor.AI_TRANSLATOR)

    count()

    numberOf(testData.tom.self.id, NEW_KEYS).assert.isNull()
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  @Test
  fun `deleted author's items are still counted for the others`() {
    changedBy(testData.cartTotalDe, authorId = 999_999_999)

    count()

    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  private fun addFiveItems() {
    listOf(testData.cartTotal, testData.cartEmpty, testData.cartPay).forEach { newKey(it, testData.tom) }
    changed(testData.cartTotalDe, testData.tom)
    changed(testData.cartEmptyDe, testData.tom)
  }

  private fun statementsOfOneRun(): Int {
    Mockito.clearInvocations(jdbcTemplate)
    count()
    return Mockito.mockingDetails(jdbcTemplate).invocations.size
  }

  @Test
  fun `count skips a muted project and narrows to project languages`() {
    projectSetting(testData.eva.self, ProjectNotificationRule(muted = true))
    projectSetting(testData.tom.self, ProjectNotificationRule(languageIds = listOf(testData.french.self.id)))

    changed(testData.cartTotalDe, testData.jana)
    count()

    numberOf(testData.eva.self.id, TRANSLATIONS_TO_CHECK).assert.isNull()
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isNull()
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
  }

  @Test
  fun `counted once per period and own changes skipped`() {
    changedBy(testData.cartTotalDe, testData.anna.id)
    count()
    summaryOf(testData.anna.id).assert.isNull()

    changed(testData.cartTotalDe, testData.tom)
    count()
    moveCurrentDate(Duration.ofMinutes(20))
    changed(testData.cartTotalDe, testData.tom)
    count()

    summaryOf(testData.anna.id).assert.isEqualTo(1)
    summaryReasonsOf(testData.anna.id).assert.isEqualTo(reasonsOf(testData.anna.id))
  }

  @Test
  fun `bell and summary disagree after a summary reset`() {
    changed(testData.cartTotalDe, testData.tom)
    count()
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    summaryOf(testData.anna.id).assert.isEqualTo(1)

    moveCurrentDate(Duration.ofMinutes(30))
    resetSummary(testData.anna.id)

    moveCurrentDate(Duration.ofMinutes(30))
    changedBy(testData.cartTotalDe, testData.anna.id)
    count()
    skippedUserOf(testData.cartTotalDe).assert.isNull()
    skippedSummaryUserOf(testData.cartTotalDe).assert.isEqualTo(testData.anna.id)

    moveCurrentDate(Duration.ofMinutes(30))
    changed(testData.cartTotalDe, testData.tom)
    count()
    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    summaryOf(testData.anna.id).assert.isEqualTo(1)
  }

  @Test
  fun `no counter with the summary off or for a project not in the summary`() {
    executeInNewTransaction {
      summaryScheduleService.setFrequency(userAccountService.get(testData.anna.id), SummaryFrequency.OFF)
    }
    projectSetting(
      testData.eva.self,
      ProjectNotificationRule(overrides = mapOf("TRANSLATIONS_TO_CHECK" to mapOf("EMAIL" to true))),
    )

    changed(testData.cartTotalDe, testData.jana)
    count()

    numberOf(testData.anna.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    numberOf(testData.tom.self.id, TRANSLATIONS_TO_CHECK).assert.isEqualTo(1)
    summaryOf(testData.anna.id).assert.isNull()
    summaryOf(testData.tom.self.id).assert.isNull()
    summaryOf(testData.eva.self.id).assert.isEqualTo(1)
  }

  private fun summaryOf(userId: Long): Int? =
    jdbcTemplate
      .queryForList(
        "select number from notification_summary_counter where user_id = ? and project_id = ? and type = ?",
        Int::class.java,
        userId,
        testData.project.id,
        TRANSLATIONS_TO_CHECK.name,
      ).singleOrNull()

  private fun summaryReasonsOf(userId: Long): Map<String, Int> =
    parseReasons(
      jdbcTemplate.queryForObject(
        "select reason_counts::text from notification_summary_counter where user_id = ? and type = ?",
        String::class.java,
        userId,
        TRANSLATIONS_TO_CHECK.name,
      ),
    )

  private fun resetSummary(userId: Long) {
    jdbcTemplate.update(
      "update notification_summary_counter set number = 0, reason_counts = null, since = ? where user_id = ?",
      Timestamp(currentDateProvider.date.time),
      userId,
    )
  }

  private fun skippedSummaryUserOf(translation: TranslationBuilder): Long? =
    jdbcTemplate
      .queryForList(
        "select skipped_summary_user_id from notification_item where type = 'TRANSLATIONS_TO_CHECK' and item_id = ?",
        Long::class.java,
        translation.self.id,
      ).single()

  private fun projectSetting(
    user: UserAccount,
    setting: ProjectNotificationRule,
  ) {
    executeInNewTransaction { notificationSettingsService.saveProjectSetting(user, testData.project, setting) }
  }

  private fun count() {
    executeInNewTransaction { runner.run(testData.project.id) }
  }

  private fun changed(
    translation: TranslationBuilder,
    author: UserAccountBuilder,
  ) = changedBy(translation, author.self.id)

  private fun changedBy(
    translation: TranslationBuilder,
    authorId: Long,
    systemActor: SystemActor? = null,
  ) = pending(
    "TRANSLATIONS_TO_CHECK",
    translation.self.id,
    translation.self.key.id,
    translation.self.language.id,
    authorId,
    systemActor,
  )

  private fun cleared(
    translation: TranslationBuilder,
    author: UserAccountBuilder,
  ) {
    jdbcTemplate.update("update translation set text = '' where id = ?", translation.self.id)
    pending(
      "TRANSLATIONS_TO_CHECK",
      translation.self.id,
      translation.self.key.id,
      translation.self.language.id,
      author.self.id,
      cleared = true,
    )
  }

  private fun newKey(
    key: KeyBuilder,
    author: UserAccountBuilder,
  ) = pending("NEW_KEYS", key.self.id, key.self.id, 0, author.self.id)

  private fun pending(
    type: String,
    itemId: Long,
    keyId: Long,
    languageId: Long,
    authorId: Long,
    systemActor: SystemActor? = null,
    cleared: Boolean = false,
  ) {
    val now = Timestamp(currentDateProvider.date.time)
    jdbcTemplate.update(
      """
      insert into notification_pending_item
        (project_id, type, item_id, key_id, language_id, cleared, author_id, system_actor, recheck_after, created_at)
      values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      """,
      testData.project.id,
      type,
      itemId,
      keyId,
      languageId,
      cleared,
      authorId,
      systemActor?.name,
      now,
      now,
    )
  }

  private fun close(userId: Long) {
    jdbcTemplate.update(
      "update notification set ended_at = ? where user_id = ? and ended_at is null",
      Timestamp(currentDateProvider.date.time),
      userId,
    )
  }

  private fun numberOf(
    userId: Long,
    type: NotificationType,
  ): Int? =
    jdbcTemplate
      .queryForList(
        "select number from notification where user_id = ? and project_id = ? and type = ? and ended_at is null",
        Int::class.java,
        userId,
        testData.project.id,
        type.name,
      ).singleOrNull()

  private fun closedNumbersOf(userId: Long): List<Int?> =
    jdbcTemplate.queryForList(
      "select number from notification where user_id = ? and ended_at is not null",
      Int::class.java,
      userId,
    )

  private fun reasonsOf(userId: Long): Map<String, Int> =
    parseReasons(
      jdbcTemplate.queryForObject(
        "select reason_counts::text from notification where user_id = ? and type = ? and ended_at is null",
        String::class.java,
        userId,
        TRANSLATIONS_TO_CHECK.name,
      ),
    )

  private fun parseReasons(json: String?): Map<String, Int> =
    objectMapper.readValue(json, Map::class.java).mapKeys { it.key as String }.mapValues {
      (it.value as Number).toInt()
    }

  private fun skippedUserOf(translation: TranslationBuilder): Long? =
    jdbcTemplate
      .queryForList(
        "select skipped_user_id from notification_item where type = 'TRANSLATIONS_TO_CHECK' and item_id = ?",
        Long::class.java,
        translation.self.id,
      ).single()

  private fun pendingCount(): Int =
    jdbcTemplate.queryForObject(
      "select count(*) from notification_pending_item where project_id = ?",
      Int::class.java,
      testData.project.id,
    )!!
}
