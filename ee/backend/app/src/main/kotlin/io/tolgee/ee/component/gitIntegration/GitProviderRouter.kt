package io.tolgee.ee.component.gitIntegration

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

  override fun getBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ) = of(repo).getBranchTip(repo, branch)

  override fun findBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ) = of(repo).findBranchTip(repo, branch)

  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ) = of(repo).getCommit(repo, sha)

  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ) = of(repo).getFile(repo, path, ref)

  override fun pushCommit(
    repo: GitRepositoryRef,
    branch: String,
    parentSha: String,
    files: Map<String, String>,
    message: String,
    expectedTip: String?,
  ) = of(repo).pushCommit(repo, branch, parentSha, files, message, expectedTip)

  override fun findMergeBlocker(
    repo: GitRepositoryRef,
    number: Int,
  ) = of(repo).findMergeBlocker(repo, number)

  override fun mergePullRequest(
    repo: GitRepositoryRef,
    number: Int,
    headSha: String,
  ) = of(repo).mergePullRequest(repo, number, headSha)

  override fun commentOnPullRequest(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) = of(repo).commentOnPullRequest(repo, number, body)

  override fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ) = of(repo).findOpenPullRequest(repo, head, base)

  override fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ) = of(repo).openPullRequest(repo, head, base, title, body)

  override fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) = of(repo).updatePullRequestBody(repo, number, body)

  override fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  ) = of(repo).closePullRequest(repo, number)

  override fun getPullRequestStatus(
    repo: GitRepositoryRef,
    number: Int,
    head: String,
    base: String,
  ) = of(repo).getPullRequestStatus(repo, number, head, base)

  override fun compare(
    repo: GitRepositoryRef,
    base: String,
    head: String,
  ) = of(repo).compare(repo, base, head)

  override fun listFiles(
    repo: GitRepositoryRef,
    commit: String,
  ) = of(repo).listFiles(repo, commit)

  override fun deleteBranchIfExists(
    repo: GitRepositoryRef,
    branch: String,
  ) = of(repo).deleteBranchIfExists(repo, branch)

  override fun isBranchProtected(
    repo: GitRepositoryRef,
    branch: String,
  ) = of(repo).isBranchProtected(repo, branch)
}
