package io.tolgee.model.gitIntegration

import io.tolgee.model.Project
import io.tolgee.model.StandardAuditModel
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.util.Date

/**
 * An access token a user entered for a Git provider that has no app to install. It is offered
 * only inside the project where it was entered.
 */
@Entity
@Table(
  indexes = [
    Index(columnList = "project_id", name = "IDX_git_access_token_project_id"),
  ],
)
class GitAccessToken(
  @ManyToOne(fetch = FetchType.LAZY)
  var project: Project,
) : StandardAuditModel() {
  @Enumerated(EnumType.STRING)
  var provider: GitProvider = GitProvider.GITLAB

  /** The address of the provider's instance, without a slash at the end. */
  var baseUrl: String = ""

  @Column(columnDefinition = "text")
  var token: String = ""

  /** The name the token has at the provider. */
  var name: String = ""

  var expiresAt: Date? = null
}
