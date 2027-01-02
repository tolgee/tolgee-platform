package io.tolgee.service.notification

import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationProjectSetting
import io.tolgee.model.notifications.NotificationProjectSettingId
import io.tolgee.model.notifications.NotificationSetting
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.repository.notification.NotificationProjectSettingRepository
import io.tolgee.repository.notification.NotificationSettingRepository
import io.tolgee.service.notification.summary.SummaryScheduleService
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class NotificationSettingsService(
  private val notificationSettingRepository: NotificationSettingRepository,
  private val notificationProjectSettingRepository: NotificationProjectSettingRepository,
  private val summaryScheduleService: SummaryScheduleService,
  @Lazy
  private val businessEventPublisher: BusinessEventPublisher,
) {
  @Transactional
  fun resetAll(user: UserAccount) {
    notificationSettingRepository.deleteByUserId(user.id)
    notificationProjectSettingRepository.deleteByUserId(user.id)
    applyNewAccountSettings(user)
  }

  @Transactional
  fun applyNewAccountSettings(user: UserAccount) {
    summaryScheduleService.setFrequency(user, SummaryFrequency.WEEKLY)
    NEW_ACCOUNT_SUMMARY_EMAILS.forEach { save(user, it, NotificationChannel.EMAIL, true) }
  }

  fun isCustomized(user: UserAccount): Boolean =
    user.summaryFrequency != SummaryFrequency.WEEKLY ||
      getSettings(user).any { it.enabled != isOnForNewAccount(it.group, it.channel) } ||
      notificationProjectSettingRepository.findByUserId(user.id).isNotEmpty()

  private fun isOnForNewAccount(
    group: NotificationTypeGroup,
    channel: NotificationChannel,
  ) = SettingsSnapshot.isOnByDefault(group, channel) ||
    (channel == NotificationChannel.EMAIL && group in NEW_ACCOUNT_SUMMARY_EMAILS)

  @Transactional
  fun changeSummaryFrequency(
    user: UserAccount,
    frequency: SummaryFrequency,
    setBy: String,
    eventData: Map<String, Any?> = mapOf(),
  ) {
    val from = user.summaryFrequency
    setSummaryFrequency(user, frequency)
    if (from == frequency) return
    businessEventPublisher.publish(
      OnBusinessEventToCaptureEvent(
        eventName = "NOTIFICATION_SUMMARY_FREQUENCY_CHANGE",
        userAccountId = user.id,
        userAccountDto = UserAccountDto.fromEntity(user),
        data = mapOf("from" to from.name, "to" to frequency.name, "setBy" to setBy) + eventData,
      ),
    )
  }

  private fun setSummaryFrequency(
    user: UserAccount,
    frequency: SummaryFrequency,
  ) {
    if (frequency == SummaryFrequency.OFF) {
      SettingsSnapshot.SUMMARY_GROUPS.forEach { save(user, it, NotificationChannel.EMAIL, false) }
      notificationProjectSettingRepository.findByUserId(user.id).forEach {
        saveProjectSetting(user, it.project, it.toRule().withoutSummaryEmails())
      }
    }
    summaryScheduleService.setFrequency(user, frequency)
  }

  fun getSettings(user: UserAccount): List<NotificationSetting> {
    val dbData = notificationSettingRepository.findByUserId(user.id)

    return NotificationTypeGroup.entries.flatMap { group ->
      NotificationChannel.entries.map { channel ->
        dbData.find { it.group == group && it.channel == channel } ?: getDefaultSettings(user, group, channel)
      }
    }
  }

  fun isEnabled(
    userId: Long,
    projectId: Long?,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
  ): Boolean = loadSnapshot(projectId, listOf(userId)).isEnabled(userId, group, channel)

  fun loadSnapshot(
    projectId: Long?,
    userIds: Collection<Long>,
  ): SettingsSnapshot {
    if (userIds.isEmpty()) return SettingsSnapshot.PERMISSIONS_ONLY
    val projectRules =
      projectId
        ?.let { notificationProjectSettingRepository.findByProjectIdAndUserIds(it, userIds) }
        .orEmpty()
        .associate { it.user.id to it.toRule() }
    return SettingsSnapshot(loadGlobalValues(userIds), projectRules)
  }

  fun getProjectSettings(userId: Long): Map<Long, ProjectNotificationRule> =
    notificationProjectSettingRepository.findByUserId(userId).associate { it.project.id to it.toRule() }

  @Transactional
  fun saveProjectSetting(
    user: UserAccount,
    project: Project,
    rule: ProjectNotificationRule,
  ) {
    if (user.summaryFrequency == SummaryFrequency.OFF && rule.turnsOnSummaryEmail()) {
      throw BadRequestException(Message.SUMMARY_EMAIL_IS_OFF)
    }
    if (!rule.changesAnything()) {
      notificationProjectSettingRepository.deleteByUserIdAndProjectId(user.id, project.id)
      return
    }
    val entity =
      notificationProjectSettingRepository
        .findById(NotificationProjectSettingId(user.id, project.id))
        .orElse(null) ?: NotificationProjectSetting(user, project)
    entity.muted = rule.muted
    entity.languageIds = rule.languageIds
    entity.overrides =
      rule.overrides?.entries?.associate { (group, channels) -> group.name to channels.mapKeys { it.key.name } }
    notificationProjectSettingRepository.save(entity)
  }

  @Transactional
  fun deleteProjectSetting(
    userId: Long,
    projectId: Long,
  ) = notificationProjectSettingRepository.deleteByUserIdAndProjectId(userId, projectId)

  fun save(
    user: UserAccount,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
    enabled: Boolean,
  ) {
    if (enabled && channel == NotificationChannel.EMAIL && group in SettingsSnapshot.SUMMARY_GROUPS &&
      user.summaryFrequency == SummaryFrequency.OFF
    ) {
      throw BadRequestException(Message.SUMMARY_EMAIL_IS_OFF)
    }
    val setting =
      notificationSettingRepository.findByUserIdAndGroupAndChannel(user.id, group, channel)
        ?: getDefaultSettings(user, group, channel)
    setting.enabled = enabled
    notificationSettingRepository.save(setting)
  }

  private fun loadGlobalValues(userIds: Collection<Long>) =
    notificationSettingRepository
      .findByUserIdIn(userIds)
      .associate { Triple(it.user.id, it.group, it.channel) to it.enabled }

  private fun NotificationProjectSetting.toRule() =
    ProjectNotificationRule(
      muted,
      languageIds,
      overrides?.entries?.associate { (group, channels) ->
        NotificationTypeGroup.valueOf(group) to channels.mapKeys { NotificationChannel.valueOf(it.key) }
      },
    )

  private fun ProjectNotificationRule.withoutSummaryEmails() =
    copy(
      overrides =
        overrides
          ?.mapValues { (group, channels) ->
            channels.filterKeys { !SettingsSnapshot.isSummaryEmail(group, it) }
          }?.filterValues { it.isNotEmpty() }
          ?.ifEmpty { null },
    )

  private fun ProjectNotificationRule.turnsOnSummaryEmail() =
    overrides.orEmpty().any { (group, channels) ->
      channels.any { (channel, on) ->
        on && SettingsSnapshot.isSummaryEmail(group, channel)
      }
    }

  private fun ProjectNotificationRule.changesAnything() = muted || languageIds != null || !overrides.isNullOrEmpty()

  private fun getDefaultSettings(
    user: UserAccount,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
  ) = NotificationSetting().apply {
    this.user = user
    this.group = group
    this.channel = channel
    this.enabled = SettingsSnapshot.isOnByDefault(group, channel)
  }

  companion object {
    private val NEW_ACCOUNT_SUMMARY_EMAILS =
      setOf(
        NotificationTypeGroup.NEW_KEYS,
        NotificationTypeGroup.TRANSLATIONS_TO_CHECK,
        NotificationTypeGroup.SUGGESTIONS,
      )
  }
}
