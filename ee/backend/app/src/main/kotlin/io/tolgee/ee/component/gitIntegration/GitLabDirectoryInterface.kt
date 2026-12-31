package io.tolgee.ee.component.gitIntegration

import java.util.Date

data class GitLabTokenInfo(
  val name: String,
  val expiresAt: Date?,
)

data class GitLabRepository(
  val id: Long,
  val fullName: String,
  val defaultBranch: String,
)

/** What GitLab is asked while a repository is being connected, before there is anything to push. */
interface GitLabDirectoryInterface {
  /**
   * Throws [GitProviderException] with `GIT_ACCESS_TOKEN_REJECTED` for a token GitLab does not
   * accept or that lacks the `api` scope.
   */
  fun readToken(access: GitTokenAccess): GitLabTokenInfo

  /** The projects the token can push to, the most recently active first. A long list is cut. */
  fun listPushableRepositories(access: GitTokenAccess): List<GitLabRepository>

  /** One project by its id, or null when the token cannot push to it. */
  fun findPushableRepository(
    access: GitTokenAccess,
    repositoryId: Long,
  ): GitLabRepository?

  fun listBranches(repo: GitRepositoryRef): List<GitBranchInfo>
}
