package io.tolgee.service.notification

import io.tolgee.component.FrontendUrlProvider
import io.tolgee.model.notifications.Notification
import io.tolgee.util.I18n
import org.springframework.stereotype.Component
import org.springframework.web.util.HtmlUtils

@Component
class GitAlertEmailComposer(
  private val frontendUrlProvider: FrontendUrlProvider,
  private val i18n: I18n,
) : EmailComposer {
  override fun composeEmail(notification: Notification): String {
    val project = requireNotNull(notification.project) { "A Git alert must have a project" }
    val what =
      i18n.translate(
        "notifications.email.git.${notification.type}",
        HtmlUtils.htmlEscape(project.name),
        HtmlUtils.htmlEscape(notification.gitRepository.orEmpty()),
        HtmlUtils.htmlEscape(notification.gitBranch.orEmpty()),
      )
    val link = i18n.translate("notifications.email.git-tab-link", frontendUrlProvider.getGitUrl(project.id))
    return "$what<br/><br/>$link"
  }
}
