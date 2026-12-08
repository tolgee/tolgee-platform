package io.tolgee.model.gitIntegration

/** What a person confirmed before a push by hand. */
enum class GitPushConfirmation {
  /** Updating a pull request that is approved. */
  APPROVED,

  /** Replacing commits that other people added to the pull request. Covers [APPROVED] too. */
  REPLACE_COMMITS,
}
