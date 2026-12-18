package io.tolgee.service.notification

import io.tolgee.batch.BatchJobService
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.NotificationEmailRequest
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.dtos.request.notification.NotificationFilters
import io.tolgee.dtos.response.CursorValue
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.repository.notification.NotificationRepository
import io.tolgee.security.ratelimit.RateLimitBlockedException
import io.tolgee.security.ratelimit.RateLimitPolicy
import io.tolgee.security.ratelimit.RateLimitService
import io.tolgee.security.ratelimit.RateLimitedException
import io.tolgee.util.executeInNewTransaction
import jakarta.transaction.Transactional
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import java.sql.Timestamp
import java.time.Duration
import java.time.Instant

@Service
class NotificationService(
  private val notificationRepository: NotificationRepository,
  private val applicationEventPublisher: ApplicationEventPublisher,
  private val emailNotificationsService: EmailNotificationsService,
  private val notificationSettingsService: NotificationSettingsService,
  @Lazy
  private val batchJobService: BatchJobService,
  @Lazy
  private val rateLimitService: RateLimitService,
  private val tolgeeProperties: TolgeeProperties,
  private val transactionManager: PlatformTransactionManager,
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

  fun getCountOfUnseenNotifications(userId: Long): Int = notificationRepository.countUnseenByUserId(userId).toInt()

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

    val inApp = notifications.filter { isOn(it, NotificationChannel.IN_APP) }
    notificationRepository.saveAll(inApp)
    inApp.forEach { applicationEventPublisher.publishEvent(OnNotificationsChangedForUser(it.user.id, it)) }
    val emailTargets =
      notifications
        .filter { it.type.group == NotificationTypeGroup.MENTIONS && isOn(it, NotificationChannel.EMAIL) }
        .filter { isMentionEmailWithinLimits(it) }
        .map { NotificationEmailTarget.comment(it.user.id, requireNotNull(it.linkedComment).id, it.type) }
    if (emailTargets.isEmpty()) return
    batchJobService.startJob(
      request = NotificationEmailRequest(emailTargets),
      type = BatchJobType.NOTIFICATION_EMAIL,
      isHidden = true,
    )
  }

  private fun isMentionEmailWithinLimits(notification: Notification): Boolean {
    val limits = tolgeeProperties.notifications
    val authorId = requireNotNull(notification.originatingUser).id
    // The rate limit cache writes on commit, so inside the comment's transaction every check would see the same bucket.
    return executeInNewTransaction(
      transactionManager,
      propagationBehavior = TransactionDefinition.PROPAGATION_NOT_SUPPORTED,
    ) {
      tryConsume("mention-email::author.$authorId", limits.mentionEmailsPerAuthorPerHour) &&
        tryConsume("mention-email::recipient.${notification.user.id}", limits.mentionEmailsPerRecipientPerHour)
    }
  }

  private fun tryConsume(
    bucketName: String,
    limit: Int,
  ): Boolean {
    if (limit <= 0) return false
    try {
      rateLimitService.consumeBucket(RateLimitPolicy(bucketName, limit, Duration.ofHours(1), false))
      return true
    } catch (e: RateLimitedException) {
      return false
    } catch (e: RateLimitBlockedException) {
      return false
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
