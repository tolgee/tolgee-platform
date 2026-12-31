package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitProvider
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component

/** Sends every call to the provider of its repository, or to the provider in memory when there is one. */
@Component
@Primary
class GitProviderRouter(
  private val gitHubProvider: GitHubProvider,
  private val gitLabProvider: GitLabProvider,
  private val inMemoryProvider: InMemoryGitProvider?,
) : GitProviderInterface {
  private fun of(repo: GitRepositoryRef): GitProviderInterface {
    if (inMemoryProvider != null) return inMemoryProvider
    return when (repo.provider) {
      GitProvider.GITHUB -> gitHubProvider
      GitProvider.GITLAB -> gitLabProvider
    }
  }

  /**
   * Providers answer "not found" for everything in a repository they hide, so a request that
   * failed for no clear reason may mean that the access was lost.
   */
  private fun <T> ask(
    repo: GitRepositoryRef,
    request: GitProviderInterface.() -> T,
  ): T {
    val provider = of(repo)
    try {
      return provider.request()
    } catch (e: GitProviderException) {
      if (e.messageCode == Message.GIT_PROVIDER_REQUEST_FAILED) throwIfAccessIsLost(provider, repo)
      throw e
    }
  }

  private fun throwIfAccessIsLost(
    provider: GitProviderInterface,
    repo: GitRepositoryRef,
  ) {
    try {
      provider.checkAccess(repo)
    } catch (e: GitProviderException) {
      if (e.messageCode == Message.GIT_PROVIDER_ACCESS_LOST) throw e
    }
  }

  override fun checkAccess(repo: GitRepositoryRef) = ask(repo) { checkAccess(repo) }

  override fun getBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ) = ask(repo) { getBranchTip(repo, branch) }

  override fun findBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ) = ask(repo) { findBranchTip(repo, branch) }

  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ) = ask(repo) { getCommit(repo, sha) }

  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ) = ask(repo) { getFile(repo, path, ref) }

  override fun getFiles(
    repo: GitRepositoryRef,
    paths: Collection<String>,
    ref: String,
  ) = ask(repo) { getFiles(repo, paths, ref) }

  override fun pushCommit(
    repo: GitRepositoryRef,
    branch: String,
    parentSha: String,
    files: Map<String, String>,
    newPaths: Set<String>,
    message: String,
    expectedTip: String?,
  ) = ask(repo) { pushCommit(repo, branch, parentSha, files, newPaths, message, expectedTip) }

  override fun findMergeBlocker(
    repo: GitRepositoryRef,
    number: Int,
  ) = ask(repo) { findMergeBlocker(repo, number) }

  override fun mergePullRequest(
    repo: GitRepositoryRef,
    number: Int,
    headSha: String,
  ) = ask(repo) { mergePullRequest(repo, number, headSha) }

  override fun commentOnPullRequest(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) = ask(repo) { commentOnPullRequest(repo, number, body) }

  override fun updateComment(
    repo: GitRepositoryRef,
    number: Int,
    commentId: Long,
    body: String,
  ) = ask(repo) { updateComment(repo, number, commentId, body) }

  override fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ) = ask(repo) { findOpenPullRequest(repo, head, base) }

  override fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ) = ask(repo) { openPullRequest(repo, head, base, title, body) }

  override fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) = ask(repo) { updatePullRequestBody(repo, number, body) }

  override fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  ) = ask(repo) { closePullRequest(repo, number) }

  override fun getPullRequestStatus(
    repo: GitRepositoryRef,
    number: Int,
    head: String,
    base: String,
  ) = ask(repo) { getPullRequestStatus(repo, number, head, base) }

  override fun compare(
    repo: GitRepositoryRef,
    base: String,
    head: String,
  ) = ask(repo) { compare(repo, base, head) }

  override fun listFiles(
    repo: GitRepositoryRef,
    commit: String,
  ) = ask(repo) { listFiles(repo, commit) }

  override fun deleteBranchIfExists(
    repo: GitRepositoryRef,
    branch: String,
  ) = ask(repo) { deleteBranchIfExists(repo, branch) }

  override fun isBranchProtected(
    repo: GitRepositoryRef,
    branch: String,
  ) = ask(repo) { isBranchProtected(repo, branch) }
}
