package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message

/**
 * A Git provider that lives in memory, for tests and for the E2E backend. A commit holds the whole
 * file tree, the way Git does. Its methods run one at a time, because the checker pushes on two
 * threads.
 *
 * With [initialFiles] a branch that nobody created starts with those files, so the E2E backend,
 * which cannot seed a repository, has something to compare with.
 */
class InMemoryGitProvider(
  private val initialFiles: Map<String, String> = emptyMap(),
) : GitProviderInterface {
  class Commit(
    val sha: String,
    val parent: String?,
    val files: Map<String, String>,
    val message: String,
  )

  class PullRequest(
    val repository: String,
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
  var failNextCall: Throwable? = null

  /** Every call for these repositories fails with lost access. */
  val unreachableRepositories = mutableSetOf<String>()

  /** Runs inside [commitFiles], while a push is talking to the provider. */
  var beforeCommit: (() -> Unit)? = null

  private val branches = mutableMapOf<String, String>()
  private var counter = 0

  @Synchronized
  fun reset() {
    commits.clear()
    pullRequests.clear()
    pushedCommits.clear()
    branches.clear()
    failNextCall = null
    unreachableRepositories.clear()
    beforeCommit = null
    counter = 0
  }

  @Synchronized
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

  @Synchronized
  fun tip(
    repository: String,
    branch: String,
  ): Commit? = branches[key(repository, branch)]?.let { commits.getValue(it) }

  @Synchronized
  fun deleteBranch(
    repository: String,
    branch: String,
  ) {
    branches.remove(key(repository, branch))
  }

  @Synchronized
  fun merge(
    repository: String,
    number: Int,
  ) {
    val pullRequest = pullRequests.single { it.number == number }
    val head = tip(repository, pullRequest.head)!!
    seedBranch(repository, pullRequest.base, head.files)
    pullRequest.open = false
  }

  @Synchronized
  override fun getBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String {
    failIfAsked(repo)
    return tipOf(repo, branch) ?: throw GitProviderException(Message.GIT_BRANCH_NOT_FOUND, branch)
  }

  @Synchronized
  override fun findBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String? {
    failIfAsked(repo)
    return branches[key(repo.fullName, branch)]
  }

  private fun tipOf(
    repo: GitRepositoryRef,
    branch: String,
  ): String? {
    val existing = branches[key(repo.fullName, branch)]
    if (existing != null || initialFiles.isEmpty()) return existing
    return seedBranch(repo.fullName, branch, initialFiles).sha
  }

  @Synchronized
  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ): GitCommitInfo {
    failIfAsked(repo)
    val commit = commits.getValue(sha)
    return GitCommitInfo(commit.sha, "tree${commit.files.hashCode()}", commit.parent)
  }

  @Synchronized
  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String? {
    failIfAsked(repo)
    return commits.getValue(ref).files[path]
  }

  @Synchronized
  override fun commitFiles(
    repo: GitRepositoryRef,
    parentSha: String,
    files: Map<String, String>,
    message: String,
  ): String {
    failIfAsked(repo)
    beforeCommit?.invoke()
    val commit = newCommit(parentSha, commits.getValue(parentSha).files + files, message)
    pushedCommits.add(commit)
    return commit.sha
  }

  @Synchronized
  override fun setBranch(
    repo: GitRepositoryRef,
    branch: String,
    sha: String,
  ) {
    failIfAsked(repo)
    branches[key(repo.fullName, branch)] = sha
  }

  @Synchronized
  override fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ): GitPullRequest? {
    failIfAsked(repo)
    return pullRequests
      .find { it.repository == repo.fullName && it.open && it.head == head && it.base == base }
      ?.toResult()
  }

  @Synchronized
  override fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ): GitPullRequest {
    failIfAsked(repo)
    val pullRequest = PullRequest(repo.fullName, pullRequests.size + 1, head, base, title, body)
    pullRequests.add(pullRequest)
    return pullRequest.toResult()
  }

  @Synchronized
  override fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) {
    failIfAsked(repo)
    pullRequests.single { it.number == number }.body = body
  }

  @Synchronized
  override fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  ) {
    failIfAsked(repo)
    pullRequests.single { it.number == number }.open = false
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

  private fun failIfAsked(repo: GitRepositoryRef) {
    if (repo.fullName in unreachableRepositories) {
      throw GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found")
    }
    val failure = failNextCall ?: return
    failNextCall = null
    throw failure
  }

  private fun key(
    repository: String,
    branch: String,
  ) = "$repository:$branch"
}
