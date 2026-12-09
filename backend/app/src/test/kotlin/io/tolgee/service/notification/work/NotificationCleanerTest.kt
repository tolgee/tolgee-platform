package io.tolgee.service.notification.work

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.sql.Date as SqlDate

class NotificationCleanerTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var notificationCleaner: NotificationCleaner

  private val now = Instant.parse("2027-03-01T12:00:00Z")

  private fun save(build: WorkNotificationsTestData.() -> Unit = {}) {
    setForcedDate(Date.from(now))
    testData = WorkNotificationsTestData()
    testData.build()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    notificationCleaner.batchSize = NotificationCleaner.BATCH_SIZE
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `memory row older than every open notification and counter is deleted`() {
    save { open(eva, NotificationType.NEW_KEYS, daysAgo(2)) }
    counter(testData.anna.id, "NEW_KEYS", daysAgo(3))
    item("NEW_KEYS", testData.cartTotal.self.id, daysAgo(4))
    item("NEW_KEYS", testData.cartEmpty.self.id, daysAgo(1))
    item("TRANSLATIONS_TO_CHECK", testData.cartTotalDe.self.id, daysAgo(1))
    notificationCleaner.batchSize = 1

    notificationCleaner.cleanup()

    items().assert.containsExactly("NEW_KEYS" to testData.cartEmpty.self.id)
  }

  @Test
  fun `memory row newer than an open notification stays`() {
    save { open(eva, NotificationType.NEW_KEYS, daysAgo(10)) }
    item("NEW_KEYS", testData.cartTotal.self.id, daysAgo(5))
    item("TRANSLATIONS_TO_CHECK", testData.cartTotalDe.self.id, daysAgo(5))
    counter(testData.anna.id, "TRANSLATIONS_TO_CHECK", daysAgo(6))

    notificationCleaner.cleanup()

    items().assert.containsExactlyInAnyOrder(
      "NEW_KEYS" to testData.cartTotal.self.id,
      "TRANSLATIONS_TO_CHECK" to testData.cartTotalDe.self.id,
    )
  }

  @Test
  fun `memory row older than 30 days is deleted even with an older open notification`() {
    save { open(eva, NotificationType.NEW_KEYS, daysAgo(40)) }
    item("NEW_KEYS", testData.cartTotal.self.id, daysAgo(31))
    item("NEW_KEYS", testData.cartEmpty.self.id, daysAgo(29))

    notificationCleaner.cleanup()

    items().assert.containsExactly("NEW_KEYS" to testData.cartEmpty.self.id)
  }

  @Test
  fun `work notification ended over 14 days ago is deleted and a newer one stays`() {
    save {
      open(eva, NotificationType.NEW_KEYS, daysAgo(100), endedAt = daysAgo(15))
      open(tom, NotificationType.NEW_KEYS, daysAgo(100), endedAt = daysAgo(13))
      open(jana, NotificationType.NEW_KEYS, daysAgo(100))
    }

    notificationCleaner.cleanup()

    jdbcTemplate
      .queryForList("select user_id from notification where project_id = ?", Long::class.java, testData.project.id)
      .assert
      .containsExactlyInAnyOrder(testData.tom.self.id, testData.jana.self.id)
  }

  @Test
  fun `other notifications go 14 days after the last update when read and 90 days when unread`() {
    lateinit var readOld: Notification
    lateinit var readNew: Notification
    lateinit var unreadOld: Notification
    lateinit var unreadVeryOld: Notification
    lateinit var openWork: Notification
    save {
      readOld = other(seen = true)
      readNew = other(seen = true)
      unreadOld = other(seen = false)
      unreadVeryOld = other(seen = false)
      openWork = addWorkNotification(eva, NotificationType.NEW_KEYS, daysAgo(100))
    }
    setReadAndUpdated(readOld, daysAgo(15))
    setReadAndUpdated(readNew, daysAgo(13))
    setReadAndUpdated(unreadOld, daysAgo(89))
    setReadAndUpdated(unreadVeryOld, daysAgo(91))
    setReadAndUpdated(openWork, daysAgo(100), seen = true)

    notificationCleaner.cleanup()

    jdbcTemplate
      .queryForList("select id from notification where user_id = ?", Long::class.java, testData.eva.self.id)
      .assert
      .containsExactlyInAnyOrder(readNew.id, unreadOld.id, openWork.id)
  }

  @Test
  fun `review day older than 90 days is deleted`() {
    save()
    val today = LocalDate.ofInstant(now, ZoneOffset.UTC)
    listOf(91L, 89L).forEach {
      jdbcTemplate.update(
        "insert into notification_review_day (project_id, day, count) values (?, ?, 1)",
        testData.project.id,
        SqlDate.valueOf(today.minusDays(it)),
      )
    }

    notificationCleaner.cleanup()

    jdbcTemplate
      .queryForList(
        "select day from notification_review_day where project_id = ?",
        SqlDate::class.java,
        testData.project.id,
      ).map { it!!.toLocalDate() }
      .assert
      .containsExactly(today.minusDays(89))
  }

  private fun daysAgo(days: Long) = Date.from(now - Duration.ofDays(days))

  private fun WorkNotificationsTestData.other(seen: Boolean): Notification =
    eva
      .addNotification {
        user = eva.self
        type = NotificationType.PASSWORD_CHANGED
        this.seen = seen
      }.self

  private fun setReadAndUpdated(
    notification: Notification,
    updatedAt: Date,
    seen: Boolean = notification.seen,
  ) {
    jdbcTemplate.update(
      "update notification set updated_at = ?, seen = ? where id = ?",
      Timestamp(updatedAt.time),
      seen,
      notification.id,
    )
  }

  private fun open(
    builder: UserAccountBuilder,
    notificationType: NotificationType,
    started: Date,
    endedAt: Date? = null,
  ) {
    testData.addWorkNotification(builder, notificationType, started, ended = endedAt)
  }

  private fun counter(
    userId: Long,
    type: String,
    since: Date,
  ) {
    jdbcTemplate.update(
      "insert into notification_summary_counter (user_id, project_id, type, number, since) values (?, ?, ?, 1, ?)",
      userId,
      testData.project.id,
      type,
      Timestamp(since.time),
    )
  }

  private fun item(
    type: String,
    itemId: Long,
    lastAddedAt: Date,
  ) {
    jdbcTemplate.update(
      "insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at) " +
        "values (?, ?, ?, 0, 'EDIT', ?)",
      testData.project.id,
      type,
      itemId,
      Timestamp(lastAddedAt.time),
    )
  }

  private fun items(): List<Pair<String, Long>> =
    jdbcTemplate.query(
      "select type, item_id from notification_item where project_id = ?",
      { rs, _ -> rs.getString(1) to rs.getLong(2) },
      testData.project.id,
    )
}
