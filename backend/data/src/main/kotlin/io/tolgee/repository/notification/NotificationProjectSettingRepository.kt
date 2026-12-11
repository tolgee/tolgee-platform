package io.tolgee.repository.notification

import io.tolgee.model.notifications.NotificationProjectSetting
import io.tolgee.model.notifications.NotificationProjectSettingId
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface NotificationProjectSettingRepository :
  JpaRepository<NotificationProjectSetting, NotificationProjectSettingId> {
  fun findByUserId(userId: Long): List<NotificationProjectSetting>

  @Query("from NotificationProjectSetting s where s.project.id = :projectId and s.user.id in :userIds")
  fun findByProjectIdAndUserIds(
    projectId: Long,
    userIds: Collection<Long>,
  ): List<NotificationProjectSetting>

  @Modifying
  @Query("delete from NotificationProjectSetting s where s.user.id = :userId and s.project.id = :projectId")
  fun deleteByUserIdAndProjectId(
    userId: Long,
    projectId: Long,
  )

  @Modifying
  @Query("delete from NotificationProjectSetting s where s.user.id = :userId")
  fun deleteByUserId(userId: Long)
}
