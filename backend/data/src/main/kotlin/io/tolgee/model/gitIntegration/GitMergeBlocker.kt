package io.tolgee.model.gitIntegration

/** What keeps an open pull request from being merged, as far as the provider tells. */
enum class GitMergeBlocker {
  CHECKS_RUNNING,
  CHECKS_FAILED,
  NEEDS_APPROVAL,
  CONFLICT,

  /** The target branch moved and the repository wants the pull request to be up to date with it. */
  BEHIND,

  /** The branch of the pull request holds something Tolgee did not push. */
  OTHER_CHANGES,
  OTHER,
}
