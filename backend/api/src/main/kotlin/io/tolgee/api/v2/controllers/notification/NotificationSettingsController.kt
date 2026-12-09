package io.tolgee.api.v2.controllers.notification

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.dtos.request.notification.NotificationProjectSettingsRequest
import io.tolgee.dtos.request.notification.NotificationSettingsRequest
import io.tolgee.dtos.request.notification.NotificationSummaryRequest
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.hateoas.notification.NotificationProjectSettingsModel
import io.tolgee.hateoas.notification.NotificationSettingModel
import io.tolgee.hateoas.notification.NotificationSettingsModelAssembler
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.notification.NotificationProjectSettingsService
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.notification.ProjectNotificationRule
import io.tolgee.service.notification.summary.SummaryScheduleService
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.PermissionService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/notification-settings",
  ],
)
@Tag(name = "Notifications", description = "Manipulates notification settings")
class NotificationSettingsController(
  private val notificationSettingsService: NotificationSettingsService,
  private val authenticationFacade: AuthenticationFacade,
  private val notificationSettingsModelAssembler: NotificationSettingsModelAssembler,
  private val projectService: ProjectService,
  private val permissionService: PermissionService,
  private val notificationProjectSettingsService: NotificationProjectSettingsService,
  private val summaryScheduleService: SummaryScheduleService,
) {
  @GetMapping
  @Operation(
    summary = "Get notification settings",
    description =
      "Returns the global notification settings of the currently logged in user. " +
        "A global value of false turns the channel off in every project. True only means it is not " +
        "switched off: the real value is per project, see `defaults` of /v2/notification-settings/projects.",
  )
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun getNotificationsSettings(): NotificationSettingModel {
    val user = authenticationFacade.authenticatedUserEntity
    val data = notificationSettingsService.getSettings(user)
    return notificationSettingsModelAssembler
      .toModel(data)
      .copy(summaryFrequency = user.summaryFrequency, customized = notificationSettingsService.isCustomized(user))
  }

  @DeleteMapping
  @Operation(
    summary = "Reset notification settings",
    description =
      "Turns every switch back on, removes all project settings and sets the summary frequency to its default",
  )
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun resetNotificationSettings() {
    notificationSettingsService.resetAll(authenticationFacade.authenticatedUserEntity)
  }

  @PutMapping("/summary")
  @Operation(
    summary = "Set the summary email frequency",
    description = "OFF turns the summary off and deletes what was counted for it",
  )
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun putSummaryFrequency(
    @RequestBody @Valid request: NotificationSummaryRequest,
  ) {
    summaryScheduleService.setFrequency(authenticationFacade.authenticatedUserEntity, request.frequency)
  }

  @PutMapping
  @Operation(summary = "Save notification setting", description = "Saves new value for given parameters")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun putNotificationSetting(
    @RequestBody @Valid request: NotificationSettingsRequest,
  ) {
    if (request.group == NotificationTypeGroup.ACCOUNT_SECURITY) {
      throw BadRequestException("Account security settings cannot be changed.")
    }

    notificationSettingsService.save(
      authenticationFacade.authenticatedUserEntity,
      request.group,
      request.channel,
      request.enabled,
    )
  }

  @GetMapping("/projects")
  @Operation(
    summary = "Get project notification settings",
    description = "Returns the notification settings of each project the currently logged in user can access",
  )
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun getProjectSettings(): List<NotificationProjectSettingsModel> =
    notificationProjectSettingsService
      .getAll(authenticationFacade.authenticatedUserEntity)
      .map { NotificationProjectSettingsModel.of(it) }

  @PutMapping("/projects/{projectId}")
  @Operation(summary = "Save project notification settings", description = "Mute, languages and overrides of a project")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun putProjectSettings(
    @PathVariable projectId: Long,
    @RequestBody request: NotificationProjectSettingsRequest,
  ) {
    val user = authenticationFacade.authenticatedUserEntity
    if (permissionService.getProjectPermissionScopesNoApiKey(projectId, user.id).isNullOrEmpty()) {
      throw NotFoundException()
    }
    if (request.overrides?.containsKey(NotificationTypeGroup.ACCOUNT_SECURITY) == true) {
      throw BadRequestException("Account security settings cannot be changed.")
    }
    notificationSettingsService.saveProjectSetting(
      user,
      projectService.get(projectId),
      ProjectNotificationRule(
        muted = request.muted,
        languageIds = request.languageIds,
        overrides =
          request.overrides?.entries?.associate { (group, channels) ->
            group.name to channels.mapKeys { it.key.name }
          },
      ),
    )
  }

  @DeleteMapping("/projects/{projectId}")
  @Operation(summary = "Reset project notification settings", description = "The project follows the global settings")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun deleteProjectSettings(
    @PathVariable projectId: Long,
  ) {
    notificationSettingsService.deleteProjectSetting(authenticationFacade.authenticatedUser.id, projectId)
  }
}
