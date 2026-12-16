package io.tolgee.service.notification.summary

import io.tolgee.Metrics
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.FrontendUrlProvider
import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.email.EmailService
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import io.tolgee.service.language.LanguageService
import io.tolgee.service.notification.comment.CommentEmailSender
import io.tolgee.service.notification.work.WorkNotificationLink
import io.tolgee.service.notification.work.WorkRecipient
import io.tolgee.service.notification.work.WorkRecipients
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.UserAccountService
import io.tolgee.util.Logging
import io.tolgee.util.getJson
import io.tolgee.util.logger
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.sql.Timestamp
import java.util.Date
import java.util.Locale

@Component
class SummaryEmailSender(
  private val jdbcTemplate: JdbcTemplate,
  private val workRecipients: WorkRecipients,
  private val languageService: LanguageService,
  private val projectService: ProjectService,
  private val userAccountService: UserAccountService,
  private val emailService: EmailService,
  private val currentDateProvider: CurrentDateProvider,
  private val frontendUrlProvider: FrontendUrlProvider,
  private val objectMapper: ObjectMapper,
  private val metrics: Metrics,
  private val businessEventPublisher: BusinessEventPublisher,
) : Logging {
  fun send(userId: Long) {
    val user = userAccountService.findActive(userId) ?: return
    if (!CommentEmailSender.hasEmailAddress(user.username)) return skipped()
    val frontendUrl =
      frontendUrlProvider.stableUrl ?: return skipped().also { logger.warn(CommentEmailSender.MISSING_FRONTEND_URL) }
    val readAt = currentDateProvider.date
    val projects =
      loadCounters(userId)
        .groupBy { it.projectId }
        .mapNotNull { (projectId, counters) ->
          val recipient = workRecipients.load(projectId, userId).singleOrNull()
          val included = dropCountersOutsideSummary(userId, projectId, recipient, counters)
          recipient?.let { buildProjectBlock(projectId, it, included, readAt, frontendUrl) }
        }
    if (projects.isEmpty()) return
    try {
      emailService.sendEmailTemplate(
        recipient = user.username,
        template = "work-summary",
        locale = Locale.ENGLISH,
        properties =
          mapOf(
            "recipientName" to user.name,
            "projects" to projects.map { it.model },
            "settingsLink" to frontendUrlProvider.getNotificationSettingsUrl(),
          ),
      )
    } catch (e: Exception) {
      metrics.notificationEmailCounter(EMAIL_KIND, "failed").increment()
      throw e
    }
    subtract(userId, projects.flatMap { it.sent }, readAt)
    metrics.notificationEmailCounter(EMAIL_KIND, "sent").increment()
    businessEventPublisher.publish(
      OnBusinessEventToCaptureEvent(
        eventName = "NOTIFICATION_EMAIL_SENT",
        userAccountId = userId,
        data =
          mapOf(
            "emailKind" to EMAIL_KIND,
            "frequency" to user.summaryFrequency.name,
            "notificationTypes" to
              projects
                .flatMap { it.sent }
                .map { it.type.name }
                .distinct()
                .sorted(),
          ),
      ),
    )
  }

  private fun skipped() = metrics.notificationEmailCounter(EMAIL_KIND, "skipped").increment()

  /** Without the delete, a counter of a project left out of the summary would come back when it is included again. */
  private fun dropCountersOutsideSummary(
    userId: Long,
    projectId: Long,
    recipient: WorkRecipient?,
    counters: List<Counter>,
  ): List<Counter> {
    val (included, excluded) = counters.partition { recipient != null && it.type.group in recipient.summaryGroups }
    delete(userId, projectId, excluded)
    return included
  }

  private fun buildProjectBlock(
    projectId: Long,
    recipient: WorkRecipient,
    counters: List<Counter>,
    readAt: Date,
    frontendUrl: String,
  ): ProjectBlock? {
    val sent = counters.filter { it.number > 0 }
    if (sent.isEmpty()) return null
    val tags =
      WorkNotificationLink.languageTags(
        languageService.getProjectLanguages(projectId),
        recipient.workLanguageIds,
      )
    val lines =
      sent.map {
        SummaryLine(
          type = it.type.name,
          number = it.number,
          link =
            frontendUrl +
              WorkNotificationLink.ofSummary(it.type, projectId, tags, it.since, readAt),
          reasons =
            WorkReason.entries
              .mapNotNull { reason -> it.reasons[reason.name]?.let { SummaryReason(reason.name, it) } },
        )
      }
    return ProjectBlock(SummaryProject(projectService.getDto(projectId).name, lines), sent)
  }

  private fun loadCounters(userId: Long): List<Counter> =
    jdbcTemplate.query(
      """
      select project_id, type, number, reason_counts::text as reason_counts, since
      from notification_summary_counter where user_id = ?
      order by project_id, type
      """,
      { rs, _ ->
        Counter(
          projectId = rs.getLong("project_id"),
          type = NotificationType.valueOf(rs.getString("type")),
          number = rs.getInt("number"),
          reasons = rs.getJson<Map<String, Int>>("reason_counts").orEmpty(),
          since = Date(rs.getTimestamp("since").time),
        )
      },
      userId,
    )

  private fun delete(
    userId: Long,
    projectId: Long,
    counters: List<Counter>,
  ) {
    if (counters.isEmpty()) return
    jdbcTemplate.update(
      "delete from notification_summary_counter where user_id = ? and project_id = ? and type = any(?)",
      userId,
      projectId,
      counters.map { it.type.name }.toTypedArray(),
    )
  }

  /** Subtracts what was sent, so a count that committed while the email was built stays for the next one. */
  private fun subtract(
    userId: Long,
    sent: List<Counter>,
    readAt: Date,
  ) {
    jdbcTemplate.batchUpdate(
      """
      update notification_summary_counter c set
        number = greatest(c.number - ?, 0),
        reason_counts = (
          select jsonb_object_agg(k, v) from (
            select k, coalesce((c.reason_counts ->> k)::int, 0) - coalesce((cast(? as jsonb) ->> k)::int, 0) as v
            from jsonb_object_keys(coalesce(c.reason_counts, '{}')) k
          ) left_over where v > 0
        ),
        since = ?
      where user_id = ? and project_id = ? and type = ?
      """,
      sent,
      sent.size,
    ) { ps, counter ->
      ps.setInt(1, counter.number)
      ps.setString(2, objectMapper.writeValueAsString(counter.reasons))
      ps.setTimestamp(3, Timestamp(readAt.time))
      ps.setLong(4, userId)
      ps.setLong(5, counter.projectId)
      ps.setString(6, counter.type.name)
    }
  }

  private class Counter(
    val projectId: Long,
    val type: NotificationType,
    val number: Int,
    val reasons: Map<String, Int>,
    val since: Date,
  )

  private class ProjectBlock(
    val model: SummaryProject,
    val sent: List<Counter>,
  )

  class SummaryProject(
    val name: String,
    val lines: List<SummaryLine>,
  )

  class SummaryLine(
    val type: String,
    val number: Int,
    val link: String,
    val reasons: List<SummaryReason>,
  )

  class SummaryReason(
    val type: String,
    val number: Int,
  )

  companion object {
    private const val EMAIL_KIND = "SUMMARY"
  }
}
