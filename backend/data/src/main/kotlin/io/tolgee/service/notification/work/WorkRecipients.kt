package io.tolgee.service.notification.work

import io.tolgee.dtos.ComputedPermissionDto
import io.tolgee.dtos.cacheable.IPermission
import io.tolgee.dtos.cacheable.PermissionDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.exceptions.LanguageNotPermittedException
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.model.views.WorkRecipientRowView
import io.tolgee.repository.UserAccountRepository
import io.tolgee.service.language.LanguageService
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.notification.SettingsSnapshot
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.PermissionService
import org.springframework.stereotype.Component

@Component
class WorkRecipients(
  private val userAccountRepository: UserAccountRepository,
  private val permissionService: PermissionService,
  private val projectService: ProjectService,
  private val languageService: LanguageService,
  private val notificationSettingsService: NotificationSettingsService,
) {
  fun load(
    projectId: Long,
    userId: Long? = null,
    settings: SettingsSnapshot? = null,
  ): List<WorkRecipient> {
    val project = projectService.findDto(projectId) ?: return emptyList()
    val basePermission =
      permissionService.find(organizationId = project.organizationOwnerId)
        ?: throw IllegalStateException("Organization has no base permission")
    val languageIds = languageService.getProjectLanguages(projectId).map { it.id }
    val recipients =
      userAccountRepository
        .findWorkRecipientRows(projectId, userId)
        .distinctBy { it.userId }
        .map { row -> toRecipient(row, project, basePermission, languageIds) }
    val snapshot = settings ?: notificationSettingsService.loadSnapshot(projectId, recipients.map { it.userId })
    return recipients.map { it.withSettings(snapshot) }
  }

  private fun toRecipient(
    row: WorkRecipientRowView,
    project: ProjectDto,
    basePermission: IPermission,
    languageIds: List<Long>,
  ): WorkRecipient {
    val userId = row.userId
    val permission =
      permissionService.computeProjectPermission(
        organizationRole = row.organizationRole?.let { OrganizationRoleType.entries[it] },
        organizationBasePermission = basePermission,
        directPermission = directPermission(row, userId, project.id),
        isProjectPublic = project.public,
        asScopedCredential = false,
        isGuest = false,
      )
    return WorkRecipient(
      userId = userId,
      hasSummary = row.summaryFrequency != SummaryFrequency.OFF.name,
      editLanguageIds =
        permittedLanguages(permission, Scope.TRANSLATIONS_EDIT, languageIds) {
          permission.checkTranslatePermitted(it)
        },
      reviewLanguageIds =
        permittedLanguages(permission, Scope.TRANSLATIONS_STATE_EDIT, languageIds) {
          permission.checkStateChangePermitted(it)
        },
      viewLanguageIds =
        permittedLanguages(permission, Scope.TRANSLATIONS_VIEW, languageIds) {
          permission.checkViewPermitted(it)
        },
    )
  }

  private fun directPermission(
    row: WorkRecipientRowView,
    userId: Long,
    projectId: Long,
  ): PermissionDto? {
    val permissionId = row.permissionId ?: return null
    val type = row.permissionType?.let { ProjectPermissionType.valueOf(it) }
    val scopes = parseList(row.scopes).map { Scope.valueOf(it) }
    return PermissionDto(
      id = permissionId,
      userId = userId,
      invitationId = null,
      scopes = scopes.ifEmpty { null }?.toTypedArray() ?: type?.availableScopes ?: emptyArray(),
      projectId = projectId,
      organizationId = null,
      translateLanguageIds = parseIds(row.editLanguages),
      type = type,
      granular = scopes.isNotEmpty(),
      viewLanguageIds = parseIds(row.viewLanguages),
      stateChangeLanguageIds = parseIds(row.stateLanguages),
      // Work notifications check only edit and state-change rights.
      suggestLanguageIds = null,
      suggestManageLanguageIds = null,
    )
  }

  private fun permittedLanguages(
    permission: ComputedPermissionDto,
    scope: Scope,
    languageIds: List<Long>,
    check: (Long) -> Unit,
  ): Set<Long> {
    if (scope !in permission.expandedScopes) return emptySet()
    return languageIds.filter { isPermitted(it, check) }.toSet()
  }

  private fun isPermitted(
    languageId: Long,
    check: (Long) -> Unit,
  ): Boolean {
    try {
      check(languageId)
      return true
    } catch (e: LanguageNotPermittedException) {
      return false
    }
  }

  private fun parseList(value: String?): List<String> = value?.split(",")?.filter { it.isNotBlank() }.orEmpty()

  private fun parseIds(value: String?): Set<Long> = parseList(value).map { it.toLong() }.toSet()
}

