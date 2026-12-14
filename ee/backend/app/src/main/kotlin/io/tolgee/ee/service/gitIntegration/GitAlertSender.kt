package io.tolgee.ee.service.gitIntegration

import io.tolgee.dtos.request.userAccount.UserAccountPermissionsFilters
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.model.notifications.Notification
import io.tolgee.service.notification.NotificationService
import io.tolgee.service.security.UserAccountService
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager

@Component
class GitAlertSender(
  private val userAccountService: UserAccountService,
  private val notificationService: NotificationService,
  private val entityManager: EntityManager,
  private val transactionManager: PlatformTransactionManager,
) : Logging {
  /**
   * Runs apart from the push: an email server that hangs must not hold the lock of the branch or a
   * thread of the pushes. Each person is told in a transaction of their own, so one who cannot be
   * told does not take the alert from the others.
   */
  @Async
  fun send(
    alert: GitAlert,
    exceptUserId: Long?,
  ) {
    val recipients =
      try {
        managersOf(alert.projectId).map { it.id }.filter { it != exceptUserId }
      } catch (e: Exception) {
        logger.warn("Could not find who to send the Git alert ${alert.type} of project ${alert.projectId} to", e)
        return
      }
    recipients.forEach { userId ->
      try {
        notify(userId, alert)
      } catch (e: Exception) {
        logger.warn("Could not send the Git alert ${alert.type} of project ${alert.projectId} to user $userId", e)
      }
    }
  }

  private fun notify(
    userId: Long,
    alert: GitAlert,
  ) {
    executeInNewTransaction(transactionManager) {
      notificationService.notify(
        Notification().apply {
          this.user = entityManager.getReference(UserAccount::class.java, userId)
          this.type = alert.type
          this.project = entityManager.getReference(Project::class.java, alert.projectId)
          this.gitRepository = alert.repository
          this.gitBranch = alert.branch
        },
      )
    }
  }

  private fun managersOf(projectId: Long) =
    userAccountService
      .findWithMinimalPermissions(
        UserAccountPermissionsFilters().apply { filterMinimalScope = Scope.GIT_MANAGE.name },
        projectId,
        search = null,
        PageRequest.of(0, MAX_RECIPIENTS),
      ).content

  companion object {
    private const val MAX_RECIPIENTS = 200
  }
}
