package io.tolgee.model.gitIntegration

/** How a push reaches the Git branch. */
enum class GitPushMethod {
  PULL_REQUEST,

  /** One commit on top of the branch, with no pull request. */
  COMMIT,
}
