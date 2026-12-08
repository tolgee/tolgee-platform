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

  var lastPushedAt: Date? = null

  var pullRequestNumber: Int? = null

  var pullRequestUrl: String? = null

  /** How many strings the pull request changes or adds, counted at the last push. */
  @ColumnDefault("0")
  var pullRequestChanges: Int = 0

  /** Null when there never was a pull request, or when the last one was closed by a push. */
  @Enumerated(EnumType.STRING)
  var pullRequestState: GitPullRequestState? = null

  var pullRequestMergedAt: Date? = null

  /** The commit the last push put on the branch of the pull request. Another tip is someone else's. */
  var pushedCommitSha: String? = null

  /** The tip of the target branch that the open pull request was last judged against. */
  var checkedTargetSha: String? = null

  /** When the state of the open pull request is read again. Null when none is open. */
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

  /** When the checker pushes this branch by itself. Null means no automatic push is planned. */
  var nextPushAt: Date? = null
}
