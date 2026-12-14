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
  fun `memory row older than 90 days is deleted, a newer one stays without any open notification`() {
    save()
    item("NEW_KEYS", testData.cartTotal.self.id, daysAgo(91))
    item("NEW_KEYS", testData.cartEmpty.self.id, daysAgo(89))
    item("TRANSLATIONS_TO_CHECK", testData.cartTotalDe.self.id, daysAgo(89))
    notificationCleaner.batchSize = 1

    notificationCleaner.cleanup()

    items().assert.containsExactlyInAnyOrder(
      "NEW_KEYS" to testData.cartEmpty.self.id,
      "TRANSLATIONS_TO_CHECK" to testData.cartTotalDe.self.id,
    )
  }

  @Test
  fun `work notification ended over 90 days ago is deleted and a newer one stays`() {
    save {
      open(eva, NotificationType.NEW_KEYS, daysAgo(200), endedAt = daysAgo(91))
      open(tom, NotificationType.NEW_KEYS, daysAgo(200), endedAt = daysAgo(89))
      open(jana, NotificationType.NEW_KEYS, daysAgo(200))
    }

    notificationCleaner.cleanup()

    jdbcTemplate
      .queryForList("select user_id from notification where project_id = ?", Long::class.java, testData.project.id)
      .assert
      .containsExactlyInAnyOrder(testData.tom.self.id, testData.jana.self.id)
  }

  @Test
  fun `other notifications go 90 days after the last update, read or not, and security ones stay`() {
    lateinit var readOld: Notification
    lateinit var readNew: Notification
    lateinit var unreadOld: Notification
    lateinit var unreadNew: Notification
    lateinit var security: Notification
    lateinit var openWork: Notification
    save {
      readOld = other(seen = true)
      readNew = other(seen = true)
      unreadOld = other(seen = false)
      unreadNew = other(seen = false)
      security = other(seen = true)
      openWork = addWorkNotification(eva, NotificationType.NEW_KEYS, daysAgo(200))
    }
    setReadAndUpdated(readOld, daysAgo(91), type = NotificationType.COMMENT_MENTION)
    setReadAndUpdated(readNew, daysAgo(89), type = NotificationType.COMMENT_MENTION)
    setReadAndUpdated(unreadOld, daysAgo(91), type = NotificationType.COMMENT_MENTION)
    setReadAndUpdated(unreadNew, daysAgo(89), type = NotificationType.COMMENT_MENTION)
    setReadAndUpdated(security, daysAgo(1000))
    setReadAndUpdated(openWork, daysAgo(200), seen = true)

    notificationCleaner.cleanup()

    jdbcTemplate
      .queryForList("select id from notification where user_id = ?", Long::class.java, testData.eva.self.id)
      .assert
      .containsExactlyInAnyOrder(readNew.id, unreadNew.id, security.id, openWork.id)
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
    type: NotificationType = notification.type,
  ) {
    jdbcTemplate.update(
      "update notification set updated_at = ?, seen = ?, type = ? where id = ?",
      Timestamp(updatedAt.time),
      seen,
      type.name,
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
