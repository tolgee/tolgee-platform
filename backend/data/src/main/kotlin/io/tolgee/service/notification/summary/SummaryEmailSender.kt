package io.tolgee.service.notification.summary

import io.tolgee.EmailOutcome
import io.tolgee.Metrics
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.FrontendUrlProvider
import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.email.EmailService
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import io.tolgee.service.language.LanguageService
import io.tolgee.service.notification.NotificationEmails
import io.tolgee.service.notification.work.NotificationWorkRunner.Companion.PROJECT_LOCK_PREFIX
import io.tolgee.service.notification.work.WorkNotificationLink
import io.tolgee.service.notification.work.WorkRecipient
import io.tolgee.service.notification.work.WorkRecipients
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.UserAccountService
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.getJson
import io.tolgee.util.logger
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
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
  private val transactionManager: PlatformTransactionManager,
  private val summaryUnsubscribeService: SummaryUnsubscribeService,
) : Logging {
  fun send(userId: Long) {
    val user = userAccountService.findActive(userId) ?: return
    if (!NotificationEmails.hasEmailAddress(user.username)) return skipped()
    val frontendUrl =
      frontendUrlProvider.stableUrl ?: return skipped().also { logger.warn(NotificationEmails.MISSING_FRONTEND_URL) }
    val (readAt, counters) = readAfterRunningWork(userId)
    val projects = buildProjectBlocksAndDropOtherCounters(userId, counters, readAt, frontendUrl)
    if (projects.isEmpty()) return
    sendEmail(user, projects, frontendUrl)
    val sent = projects.flatMap { it.sent }
    subtract(userId, sent, readAt)
    metrics.notificationEmailCounter(EMAIL_KIND, EmailOutcome.SENT).increment()
    reportSent(user, sent)
  }

  /**
   * Reads while the locks are held, so a run that starts after them stores a later time and is not counted yet.
   * Counters of a project that got its first counter after the locks wait for the next summary.
   */
  private fun readAfterRunningWork(userId: Long): Pair<Date, List<Counter>> =
    executeInNewTransaction(transactionManager) {
      val lockedProjectIds =
        jdbcTemplate.query(
          """
          select project_id, pg_advisory_xact_lock_shared(hashtextextended('$PROJECT_LOCK_PREFIX' || project_id, 0))
          from (select distinct project_id from notification_summary_counter where user_id = ? order by project_id) p
          """,
          { rs, _ -> rs.getLong("project_id") },
          userId,
        )
      currentDateProvider.date to loadCounters(userId, lockedProjectIds)
    }

  private fun buildProjectBlocksAndDropOtherCounters(
    userId: Long,
    counters: List<Counter>,
    readAt: Date,
    frontendUrl: String,
  ): List<ProjectBlock> {
    val blocks = mutableListOf<ProjectBlock>()
    counters.groupBy { it.projectId }.forEach { (projectId, projectCounters) ->
      val recipient = workRecipients.loadOne(projectId, userId)
      val included = dropCountersOutsideSummary(userId, projectId, recipient, projectCounters)
      if (recipient == null) return@forEach
      buildProjectBlock(projectId, recipient, included, readAt, frontendUrl)?.let { blocks.add(it) }
    }
    return blocks
  }

  private fun sendEmail(
    user: UserAccount,
    projects: List<ProjectBlock>,
    frontendUrl: String,
  ) {
    val unsubscribeToken = summaryUnsubscribeService.createToken(user.id)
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
            "unsubscribeLink" to frontendUrlProvider.getSummaryUnsubscribeUrl(unsubscribeToken),
          ),
        headers = summaryUnsubscribeService.createEmailHeaders(unsubscribeToken, frontendUrl),
      )
    } catch (e: Exception) {
      metrics.notificationEmailCounter(EMAIL_KIND, NotificationEmails.failureOutcome(e)).increment()
      throw e
    }
  }

  private fun reportSent(
    user: UserAccount,
    sent: List<Counter>,
  ) {
    businessEventPublisher.publish(
      OnBusinessEventToCaptureEvent(
        eventName = "NOTIFICATION_EMAIL_SENT",
        userAccountId = user.id,
        data =
          mapOf(
            "emailKind" to EMAIL_KIND,
            "frequency" to user.summaryFrequency.name,
            "notificationTypes" to sent.map { it.type.name }.distinct().sorted(),
          ),
      ),
    )
  }

  private fun skipped() = metrics.notificationEmailCounter(EMAIL_KIND, EmailOutcome.SKIPPED).increment()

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
      sent.map { counter ->
        SummaryLine(
          type = counter.type.name,
          number = counter.number,
          link =
            frontendUrl +
              WorkNotificationLink.ofSummary(counter.type, projectId, tags, counter.since, readAt),
          reasons =
            WorkReason.entries
              .mapNotNull { reason -> counter.reasons[reason.name]?.let { SummaryReason(reason.name, it) } },
        )
      }
    return ProjectBlock(SummaryProject(projectService.getDto(projectId).name, lines), sent)
  }

  private fun loadCounters(
    userId: Long,
    projectIds: List<Long>,
  ): List<Counter> =
    jdbcTemplate.query(
      """
      select project_id, type, number, reason_counts::text as reason_counts, since
      from notification_summary_counter where user_id = ? and project_id = any(?)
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
      projectIds.toTypedArray(),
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
