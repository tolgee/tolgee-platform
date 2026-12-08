package io.tolgee.ee.component.gitIntegration

import io.tolgee.model.gitIntegration.GitPullRequestState
import java.util.Date

/** What is stored for a branch whose pull request is open. */
class GitPullRequestFacts(
  val pushedCommitSha: String?,
  val checkedTargetSha: String?,
  val lastChangeAt: Date?,
  /** The folder of the translation files, with a trailing slash, or empty for the repository root. */
  val folder: String,
)

sealed class GitPullRequestDecision {
  data class Merged(
    val mergedAt: Date?,
  ) : GitPullRequestDecision()

  data class Closed(
    /** A change was made after the close, so the push planned for it stays. */
    val keepPlannedPush: Boolean,
  ) : GitPullRequestDecision()

  /** The branch is gone while the pull request is open. Nothing is known, so nothing changes. */
  object Unknown : GitPullRequestDecision()

  data class Open(
    val state: GitPullRequestState,
    val pushedCommitSha: String?,
    val checkedTargetSha: String?,
    /**
     * Translation files changed on the target branch since it was last judged. The pull request
     * has to be rebuilt on the new tip even when its files come out the same, or it would conflict.
     */
    val targetChanged: Boolean,
  ) : GitPullRequestDecision()
}

object GitPullRequestRules {
  /**
   * [parentsOf] and [compare] ask the provider. They are called only when the tip of the branch
   * is not the stored commit, or when the target branch moved.
   */
  fun decide(
    facts: GitPullRequestFacts,
    status: GitPullRequestStatus,
    parentsOf: (sha: String) -> List<String>,
    compare: (base: String, head: String) -> GitComparison,
  ): GitPullRequestDecision {
    if (status.state == GitPullRequestStatus.State.MERGED) return GitPullRequestDecision.Merged(status.mergedAt)
    if (status.state == GitPullRequestStatus.State.CLOSED) {
      return GitPullRequestDecision.Closed(keepPlannedPush = changedAfter(facts.lastChangeAt, status.closedAt))
    }
    val tip = status.headTip ?: return GitPullRequestDecision.Unknown
    val own =
      ownCommit(facts.pushedCommitSha, tip, status.targetTip, parentsOf, compare)
        ?: return open(GitPullRequestState.PAUSED, facts.pushedCommitSha, facts)
    if (status.approved) return open(GitPullRequestState.APPROVED, own, facts)

    val checked = facts.checkedTargetSha
    if (checked == null || checked == status.targetTip) {
      return GitPullRequestDecision.Open(GitPullRequestState.OPEN, own, status.targetTip, targetChanged = false)
    }
    val paths = compare(checked, status.targetTip).changedPaths
    val changed = paths == null || paths.any { it.startsWith(facts.folder) }
    // A changed target stays unjudged until a push has rebuilt the pull request on it.
    val judged = checked.takeIf { changed } ?: status.targetTip
    return GitPullRequestDecision.Open(GitPullRequestState.OPEN, own, judged, changed)
  }

  /** The target tip that was judged stays, so nothing is missed once the pull request is released. */
  private fun open(
    state: GitPullRequestState,
    pushedCommitSha: String?,
    facts: GitPullRequestFacts,
  ) = GitPullRequestDecision.Open(state, pushedCommitSha, facts.checkedTargetSha, targetChanged = false)

  /**
   * The commit to take as Tolgee's own, or null when the tip is someone else's. A merge of the
   * target branch into the pull request ("Update branch") counts as Tolgee's own.
   */
  private fun ownCommit(
    stored: String?,
    tip: String,
    targetTip: String,
    parentsOf: (sha: String) -> List<String>,
    compare: (base: String, head: String) -> GitComparison,
  ): String? {
    if (stored == null || stored == tip) return tip
    val parents = parentsOf(tip)
    if (parents.size != 2 || parents[0] != stored) return null
    if (!compare(parents[1], targetTip).baseIsAncestor) return null
    return tip
  }

  private fun changedAfter(
    lastChangeAt: Date?,
    closedAt: Date?,
  ): Boolean {
    if (lastChangeAt == null || closedAt == null) return false
    return lastChangeAt.after(closedAt)
  }
}
