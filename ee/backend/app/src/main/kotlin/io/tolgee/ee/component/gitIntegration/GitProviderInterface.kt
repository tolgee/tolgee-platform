package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import java.util.Date

data class GitRepositoryRef(
  val installationId: Long,
  val fullName: String,
)

data class GitBranchInfo(
  val name: String,
  val isProtected: Boolean,
)

data class GitPullRequest(
  val number: Int,
  val url: String,
)

data class GitCommitInfo(
  val sha: String,
  val treeSha: String,
  val parentShas: List<String>,
)

data class GitPullRequestStatus(
  val state: State,
  val mergedAt: Date?,
  val closedAt: Date?,
  /** At least one approving review that was not dismissed, by someone who belongs to the repository. */
  val approved: Boolean,
  /** The tip of the branch the pull request comes from, or null when that branch is gone. */
  val headTip: String?,
  val targetTip: String,
) {
  enum class State { OPEN, CLOSED, MERGED }
}

data class GitComparison(
  val baseIsAncestor: Boolean,
  /**
   * The paths the head changed since the base. Null when that is not known: the base is not an
   * ancestor of the head, or the provider cut the list.
   */
  val changedPaths: List<String>?,
)

data class GitFileList(
  val paths: List<String>,
  /** The provider cut the list, so files are missing from it. */
  val truncated: Boolean,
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

  /**
   * Moves the branch to the commit by force, but only when it still points at [expectedTip].
   * Returns false when it does not, and then moves nothing.
   */
  fun moveBranchFrom(
    repo: GitRepositoryRef,
    branch: String,
    expectedTip: String,
    sha: String,
  ): Boolean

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

  /**
   * The tips come from the branches themselves. A provider may report the old head of a pull
   * request for a moment after its branch moved.
   */
  fun getPullRequestStatus(
    repo: GitRepositoryRef,
    number: Int,
    head: String,
    base: String,
  ): GitPullRequestStatus

  fun compare(
    repo: GitRepositoryRef,
    base: String,
    head: String,
  ): GitComparison

  /** Every file of the commit, in all folders. */
  fun listFiles(
    repo: GitRepositoryRef,
    commit: String,
  ): GitFileList

  fun deleteBranchIfExists(
    repo: GitRepositoryRef,
    branch: String,
  )

  /** A protected branch refuses a commit unless the app may bypass the protection. */
  fun isBranchProtected(
    repo: GitRepositoryRef,
    branch: String,
  ): Boolean
}
