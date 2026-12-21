package io.tolgee.service.notification.summary

import io.tolgee.component.CurrentDateProvider
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.repository.UserAccountRepository
import io.tolgee.repository.UserPreferencesRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.time.ZoneId
import java.util.Date

/**
 * `user_account.next_summary_at` has no entity field and is written only with native SQL:
 * the scheduler moves it, and a JPA save of a user loaded earlier would write the old time back.
 */
@Service
class SummaryScheduleService(
  private val jdbcTemplate: JdbcTemplate,
  private val currentDateProvider: CurrentDateProvider,
  private val userAccountRepository: UserAccountRepository,
  private val userPreferencesRepository: UserPreferencesRepository,
) {
  @Transactional
  fun setFrequency(
    user: UserAccount,
    frequency: SummaryFrequency,
  ) {
    user.summaryFrequency = frequency
    userAccountRepository.save(user)
    if (frequency == SummaryFrequency.OFF) {
      jdbcTemplate.update("delete from notification_summary_counter where user_id = ?", user.id)
    }
    recalculate(user.id, frequency, zoneOf(user.id))
  }

  fun recalculate(
    userId: Long,
    frequency: SummaryFrequency,
    zone: ZoneId,
  ) {
    setNextSummaryAt(userId, SummaryScheduleCalculator.next(frequency, zone, currentDateProvider.date))
  }

  fun setNextSummaryAt(
    userId: Long,
    at: Date?,
  ) {
    userAccountRepository.setNextSummaryAt(userId, at)
  }

  /** See [SummaryScheduler.isOnTime]. */
  fun forgetSlotsPassedWithNothingWaiting(
    userIds: Collection<Long>,
    now: Date,
  ) {
    if (userIds.isEmpty()) return
    jdbcTemplate.update(
      """
      update user_account ua set next_summary_at = null
      where ua.id = any(?) and ua.next_summary_at < ?
        and not exists (select 1 from notification_summary_counter c where c.user_id = ua.id and c.number > 0)
      """,
      userIds.toTypedArray(),
      Timestamp(now.time),
    )
  }

  fun zoneOf(userId: Long): ZoneId = zoneOf(userPreferencesRepository.findTimeZone(userId))

  companion object {
    fun zoneOf(name: String?): ZoneId = name?.let { ZoneId.of(it) } ?: ZoneId.of("UTC")
  }
}
