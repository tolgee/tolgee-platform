package io.tolgee.service.notification.work

import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationListener
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.PayloadApplicationEvent
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Duration
import java.util.Date

class WorkNotificationActivityTest : AuthorizedControllerTest() {
  private lateinit var testData: WorkNotificationsTestData
  private lateinit var toCheck: Notification
  private lateinit var newKeys: Notification
  private lateinit var olderToCheck: Notification
  private lateinit var olderNewKeys: Notification

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var runner: NotificationWorkRunner

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  private val workEventUserIds = mutableListOf<Long>()

  private val workEventListener =
    ApplicationListener<PayloadApplicationEvent<*>> { event ->
      (event.payload as? OnNotificationsChangedForUser)
        ?.takeIf { it.workNotificationsChanged }
        ?.let { workEventUserIds.add(it.userId) }
    }

  @BeforeEach
  fun setup() {
    setForcedDate(Date(1_800_000_000_000))
    testData = WorkNotificationsTestData()
    toCheck = addEvaNotification(NotificationType.TRANSLATIONS_TO_CHECK)
    newKeys = addEvaNotification(NotificationType.NEW_KEYS)
    olderToCheck = addEndedEvaNotification(NotificationType.TRANSLATIONS_TO_CHECK)
    olderNewKeys = addEndedEvaNotification(NotificationType.NEW_KEYS)
    testDataService.saveTestData(testData.root)
    loginAsUser(testData.eva.self.username)
    workEventUserIds.clear()
    (applicationContext as ConfigurableApplicationContext).addApplicationListener(workEventListener)
  }

