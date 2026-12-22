package io.tolgee.api.v2.controllers.notification

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.dtos.request.notification.NotificationsMarkSeenRequest
import io.tolgee.exceptions.NotFoundException
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.notification.NotificationService
import io.tolgee.service.notification.work.WorkNotificationActivityService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/",
  ],
)
@Tag(name = "Notifications", description = "Manipulates notifications")
class NotificationOperationsController(
  private val notificationService: NotificationService,
  private val authenticationFacade: AuthenticationFacade,
  private val workNotificationActivityService: WorkNotificationActivityService,
) {
  @PutMapping("/notifications-mark-seen")
  @Operation(summary = "Marks notifications of the currently logged in user with given IDs as seen.")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun markNotificationsAsSeen(
    @RequestBody @Valid request: NotificationsMarkSeenRequest,
  ) {
    notificationService.markNotificationsAsSeen(request.notificationIds, authenticationFacade.authenticatedUser.id)
  }

  @PutMapping("/notifications/{id}/close")
  @Operation(summary = "Ends a work notification of the currently logged in user. The next work starts a new one.")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun closeNotification(
    @PathVariable id: Long,
  ) {
    if (!workNotificationActivityService.closeOnClick(authenticationFacade.authenticatedUser.id, id)) {
      throw NotFoundException()
    }
  }

  @PostMapping("/notifications/activity-ping")
  @Operation(
    summary = "Records activity in the web app. After a time away, it ends the user's open work notifications.",
  )
  fun activityPing() {
    workNotificationActivityService.recordActivityAndEndWorkAfterAway(authenticationFacade.authenticatedUser.id)
  }
}
