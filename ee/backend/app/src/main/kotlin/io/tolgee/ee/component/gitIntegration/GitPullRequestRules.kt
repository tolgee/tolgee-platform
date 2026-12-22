package io.tolgee.ee.component.gitIntegration

import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitPullRequestState
import java.util.Date

/** What is stored for a branch whose pull request is open. */
class GitPullRequestFacts(
  val pushedCommitSha: String?,
  val checkedTargetSha: String?,
  /** The folder of the translation files, with a trailing slash, or empty for the repository root. */
  val folder: String,
  /** A push that waits judges the moved target branch itself, so the regular check leaves it alone. */
  val pushWaits: Boolean = false,
)

sealed class GitPullRequestDecision {
  sealed class Ended : GitPullRequestDecision()

  data class Merged(
    val mergedAt: Date?,
    /** Translation files changed on the target before the merge, so a push has to follow it. */
    val rebuildWaits: Boolean = false,
  ) : Ended()

  data class Closed(
    val closedAt: Date?,
  ) : Ended()

  object HeadBranchGone : GitPullRequestDecision()

  data class Open(
    val state: GitPullRequestState,
    val pushedCommitSha: String?,
    val checkedTargetSha: String?,
    /**
     * Translation files changed on the target branch since it was last judged. The pull request
     * has to be rebuilt on the new tip even when its files come out the same, or it would conflict.
     */
    val targetChanged: Boolean,
    /** Set for an auto-merge pull request that was looked at and not merged. */
    val mergeBlocker: GitMergeBlocker? = null,
  ) : GitPullRequestDecision()
}

object GitPullRequestRules {
  fun decide(
    facts: GitPullRequestFacts,
    status: GitPullRequestStatus,
    parentsOf: (sha: String) -> List<String>,
    compare: (base: String, head: String) -> GitComparison,
  ): GitPullRequestDecision {
    if (status.state == GitPullRequestStatus.State.MERGED) return GitPullRequestDecision.Merged(status.mergedAt)
    if (status.state == GitPullRequestStatus.State.CLOSED) return GitPullRequestDecision.Closed(status.closedAt)
    val tip = status.headTip ?: return GitPullRequestDecision.HeadBranchGone
    val own =
      ownTip(facts.pushedCommitSha, tip, status.targetTip, parentsOf, compare)
        ?: return GitPullRequestDecision.Open(
          state = GitPullRequestState.PAUSED,
          pushedCommitSha = facts.pushedCommitSha,
          checkedTargetSha = facts.checkedTargetSha,
          targetChanged = false,
        )
    val checked = own.builtOn ?: facts.checkedTargetSha
    if (status.approved) {
      return GitPullRequestDecision.Open(GitPullRequestState.APPROVED, tip, checked, targetChanged = false)
    }
    if (checked == null || checked == status.targetTip) {
      return GitPullRequestDecision.Open(GitPullRequestState.OPEN, tip, status.targetTip, targetChanged = false)
    }
    if (facts.pushWaits) {
      return GitPullRequestDecision.Open(GitPullRequestState.OPEN, tip, checked, targetChanged = false)
    }
    val changed = translationFilesChanged(compare(checked, status.targetTip), facts.folder)
    // A changed target stays unjudged until a push has rebuilt the pull request on it.
    val judged = checked.takeIf { changed } ?: status.targetTip
    return GitPullRequestDecision.Open(GitPullRequestState.OPEN, tip, judged, changed)
  }

  private class OwnTip(
    /** The target commit the tip is built on, when the tip itself tells. */
    val builtOn: String? = null,
  )

  /** Null when the tip is someone else's. */
  private fun ownTip(
    stored: String?,
    tip: String,
    targetTip: String,
    parentsOf: (sha: String) -> List<String>,
    compare: (base: String, head: String) -> GitComparison,
  ): OwnTip? {
    if (stored == tip) return OwnTip()
    val parents = parentsOf(tip)
    if (stored == null) return oneCommitOnTarget(parents, targetTip, compare)
    if (parents.size != 2 || parents[0] != stored) return null
    val mergedTarget = parents[1]
    if (!isOnTarget(mergedTarget, targetTip, compare)) return null
    if (!bringsOnlyOwnFiles(stored, tip, mergedTarget, parentsOf, compare)) return null
    return OwnTip(builtOn = mergedTarget)
  }

  /** Any other file in the merge is a person's change, and the next push would rebuild it away. */
  private fun bringsOnlyOwnFiles(
    stored: String,
    tip: String,
    mergedTarget: String,
    parentsOf: (sha: String) -> List<String>,
    compare: (base: String, head: String) -> GitComparison,
  ): Boolean {
    val storedBase = parentsOf(stored).lastOrNull() ?: return false
    val ownPaths = compare(storedBase, stored).changedPaths ?: return false
    val broughtPaths = compare(mergedTarget, tip).changedPaths ?: return false
    return ownPaths.containsAll(broughtPaths)
  }

  private fun oneCommitOnTarget(
    parents: List<String>,
    targetTip: String,
    compare: (base: String, head: String) -> GitComparison,
  ): OwnTip? {
    val parent = parents.singleOrNull() ?: return null
    if (!isOnTarget(parent, targetTip, compare)) return null
    return OwnTip(builtOn = parent)
  }

  private fun isOnTarget(
    commit: String,
    targetTip: String,
    compare: (base: String, head: String) -> GitComparison,
  ): Boolean {
    return commit == targetTip || compare(commit, targetTip).baseIsAncestor
  }

  private fun translationFilesChanged(
    comparison: GitComparison,
    folder: String,
  ): Boolean {
    val paths = comparison.changedPaths
    if (!comparison.baseIsAncestor || paths == null) return true
    return paths.any { it.startsWith(folder) }
  }
}
