package io.tolgee.repository.notification

import io.tolgee.dtos.request.notification.NotificationFilters
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.util.Date

@Repository
@Lazy
interface NotificationRepository : JpaRepository<Notification, Long> {
  @Query(
    """
    SELECT count(n)
     FROM Notification n
     LEFT JOIN n.project p
     WHERE n.user.id = :userId
        AND n.seen = false
        AND n.user.deletedAt is null
        AND n.user.disabledAt is null
        AND (p.id is null OR p.deletedAt is null)
    """,
  )
  fun countUnseenByUserId(userId: Long): Long

  @Query(
    """
    SELECT n
     FROM Notification n
     LEFT JOIN FETCH n.user AS u
     LEFT JOIN FETCH n.originatingUser
     LEFT JOIN FETCH n.linkedTask
     LEFT JOIN n.project p
     WHERE u.id = :userId
        AND u.deletedAt is null
        AND u.disabledAt is null
        AND (p.id is null OR p.deletedAt is null)
        AND (
                :#{#filters.filterSeen} is null
                OR :#{#filters.filterSeen} = n.seen
            )
        AND (
                CAST(:cursorUpdatedAt AS timestamp) is null
                OR :cursorId is null
                OR :cursorUpdatedAt > n.updatedAt
                OR :cursorUpdatedAt = n.updatedAt AND :cursorId > n.id
            )
    """,
  )
  fun fetchNotificationsByUserId(
    userId: Long,
    pageable: Pageable,
    filters: NotificationFilters,
    cursorUpdatedAt: Timestamp? = null,
    cursorId: Long? = null,
  ): Page<Notification>

  @Query(
    """
    SELECT n
     FROM Notification n
     LEFT JOIN n.project p
     WHERE n.id = :id
        AND n.user.id = :userId
        AND (p.id is null OR p.deletedAt is null)
    """,
  )
  fun findByIdAndUserId(
    id: Long,
    userId: Long,
  ): Notification?

  fun existsByIdAndUserIdAndTypeIn(
    id: Long,
    userId: Long,
    types: Collection<NotificationType>,
  ): Boolean

  @Modifying
  @Query(
    """
    UPDATE Notification n SET n.endedAt = :at
    WHERE n.id = :id AND n.user.id = :userId AND n.endedAt IS NULL AND n.type IN :types
    """,
  )
  fun endOpen(
    id: Long,
    userId: Long,
    types: Collection<NotificationType>,
    at: Date,
  ): Int

  @Modifying
  @Query(
    """
    UPDATE Notification n SET n.endedAt = :at
    WHERE n.user.id = :userId AND n.endedAt IS NULL AND n.type IN :types
    """,
  )
  fun endAllOpen(
    userId: Long,
    types: Collection<NotificationType>,
    at: Date,
  ): Int

  @Query(
    """
    UPDATE Notification n
    SET n.seen = true
    WHERE n.user.id = :userId
        AND n.id IN :notificationIds 
        AND n.seen = false
    """,
  )
  @Modifying
  fun markNotificationsAsSeen(
    notificationIds: List<Long>,
    userId: Long,
  ): Int
}
