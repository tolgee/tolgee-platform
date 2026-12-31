package io.tolgee.model.gitIntegration

/** How a push reaches the Git branch. */
enum class GitPushMethod {
  PULL_REQUEST,

  /** A pull request that Tolgee merges as soon as the provider lets it. */
  PULL_REQUEST_AUTO_MERGE,

  /** One commit on top of the branch, with no pull request. */
  COMMIT,
  ;

  val opensPullRequest: Boolean get() = this != COMMIT
}
