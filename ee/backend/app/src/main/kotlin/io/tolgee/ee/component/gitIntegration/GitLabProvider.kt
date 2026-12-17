package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.util.UriComponentsBuilder
import org.springframework.web.util.UriUtils
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.JsonNodeFactory
import java.net.URI
import java.nio.charset.CharacterCodingException
import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Date

/**
 * GitLab through its REST API, with the access token of the repository.
 *
 * GitLab cannot make a commit that is on no branch and cannot move a branch only when it is where
 * it is expected. So [pushCommit] looks at the branch first and commits afterwards. A commit that
 * lands on a branch as it is names the last version of every file it replaces, which GitLab
 * refuses when the file changed in between.
 */
@Component
class GitLabProvider(
  private val http: GitLabHttp,
) : GitProviderInterface,
  GitLabDirectoryInterface {
  override fun readToken(access: GitTokenAccess): GitLabTokenInfo {
    val token =
      try {
        http.json(HttpMethod.GET, uri("${access.baseUrl}$API/personal_access_tokens/self"), access.token)
      } catch (e: GitLabHttpException) {
        if (e.status == HttpStatus.UNAUTHORIZED.value() ||
          e.status == HttpStatus.FORBIDDEN.value()
        ) {
          throw rejected(e.detail)
        }
        throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, e.detail)
      }
    val scopes =
      token
        .get("scopes")
        ?.toList()
        .orEmpty()
        .map { it.asString() }
    if (token.get("active")?.asBoolean() == false || API_SCOPE !in scopes) throw rejected(null)
    return GitLabTokenInfo(token.get("name")?.asString().orEmpty(), token.get("expires_at").toDay())
  }

  private fun rejected(detail: String?) = GitProviderException(Message.GIT_ACCESS_TOKEN_REJECTED, detail)

  override fun listPushableRepositories(access: GitTokenAccess): List<GitLabRepository> {
    val query = PUSHABLE + ("order_by" to "last_activity_at")
    return pages(MAX_REPOSITORY_PAGES) { page ->
      call { http.json(HttpMethod.GET, uri("${access.baseUrl}$API/projects", query + pageQuery(page)), access.token) }
    }.items.mapNotNull { it.toRepository() }
  }

  /** The list is asked for the one id, so the same rules decide as in [listPushableRepositories]. */
  override fun findPushableRepository(
    access: GitTokenAccess,
    repositoryId: Long,
  ): GitLabRepository? {
    val query = PUSHABLE + mapOf("id_after" to "${repositoryId - 1}", "id_before" to "${repositoryId + 1}")
    return call { http.json(HttpMethod.GET, uri("${access.baseUrl}$API/projects", query), access.token) }
      .firstOrNull()
      ?.toRepository()
  }

  /** A project without a branch has nothing to push to. */
  private fun JsonNode.toRepository(): GitLabRepository? {
    val defaultBranch = get("default_branch").textOrNull() ?: return null
    return GitLabRepository(get("id").asLong(), get("path_with_namespace").asString(), defaultBranch)
  }

  override fun listBranches(repo: GitRepositoryRef): List<GitBranchInfo> {
    return pages(MAX_PAGES) { page -> get(repo, "/repository/branches", pageQuery(page)) }.items.map {
      GitBranchInfo(it.get("name").asString(), it.refusesPush())
    }
  }

  override fun isBranchProtected(
    repo: GitRepositoryRef,
    branch: String,
  ): Boolean = get(repo, "/repository/branches/${encode(branch)}").refusesPush()

  /** A protected branch still takes a push from a token whose role is allowed to push to it. */
  private fun JsonNode.refusesPush(): Boolean {
    return get("protected")?.asBoolean() == true && get("can_push")?.asBoolean() == false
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
    return find(repo, "/repository/branches/${encode(branch)}")
      ?.get("commit")
      ?.get("id")
      ?.asString()
  }

  /** A project the token no longer reaches answers 404 for its branches too. */
  private fun missingBranchOrRepository(
    repo: GitRepositoryRef,
    branch: String,
  ): GitProviderException {
    checkAccess(repo)
    return GitProviderException(Message.GIT_BRANCH_NOT_FOUND, branch)
  }

  override fun checkAccess(repo: GitRepositoryRef) {
    try {
      http.json(HttpMethod.GET, projectUri(repo, ""), token(repo))
    } catch (e: GitLabHttpException) {
      throw e.toProviderException(notFound = Message.GIT_PROVIDER_ACCESS_LOST)
    }
  }

  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ): GitCommitInfo {
    val commit = get(repo, "/repository/commits/${encode(sha)}", mapOf("stats" to "false"))
    return GitCommitInfo(commit.get("id").asString(), commit.get("parent_ids").toList().map { it.asString() })
  }

  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String? {
    val uri = projectUri(repo, "/repository/files/${encodeFile(path)}/raw", mapOf("ref" to ref))
    try {
      val bytes = http.bytes(HttpMethod.GET, uri, token(repo)) ?: return ""
      return GitFileText.decode(bytes)
    } catch (e: GitLabHttpException) {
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
    val blobs = askInGroups(paths, FILES_PER_REQUEST) { askForFiles(repo, it, ref) }.toMap()
    val listed = listed(repo, paths.filter { it !in blobs }, ref)
    return paths
      .distinct()
      .mapNotNull { path ->
        val exists = path in blobs || listed?.contains(path) == true
        if (!exists && listed != null) return@mapNotNull null
        val text = blobs[path]?.exactText() ?: getFile(repo, path, ref)
        if (text == null && exists) throw GitProviderException(Message.GIT_REPOSITORY_FILE_INVALID, path)
        text?.let { path to it }
      }.toMap()
  }

  /**
   * A GitLab that gave no answer once is not asked for the next group: each could take as long as
   * the timeout. What is left out of the result has to be asked for alone.
   */
  private fun <T> askInGroups(
    paths: Collection<String>,
    size: Int,
    ask: (List<String>) -> List<T>?,
  ): List<T> {
    val answers = mutableListOf<T>()
    paths.distinct().chunked(size).forEach { group -> answers += ask(group) ?: return answers }
    return answers
  }

  private fun askForFiles(
    repo: GitRepositoryRef,
    paths: List<String>,
    ref: String,
  ): List<Pair<String, GitBlob>>? {
    val repository = askAboutRepository(repo, FILES_QUERY, mapOf("ref" to ref, "paths" to paths)) ?: return null
    // An entry GitLab failed to read is null.
    return repository.at("/blobs/nodes").toList().filter { it.isObject }.map {
      val text = it.get("rawTextBlob").takeUnless { text -> text.isNull }
      it.get("path").asString() to GitBlob(text?.asString(), it.get("oid").asString())
    }
  }

  /** Null when GitLab could not answer: an older one does not know the question. */
  private fun askAboutRepository(
    repo: GitRepositoryRef,
    query: String,
    variables: Map<String, Any>,
  ): JsonNode? {
    val id = "gid://gitlab/Project/${checkNotNull(repo.repositoryId)}"
    val body = mapOf("query" to query, "variables" to variables + ("id" to id))
    try {
      val answer = http.json(HttpMethod.POST, uri("${access(repo).baseUrl}/api/graphql"), token(repo), body)
      return answer.at("/data/projects/nodes/0/repository").takeIf { it.isObject }
    } catch (e: GitLabHttpException) {
      return null
    }
  }

  /**
   * Which of the [paths] exist, or null when only a question for each can tell. GitLab at times
   * leaves existing files out of an answer for many files and reports no error. Taken as missing,
   * they would be written as new files, without the keys only Git has.
   */
  private fun listed(
    repo: GitRepositoryRef,
    paths: List<String>,
    ref: String,
  ): Set<String>? {
    if (paths.size <= FILES_ASKED_ALONE) return null
    val query = listOf("ref" to ref, "recursive" to "true") + listOfNotNull(commonFolder(paths)?.let { "path" to it })
    val list =
      try {
        pages(minOf(paths.size, MAX_TREE_PAGES)) { page -> folderPage(repo, query, page) }
      } catch (e: GitProviderException) {
        return null
      }
    if (list.cut) return null
    return list.items.map { it.get("path").asString() }.toSet() intersect paths.toSet()
  }

  private fun folderPage(
    repo: GitRepositoryRef,
    query: List<Pair<String, String>>,
    page: Int,
  ): JsonNode {
    find(repo, "/repository/tree", query + pageQuery(page).toList())?.let { return it }
    if (page == 1) return JsonNodeFactory.instance.arrayNode()
    throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "The list of the files ended early")
  }

  private fun commonFolder(paths: List<String>): String? {
    return paths
      .map { it.split('/').dropLast(1) }
      .reduce { common, folders ->
        common.zip(folders).takeWhile { (first, second) -> first == second }.map { it.first }
      }.joinToString("/")
      .ifEmpty { null }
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
    if (expectedTip != null && findBranchTip(repo, branch) != expectedTip) return null
    val ontoBranch = expectedTip == parentSha
    val existing = files.keys - newPaths
    val lastCommits = existing.takeIf { ontoBranch }?.let { lastCommitsOf(repo, it, parentSha) }.orEmpty()
    val actions = files.map { (path, content) -> action(path, content, path in newPaths, lastCommits[path]) }
    val commit = mutableMapOf<String, Any>("branch" to branch, "commit_message" to message, "actions" to actions)
    if (!ontoBranch) {
      commit["start_sha"] = parentSha
      commit["force"] = true
    }
    try {
      return http
        .json(
          HttpMethod.POST,
          projectUri(repo, "/repository/commits"),
          token(repo),
          commit,
        ).get("id")
        .asString()
    } catch (e: GitLabHttpException) {
      // GitLab refused a file that changed since it was read: someone pushed after the look at the branch.
      if (ontoBranch && e.status == HttpStatus.BAD_REQUEST.value() &&
        findBranchTip(repo, branch) != expectedTip
      ) {
        return null
      }
      throw e.toProviderException()
    }
  }

  private fun action(
    path: String,
    content: String,
    isNew: Boolean,
    lastCommit: String?,
  ): Map<String, String> {
    if (isNew) return mapOf("action" to "create", "file_path" to path, "content" to content)
    val update = mapOf("action" to "update", "file_path" to path, "content" to content)
    if (lastCommit == null) return update
    return update + ("last_commit_id" to lastCommit)
  }

  private fun lastCommitsOf(
    repo: GitRepositoryRef,
    paths: Collection<String>,
    ref: String,
  ): Map<String, String> {
    val known = askInGroups(paths, LAST_COMMITS_PER_REQUEST) { askForLastCommits(repo, it, ref) }.toMap()
    return paths.associateWith { path ->
      known[path] ?: lastCommitOf(repo, path, ref)
        ?: throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, path)
    }
  }

  private fun askForLastCommits(
    repo: GitRepositoryRef,
    paths: List<String>,
    ref: String,
  ): List<Pair<String, String>>? {
    val repository =
      askAboutRepository(repo, lastCommitsQuery(paths.size), lastCommitsVariables(paths, ref)) ?: return null
    return paths.mapIndexedNotNull { index, path ->
      repository.at("/file$index/lastCommit/sha").textOrNull()?.let { path to it }
    }
  }

  private fun lastCommitsVariables(
    paths: List<String>,
    ref: String,
  ): Map<String, Any> = mapOf("ref" to ref) + paths.mapIndexed { index, path -> "file$index" to path }

  private fun lastCommitsQuery(count: Int): String {
    val parameters = (0 until count).joinToString("") { $$", $file$$it: String!" }
    val fields =
      (0 until count).joinToString(" ") { $$"file$$it: tree(ref: $ref, path: $file$$it) { lastCommit { sha } }" }
    return $$"query($id: ID!, $ref: String!$$parameters) { projects(ids: [$id]) { nodes { repository { $$fields } } } }"
  }

  /** The last commit that changed the file, or null when the commit has no such file. */
  private fun lastCommitOf(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String? {
    val uri = projectUri(repo, "/repository/files/${encodeFile(path)}", mapOf("ref" to ref))
    try {
      return http.head(uri, token(repo)).getFirst(LAST_COMMIT_HEADER)
        ?: throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, path)
    } catch (e: GitLabHttpException) {
      if (e.status == HttpStatus.NOT_FOUND.value()) return null
      throw e.toProviderException()
    }
  }

  override fun findOpenPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
  ): GitPullRequest? {
    val query = mapOf("state" to "opened", "source_branch" to head, "target_branch" to base)
    // A fork can have a branch of the same name, and its merge request is listed here too.
    return get(repo, "/merge_requests", query)
      .firstOrNull { it.get("source_project_id") == it.get("target_project_id") }
      ?.toPullRequest()
  }

  override fun openPullRequest(
    repo: GitRepositoryRef,
    head: String,
    base: String,
    title: String,
    body: String,
  ): GitPullRequest {
    val request = mapOf("source_branch" to head, "target_branch" to base, "title" to title, "description" to body)
    return call {
      http.json(HttpMethod.POST, projectUri(repo, "/merge_requests"), token(repo), request)
    }.toPullRequest()
  }

  override fun updatePullRequestBody(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ) {
    change(repo, number, mapOf("description" to body))
  }

  override fun closePullRequest(
    repo: GitRepositoryRef,
    number: Int,
  ) {
    change(repo, number, mapOf("state_event" to "close"))
  }

  private fun change(
    repo: GitRepositoryRef,
    number: Int,
    change: Map<String, String>,
  ) {
    call { http.json(HttpMethod.PUT, projectUri(repo, "/merge_requests/$number"), token(repo), change) }
  }

  /**
   * GitLab says a merge request can be merged while its pipeline still runs, when the project does
   * not ask for a passing pipeline. So the pipeline is looked at first.
   */
  override fun findMergeBlocker(
    repo: GitRepositoryRef,
    number: Int,
  ): GitMergeBlocker? {
    val mergeRequest = get(repo, "/merge_requests/$number")
    if (mergeRequest.get("draft")?.asBoolean() == true) return GitMergeBlocker.OTHER
    val pipeline =
      mergeRequest
        .get("head_pipeline")
        ?.takeUnless { it.isNull }
        ?.get("status")
        ?.asString()
    if (pipeline in PIPELINE_RUNNING) return GitMergeBlocker.CHECKS_RUNNING
    if (pipeline in PIPELINE_FAILED) return GitMergeBlocker.CHECKS_FAILED
    // A GitLab older than 15.6 has only the plain status.
    val detailed = mergeRequest.get("detailed_merge_status").textOrNull()
    if (detailed == null) {
      return GitMergeBlocker.OTHER.takeIf { mergeRequest.get("merge_status")?.asString() != "can_be_merged" }
    }
    if (detailed == "mergeable") return null
    return MERGE_BLOCKERS[detailed] ?: GitMergeBlocker.OTHER
  }

  override fun mergePullRequest(
    repo: GitRepositoryRef,
    number: Int,
    headSha: String,
  ) {
    call {
      http.json(HttpMethod.PUT, projectUri(repo, "/merge_requests/$number/merge"), token(repo), mapOf("sha" to headSha))
    }
  }

  override fun commentOnPullRequest(
    repo: GitRepositoryRef,
    number: Int,
    body: String,
  ): Long {
    val uri = projectUri(repo, "/merge_requests/$number/notes")
    return call { http.json(HttpMethod.POST, uri, token(repo), mapOf("body" to body)) }.get("id").asLong()
  }

  override fun updateComment(
    repo: GitRepositoryRef,
    number: Int,
    commentId: Long,
    body: String,
  ): Boolean {
    val uri = projectUri(repo, "/merge_requests/$number/notes/$commentId")
    try {
      http.json(HttpMethod.PUT, uri, token(repo), mapOf("body" to body))
      return true
    } catch (e: GitLabHttpException) {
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
    val mergeRequest = get(repo, "/merge_requests/$number")
    val state = STATES[mergeRequest.get("state").asString()] ?: GitPullRequestStatus.State.OPEN
    return GitPullRequestStatus(
      state = state,
      mergedAt = mergeRequest.get("merged_at").toDate(),
      closedAt = mergeRequest.get("closed_at").toDate(),
      approved = state == GitPullRequestStatus.State.OPEN && isApproved(repo, number),
      headTip = findBranchTip(repo, head),
      targetTip = findBranchTip(repo, base) ?: throw GitProviderException(Message.GIT_BRANCH_NOT_FOUND, base),
    )
  }

  /**
   * GitLab's own `approved` is true on a paid plan as soon as the approval rules are met, also when
   * they ask for nobody. So the people who approved are counted.
   */
  private fun isApproved(
    repo: GitRepositoryRef,
    number: Int,
  ): Boolean {
    return get(repo, "/merge_requests/$number/approvals")
      .get("approved_by")
      ?.toList()
      .orEmpty()
      .isNotEmpty()
  }

  override fun compare(
    repo: GitRepositoryRef,
    base: String,
    head: String,
  ): GitComparison {
    val unknown = GitComparison(baseIsAncestor = false, changedPaths = null)
    // A commit that was rewritten away is not found any more, which this call answers with 400.
    val refs = listOf("refs[]" to base, "refs[]" to head)
    val mergeBase = find(repo, "/repository/merge_base", refs, alsoMissing = HttpStatus.BAD_REQUEST) ?: return unknown
    if (mergeBase.get("id")?.asString() != base) return unknown
    val comparison = find(repo, "/repository/compare", listOf("from" to base, "to" to head)) ?: return unknown
    val diffs = comparison.get("diffs")?.toList().orEmpty()
    val cut = comparison.get("compare_timeout")?.asBoolean() == true || diffs.size >= COMPARE_FILE_LIMIT
    if (cut) return GitComparison(baseIsAncestor = true, changedPaths = null)
    val paths = diffs.flatMap { listOf(it.get("old_path").asString(), it.get("new_path").asString()) }.distinct()
    return GitComparison(baseIsAncestor = true, changedPaths = paths)
  }

  override fun listFiles(
    repo: GitRepositoryRef,
    commit: String,
  ): GitFileList {
    val query = mapOf("ref" to commit, "recursive" to "true")
    val listed = pages(MAX_TREE_PAGES) { page -> get(repo, "/repository/tree", query + pageQuery(page)) }
    val paths = listed.items.filter { it.get("type").asString() == "blob" }.map { it.get("path").asString() }
    return GitFileList(paths, listed.cut)
  }

  override fun deleteBranchIfExists(
    repo: GitRepositoryRef,
    branch: String,
  ) {
    try {
      http.bytes(HttpMethod.DELETE, projectUri(repo, "/repository/branches/${encode(branch)}"), token(repo))
    } catch (e: GitLabHttpException) {
      if (e.status == HttpStatus.NOT_FOUND.value()) return
      throw e.toProviderException()
    }
  }

  private class Pages(
    val items: List<JsonNode>,
    /** There were more pages than are read. */
    val cut: Boolean,
  )

  private fun pages(
    limit: Int,
    fetch: (page: Int) -> JsonNode,
  ): Pages {
    val items = mutableListOf<JsonNode>()
    val stopAt = System.nanoTime() + PAGING_TIME.toNanos()
    for (page in 1..limit) {
      val pageItems = fetch(page).toList()
      items.addAll(pageItems)
      if (pageItems.size < PAGE_SIZE) return Pages(items, cut = false)
      // A GitLab that answers slowly must not keep the caller for as long as it likes.
      if (System.nanoTime() > stopAt) break
    }
    return Pages(items, cut = true)
  }

  private fun get(
    repo: GitRepositoryRef,
    path: String,
    query: Map<String, String> = emptyMap(),
  ): JsonNode = call { http.json(HttpMethod.GET, projectUri(repo, path, query), token(repo)) }

  /** Null when GitLab does not find what was asked for. */
  private fun find(
    repo: GitRepositoryRef,
    path: String,
    query: List<Pair<String, String>> = emptyList(),
    alsoMissing: HttpStatus? = null,
  ): JsonNode? {
    try {
      return http.json(HttpMethod.GET, uri(projectUrl(repo) + path, query), token(repo))
    } catch (e: GitLabHttpException) {
      if (e.status == HttpStatus.NOT_FOUND.value() || e.status == alsoMissing?.value()) return null
      throw e.toProviderException()
    }
  }

  private fun <T> call(block: () -> T): T {
    try {
      return block()
    } catch (e: GitLabHttpException) {
      throw e.toProviderException()
    }
  }

  /**
   * Only 401 means the token stopped working. GitLab answers 403 to a token that works and is not
   * allowed to do this one thing, and says why, so that is kept as GitLab's words.
   */
  private fun GitLabHttpException.toProviderException(
    notFound: Message = Message.GIT_PROVIDER_REQUEST_FAILED,
  ): GitProviderException {
    return when (status) {
      HttpStatus.UNAUTHORIZED.value() -> GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, detail)
      HttpStatus.NOT_FOUND.value() -> GitProviderException(notFound, detail)
      else -> GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, detail)
    }
  }

  /** The address ends up in a link, and a self-managed GitLab can answer anything. */
  private fun JsonNode.toPullRequest(): GitPullRequest {
    val url = get("web_url").asString()
    if (!url.startsWith("https://") && !url.startsWith("http://")) {
      throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "web_url")
    }
    return GitPullRequest(get("iid").asInt(), url)
  }

  private fun JsonNode?.textOrNull(): String? {
    if (this == null || isNull) return null
    return asString().takeIf { it.isNotEmpty() }
  }

  private fun JsonNode?.toDate(): Date? {
    val text = textOrNull() ?: return null
    return Date.from(OffsetDateTime.parse(text).toInstant())
  }

  /** GitLab gives the expiry of a token as a day. */
  private fun JsonNode?.toDay(): Date? {
    val text = textOrNull() ?: return null
    return Date.from(LocalDate.parse(text).atStartOfDay(ZoneOffset.UTC).toInstant())
  }

  private fun token(repo: GitRepositoryRef) = access(repo).token

  private fun access(repo: GitRepositoryRef): GitTokenAccess {
    return repo.access ?: throw GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, null)
  }

  private fun projectUrl(repo: GitRepositoryRef): String {
    return "${access(repo).baseUrl}$API/projects/${checkNotNull(repo.repositoryId)}"
  }

  private fun projectUri(
    repo: GitRepositoryRef,
    path: String,
    query: Map<String, String> = emptyMap(),
  ): URI = uri(projectUrl(repo) + path, query.toList())

  private fun uri(
    url: String,
    query: Map<String, String>,
  ): URI = uri(url, query.toList())

  private fun uri(
    url: String,
    query: List<Pair<String, String>> = emptyList(),
  ): URI {
    val builder = UriComponentsBuilder.fromUriString(url)
    query.forEach { (name, value) -> builder.queryParam(encode(name), encode(value)) }
    return builder.build(true).toUri()
  }

  private fun pageQuery(page: Int) = mapOf("per_page" to PAGE_SIZE.toString(), "page" to page.toString())

  /** GitLab takes a project path, a branch and a file path as one part of the address, slashes encoded. */
  private fun encode(value: String): String = UriUtils.encode(value, Charsets.UTF_8)

  /** A `.` or `..` part never names a file, and in an address it would leave the repository. */
  private fun encodeFile(path: String): String {
    if (path.split('/').any { it == "." || it == ".." }) {
      throw GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, path)
    }
    return encode(path)
  }

  companion object {
    private const val API = "/api/v4"
    private const val API_SCOPE = "api"
    private const val DEVELOPER_ACCESS = "30"
    private val PUSHABLE =
      mapOf(
        "membership" to "true",
        "min_access_level" to DEVELOPER_ACCESS,
        "archived" to "false",
        "simple" to "true",
      )
    private const val LAST_COMMIT_HEADER = "X-Gitlab-Last-Commit-Id"
    private const val PAGE_SIZE = 100
    private const val MAX_PAGES = 10
    private const val MAX_REPOSITORY_PAGES = 5
    private const val MAX_TREE_PAGES = 100

    /** GitLab refuses a question above a complexity of 200, and every file adds about two to it. */
    private const val FILES_PER_REQUEST = 50

    /** Up to this many files are not worth a list of their folder, which can be the whole repository. */
    private const val FILES_ASKED_ALONE = 10

    /** The last commit of a file adds about 26 to the complexity. */
    private const val LAST_COMMITS_PER_REQUEST = 7
    private val FILES_QUERY =
      $$"""
      query($id: ID!, $ref: String!, $paths: [String!]!) {
        projects(ids: [$id]) {
          nodes { repository { blobs(ref: $ref, paths: $paths) { nodes { path oid rawTextBlob } } } }
        }
      }
      """.trimIndent()
    private val PAGING_TIME: Duration = Duration.ofSeconds(90)

    /** GitLab may cut a long list of changed files and does not say so. */
    private const val COMPARE_FILE_LIMIT = 1000

    private val PIPELINE_RUNNING =
      setOf("created", "waiting_for_resource", "preparing", "pending", "running", "scheduled")
    private val PIPELINE_FAILED = setOf("failed", "canceled")
    private val MERGE_BLOCKERS =
      mapOf(
        "checking" to GitMergeBlocker.CHECKS_RUNNING,
        "unchecked" to GitMergeBlocker.CHECKS_RUNNING,
        "preparing" to GitMergeBlocker.CHECKS_RUNNING,
        "approvals_syncing" to GitMergeBlocker.CHECKS_RUNNING,
        "ci_still_running" to GitMergeBlocker.CHECKS_RUNNING,
        "ci_must_pass" to GitMergeBlocker.CHECKS_FAILED,
        "not_approved" to GitMergeBlocker.NEEDS_APPROVAL,
        "conflict" to GitMergeBlocker.CONFLICT,
        "need_rebase" to GitMergeBlocker.BEHIND,
      )
    private val STATES =
      mapOf(
        "opened" to GitPullRequestStatus.State.OPEN,
        "locked" to GitPullRequestStatus.State.OPEN,
        "closed" to GitPullRequestStatus.State.CLOSED,
        "merged" to GitPullRequestStatus.State.MERGED,
      )
  }
}
