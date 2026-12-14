package io.tolgee.service.notification

import io.tolgee.batch.BatchJobService
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.NotificationEmailRequest
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.component.CurrentDateProvider
import io.tolgee.dtos.request.notification.NotificationFilters
import io.tolgee.dtos.response.CursorValue
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.repository.notification.NotificationRepository
import io.tolgee.service.notification.summary.SummaryScheduleService
import jakarta.transaction.Transactional
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import java.sql.Timestamp
import java.time.Instant

@Service
class NotificationService(
  private val notificationRepository: NotificationRepository,
  private val applicationEventPublisher: ApplicationEventPublisher,
  private val emailNotificationsService: EmailNotificationsService,
  private val notificationSettingsService: NotificationSettingsService,
  @Lazy
  private val batchJobService: BatchJobService,
  private val jdbcTemplate: JdbcTemplate,
  private val currentDateProvider: CurrentDateProvider,
  private val summaryScheduleService: SummaryScheduleService,
) {
  fun getNotifications(
    userId: Long,
    pageable: Pageable = Pageable.unpaged(),
    filters: NotificationFilters = NotificationFilters(),
    cursor: Map<String, CursorValue>? = null,
  ): Page<Notification> =
    notificationRepository.fetchNotificationsByUserId(
      userId,
      pageable,
      filters,
      cursor?.get("updatedAt")?.value?.let { Timestamp.from(Instant.ofEpochMilli(it.toLong())) },
      cursor?.get("id")?.value?.toLong(),
    )

  fun findOfUser(
    userId: Long,
    notificationId: Long,
  ): Notification? = notificationRepository.findByIdAndUserId(notificationId, userId)

  fun getCountOfUnseenNotifications(userId: Long): Int =
    notificationRepository
      .fetchNotificationsByUserId(
        userId,
        PageRequest.of(0, 1),
        NotificationFilters(false),
      ).totalElements
      .toInt()

  fun deleteNotificationsOfUser(userId: Long) {
    getNotifications(userId).forEach {
      notificationRepository.delete(it)
    }
  }

  @Transactional
  fun notify(notification: Notification) {
    if (notification.type.group == NotificationTypeGroup.TASKS && notification.linkedTask == null) {
      throw IllegalArgumentException("Task notification must have a linked task")
    }
    require(notification.linkedComment == null) { "Use notifyAboutComment" }
    require(notification.type !in NotificationType.WORK_TYPES) { "Work notifications are written by their run" }
    if (isEnabled(notification, NotificationChannel.EMAIL)) {
      emailNotificationsService.sendEmailNotification(notification)
    }
    saveIfInAppEnabled(notification)
  }

  /** [settings] holds the settings of every notified person in the comment's project. */
  @Transactional
  fun notifyAboutComment(
    notifications: List<Notification>,
    settings: SettingsSnapshot,
  ) {
    fun isOn(
      notification: Notification,
      channel: NotificationChannel,
    ) = settings.isEnabled(notification.user.id, notification.type.group, channel)

    val inApp =
      notifications.filter {
        it.type != NotificationType.COMMENT_ADDED &&
          isOn(
            it,
            NotificationChannel.IN_APP,
          )
      }
    notificationRepository.saveAll(inApp)
    inApp.forEach { applicationEventPublisher.publishEvent(OnNotificationsChangedForUser(it.user.id, it)) }
    countForSummary(
      notifications.filter {
        it.type == NotificationType.COMMENT_ADDED &&
          isOn(it, NotificationChannel.EMAIL)
      },
    )
    val emailTargets =
      notifications
        .filter { it.type.group == NotificationTypeGroup.MENTIONS && isOn(it, NotificationChannel.EMAIL) }
        .map { NotificationEmailTarget(it.user.id, requireNotNull(it.linkedComment).id, it.type) }
    if (emailTargets.isEmpty()) return
    batchJobService.startJob(
      request = NotificationEmailRequest(emailTargets),
      type = BatchJobType.NOTIFICATION_EMAIL,
      isHidden = true,
    )
  }

  private fun countForSummary(comments: List<Notification>) {
    val counted =
      comments.filter {
        it.user.summaryFrequency != SummaryFrequency.OFF
      }
    if (counted.isEmpty()) return
    summaryScheduleService.forgetSlotsPassedWithNothingWaiting(counted.map { it.user.id }, currentDateProvider.date)
    val now = Timestamp(currentDateProvider.date.time)
    jdbcTemplate.batchUpdate(
      """
      insert into notification_summary_counter (user_id, project_id, type, number, since)
      values (?, ?, ?, 1, ?)
      on conflict (user_id, project_id, type) do update set number = notification_summary_counter.number + 1
      """,
      counted,
      counted.size,
    ) { ps, notification ->
      ps.setLong(1, notification.user.id)
      ps.setLong(2, requireNotNull(notification.project).id)
      ps.setString(3, notification.type.name)
      ps.setTimestamp(4, now)
    }
  }

  private fun saveIfInAppEnabled(notification: Notification) {
    if (!isEnabled(notification, NotificationChannel.IN_APP)) return
    notificationRepository.save(notification)
    applicationEventPublisher.publishEvent(OnNotificationsChangedForUser(notification.user.id, notification))
  }

  private fun isEnabled(
    notification: Notification,
    channel: NotificationChannel,
  ) = notificationSettingsService.isEnabled(
    notification.user.id,
    notification.project?.id,
    notification.type.group,
    channel,
  )

  @Transactional
  fun markNotificationsAsSeen(
    notificationIds: List<Long>,
    userId: Long,
  ) {
    val modifiedCount = notificationRepository.markNotificationsAsSeen(notificationIds, userId)

    if (modifiedCount > 0) {
      applicationEventPublisher.publishEvent(
        OnNotificationsChangedForUser(
          userId,
        ),
      )
    }
  }
}
