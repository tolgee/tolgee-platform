package io.tolgee.ee.service.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.notifications.NotificationType
import io.tolgee.security.authentication.AuthenticationFacade
import org.springframework.stereotype.Service

/** Tells the people who can manage Git in a project that pushes to a Git branch stopped. */
@Service
class GitAlertService(
  private val sender: GitAlertSender,
  private val authenticationFacade: AuthenticationFacade,
) {
  /**
   * The person whose own click led here sees the result on the page and gets no alert. A request
   * with an API key or a token comes from a script, so its owner is told like everyone else.
   */
  fun alert(alert: GitAlert) {
    val person = authenticationFacade.authenticatedUserOrNull?.takeIf { !authenticationFacade.isApiAuthentication }
    sender.send(alert, exceptUserId = person?.id)
  }

  companion object {
    private const val TRIES_BEFORE_AN_ALERT = 3

    /** Trying again does not end these, so nobody has to wait for more tries to hear of them. */
    private val LASTING_FAILURES =
      setOf(
        Message.GIT_PROVIDER_ACCESS_LOST,
        Message.GIT_BRANCH_NOT_FOUND,
        Message.GIT_BRANCH_PROTECTED,
        Message.GIT_REPOSITORY_FILE_INVALID,
        Message.GIT_REPOSITORY_FILE_CONFLICT,
        Message.GIT_ARRAY_TOO_SPARSE,
      )

    fun isWorthAnAlert(mapping: GitBranchMapping): Boolean {
      val error = mapping.lastError ?: return false
      if (error in LASTING_FAILURES) return true
      return mapping.failedAttempts >= TRIES_BEFORE_AN_ALERT
    }
  }
}

/** Read from the branch while its transaction is open, sent after it. */
class GitAlert(
  val projectId: Long,
  val type: NotificationType,
  val repository: String,
  val branch: String,
) {
  constructor(mapping: GitBranchMapping, type: NotificationType) : this(
    mapping.connection.project.id,
    type,
    mapping.connection.repositoryFullName,
    mapping.gitBranch,
  )
}
