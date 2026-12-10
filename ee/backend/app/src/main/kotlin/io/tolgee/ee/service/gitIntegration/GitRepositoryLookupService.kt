package io.tolgee.ee.service.gitIntegration

import io.tolgee.ee.component.gitIntegration.GitBranchInfo
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.model.gitIntegration.GitAccessToken
import io.tolgee.model.gitIntegration.GitProvider
import org.springframework.stereotype.Service

/** Names a repository that can be connected: its id at the provider and, where one is used, the access token. */
data class GitRepositoryKey(
  val provider: GitProvider,
  val repositoryId: Long,
  val accessTokenId: Long? = null,
)

class GitConnectableRepository(
  val key: GitRepositoryKey,
  val fullName: String,
  val repo: GitRepositoryRef,
  val accessToken: GitAccessToken? = null,
)

/** Finds a repository the project may connect, at whichever provider it is. */
@Service
class GitRepositoryLookupService(
  private val gitHubConnectService: GitHubConnectService,
  private val gitLabConnectService: GitLabConnectService,
) {
  fun get(
    projectId: Long,
    key: GitRepositoryKey,
  ): GitConnectableRepository {
    return when (key.provider) {
      GitProvider.GITHUB -> gitHub(projectId, key)
      GitProvider.GITLAB -> gitLab(projectId, key)
    }
  }

  fun listBranches(
    projectId: Long,
    key: GitRepositoryKey,
  ): List<GitBranchInfo> {
    val branches =
      when (key.provider) {
        GitProvider.GITHUB -> gitHubConnectService.listBranches(projectId, key.repositoryId)
        GitProvider.GITLAB -> gitLabConnectService.listBranches(get(projectId, key).repo)
      }
    return branches.filterNot { GitPushService.isPushBranch(it.name) }
  }

  private fun gitHub(
    projectId: Long,
    key: GitRepositoryKey,
  ): GitConnectableRepository {
    val repository = gitHubConnectService.getAvailableRepository(projectId, key.repositoryId)
    val repo = GitRepositoryRef(repository.installationId, repository.fullName)
    return GitConnectableRepository(key.copy(accessTokenId = null), repository.fullName, repo)
  }

  private fun gitLab(
    projectId: Long,
    key: GitRepositoryKey,
  ): GitConnectableRepository {
    val found = gitLabConnectService.getAvailableRepository(projectId, key.accessTokenId, key.repositoryId)
    val repo = GitLabConnectService.repoOf(found.token, found.repository.fullName)
    return GitConnectableRepository(key, found.repository.fullName, repo, found.token)
  }
}
