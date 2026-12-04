package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

/**
 * A Git provider that lives in memory, for tests. A commit holds the whole file tree, the way
 * Git does.
 */
class InMemoryGitProvider : GitProviderInterface {
  class Commit(
    val sha: String,
    val parent: String?,
    val files: Map<String, String>,
    val message: String,
  )

  class PullRequest(
    val number: Int,
    val head: String,
    val base: String,
    val title: String,
    var body: String,
    var open: Boolean = true,
  )

  val commits = linkedMapOf<String, Commit>()
  val pullRequests = mutableListOf<PullRequest>()

  /** Commits made through [commitFiles], which is what Tolgee uses; seeding does not count. */
  val pushedCommits = mutableListOf<Commit>()
  var failNextCall: GitProviderException? = null

  private val branches = mutableMapOf<String, String>()
  private var counter = 0

  fun reset() {
    commits.clear()
    pullRequests.clear()
    pushedCommits.clear()
    branches.clear()
    failNextCall = null
    counter = 0
  }

  fun seedBranch(
    repository: String,
    branch: String,
    files: Map<String, String> = emptyMap(),
  ): Commit {
    val parent = branches[key(repository, branch)]
    val commit = newCommit(parent, (parent?.let { commits.getValue(it).files } ?: emptyMap()) + files, "seed")
    branches[key(repository, branch)] = commit.sha
    return commit
  }

  fun tip(
    repository: String,
    branch: String,
  ): Commit? = branches[key(repository, branch)]?.let { commits.getValue(it) }

  fun merge(
    repository: String,
    number: Int,
  ) {
    val pullRequest = pullRequests.single { it.number == number }
    val head = tip(repository, pullRequest.head)!!
    seedBranch(repository, pullRequest.base, head.files)
    pullRequest.open = false
  }

  override fun getBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String {
    failIfAsked()
    return branches[key(repo.fullName, branch)] ?: throw GitProviderException(Message.GIT_BRANCH_NOT_FOUND, branch)
  }

  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String? {
    failIfAsked()
    return commits.getValue(ref).files[path]
  }

  override fun commitFiles(
    repo: GitRepositoryRef,
    parentSha: String,
    files: Map<String, String>,
    message: String,
  ): String {
    failIfAsked()
    val commit = newCommit(parentSha, commits.getValue(parentSha).files + files, message)
    pushedCommits.add(commit)
    return commit.sha
  }

  override fun setBranch(
    repo: GitRepositoryRef,
    branch: String,
    sha: String,
  ) {
    failIfAsked()
    branches[key(repo.fullName, branch)] = sha
  }

  override fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ): GitPullRequest? {
    failIfAsked()
    return pullRequests.find { it.open && it.head == head && it.base == base }?.toResult()
  }

  override fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ): GitPullRequest {
    failIfAsked()
    val pullRequest = PullRequest(pullRequests.size + 1, head, base, title, body)
    pullRequests.add(pullRequest)
    return pullRequest.toResult()
  }

  override fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) {
    failIfAsked()
    pullRequests.single { it.number == number }.body = body
  }

  private fun PullRequest.toResult() = GitPullRequest(number, "https://git.example/pull/$number")

  private fun newCommit(
    parent: String?,
    files: Map<String, String>,
    message: String,
  ): Commit {
    val commit = Commit("sha${++counter}", parent, files, message)
    commits[commit.sha] = commit
    return commit
  }

  private fun failIfAsked() {
    val failure = failNextCall ?: return
    failNextCall = null
    throw failure
  }

  private fun key(
    repository: String,
    branch: String,
  ) = "$repository:$branch"

  @TestConfiguration
  class Configuration {
    @Bean
    @Primary
    fun inMemoryGitProvider() = InMemoryGitProvider()
  }
}
