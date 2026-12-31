package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import java.util.Date
import kotlin.reflect.KMutableProperty0

/**
 * A Git provider that lives in memory, for tests and for the E2E backend. A commit holds the whole
 * file tree, the way Git does. Its methods run one at a time, because the checker pushes on two
 * threads.
 *
 * With [initialFiles] a branch that nobody created starts with the files given for its
 * repository, so the E2E backend, which cannot seed a repository, has something to compare with.
 */
class InMemoryGitProvider(
  private val initialFiles: (repository: String) -> Map<String, String> = { emptyMap() },
) : GitProviderInterface {
  class Commit(
    val sha: String,
    val parent: String?,
    val files: Map<String, String>,
    val message: String,
    val secondParent: String? = null,
  )

  class PullRequest(
    val repository: String,
    val number: Int,
    val head: String,
    var base: String,
    val title: String,
    var body: String,
    var open: Boolean = true,
    var merged: Boolean = false,
    var approved: Boolean = false,
    var closedAt: Date? = null,
    val comments: MutableList<String> = mutableListOf(),
  )

  val commits = linkedMapOf<String, Commit>()
  val pullRequests = mutableListOf<PullRequest>()

  /** What keeps a pull request from being merged, by its number. One that is not here can be merged. */
  val mergeBlockers = mutableMapOf<Int, GitMergeBlocker>()

  /** The provider calls a pull request mergeable and refuses the merge all the same. */
  var refusesMerges = false

  /** Commits made through [commitFiles], which is what Tolgee uses; seeding does not count. */
  val pushedCommits = mutableListOf<Commit>()
  var failNextCall: Throwable? = null

  private val protectedBranches = mutableSetOf<String>()

  /** Every call for these repositories fails with lost access. */
  val unreachableRepositories = mutableSetOf<String>()

  /** Runs inside [commitFiles], while a push is talking to the provider. */
  var beforeCommit: (() -> Unit)? = null

  /** Runs inside [moveBranchFrom], before the branch is looked at. */
  var beforeMove: (() -> Unit)? = null
  var failOpenPullRequest: Throwable? = null
  var failUpdatePullRequestBody: Throwable? = null
  var failAfterSetBranch: Throwable? = null
  var failComment: Throwable? = null

  /** File lists come back cut, the way GitHub cuts the list of a very large repository. */
  var cutFileLists = false

  var now: () -> Date = { Date() }

  private val branches = mutableMapOf<String, String>()

  /** Not set back by [reset]: a commit name must never come again, the way it never does in Git. */
  private var counter = 0

  @Synchronized
  fun reset() {
    commits.clear()
    pullRequests.clear()
    mergeBlockers.clear()
    refusesMerges = false
    pushedCommits.clear()
    branches.clear()
    protectedBranches.clear()
    failNextCall = null
    unreachableRepositories.clear()
    beforeCommit = null
    beforeMove = null
    now = { Date() }
    failOpenPullRequest = null
    failUpdatePullRequestBody = null
    failAfterSetBranch = null
    failComment = null
    cutFileLists = false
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

  /** The branch refuses a commit from now on. */
  @Synchronized
  fun protect(
    repository: String,
    branch: String,
  ) {
    protectedBranches.add(key(repository, branch))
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
    val pullRequest = pullRequest(number)
    val head = tip(repository, pullRequest.head)!!
    seedBranch(repository, pullRequest.base, head.files)
    pullRequest.open = false
    pullRequest.merged = true
    pullRequest.closedAt = now()
  }

  @Synchronized
  fun approve(number: Int) {
    pullRequest(number).approved = true
  }

  @Synchronized
  fun dismissApproval(number: Int) {
    pullRequest(number).approved = false
  }

  @Synchronized
  fun close(number: Int) {
    val pullRequest = pullRequest(number)
    pullRequest.open = false
    pullRequest.closedAt = now()
  }

  @Synchronized
  fun reopen(number: Int) {
    val pullRequest = pullRequest(number)
    pullRequest.open = true
    pullRequest.closedAt = null
  }

  @Synchronized
  fun commitByPerson(
    repository: String,
    branch: String,
    files: Map<String, String>,
  ): Commit {
    val parent = branches.getValue(key(repository, branch))
    val commit = newCommit(parent, commits.getValue(parent).files + files, "by a person")
    branches[key(repository, branch)] = commit.sha
    return commit
  }

  /**
   * What "Update branch" does: a merge commit of the pull request's branch and its target. With
   * [extraFiles] it is a merge commit a person made by hand, with changes of their own in it.
   */
  @Synchronized
  fun updateBranch(
    repository: String,
    number: Int,
    extraFiles: Map<String, String> = emptyMap(),
  ): Commit {
    val pullRequest = pullRequest(number)
    val head = tip(repository, pullRequest.head)!!
    val target = tip(repository, pullRequest.base)!!
    val before = head.parent?.let { commits.getValue(it).files }.orEmpty()
    val ownChanges = head.files.filter { (path, content) -> before[path] != content }
    val commit = newCommit(head.sha, target.files + ownChanges + extraFiles, "Merge branch", target.sha)
    branches[key(repository, pullRequest.head)] = commit.sha
    return commit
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
    val files = initialFiles(repo.fullName)
    if (existing != null || files.isEmpty()) return existing
    return seedBranch(repo.fullName, branch, files).sha
  }

  @Synchronized
  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ): GitCommitInfo {
    failIfAsked(repo)
    val commit = commits.getValue(sha)
    return GitCommitInfo(commit.sha, listOfNotNull(commit.parent, commit.secondParent))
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
  override fun getFiles(
    repo: GitRepositoryRef,
    paths: Collection<String>,
    ref: String,
  ): Map<String, String> {
    failIfAsked(repo)
    return commits.getValue(ref).files.filterKeys { it in paths }
  }

  @Synchronized
  override fun pushCommit(
    repo: GitRepositoryRef,
    branch: String,
    parentSha: String,
    files: Map<String, String>,
    newPaths: Set<String>,
    message: String,
    expectedTip: String?,
  ): String? {
    val present = files.keys.filter { it in commits.getValue(parentSha).files }
    check(files.keys - newPaths == present.toSet()) { "The new files of the push are not the ones missing in Git" }
    val commit = commitFiles(repo, parentSha, files, message)
    if (expectedTip != null) return commit.takeIf { moveBranchFrom(repo, branch, expectedTip, commit) }
    setBranch(repo, branch, commit)
    return commit
  }

  @Synchronized
  fun commitFiles(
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
  fun setBranch(
    repo: GitRepositoryRef,
    branch: String,
    sha: String,
  ) {
    failIfAsked(repo)
    branches[key(repo.fullName, branch)] = sha
    throwOnce(::failAfterSetBranch)
  }

  @Synchronized
  fun moveBranchFrom(
    repo: GitRepositoryRef,
    branch: String,
    expectedTip: String,
    sha: String,
  ): Boolean {
    failIfAsked(repo)
    beforeMove?.invoke()
    if (key(repo.fullName, branch) in protectedBranches) {
      throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "Refused")
    }
    if (branches[key(repo.fullName, branch)] != expectedTip) return false
    branches[key(repo.fullName, branch)] = sha
    throwOnce(::failAfterSetBranch)
    return true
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
    throwOnce(::failOpenPullRequest)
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
    throwOnce(::failUpdatePullRequestBody)
    pullRequest(number).body = body
  }

  @Synchronized
  override fun findMergeBlocker(
    repo: GitRepositoryRef,
    number: Int,
  ): GitMergeBlocker? {
    failIfAsked(repo)
    return mergeBlockers[number]
  }

  @Synchronized
  override fun mergePullRequest(
    repo: GitRepositoryRef,
    number: Int,
    headSha: String,
  ) {
    failIfAsked(repo)
    val head = branches[key(repo.fullName, pullRequest(number).head)]
    if (refusesMerges || mergeBlockers[number] != null || head != headSha) {
      throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "Not mergeable")
    }
    merge(repo.fullName, number)
  }

  @Synchronized
  override fun commentOnPullRequest(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ): Long {
    failIfAsked(repo)
    failComment?.let { throw it }
    val comments = pullRequest(number).comments
    comments.add(body)
    return comments.lastIndex.toLong()
  }

  @Synchronized
  override fun updateComment(
    repo: GitRepositoryRef,
    number: Int,
    commentId: Long,
    body: String,
  ): Boolean {
    failIfAsked(repo)
    failComment?.let { throw it }
    val comments = pullRequest(number).comments
    if (commentId !in comments.indices) return false
    comments[commentId.toInt()] = body
    return true
  }

  @Synchronized
  override fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  ) {
    failIfAsked(repo)
    close(number)
  }

  @Synchronized
  override fun getPullRequestStatus(
    repo: GitRepositoryRef,
    number: Int,
    head: String,
    base: String,
  ): GitPullRequestStatus {
    failIfAsked(repo)
    val pullRequest = pullRequests.single { it.repository == repo.fullName && it.number == number }
    return GitPullRequestStatus(
      state = stateOf(pullRequest),
      mergedAt = pullRequest.closedAt.takeIf { pullRequest.merged },
      closedAt = pullRequest.closedAt,
      approved = pullRequest.approved,
      headTip = branches[key(repo.fullName, head)],
      targetTip = tipOf(repo, base) ?: throw GitProviderException(Message.GIT_BRANCH_NOT_FOUND, base),
    )
  }

  private fun stateOf(pullRequest: PullRequest): GitPullRequestStatus.State {
    if (pullRequest.merged) return GitPullRequestStatus.State.MERGED
    if (pullRequest.open) return GitPullRequestStatus.State.OPEN
    return GitPullRequestStatus.State.CLOSED
  }

  @Synchronized
  override fun compare(
    repo: GitRepositoryRef,
    base: String,
    head: String,
  ): GitComparison {
    failIfAsked(repo)
    val before = commits.getValue(base).files
    val after = commits.getValue(head).files
    val paths = (before.keys + after.keys).filter { before[it] != after[it] }
    val baseIsAncestor = isAncestor(base, head)
    return GitComparison(baseIsAncestor, paths.takeIf { baseIsAncestor })
  }

  private fun isAncestor(
    ancestor: String,
    sha: String?,
  ): Boolean {
    if (sha == null) return false
    if (sha == ancestor) return true
    val commit = commits.getValue(sha)
    return isAncestor(ancestor, commit.parent) || isAncestor(ancestor, commit.secondParent)
  }

  @Synchronized
  override fun listFiles(
    repo: GitRepositoryRef,
    commit: String,
  ): GitFileList {
    failIfAsked(repo)
    return GitFileList(
      commits
        .getValue(commit)
        .files.keys
        .toList(),
      cutFileLists,
    )
  }

  @Synchronized
  override fun isBranchProtected(
    repo: GitRepositoryRef,
    branch: String,
  ): Boolean = key(repo.fullName, branch) in protectedBranches

  @Synchronized
  override fun deleteBranchIfExists(
    repo: GitRepositoryRef,
    branch: String,
  ) {
    failIfAsked(repo)
    branches.remove(key(repo.fullName, branch))
  }

  private fun PullRequest.toResult() = GitPullRequest(number, "https://git.example/pull/$number")

  private fun newCommit(
    parent: String?,
    files: Map<String, String>,
    message: String,
    secondParent: String? = null,
  ): Commit {
    val commit = Commit("sha${++counter}", parent, files, message, secondParent)
    commits[commit.sha] = commit
    return commit
  }

  private fun pullRequest(number: Int) = pullRequests.single { it.number == number }

  private fun throwOnce(failure: KMutableProperty0<Throwable?>) {
    val exception = failure.get() ?: return
    failure.set(null)
    throw exception
  }

  override fun checkAccess(repo: GitRepositoryRef) {
    if (repo.fullName in unreachableRepositories) {
      throw GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found")
    }
  }

  private fun failIfAsked(repo: GitRepositoryRef) {
    checkAccess(repo)
    val failure = failNextCall ?: return
    failNextCall = null
    throw failure
  }

  private fun key(
    repository: String,
    branch: String,
  ) = "$repository:$branch"
}
