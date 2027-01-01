package io.tolgee.api.v2.controllers.notification

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.sort.AllowedSort
import io.tolgee.constants.Message
import io.tolgee.dtos.request.notification.NotificationFilters
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.hateoas.PagedModelWithNextCursor
import io.tolgee.hateoas.notification.NotificationEnhancer
import io.tolgee.hateoas.notification.NotificationModel
import io.tolgee.hateoas.notification.NotificationModelAssembler
import io.tolgee.hateoas.notification.NotificationWebsocketModel
import io.tolgee.model.notifications.Notification
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.notification.NotificationService
import io.tolgee.service.queryBuilders.CursorUtil
import io.tolgee.websocket.WebsocketEvent
import io.tolgee.websocket.WebsocketEventPublisher
import io.tolgee.websocket.WebsocketEventType
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.data.web.SortDefault
import org.springframework.data.web.SortDefault.SortDefaults
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/notification",
  ],
)
@Tag(name = "Notifications", description = "Manipulates notifications")
class NotificationController(
  private val notificationService: NotificationService,
  private val authenticationFacade: AuthenticationFacade,
  private val enhancers: List<NotificationEnhancer>,
  private val pagedResourcesAssembler: PagedResourcesAssembler<Notification>,
  private val websocketEventPublisher: WebsocketEventPublisher,
  private val currentDateProvider: CurrentDateProvider,
) {
  private val defaultSort: Sort = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"))

  @GetMapping
  @Operation(summary = "Gets notifications of the currently logged in user, the last changed is first.")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun getNotifications(
    @ParameterObject
    @SortDefaults(
      SortDefault(sort = ["updatedAt"], direction = Sort.Direction.DESC),
      SortDefault(sort = ["id"], direction = Sort.Direction.DESC),
    )
    @AllowedSort("createdAt")
    pageable: Pageable,
    @ParameterObject
    filters: NotificationFilters = NotificationFilters(),
    cursor: String? = null,
  ): PagedModelWithNextCursor<NotificationModel> {
    if (cursor != null &&
      pageable.pageNumber > 0 &&
      !pageable.sort.equals(defaultSort)
    ) {
      throw BadRequestException(Message.SORTING_AND_PAGING_IS_NOT_SUPPORTED_WHEN_USING_CURSOR)
    }

    val parsedCursor =
      cursor
        ?.let { CursorUtil.parseCursor(it) }
        ?.apply {
          if (get("updatedAt")?.direction != Sort.Direction.DESC ||
            get("id")?.direction != Sort.Direction.DESC
          ) {
            throw BadRequestException("Supplied cursor is not valid, custom sorting is not supported.")
          }
        }
    val notifications =
      notificationService.getNotifications(
        authenticationFacade.authenticatedUser.id,
        pageable,
        filters,
        parsedCursor,
      )
    val model =
      pagedResourcesAssembler.toModel(
        notifications,
        NotificationModelAssembler(enhancers, notifications),
      )
    val nextCursor =
      model.content
        .let { if (it.size < pageable.pageSize) null else it.last() }
        ?.let { CursorUtil.getCursor(it, pageable.sort) }

    return PagedModelWithNextCursor(model, nextCursor)
  }

  @GetMapping("/{id}")
  @Operation(summary = "Gets one notification of the currently logged in user")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  fun getNotification(
    @PathVariable id: Long,
  ): NotificationModel {
    val notification =
      notificationService.findOfUser(authenticationFacade.authenticatedUser.id, id) ?: throw NotFoundException()
    return NotificationModelAssembler(enhancers, PageImpl(listOf(notification))).toModel(notification)
  }

  @TransactionalEventListener
  fun onNotificationsChanged(event: OnNotificationsChangedForUser) {
    val websocketModel =
      NotificationWebsocketModel(
        notificationService.getCountOfUnseenNotifications(event.userId),
        event.newNotification?.let {
          NotificationModelAssembler(enhancers, PageImpl(listOf(it))).toModel(it)
        },
        event.workNotificationsChanged,
      )

    val websocketEvent =
      WebsocketEvent(
        data = websocketModel,
        timestamp = currentDateProvider.date.time,
      )

    websocketEventPublisher(
      WebsocketEventType.NOTIFICATIONS_CHANGED.userDestinationFor(event.userId),
      websocketEvent,
    )
  }
}