class WorkRecipient(
  val userId: Long,
  val editLanguageIds: Set<Long>,
  val reviewLanguageIds: Set<Long>,
  val viewLanguageIds: Set<Long> = editLanguageIds + reviewLanguageIds,
  val chosenEditLanguageIds: Set<Long> = editLanguageIds,
  val chosenReviewLanguageIds: Set<Long> = reviewLanguageIds,
  val inAppGroups: Set<NotificationTypeGroup> = SettingsSnapshot.WORK_GROUPS,
  val hasSummary: Boolean = false,
  val summaryGroups: Set<NotificationTypeGroup> = emptySet(),
  val mentionsOn: Boolean = true,
) {
  fun withSettings(settings: SettingsSnapshot) =
    WorkRecipient(
      userId = userId,
      editLanguageIds = editLanguageIds,
      reviewLanguageIds = reviewLanguageIds,
      viewLanguageIds = viewLanguageIds,
      hasSummary = hasSummary,
      chosenEditLanguageIds = settings.notificationLanguageIds(userId, editLanguageIds),
      chosenReviewLanguageIds = settings.notificationLanguageIds(userId, reviewLanguageIds),
      inAppGroups =
        SettingsSnapshot.WORK_GROUPS
          .filter { settings.isEnabled(userId, it, NotificationChannel.IN_APP) }
          .toSet(),
      summaryGroups =
        SettingsSnapshot.SUMMARY_GROUPS
          .filter { hasSummary && settings.isEnabled(userId, it, NotificationChannel.EMAIL) }
          .toSet(),
      mentionsOn = settings.mentionsOn(userId),
    )

  /** The languages the person gets any work or comments for, after the project's language choice. */
  val workLanguageIds: Set<Long> get() = chosenEditLanguageIds + chosenReviewLanguageIds

  fun canView(languageId: Long) = languageId in viewLanguageIds

  fun canWorkIn(languageId: Long) = languageId in editLanguageIds || languageId in reviewLanguageIds

  /** Whether the permission allows any notification of the group, whatever the settings. */
  fun canReceive(group: NotificationTypeGroup): Boolean =
    when (group) {
      NotificationTypeGroup.NEW_KEYS -> editLanguageIds.isNotEmpty()
      NotificationTypeGroup.TRANSLATIONS_TO_CHECK, NotificationTypeGroup.COMMENTS ->
        editLanguageIds.isNotEmpty() || reviewLanguageIds.isNotEmpty()
      NotificationTypeGroup.SUGGESTIONS -> editLanguageIds.intersect(reviewLanguageIds).isNotEmpty()
      NotificationTypeGroup.ACCOUNT_SECURITY, NotificationTypeGroup.TASKS, NotificationTypeGroup.MENTIONS -> true
    }

  fun languageIdsOf(audience: NotificationAudience): Set<Long> =
    when (audience) {
      NotificationAudience.EDIT -> chosenEditLanguageIds
      NotificationAudience.REVIEW -> chosenReviewLanguageIds
      NotificationAudience.ACCEPT -> chosenEditLanguageIds.intersect(chosenReviewLanguageIds)
      NotificationAudience.WORK -> workLanguageIds
    }

  fun includes(item: ClassifiedItem): Boolean = includes(item.audience, item.languageId)

  fun includes(
    audience: NotificationAudience,
    languageId: Long,
  ): Boolean {
    if (languageId == KEY_LEVEL_LANGUAGE_ID) return chosenEditLanguageIds.isNotEmpty()
    return languageId in languageIdsOf(audience)
  }
}
