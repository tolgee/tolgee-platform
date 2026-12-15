package io.tolgee.model.notifications

enum class NotificationAudience {
  EDIT,
  REVIEW,
  ACCEPT,

  /** Everybody who edits or reviews the language: plain comments. */
  WORK,
}
