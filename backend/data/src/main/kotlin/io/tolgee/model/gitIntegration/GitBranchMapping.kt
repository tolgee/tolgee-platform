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
import java.util.Date

@Entity
@Table(
  indexes = [
    Index(columnList = "connection_id"),
    Index(columnList = "branch_id"),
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

  @Enumerated(EnumType.STRING)
  var lastError: Message? = null

  @Column(columnDefinition = "text")
  var lastErrorDetail: String? = null
}
