package io.tolgee.model.gitIntegration

import io.tolgee.model.Organization
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

/**
 * A repository that projects of an organization may connect. An entry is created only for a
 * repository that a user of the organization proved they can push to at the provider.
 */
@Entity
@Table(
  uniqueConstraints = [
    UniqueConstraint(
      columnNames = ["organization_id", "provider", "repository_id"],
      name = "git_available_repository_unique",
    ),
  ],
  indexes = [
    Index(columnList = "added_by_id"),
  ],
)
class GitAvailableRepository(
  @ManyToOne(fetch = FetchType.LAZY)
  var organization: Organization,
) : StandardAuditModel() {
  @Enumerated(EnumType.STRING)
  var provider: GitProvider = GitProvider.GITHUB

  var installationId: Long = 0

  var repositoryId: Long = 0

  var fullName: String = ""

  var defaultBranch: String = ""

  @ManyToOne(fetch = FetchType.LAZY)
  var addedBy: UserAccount? = null
}
