package io.tolgee.controllers.internal

import io.swagger.v3.oas.annotations.Hidden
import io.tolgee.component.CurrentDateProvider
import io.tolgee.service.notification.summary.SummaryScheduleCalculator
import io.tolgee.service.notification.summary.SummaryScheduleService
import io.tolgee.service.notification.summary.SummaryScheduler
import io.tolgee.service.notification.work.NotificationPendingRepository
import io.tolgee.service.notification.work.NotificationWorkRunner
import io.tolgee.service.notification.work.WorkNotificationActivityService
import io.tolgee.service.security.UserAccountService
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@Hidden
@RequestMapping(value = ["internal/notifications"])
@ConditionalOnExpression("\${tolgee.internal.controller-enabled:false} or \${tolgee.internal.test-clock-enabled:false}")
class NotificationsTestController(
  private val workNotificationActivityService: WorkNotificationActivityService,
  private val summaryScheduler: SummaryScheduler,
  private val summaryScheduleService: SummaryScheduleService,
  private val currentDateProvider: CurrentDateProvider,
  private val userAccountService: UserAccountService,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val notificationWorkRunner: NotificationWorkRunner,
) {
  @PostMapping("/end-current/{userId}")
  fun endCurrent(
    @PathVariable userId: Long,
  ) {
    workNotificationActivityService.closeOpen(userId)
  }

  /** The test clock is frozen, so the quiet time never passes while it is set; this skips it. */
  @PostMapping("/process-now")
  fun processNow() {
    val projectIds =
      notificationPendingRepository.findProjectIdsWithPendingRevisions() +
        notificationPendingRepository.findEarliestRechecks().map { it.projectId } +
        notificationPendingRepository.findProjectIdsWithEndedJobWaits()
    projectIds.toSet().forEach { notificationWorkRunner.run(it) }
  }

  @PostMapping("/next-summary/{userId}")
  fun jumpToNextSummary(
    @PathVariable userId: Long,
  ) {
    val frequency = userAccountService.get(userId).summaryFrequency
    val next =
      SummaryScheduleCalculator.next(frequency, summaryScheduleService.zoneOf(userId), currentDateProvider.date)
        ?: return
    summaryScheduleService.setNextSummaryAt(userId, next)
    currentDateProvider.forcedDate = next
    summaryScheduler.startDueSummaries()
  }
}
