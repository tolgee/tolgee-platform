package io.tolgee.service.notification.summary

import io.tolgee.model.notifications.SummaryFrequency
import org.springframework.scheduling.support.CronExpression
import java.time.ZoneId
import java.util.Date

object SummaryScheduleCalculator {
  fun next(
    frequency: SummaryFrequency,
    zone: ZoneId,
    after: Date,
  ): Date? {
    val cron = frequency.cron ?: return null
    val next = CronExpression.parse(cron).next(after.toInstant().atZone(zone)) ?: return null
    return Date.from(next.toInstant())
  }
}