  @AfterEach
  fun cleanup() {
    (applicationContext as ConfigurableApplicationContext).removeApplicationListener(workEventListener)
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `ping after the away time closes open work notifications`() {
    setLastActivity(Duration.ofMinutes(31))

    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    endedAt(toCheck).assert.isNotNull()
    endedAt(newKeys).assert.isNotNull()
  }

  @Test
  fun `ping within the away time keeps them`() {
    setLastActivity(Duration.ofMinutes(5))

    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    endedAt(toCheck).assert.isNull()
    lastActivity().assert.isEqualTo(Timestamp(currentDateProvider.date.time))
  }

  @Test
  fun `a delayed ping does not move the last activity back`() {
    setLastActivity(Duration.ofMinutes(-1))
    val later = lastActivity()

    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    lastActivity().assert.isEqualTo(later)
  }

  @Test
  fun `item after closing starts a new notification at 1 also when the closed one counted it`() {
    jdbcTemplate.update("delete from notification where id in (?, ?)", toCheck.id, olderToCheck.id)
    changedByTom()
    count()
    val first = openToCheckIds().single()

    performAuthPut("/v2/notifications/$first/close", null).andIsOk
    moveCurrentDate(Duration.ofMinutes(1))
    changedByTom()
    count()

    numbers(ended = false).assert.containsExactly(1)
    numbers(ended = true).assert.containsExactly(1)
  }

  @Test
  fun `close ends only the user's own notification`() {
    loginAsUser(testData.anna.username)
    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsNotFound
    endedAt(toCheck).assert.isNull()

    loginAsUser(testData.eva.self.username)
    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsOk
    endedAt(toCheck).assert.isNotNull()
    endedAt(newKeys).assert.isNull()
  }

  @Test
  fun `closing tells the bell that work notifications changed`() {
    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsOk

    workEventUserIds.assert.containsExactly(testData.eva.self.id)
  }

  @Test
  fun `coming back after time away tells the bell that work notifications changed`() {
    setLastActivity(Duration.ofMinutes(31))

    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    workEventUserIds.assert.containsExactly(testData.eva.self.id)
  }

  @Test
  fun `a click and coming back after time away are counted as ended work notifications`() {
    val clicks = counterCount("tolgee.notifications.work.ended", "reason", "click")
    val aways = counterCount("tolgee.notifications.work.ended", "reason", "away")

    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsOk
    setLastActivity(Duration.ofMinutes(31))
    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    counterCount("tolgee.notifications.work.ended", "reason", "click").assert.isEqualTo(clicks + 1)
    counterCount("tolgee.notifications.work.ended", "reason", "away").assert.isEqualTo(aways + 1)
  }

  @Test
  fun `a second click on an ended notification is not counted and does not tell the bell again`() {
    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsOk
    val clicks = counterCount("tolgee.notifications.work.ended", "reason", "click")
    val firstEnd = endedAt(toCheck)
    workEventUserIds.clear()

    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsOk

    counterCount("tolgee.notifications.work.ended", "reason", "click").assert.isEqualTo(clicks)
    endedAt(toCheck).assert.isEqualTo(firstEnd)
    workEventUserIds.assert.isEmpty()
  }

  @Test
  fun `a ping within the away time does not tell the bell anything`() {
    setLastActivity(Duration.ofMinutes(5))

    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    workEventUserIds.assert.isEmpty()
  }

  @Test
  fun `closing keeps the older ended notifications`() {
    performAuthPut("/v2/notifications/${toCheck.id}/close", null).andIsOk

    exists(toCheck).assert.isTrue()
    exists(olderToCheck).assert.isTrue()
  }

  @Test
  fun `coming back after time away keeps the older ended notifications`() {
    setLastActivity(Duration.ofMinutes(31))

    performAuthPost("/v2/notifications/activity-ping", null).andIsOk

    exists(toCheck).assert.isTrue()
    exists(olderToCheck).assert.isTrue()
    exists(olderNewKeys).assert.isTrue()
  }

  private fun addEndedEvaNotification(notificationType: NotificationType) =
    testData.addWorkNotification(
      testData.eva,
      notificationType,
      started = Date(currentDateProvider.date.time - 3 * 3_600_000),
      ended = Date(currentDateProvider.date.time - 2 * 3_600_000),
    )

  private fun exists(notification: Notification): Boolean =
    jdbcTemplate.queryForObject(
      "select count(*) from notification where id = ?",
      Long::class.java,
      notification.id,
    ) == 1L

  private fun addEvaNotification(notificationType: NotificationType) =
    testData.addWorkNotification(testData.eva, notificationType, Date(currentDateProvider.date.time - 3_600_000))

  private fun setLastActivity(ago: Duration) {
    jdbcTemplate.update(
      "update user_account set last_web_activity_at = ? where id = ?",
      Timestamp(currentDateProvider.date.time - ago.toMillis()),
      testData.eva.self.id,
    )
  }

  private fun lastActivity(): Timestamp? =
    jdbcTemplate.queryForObject(
      "select last_web_activity_at from user_account where id = ?",
      Timestamp::class.java,
      testData.eva.self.id,
    )

  private fun endedAt(notification: Notification): Timestamp? =
    jdbcTemplate.queryForObject(
      "select ended_at from notification where id = ?",
      Timestamp::class.java,
      notification.id,
    )

  private fun changedByTom() {
    val translation = testData.cartTotalDe.self
    jdbcTemplate.update(
      """
      insert into notification_pending_item
        (project_id, type, item_id, key_id, language_id, cleared, author_id, recheck_after, created_at)
      values (?, 'TRANSLATIONS_TO_CHECK', ?, ?, ?, false, ?, ?, ?)
      """,
      testData.project.id,
      translation.id,
      translation.key.id,
      translation.language.id,
      testData.tom.self.id,
      Timestamp(currentDateProvider.date.time),
      Timestamp(currentDateProvider.date.time),
    )
  }

  private fun count() {
    executeInNewTransaction { runner.run(testData.project.id) }
  }

  private fun openToCheckIds(): List<Long?> =
    jdbcTemplate.queryForList(
      "select id from notification where user_id = ? and type = 'TRANSLATIONS_TO_CHECK' and ended_at is null",
      Long::class.java,
      testData.eva.self.id,
    )

  private fun numbers(ended: Boolean): List<Int?> =
    jdbcTemplate.queryForList(
      "select number from notification where user_id = ? and type = 'TRANSLATIONS_TO_CHECK' " +
        "and (ended_at is not null) = ?",
      Int::class.java,
      testData.eva.self.id,
      ended,
    )

  private fun counterCount(
    name: String,
    vararg tags: String,
  ): Double =
    meterRegistry
      .find(name)
      .tags(*tags)
      .counter()
      ?.count() ?: 0.0
}
