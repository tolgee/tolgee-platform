package io.tolgee.ee.component.gitIntegration

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import org.springframework.http.HttpMethod
import org.springframework.stereotype.Component
import org.springframework.web.util.UriComponentsBuilder
import org.springframework.web.util.UriUtils
import tools.jackson.databind.JsonNode
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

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
  fun listBranchNames(repo: GitRepositoryRef): List<String> {
    return pages { page -> get(repo, repoUri(repo, "/branches", pageQuery(page))) }.map { it.get("name").asString() }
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
      if (e.status == NOT_FOUND) return null
      throw e.toProviderException()
    }
  }

  override fun getCommit(
    repo: GitRepositoryRef,
    sha: String,
  ): GitCommitInfo {
    val commit = get(repo, repoUri(repo, "/git/commits/$sha"))
    val parent =
      commit
        .get("parents")
        .firstOrNull()
        ?.get("sha")
        ?.asString()
    return GitCommitInfo(commit.get("sha").asString(), commit.get("tree").get("sha").asString(), parent)
  }

  /** A repository removed from the app's selection answers 404 for its branches too. */
  private fun missingBranchOrRepository(
    repo: GitRepositoryRef,
    branch: String,
  ): GitProviderException {
    try {
      http.json(HttpMethod.GET, repoUri(repo, ""), token(repo))
    } catch (e: GitHubHttpException) {
      return e.toProviderException(notFound = Message.GIT_PROVIDER_ACCESS_LOST)
    }
    return GitProviderException(Message.GIT_BRANCH_NOT_FOUND, branch)
  }

  override fun getFile(
    repo: GitRepositoryRef,
    path: String,
    ref: String,
  ): String? {
    val uri = repoUri(repo, "/contents/${encodePath(path)}", mapOf("ref" to ref))
    val token = token(repo)
    try {
      val bytes = http.bytes(HttpMethod.GET, uri, token, accept = GitHubHttp.ACCEPT_RAW) ?: return null
      return Charsets.UTF_8
        .newDecoder()
        .decode(ByteBuffer.wrap(bytes))
        .toString()
    } catch (e: GitHubHttpException) {
      if (e.status == NOT_FOUND) return null
      throw e.toProviderException()
    } catch (e: CharacterCodingException) {
      throw GitProviderException(Message.GIT_REPOSITORY_FILE_INVALID, path)
    }
  }

  override fun commitFiles(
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

  override fun setBranch(
    repo: GitRepositoryRef,
    branch: String,
    sha: String,
  ) {
    val token = token(repo)
    try {
      http.json(HttpMethod.POST, repoUri(repo, "/git/refs"), token, mapOf("ref" to "refs/heads/$branch", "sha" to sha))
    } catch (e: GitHubHttpException) {
      if (e.status != UNPROCESSABLE) throw e.toProviderException()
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
      // ponytail: at most MAX_REPOSITORIES are read and there is no search. Add search when
      // someone has more repositories than that.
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
      UNAUTHORIZED, FORBIDDEN -> GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, gitHubMessage)
      NOT_FOUND -> GitProviderException(notFound, notFoundDetail ?: gitHubMessage)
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
    query.forEach { (name, value) -> builder.queryParam(name, UriUtils.encodeQueryParam(value, Charsets.UTF_8)) }
    return builder.build(true).toUri()
  }

  private fun pageQuery(page: Int) = mapOf("per_page" to PAGE_SIZE.toString(), "page" to page.toString())

  /** Encodes each part of a path and keeps the slashes, which GitHub expects in branch and file paths. */
  private fun encodePath(path: String): String {
    return path.split('/').joinToString("/") { UriUtils.encodePathSegment(it, Charsets.UTF_8) }
  }

  companion object {
    private const val API = GitHubAppAuth.API
    private const val TOKEN_URL = "https://github.com/login/oauth/access_token"
    private const val FILE_MODE = "100644"
    private const val PAGE_SIZE = 100
    private const val MAX_PAGES = 10
    private const val MAX_REPOSITORIES = 500
    private const val UNAUTHORIZED = 401
    private const val FORBIDDEN = 403
    private const val NOT_FOUND = 404
    private const val UNPROCESSABLE = 422
  }
}
