package io.tolgee.model.gitIntegration

enum class GitPullRequestState {
  OPEN,
  APPROVED,

  /** A person committed to the branch of the pull request. */
  PAUSED,
  CLOSED,
  MERGED,
  ;

  val isOpen: Boolean
    get() = this == OPEN || this == APPROVED || this == PAUSED
}
