package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty

@DocProperty(
  prefix = "tolgee.notifications",
  description = "Configuration of work notifications.",
  displayName = "Notifications",
)
class NotificationsProperties {
  @DocProperty(description = "Whether the sweeper that starts notification work runs on this instance.")
  var sweeperEnabled: Boolean = true

  @DocProperty(description = "How often the sweeper looks for projects with new changes.")
  var sweeperIntervalInMs: Long = 20_000

  @DocProperty(description = "How long a project must have no new changes before its changes are processed.")
  var quietTimeInMs: Long = 30_000

  @DocProperty(description = "The longest time a change waits before it is processed, even when changes keep coming.")
  var maxWaitInMs: Long = 60_000

  @DocProperty(description = "How long one notification work run may take.")
  var runBudgetInMs: Long = 10_000

  @DocProperty(description = "How long one notification work run may take when tolgee.batch.concurrency is 1.")
  var runBudgetSingleSlotInMs: Long = 2_000

  @DocProperty(description = "How long the sweeper waits before it starts a project's work again after a failed run.")
  var failureBackoffInMs: Long = 600_000

  @DocProperty(description = "How many pending changes one run reads at once.")
  var pageSize: Int = 500

  @DocProperty(
    description =
      "How long a change waits for a QA or AI review flag to clear when no job works on it. " +
        "After this time it is notified anyway. The same time also ends a wait for any unfinished batch job " +
        "on the change, counted from when the change was collected.",
  )
  var flagWaitLimitInMs: Long = 4 * 60 * 60 * 1000L

  @DocProperty(
    description =
      "How long a person must be away from the web app before their open work notifications end. " +
        "The next activity in the web app ends them.",
  )
  var awayTimeInMs: Long = 30 * 60 * 1000L

  @DocProperty(
    description =
      "How many mention and reply emails one comment author can cause in an hour. " +
        "Over the limit, the people still get the notification in the app, but no email. 0 sends no email.",
  )
  var mentionEmailsPerAuthorPerHour: Int = 50

  @DocProperty(
    description =
      "How many mention and reply emails one person can get in an hour. " +
        "Over the limit, the person still gets the notification in the app, but no email. 0 sends no email.",
  )
  var mentionEmailsPerRecipientPerHour: Int = 20

  @DocProperty(description = "Whether the check that starts summary emails runs on this instance.")
  var summaryEnabled: Boolean = true

  @DocProperty(description = "How often the summary email check runs.")
  var summaryCheckIntervalInMs: Long = 60_000

  @DocProperty(description = "Whether the daily cleanup of old notification data runs on this instance.")
  var cleanupEnabled: Boolean = true

  @DocProperty(description = "How often the cleanup of old notification data runs.")
  var cleanupIntervalInMs: Long = 24 * 60 * 60 * 1000L
}
