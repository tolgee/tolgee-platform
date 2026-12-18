package io.tolgee.model.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.branching.Branch
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import java.util.Date

@Entity
@Table(
  indexes = [
    Index(columnList = "connection_id"),
    Index(columnList = "branch_id"),
    Index(columnList = "next_push_at"),
    Index(columnList = "next_check_at"),
  ],
)
class GitBranchMapping(
  @ManyToOne(fetch = FetchType.LAZY)
  var connection: GitRepositoryConnection,
) : StandardAuditModel() {
  /** Null means the project's default branch. */
  @ManyToOne(fetch = FetchType.LAZY, optional = true)
  var branch: Branch? = null

  var gitBranch: String = ""

  @Enumerated(EnumType.STRING)
  @ColumnDefault("'PULL_REQUEST'")
  var pushMethod: GitPushMethod = GitPushMethod.PULL_REQUEST

  /** Why an auto-merge pull request was not merged at the last look. Null also when nothing is known yet. */
  @Enumerated(EnumType.STRING)
  var mergeBlocker: GitMergeBlocker? = null

  var lastPushedAt: Date? = null

  var pullRequestNumber: Int? = null

  var pullRequestUrl: String? = null

  /** How many strings the pull request changes or adds, counted at the last push. */
  @ColumnDefault("0")
  var pullRequestChanges: Int = 0

  /** Null when there never was a pull request, or when a push found nothing left to deliver. */
  @Enumerated(EnumType.STRING)
  var pullRequestState: GitPullRequestState? = null

  var pullRequestMergedAt: Date? = null

  /** The provider's id of the one comment on the pull request that says whether its pushes are paused. */
  var pauseCommentId: Long? = null

  /**
   * The commit Tolgee's last push put on the branch, or an "Update branch" merge on top of it.
   * Any other tip is someone else's.
   */
  var pushedCommitSha: String? = null

  var checkedTargetSha: String? = null

  /**
   * A commit whose translation files are as Tolgee left them: its own commit, or a tip of the Git
   * branch that a push would not have changed. What differs from it was changed in Git.
   */
  var syncedCommitSha: String? = null

  /** A push would replace what someone changed in the translation files in Git, so none is made. */
  @ColumnDefault("false")
  var changedInGit: Boolean = false

  var nextCheckAt: Date? = null

  @Enumerated(EnumType.STRING)
  var lastError: Message? = null

  @Column(columnDefinition = "text")
  var lastErrorDetail: String? = null

  /** When the first change arrived that no push has covered yet. */
  var pendingSince: Date? = null

  var lastChangeAt: Date? = null

  var lastFailedAt: Date? = null

  @ColumnDefault("0")
  var failedAttempts: Int = 0

  /** People were told that pushes of this branch fail. They are told once for each run of failures. */
  @ColumnDefault("false")
  var failureAlerted: Boolean = false

  /** When the checker pushes this branch by itself. Null means no automatic push is planned. */
  var nextPushAt: Date? = null

  fun linkPullRequest(
    number: Int?,
    url: String?,
  ) {
    if (number != pullRequestNumber) pauseCommentId = null
    pullRequestNumber = number
    pullRequestUrl = url
  }

  fun storeOpenPullRequest(
    state: GitPullRequestState,
    pushedCommitSha: String?,
    checkedTargetSha: String?,
    nextCheckAt: Date,
  ): GitPauseChange? {
    val change = pauseChange(pullRequestState, state)
    pullRequestState = state
    pullRequestMergedAt = null
    this.pushedCommitSha = pushedCommitSha
    this.checkedTargetSha = checkedTargetSha
    this.nextCheckAt = nextCheckAt
    return change
  }

  private fun pauseChange(
    before: GitPullRequestState?,
    after: GitPullRequestState,
  ): GitPauseChange? {
    val wasPaused = before == GitPullRequestState.PAUSED
    val isPaused = after == GitPullRequestState.PAUSED
    if (wasPaused == isPaused) return null
    if (isPaused) return GitPauseChange.PAUSED
    return GitPauseChange.RESUMED
  }

  /** A branch that is committed to from now on has no pull request. Between the two kinds of pull request it stays. */
  fun switchTo(method: GitPushMethod) {
    val keepsPullRequest = pushMethod.opensPullRequest && method.opensPullRequest
    pushMethod = method
    mergeBlocker = null
    if (keepsPullRequest) return
    linkPullRequest(null, null)
    pullRequestState = null
    pullRequestMergedAt = null
    pullRequestChanges = 0
    pushedCommitSha = null
    checkedTargetSha = null
    nextCheckAt = null
    nextPushAt = null
    clearFailure()
  }

  fun clearFailure() {
    lastError = null
    lastErrorDetail = null
    lastFailedAt = null
    failedAttempts = 0
    failureAlerted = false
  }
}
