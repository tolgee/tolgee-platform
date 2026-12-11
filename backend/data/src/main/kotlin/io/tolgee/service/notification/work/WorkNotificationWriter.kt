package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.model.ALLOCATION_SIZE
import io.tolgee.model.SEQUENCE_NAME
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.summary.SummaryScheduleService
import io.tolgee.util.SequenceIdProvider
import org.springframework.context.ApplicationEventPublisher
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.sql.Timestamp

@Component
class WorkNotificationWriter(
  private val jdbcTemplate: JdbcTemplate,
  private val objectMapper: ObjectMapper,
  private val applicationEventPublisher: ApplicationEventPublisher,
  private val currentDateProvider: CurrentDateProvider,
  private val summaryScheduleService: SummaryScheduleService,
) {
  fun write(run: WorkRun) {
    forgetPassedSummarySlots(run)
    writeSummaryCounters(run)
    writeBellNotifications(run)
  }

  /** Must run before [writeSummaryCounters]: it checks that nothing waited at the passed slot. */
  private fun forgetPassedSummarySlots(run: WorkRun) {
    if (run.summaryDeltas.isEmpty()) return
    val userIds =
      run.summaryDeltas.keys
        .map { it.first }
        .toSet()
    summaryScheduleService.forgetSlotsPassedWithNothingWaiting(userIds, run.startedAt)
  }

  private fun writeBellNotifications(run: WorkRun) {
    if (run.bellDeltas.isEmpty()) return
    val now = Timestamp(currentDateProvider.date.time)
    val ids = SequenceIdProvider(SEQUENCE_NAME, ALLOCATION_SIZE)
    jdbcTemplate.batchUpdate(
      """
      insert into notification (id, user_id, project_id, type, number, reason_counts, started_at, seen, created_at, updated_at)
      values (?, ?, ?, ?, ?, ?::jsonb, ?, false, ?, ?)
      on conflict (project_id, user_id, type) where ended_at is null and type in ${NotificationType.WORK_TYPES_SQL}
      do update set
        number = notification.number + excluded.number,
        reason_counts = ${addedReasons("notification")},
        seen = false,
        updated_at = excluded.updated_at
      """.trimIndent(),
      run.bellDeltas.entries.toList(),
      BATCH_SIZE,
    ) { ps, (key, delta) ->
      ps.setLong(1, ids.next(ps.connection))
      ps.setLong(2, key.first)
      ps.setLong(3, run.projectId)
      ps.setString(4, key.second.name)
      ps.setInt(5, delta.number)
      ps.setString(6, reasonsJson(delta))
      ps.setTimestamp(7, Timestamp(run.startedAt.time))
      ps.setTimestamp(8, now)
      ps.setTimestamp(9, now)
    }
    run.bellDeltas.keys.map { it.first }.distinct().forEach { userId ->
      applicationEventPublisher.publishEvent(OnNotificationsChangedForUser(userId, workNotificationsChanged = true))
    }
  }

  private fun writeSummaryCounters(run: WorkRun) {
    if (run.summaryDeltas.isEmpty()) return
    jdbcTemplate.batchUpdate(
      """
      insert into notification_summary_counter (user_id, project_id, type, number, reason_counts, since)
      values (?, ?, ?, ?, ?::jsonb, ?)
      on conflict (user_id, project_id, type) do update set
        number = notification_summary_counter.number + excluded.number,
        reason_counts = ${addedReasons("notification_summary_counter")}
      """.trimIndent(),
      run.summaryDeltas.entries.toList(),
      BATCH_SIZE,
    ) { ps, (key, delta) ->
      ps.setLong(1, key.first)
      ps.setLong(2, run.projectId)
      ps.setString(3, key.second.name)
      ps.setInt(4, delta.number)
      ps.setString(5, reasonsJson(delta))
      ps.setTimestamp(6, Timestamp(run.startedAt.time))
    }
  }

  private fun reasonsJson(delta: WorkRun.Delta): String? =
    delta.reasons.takeIf { it.isNotEmpty() }?.let { objectMapper.writeValueAsString(it) }

  private fun addedReasons(table: String) =
    """
    (
      select jsonb_object_agg(
        k, coalesce(($table.reason_counts ->> k)::int, 0) + coalesce((excluded.reason_counts ->> k)::int, 0)
      )
      from jsonb_object_keys(coalesce($table.reason_counts, '{}') || coalesce(excluded.reason_counts, '{}')) k
    )
    """

  companion object {
    private const val BATCH_SIZE = 1000
  }
}
