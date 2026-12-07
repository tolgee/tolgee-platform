package io.tolgee.model.notifications

/** Reasons of "translations to check", in the order in which the first one is chosen. */
enum class WorkReason {
  OUTDATED,
  QA_ISSUE,
  LOW_SCORE,
  NOT_REVIEWED,
}
