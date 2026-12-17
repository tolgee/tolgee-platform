package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitProvider
import java.util.Date

data class GitRepositoryRef(
  val installationId: Long,
  val fullName: String,
  val provider: GitProvider = GitProvider.GITHUB,
  /** Set for a provider that is reached with an access token. */
  val access: GitTokenAccess? = null,
  /** The provider's id of the repository. GitLab is asked by it, because a project can be renamed or moved. */
  val repositoryId: Long? = null,
)

data class GitTokenAccess(
  /** The address of the provider's instance, without a slash at the end. */
  val baseUrl: String,
  val token: String,
) {
  // The token must not get into a log through a printed repository.
  override fun toString() = "GitTokenAccess(baseUrl=$baseUrl)"
}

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
  /** Throws with lost access when the repository can no longer be reached. */
  fun checkAccess(repo: GitRepositoryRef)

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

  /** Returns the files that exist at the given commit, by their path, with few requests. */
  fun getFiles(
    repo: GitRepositoryRef,
    paths: Collection<String>,
    ref: String,
  ): Map<String, String>

  /**
   * Puts one commit with [files] on top of [parentSha] and points [branch] at it. Returns the
   * commit. [newPaths] are the files that were not there when [parentSha] was read.
   *
   * With [expectedTip] the branch is moved only when it still points there. When it does not, null
   * is returned and the branch is as it was. Without it the branch is created, or moved by force.
   */
  fun pushCommit(
    repo: GitRepositoryRef,
    branch: String,
    parentSha: String,
    files: Map<String, String>,
    newPaths: Set<String>,
    message: String,
    expectedTip: String?,
  ): String?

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

  /** What keeps the open pull request from being merged now, or null when nothing does. */
  fun findMergeBlocker(
    repo: GitRepositoryRef,
    number: Int,
  ): GitMergeBlocker?

  /**
   * Merges the pull request when its branch still points at [headSha]. Throws
   * [GitProviderException] when the provider refuses.
   */
  fun mergePullRequest(
    repo: GitRepositoryRef,
    number: Int,
    headSha: String,
  )

  /** Adds a comment to the conversation of the pull request and returns its id. */
  fun commentOnPullRequest(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ): Long

  /** Returns false when the comment does not exist any more. */
  fun updateComment(
    repo: GitRepositoryRef,
    number: Int,
    commentId: Long,
    body: String,
  ): Boolean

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
