package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message

data class GitRepositoryRef(
  val installationId: Long,
  val fullName: String,
)

data class GitPullRequest(
  val number: Int,
  val url: String,
)

data class GitCommitInfo(
  val sha: String,
  val treeSha: String,
  val parentSha: String?,
)

/**
 * A failure at the Git provider that the user can act on. The detail is shown to users, so it
 * must never carry a token or a secret.
 */
class GitProviderException(
  val messageCode: Message,
  val detail: String?,
) : RuntimeException(messageCode.code)

interface GitProviderInterface {
  /** Returns the commit the branch points at. */
  fun getBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String

  /** Returns null when the branch does not exist. */
  fun findBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String?

  fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ): GitCommitInfo

  /** Returns null when the file does not exist at the given commit. */
  fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String?

  /** Creates one commit on top of [parentSha] and returns it. No branch is moved. */
  fun commitFiles(
    repo: GitRepositoryRef,
    parentSha: String,
    files: Map<String, String>,
    message: String,
  ): String

  /** Points the branch at the commit, creating the branch or moving it by force. */
  fun setBranch(
    repo: GitRepositoryRef,
    branch: String,
    sha: String,
  )

  fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ): GitPullRequest?

  fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ): GitPullRequest

  fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  )

  fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  )
}
