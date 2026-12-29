package io.tolgee.controllers.internal.e2eData

import io.tolgee.component.CurrentDateProvider
import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.summary.SummaryUnsubscribeService
import io.tolgee.service.notification.work.WorkNotificationWriter
import io.tolgee.service.notification.work.WorkRun
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import java.sql.Timestamp
import java.util.Date

@InternalController(["internal/e2e-data/work-notifications"])
class WorkNotificationsE2eDataController(
  private val jdbcTemplate: JdbcTemplate,
  private val workNotificationWriter: WorkNotificationWriter,
  private val currentDateProvider: CurrentDateProvider,
  private val summaryUnsubscribeService: SummaryUnsubscribeService,
) : AbstractE2eDataController() {
  private lateinit var current: WorkNotificationsTestData

  override val testData: TestDataBuilder
    get() {
      val data = WorkNotificationsTestData()
      data.cartTotalDe.self.outdated = true
      val started = Date(currentDateProvider.date.time - 3_600_000)
      data.addWorkNotification(
        data.eva,
        NotificationType.TRANSLATIONS_TO_CHECK,
        started,
        count = 2,
        reasons = mapOf("OUTDATED" to 1, "QA_ISSUE" to 1),
      )
      data.addWorkNotification(data.eva, NotificationType.NEW_KEYS, started, count = 2)
      current = data
      return data.root
    }

  override fun afterTestDataStored(data: TestDataBuilder) {
    jdbcTemplate.update(
      "update user_account set last_web_activity_at = ? where id = ?",
      Timestamp(currentDateProvider.date.time),
      current.eva.self.id,
    )
    listOf(current.cartEmpty, current.cartPay).forEach { key ->
      jdbcTemplate.update(
        "insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at) " +
          "values (?, 'NEW_KEYS', ?, 0, 'EDIT', ?)",
        current.project.id,
        key.self.id,
        Timestamp(currentDateProvider.date.time),
      )
    }
    jdbcTemplate.update(
      "insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at) " +
        "values (?, 'TRANSLATIONS_TO_CHECK', ?, ?, 'REVIEW', ?)",
      current.project.id,
      current.cartTotalDe.self.id,
      current.cartTotalDe.self.language.id,
      Timestamp(currentDateProvider.date.time),
    )
  }

  @PostMapping("/grow")
  @Transactional
  fun grow(
    @RequestBody request: GrowRequest,
  ) {
    val run = WorkRun(request.projectId, currentDateProvider.date)
    run.bellStartedAt = mutableMapOf()
    run.addBell(request.userId, NotificationType.TRANSLATIONS_TO_CHECK, "OUTDATED")
    workNotificationWriter.write(run)
  }

  @PostMapping("/summary-unsubscribe-token")
  fun summaryUnsubscribeToken(
    @RequestBody request: UserRequest,
  ): String = summaryUnsubscribeService.createToken(request.userId)

  data class UserRequest(
    val userId: Long,
  )

  data class GrowRequest(
    val userId: Long,
    val projectId: Long,
  )
}
