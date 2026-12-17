package io.tolgee.ee.component.gitIntegration

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.util.UriComponentsBuilder
import org.springframework.web.util.UriUtils
import tools.jackson.databind.JsonNode
import java.net.URI
import java.nio.charset.CharacterCodingException
import java.time.Duration
import java.time.Instant
import java.util.Date

data class GitHubRepository(
  val id: Long,
  val fullName: String,
  val installationId: Long,
  val defaultBranch: String,
)

@Component
class GitHubProvider(
  private val http: GitHubHttp,
  private val appAuth: GitHubAppAuth,
  private val tolgeeProperties: TolgeeProperties,
) : GitProviderInterface {
  /** How long GitHub gets to work out whether a pull request can be merged, before it is asked again. */
  var mergeableStateWait: Duration = Duration.ofSeconds(2)

  fun listBranches(repo: GitRepositoryRef): List<GitBranchInfo> {
    return pages { page -> get(repo, repoUri(repo, "/branches", pageQuery(page))) }.map {
      GitBranchInfo(it.get("name").asString(), it.get("protected")?.asBoolean() ?: false)
    }
  }

  override fun isBranchProtected(
    repo: GitRepositoryRef,
    branch: String,
  ): Boolean {
    val uri = repoUri(repo, "/branches/${encodePath(branch)}")
    return call { http.json(HttpMethod.GET, uri, token(repo)) }.get("protected")?.asBoolean() ?: false
  }

  override fun getBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String {
    return findBranchTip(repo, branch) ?: throw missingBranchOrRepository(repo, branch)
  }

  override fun findBranchTip(
    repo: GitRepositoryRef,
    branch: String,
  ): String? {
    val uri = repoUri(repo, "/branches/${encodePath(branch)}")
    val token = token(repo)
    try {
      return http
        .json(HttpMethod.GET, uri, token)
        .get("commit")
        .get("sha")
        .asString()
    } catch (e: GitHubHttpException) {
      if (e.status == HttpStatus.NOT_FOUND.value()) return null
      throw e.toProviderException()
    }
  }

  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ): GitCommitInfo {
    val commit = get(repo, repoUri(repo, "/git/commits/$sha"))
    val parents = commit.get("parents").toList().map { it.get("sha").asString() }
    return GitCommitInfo(commit.get("sha").asString(), parents)
  }

  /** A repository removed from the app's selection answers 404 for its branches too. */
  private fun missingBranchOrRepository(
    repo: GitRepositoryRef,
    branch: String,
  ): GitProviderException {
    checkAccess(repo)
    return GitProviderException(Message.GIT_BRANCH_NOT_FOUND, branch)
  }

  override fun checkAccess(repo: GitRepositoryRef) {
    try {
      http.json(HttpMethod.GET, repoUri(repo, ""), token(repo))
    } catch (e: GitHubHttpException) {
      throw e.toProviderException(notFound = Message.GIT_PROVIDER_ACCESS_LOST)
    }
  }

  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String? {
    val uri = repoUri(repo, "/contents/${encodePath(path)}", mapOf("ref" to ref))
    val token = token(repo)
    try {
      val bytes = http.bytes(HttpMethod.GET, uri, token, accept = GitHubHttp.ACCEPT_RAW) ?: return ""
      return GitFileText.decode(bytes)
    } catch (e: GitHubHttpException) {
      if (e.status == HttpStatus.NOT_FOUND.value()) return null
      throw e.toProviderException()
    } catch (e: CharacterCodingException) {
      throw GitProviderException(Message.GIT_REPOSITORY_FILE_INVALID, path)
    }
  }

  override fun getFiles(
    repo: GitRepositoryRef,
    paths: Collection<String>,
    ref: String,
  ): Map<String, String> {
    return paths
      .distinct()
      .chunked(FILES_PER_REQUEST)
      .map { group -> readGroup(repo, group, ref) }
      .fold(emptyMap()) { all, group -> all + group }
  }

  private fun readGroup(
    repo: GitRepositoryRef,
    paths: List<String>,
    ref: String,
  ): Map<String, String> {
    val answer = askForFiles(repo, paths, ref)
    val missing = answer?.fieldsNotFound().orEmpty()
    return paths
      .mapIndexedNotNull { index, path ->
        val field = "file$index"
        if (field in missing) return@mapIndexedNotNull null
        val entry = answer?.at("/data/repository/object/$field")?.takeIf { it.isObject }
        val text = entry?.toBlob()?.exactText() ?: getFile(repo, path, ref)
        if (text == null && entry != null) throw GitProviderException(Message.GIT_REPOSITORY_FILE_INVALID, path)
        text?.let { path to it }
      }.toMap()
  }

  /** GitHub names every path that does not exist. An empty field without that can be a file it failed to read. */
  private fun JsonNode.fieldsNotFound(): Set<String> {
    return get("errors")
      ?.toList()
      .orEmpty()
      .filter { it.get("type")?.asString() == "NOT_FOUND" }
      .mapNotNull {
        it
          .get("path")
          ?.lastOrNull()
          ?.asString()
      }.toSet()
  }

  /** The content of a symbolic link is the path it points to. [getFile] follows the link. */
  private fun JsonNode.toBlob(): GitBlob? {
    val blob = get("object")?.takeIf { it.has("oid") } ?: return null
    val text = blob.get("text")?.takeUnless { it.isNull || get("mode")?.asInt() == LINK_MODE }
    return GitBlob(text?.asString(), blob.get("oid").asString())
  }

  /** One field for every path, in their order. Null when GitHub gave no answer. */
  private fun askForFiles(
    repo: GitRepositoryRef,
    paths: List<String>,
    ref: String,
  ): JsonNode? {
    paths.forEach { requirePlainPath(it) }
    val names = mapOf("owner" to repo.fullName.substringBefore('/'), "name" to repo.fullName.substringAfter('/'))
    val variables = names + ("ref" to ref) + paths.mapIndexed { index, path -> "file$index" to path }
    try {
      return graphQl(repo, filesQuery(paths.size), variables)
    } catch (e: GitProviderException) {
      return null
    }
  }

  private fun filesQuery(count: Int): String {
    val parameters = (0 until count).joinToString("") { $$", $file$$it: String!" }
    val fields =
      (0 until count).joinToString(" ") { index ->
        $$"file$$index: file(path: $file$$index) { mode object { ...content } }"
      }
    return $$"""
      query($owner: String!, $name: String!, $ref: String!$$parameters) {
        repository(owner: $owner, name: $name) { object(expression: $ref) { ... on Commit { $$fields } } }
      }
      fragment content on Blob { oid text }
      """.trimIndent()
  }

  override fun pushCommit(
    repo: GitRepositoryRef,
    branch: String,
    parentSha: String,
    files: Map<String, String>,
    newPaths: Set<String>,
    message: String,
    expectedTip: String?,
  ): String? {
    val commit = commitFiles(repo, parentSha, files, message)
    if (expectedTip != null) return commit.takeIf { moveBranchFrom(repo, branch, expectedTip, commit) }
    setBranch(repo, branch, commit)
    return commit
  }

  /** Creates one commit on top of [parentSha] and returns it. No branch is moved. */
  fun commitFiles(
    repo: GitRepositoryRef,
    parentSha: String,
    files: Map<String, String>,
    message: String,
  ): String {
    val baseTree = get(repo, repoUri(repo, "/git/commits/$parentSha")).get("tree").get("sha").asString()
    val entries =
      files.map { (path, content) ->
        mapOf(
          "path" to path,
          "mode" to FILE_MODE,
          "type" to "blob",
          "content" to content,
        )
      }
    val tree = post(repo, "/git/trees", mapOf("base_tree" to baseTree, "tree" to entries)).get("sha").asString()
    val commit = mapOf("message" to message, "tree" to tree, "parents" to listOf(parentSha))
    return post(repo, "/git/commits", commit).get("sha").asString()
  }

  /** Points the branch at the commit, creating the branch or moving it by force. */
  fun setBranch(
    repo: GitRepositoryRef,
    branch: String,
    sha: String,
  ) {
    val token = token(repo)
    try {
      http.json(HttpMethod.POST, repoUri(repo, "/git/refs"), token, mapOf("ref" to "refs/heads/$branch", "sha" to sha))
    } catch (e: GitHubHttpException) {
      if (e.status != HttpStatus.UNPROCESSABLE_CONTENT.value()) throw e.toProviderException()
      // 422 here means the branch exists already.
      call {
        val uri = repoUri(repo, "/git/refs/heads/${encodePath(branch)}")
        http.json(HttpMethod.PATCH, uri, token, mapOf("sha" to sha, "force" to true))
      }
    }
  }

  override fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ): GitPullRequest? {
    val owner = repo.fullName.substringBefore('/')
    val query = mapOf("head" to "$owner:$head", "base" to base, "state" to "open", "per_page" to "1")
    return get(repo, repoUri(repo, "/pulls", query)).firstOrNull()?.toPullRequest()
  }

  override fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ): GitPullRequest {
    return post(repo, "/pulls", mapOf("title" to title, "head" to head, "base" to base, "body" to body)).toPullRequest()
  }

  override fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) {
    call { http.json(HttpMethod.PATCH, repoUri(repo, "/pulls/$number"), token(repo), mapOf("body" to body)) }
  }

  override fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  ) {
    call { http.json(HttpMethod.PATCH, repoUri(repo, "/pulls/$number"), token(repo), mapOf("state" to "closed")) }
  }

  /**
   * GitHub's `mergeable_state` says whether the pull request can be merged. For the two states
   * that only say "not yet", the checks and the reviews are asked for the reason.
   */
  override fun findMergeBlocker(
    repo: GitRepositoryRef,
    number: Int,
  ): GitMergeBlocker? {
    return when (mergeableState(repo, number)) {
      "clean", "has_hooks" -> null
      "dirty" -> GitMergeBlocker.CONFLICT
      "behind" -> GitMergeBlocker.BEHIND
      "unstable", "blocked" -> reasonOf(repo, number)
      "unknown", null -> GitMergeBlocker.CHECKS_RUNNING
      else -> GitMergeBlocker.OTHER
    }
  }

  /**
   * GitHub works the state out only after it is asked, and forgets it whenever the target moves.
   * So the first answer on a busy repository is "unknown" every time, and it is asked once more.
   */
  private fun mergeableState(
    repo: GitRepositoryRef,
    number: Int,
  ): String? {
    val uri = repoUri(repo, "/pulls/$number")
    val first = call { http.json(HttpMethod.GET, uri, token(repo)) }.get("mergeable_state")?.asString()
    if (first != null && first != "unknown") return first
    Thread.sleep(mergeableStateWait.toMillis())
    return call { http.json(HttpMethod.GET, uri, token(repo)) }.get("mergeable_state")?.asString()
  }

  private fun reasonOf(
    repo: GitRepositoryRef,
    number: Int,
  ): GitMergeBlocker {
    val variables =
      mapOf(
        "owner" to repo.fullName.substringBefore('/'),
        "name" to repo.fullName.substringAfter('/'),
        "number" to number,
      )
    val pullRequest = graphQl(repo, MERGE_QUERY, variables).get("data")?.get("repository")?.get("pullRequest")
    val checks =
      pullRequest
        ?.get("commits")
        ?.get("nodes")
        ?.firstOrNull()
        ?.get("commit")
        ?.get("statusCheckRollup")
        ?.get("state")
        ?.asString()
    val review = pullRequest?.get("reviewDecision")?.takeUnless { it.isNull }?.asString()
    return when {
      checks in CHECKS_RUNNING -> GitMergeBlocker.CHECKS_RUNNING
      checks in CHECKS_FAILED -> GitMergeBlocker.CHECKS_FAILED
      review in REVIEW_MISSING -> GitMergeBlocker.NEEDS_APPROVAL
      else -> GitMergeBlocker.OTHER
    }
  }

  /** A repository allows only some ways to merge, and says so only when one it refuses is tried. */
  override fun mergePullRequest(
    repo: GitRepositoryRef,
    number: Int,
    headSha: String,
  ) {
    MERGE_METHODS.forEach { method ->
      try {
        val body = mapOf("merge_method" to method, "sha" to headSha)
        http.json(HttpMethod.PUT, repoUri(repo, "/pulls/$number/merge"), token(repo), body)
        return
      } catch (e: GitHubHttpException) {
        val isRefusedMethod =
          e.status == HttpStatus.METHOD_NOT_ALLOWED.value() && e.gitHubMessage?.contains(METHOD_REFUSED) == true
        if (!isRefusedMethod || method == MERGE_METHODS.last()) throw e.toProviderException()
      }
    }
  }

  override fun commentOnPullRequest(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ): Long {
    // A pull request is an issue for GitHub, and its conversation is the comments of that issue.
    return post(repo, "/issues/$number/comments", mapOf("body" to body)).get("id").asLong()
  }

  override fun updateComment(
    repo: GitRepositoryRef,
    number: Int,
    commentId: Long,
    body: String,
  ): Boolean {
    val token = token(repo)
    try {
      http.json(HttpMethod.PATCH, repoUri(repo, "/issues/comments/$commentId"), token, mapOf("body" to body))
      return true
    } catch (e: GitHubHttpException) {
      if (e.status == HttpStatus.NOT_FOUND.value()) return false
      throw e.toProviderException()
    }
  }

  override fun getPullRequestStatus(
    repo: GitRepositoryRef,
    number: Int,
    head: String,
    base: String,
  ): GitPullRequestStatus {
    val variables =
      mapOf(
        "owner" to repo.fullName.substringBefore('/'),
        "name" to repo.fullName.substringAfter('/'),
        "number" to number,
        "head" to "refs/heads/$head",
        "base" to "refs/heads/$base",
      )
    val answer = graphQl(repo, STATUS_QUERY, variables)
    val repository = answer.get("data")?.get("repository")
    val pullRequest = repository?.get("pullRequest")
    if (pullRequest == null || pullRequest.isNull) {
      throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, answer.firstError())
    }
    val reviews = pullRequest.get("latestOpinionatedReviews").get("nodes")
    return GitPullRequestStatus(
      state = GitPullRequestStatus.State.valueOf(pullRequest.get("state").asString()),
      mergedAt = pullRequest.get("mergedAt").toDate(),
      closedAt = pullRequest.get("closedAt").toDate(),
      approved = reviews.any { it.isApproval() },
      headTip = repository.get("head").tip(),
      targetTip = repository.get("base").tip() ?: throw GitProviderException(Message.GIT_BRANCH_NOT_FOUND, base),
    )
  }

  /**
   * An approving review can come from anyone who sees the pull request. One from a person who
   * only reads the repository counts, one from a stranger to it does not.
   */
  private fun JsonNode.isApproval(): Boolean {
    return get("state").asString() == "APPROVED" && get("authorAssociation").asString() in REPOSITORY_PEOPLE
  }

  private fun graphQl(
    repo: GitRepositoryRef,
    query: String,
    variables: Map<String, Any?>,
  ): JsonNode {
    val body = mapOf("query" to query, "variables" to variables)
    return call { http.json(HttpMethod.POST, uri("$API/graphql", emptyMap()), token(repo), body) }
  }

  private fun JsonNode.firstError(): String? {
    return get("errors")
      ?.firstOrNull()
      ?.get("message")
      ?.asString()
  }

  /**
   * Moves the branch to the commit by force, but only when it still points at [expectedTip].
   * Returns false when it does not, and then moves nothing.
   */
  fun moveBranchFrom(
    repo: GitRepositoryRef,
    branch: String,
    expectedTip: String,
    sha: String,
  ): Boolean {
    val name = mapOf("owner" to repo.fullName.substringBefore('/'), "name" to repo.fullName.substringAfter('/'))
    val repositoryId = graphQl(repo, REPOSITORY_ID_QUERY, name).get("data")?.get("repository")?.get("id")
    val update =
      mapOf("name" to "refs/heads/$branch", "beforeOid" to expectedTip, "afterOid" to sha, "force" to true)
    val input = mapOf("repositoryId" to repositoryId?.asString(), "refUpdates" to listOf(update))
    val error = graphQl(repo, MOVE_BRANCH_MUTATION, mapOf("input" to input)).firstError() ?: return true
    // GitHub does not say why it refused, so the tip tells whether the branch was moved by someone.
    if (findBranchTip(repo, branch) != expectedTip) return false
    throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, error)
  }

  override fun compare(
    repo: GitRepositoryRef,
    base: String,
    head: String,
  ): GitComparison {
    // The files are all on the first page. One commit per page keeps the answer small.
    val uri = repoUri(repo, "/compare/$base...$head", mapOf("per_page" to "1"))
    val token = token(repo)
    val comparison =
      try {
        http.json(HttpMethod.GET, uri, token)
      } catch (e: GitHubHttpException) {
        // A commit that was rewritten away is not found any more.
        if (e.status == HttpStatus.NOT_FOUND.value()) return GitComparison(baseIsAncestor = false, changedPaths = null)
        throw e.toProviderException()
      }
    val baseIsAncestor = comparison.get("status").asString() in ANCESTOR_STATUSES
    val paths =
      comparison
        .get("files")
        ?.toList()
        .orEmpty()
        .flatMap { listOfNotNull(it.get("filename").asString(), it.get("previous_filename")?.asString()) }
    // GitHub lists what the head changed since the merge base, which says nothing about a base
    // that is not an ancestor.
    return GitComparison(baseIsAncestor, paths.takeIf { baseIsAncestor && it.size < COMPARE_FILE_LIMIT })
  }

  override fun listFiles(
    repo: GitRepositoryRef,
    commit: String,
  ): GitFileList {
    val tree = get(repo, repoUri(repo, "/git/trees/$commit", mapOf("recursive" to "1")))
    val paths =
      tree
        .get("tree")
        ?.toList()
        .orEmpty()
        .filter { it.get("type").asString() == "blob" }
        .map { it.get("path").asString() }
    return GitFileList(paths, tree.get("truncated")?.asBoolean() == true)
  }

  override fun deleteBranchIfExists(
    repo: GitRepositoryRef,
    branch: String,
  ) {
    val token = token(repo)
    try {
      http.json(HttpMethod.DELETE, repoUri(repo, "/git/refs/heads/${encodePath(branch)}"), token)
    } catch (e: GitHubHttpException) {
      // Both mean the branch is not there: 422 for a missing reference, 404 for a missing path.
      if (e.status == HttpStatus.UNPROCESSABLE_CONTENT.value() || e.status == HttpStatus.NOT_FOUND.value()) return
      throw e.toProviderException()
    }
  }

  private fun JsonNode?.toDate(): Date? {
    if (this == null || isNull) return null
    return Date.from(Instant.parse(asString()))
  }

  private fun JsonNode?.tip(): String? {
    if (this == null || isNull) return null
    return get("target").get("oid").asString()
  }

  /** Exchanges the code GitHub sent back after the user signed in for a token of that user. */
  fun exchangeCode(code: String): String {
    val github = tolgeeProperties.git.github
    val body = mapOf("client_id" to github.clientId, "client_secret" to github.clientSecret, "code" to code)
    val response = call { http.json(HttpMethod.POST, URI(TOKEN_URL), null, body, accept = "application/json") }
    return response.get("access_token")?.asString()
      ?: throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, response.get("error_description")?.asString())
  }

  /** The repositories the user can push to, in every installation of the app the user can reach. */
  fun listPushableRepositories(userToken: String): List<GitHubRepository> {
    val installations =
      pages { page -> userGet(userToken, "/user/installations", page).get("installations") }
        .map { it.get("id").asLong() }
    val result = mutableListOf<GitHubRepository>()
    installations.forEach { installationId ->
      pages(limit = { result.size >= MAX_REPOSITORIES }) { page ->
        val repositories =
          userGet(
            userToken,
            "/user/installations/$installationId/repositories",
            page,
          ).get("repositories")
        result.addAll(
          repositories.filter { it.get("permissions")?.get("push")?.asBoolean() == true }.map {
            GitHubRepository(
              it.get("id").asLong(),
              it.get("full_name").asString(),
              installationId,
              it.get("default_branch").asString(),
            )
          },
        )
        repositories
      }
    }
    return result.take(MAX_REPOSITORIES)
  }

  private fun userGet(
    userToken: String,
    path: String,
    page: Int,
  ): JsonNode {
    return call { http.json(HttpMethod.GET, uri("$API$path", pageQuery(page)), userToken) }
  }

  /** Reads pages until one comes back short, and returns all their items. */
  private fun pages(
    limit: () -> Boolean = { false },
    fetch: (page: Int) -> JsonNode,
  ): List<JsonNode> {
    val items = mutableListOf<JsonNode>()
    var page = 1
    while (page <= MAX_PAGES && !limit()) {
      val pageItems = fetch(page).toList()
      items.addAll(pageItems)
      if (pageItems.size < PAGE_SIZE) break
      page++
    }
    return items
  }

  private fun get(
    repo: GitRepositoryRef,
    uri: URI,
  ): JsonNode = call { http.json(HttpMethod.GET, uri, token(repo)) }

  private fun post(
    repo: GitRepositoryRef,
    path: String,
    body: Any,
  ): JsonNode = call { http.json(HttpMethod.POST, repoUri(repo, path), token(repo), body) }

  private fun token(repo: GitRepositoryRef): String {
    // A missing installation means the app was removed from the account.
    return call(notFound = Message.GIT_PROVIDER_ACCESS_LOST) { appAuth.installationToken(repo.installationId) }
  }

  private fun <T> call(
    notFound: Message = Message.GIT_PROVIDER_REQUEST_FAILED,
    notFoundDetail: String? = null,
    block: () -> T,
  ): T {
    try {
      return block()
    } catch (e: GitHubHttpException) {
      throw e.toProviderException(notFound, notFoundDetail)
    }
  }

  private fun GitHubHttpException.toProviderException(
    notFound: Message = Message.GIT_PROVIDER_REQUEST_FAILED,
    notFoundDetail: String? = null,
  ): GitProviderException {
    return when (status) {
      HttpStatus.UNAUTHORIZED.value(), HttpStatus.FORBIDDEN.value() ->
        GitProviderException(
          Message.GIT_PROVIDER_ACCESS_LOST,
          gitHubMessage,
        )
      HttpStatus.NOT_FOUND.value() -> GitProviderException(notFound, notFoundDetail ?: gitHubMessage)
      else -> GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, gitHubMessage)
    }
  }

  private fun JsonNode.toPullRequest() = GitPullRequest(get("number").asInt(), get("html_url").asString())

  private fun repoUri(
    repo: GitRepositoryRef,
    path: String,
    query: Map<String, String> = emptyMap(),
  ): URI = uri("$API/repos/${encodePath(repo.fullName)}$path", query)

  private fun uri(
    url: String,
    query: Map<String, String>,
  ): URI {
    val builder = UriComponentsBuilder.fromUriString(url)
    // Strict encoding: a plus sign left as it is would reach GitHub as a space.
    query.forEach { (name, value) -> builder.queryParam(name, UriUtils.encode(value, Charsets.UTF_8)) }
    return builder.build(true).toUri()
  }

  private fun pageQuery(page: Int) = mapOf("per_page" to PAGE_SIZE.toString(), "page" to page.toString())

  /**
   * Encodes each part of a path and keeps the slashes, which GitHub expects in branch and file
   * paths. A `..` part never names a branch or a file, and in an address it would leave the
   * repository.
   */
  private fun encodePath(path: String): String {
    requirePlainPath(path)
    return path.split('/').joinToString("/") { UriUtils.encodePathSegment(it, Charsets.UTF_8) }
  }

  private fun requirePlainPath(path: String) {
    if (path.split('/').none { it == "." || it == ".." }) return
    throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, path)
  }

  companion object {
    private const val API = GitHubAppAuth.API
    private const val TOKEN_URL = "https://github.com/login/oauth/access_token"
    private const val FILE_MODE = "100644"
    private const val PAGE_SIZE = 100
    private const val MAX_PAGES = 10
    private const val MAX_REPOSITORIES = 500
    private const val FILES_PER_REQUEST = 50
    private const val LINK_MODE = 40960

    /** GitHub lists at most this many files in a comparison and does not say when it cut the list. */
    private const val COMPARE_FILE_LIMIT = 300
    private val ANCESTOR_STATUSES = setOf("ahead", "identical")
    private val REPOSITORY_PEOPLE = setOf("OWNER", "MEMBER", "COLLABORATOR")
    private val REPOSITORY_ID_QUERY =
      $$"""
      query($owner: String!, $name: String!) { repository(owner: $owner, name: $name) { id } }
      """.trimIndent()
    private val MOVE_BRANCH_MUTATION =
      $$"""
      mutation($input: UpdateRefsInput!) { updateRefs(input: $input) { clientMutationId } }
      """.trimIndent()

    private val MERGE_METHODS = listOf("squash", "merge", "rebase")
    private const val METHOD_REFUSED = "not allowed on this repository"
    private val CHECKS_RUNNING = setOf("PENDING", "EXPECTED")
    private val CHECKS_FAILED = setOf("FAILURE", "ERROR")
    private val REVIEW_MISSING = setOf("REVIEW_REQUIRED", "CHANGES_REQUESTED")
    private val MERGE_QUERY =
      $$"""
      query($owner: String!, $name: String!, $number: Int!) {
        repository(owner: $owner, name: $name) {
          pullRequest(number: $number) {
            reviewDecision
            commits(last: 1) { nodes { commit { statusCheckRollup { state } } } }
          }
        }
      }
      """.trimIndent()
    private val STATUS_QUERY =
      $$"""
      query($owner: String!, $name: String!, $number: Int!, $head: String!, $base: String!) {
        repository(owner: $owner, name: $name) {
          pullRequest(number: $number) {
            state
            mergedAt
            closedAt
            latestOpinionatedReviews(first: 50) { nodes { state authorAssociation } }
          }
          head: ref(qualifiedName: $head) { target { oid } }
          base: ref(qualifiedName: $base) { target { oid } }
        }
      }
      """.trimIndent()
  }
}
