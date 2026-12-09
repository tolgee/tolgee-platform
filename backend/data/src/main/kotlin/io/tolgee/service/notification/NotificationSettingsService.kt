package io.tolgee.service.notification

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
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class NotificationSettingsService(
  private val notificationSettingRepository: NotificationSettingRepository,
  private val notificationProjectSettingRepository: NotificationProjectSettingRepository,
  private val summaryScheduleService: SummaryScheduleService,
) {
  @Transactional
  fun resetAll(user: UserAccount) {
    notificationSettingRepository.deleteByUserId(user.id)
    notificationProjectSettingRepository.deleteByUserId(user.id)
    summaryScheduleService.setFrequency(user, SummaryFrequency.DEFAULT)
  }

  fun isCustomized(user: UserAccount): Boolean =
    user.summaryFrequency != SummaryFrequency.DEFAULT ||
      notificationSettingRepository.findByUserId(user.id).any { !it.enabled } ||
      notificationProjectSettingRepository.findByUserId(user.id).isNotEmpty()

  /**
   * The global switches. A global `false` turns the channel off in every project; `true` only means
   * "not switched off": the real value is per project, see [SettingsSnapshot.isOnByDefault].
   */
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
    hasProjectEdit: Boolean,
  ): Boolean = loadForRun(projectId, listOf(userId)).isEnabled(userId, group, channel, hasProjectEdit)

  fun loadForRun(
    projectId: Long?,
    userIds: Collection<Long>,
  ): SettingsSnapshot {
    if (userIds.isEmpty()) return SettingsSnapshot(emptySet(), emptyMap())
    val projectRules =
      projectId
        ?.let { notificationProjectSettingRepository.findByProjectIdAndUserIds(it, userIds) }
        .orEmpty()
        .associate { it.user.id to it.toRule() }
    return SettingsSnapshot(loadGlobalOff(userIds), projectRules)
  }

  private fun loadGlobalOff(userIds: Collection<Long>) =
    notificationSettingRepository
      .findByUserIdIn(userIds)
      .filter { !it.enabled }
      .map { Triple(it.user.id, it.group, it.channel) }
      .toSet()

  private fun NotificationProjectSetting.toRule() = ProjectNotificationRule(muted, languageIds, overrides)

  fun getProjectSettings(userId: Long): Map<Long, NotificationProjectSetting> =
    notificationProjectSettingRepository.findByUserId(userId).associateBy { it.project.id }

  @Transactional
  fun saveProjectSetting(
    user: UserAccount,
    project: Project,
    rule: ProjectNotificationRule,
  ) {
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
    entity.overrides = rule.overrides
    notificationProjectSettingRepository.save(entity)
  }

  private fun ProjectNotificationRule.changesAnything() = muted || languageIds != null || !overrides.isNullOrEmpty()

  @Transactional
  fun deleteProjectSetting(
    userId: Long,
    projectId: Long,
  ) = notificationProjectSettingRepository.deleteByUserIdAndProjectId(userId, projectId)

  private fun getDefaultSettings(
    user: UserAccount,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
  ) = NotificationSetting().apply {
    this.user = user
    this.group = group
    this.channel = channel
    this.enabled = true
  }

  fun save(
    user: UserAccount,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
    enabled: Boolean,
  ) {
    val setting =
      notificationSettingRepository.findByUserIdAndGroupAndChannel(user.id, group, channel)
        ?: getDefaultSettings(user, group, channel)
    setting.enabled = enabled
    notificationSettingRepository.save(setting)
  }
}
