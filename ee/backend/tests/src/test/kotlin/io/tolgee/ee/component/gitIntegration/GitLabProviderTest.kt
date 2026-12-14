package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitProvider
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.RequestMatcher
import org.springframework.test.web.client.ResponseActions
import org.springframework.test.web.client.ResponseCreator
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestTemplate
import java.util.Date

class GitLabProviderTest {
  private val restTemplate = RestTemplate()
  private val server = MockRestServiceServer.bindTo(restTemplate).build()
  private val provider = GitLabProvider(GitLabHttp(restTemplate))
  private val access = GitTokenAccess("https://gitlab.example.com", "glpat-secret")
  private val repo = GitRepositoryRef(0, "tolgee/app", GitProvider.GITLAB, access, repositoryId = 501)

  @Test
  fun `reads the name and the expiry of a token with the api scope`() {
    expectApi(HttpMethod.GET, "/personal_access_tokens/self")
      .andExpect(header("PRIVATE-TOKEN", "glpat-secret"))
      .andRespond(json("""{"name":"tolgee-bot","active":true,"scopes":["api"],"expires_at":"2027-03-12"}"""))

    val token = provider.readToken(access)

    assertThat(token).isEqualTo(GitLabTokenInfo("tolgee-bot", Date(1_804_809_600_000)))
    server.verify()
  }

  @Test
  fun `a token without an expiry has none`() {
    expectApi(HttpMethod.GET, "/personal_access_tokens/self")
      .andRespond(json("""{"name":"bot","active":true,"scopes":["read_api","api"],"expires_at":null}"""))

    assertThat(provider.readToken(access).expiresAt).isNull()
  }

  @Test
  fun `a token GitLab does not know is rejected`() {
    expectApi(
      HttpMethod.GET,
      "/personal_access_tokens/self",
    ).andRespond(error(HttpStatus.UNAUTHORIZED, "401 Unauthorized"))

    assertFails(Message.GIT_ACCESS_TOKEN_REJECTED) { provider.readToken(access) }
  }

  @Test
  fun `a token without the api scope or one that is not active is rejected`() {
    expectApi(HttpMethod.GET, "/personal_access_tokens/self")
      .andRespond(json("""{"name":"bot","active":true,"scopes":["read_api","write_repository"]}"""))
    expectApi(HttpMethod.GET, "/personal_access_tokens/self")
      .andRespond(json("""{"name":"bot","active":false,"scopes":["api"]}"""))

    assertFails(Message.GIT_ACCESS_TOKEN_REJECTED) { provider.readToken(access) }
    assertFails(Message.GIT_ACCESS_TOKEN_REJECTED) { provider.readToken(access) }
  }

  @Test
  fun `an address that is not a GitLab is a failed request and not a rejected token`() {
    expectApi(HttpMethod.GET, "/personal_access_tokens/self").andRespond(withSuccess("<html>", MediaType.TEXT_HTML))
    expectApi(HttpMethod.GET, "/personal_access_tokens/self").andRespond(withStatus(HttpStatus.NOT_FOUND))

    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED) { provider.readToken(access) }
    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED) { provider.readToken(access) }
  }

  @Test
  fun `lists the projects the token can push to and skips one without a branch`() {
    val query = "membership=true&min_access_level=30&archived=false&simple=true&order_by=last_activity_at"
    expectApi(HttpMethod.GET, "/projects?$query&per_page=100&page=1").andRespond(
      json(
        """[
          {"id":501,"path_with_namespace":"tolgee/app","default_branch":"main"},
          {"id":502,"path_with_namespace":"tolgee/empty","default_branch":null}
        ]""",
      ),
    )

    assertThat(provider.listPushableRepositories(access)).containsExactly(GitLabRepository(501, "tolgee/app", "main"))
  }

  @Test
  fun `finds one project by its id with the rules of the list`() {
    val query = "membership=true&min_access_level=30&archived=false&simple=true&id_after=500&id_before=502"
    expectApi(HttpMethod.GET, "/projects?$query")
      .andRespond(json("""[{"id":501,"path_with_namespace":"tolgee/renamed","default_branch":"main"}]"""))
    expectApi(HttpMethod.GET, "/projects?$query").andRespond(json("[]"))

    assertThat(provider.findPushableRepository(access, 501)).isEqualTo(GitLabRepository(501, "tolgee/renamed", "main"))
    assertThat(provider.findPushableRepository(access, 501)).isNull()
  }

  @Test
  fun `an answer that does not end is not read past its limit`() {
    val endless = ByteArray(GitLabHttp.MAX_ANSWER_BYTES + 1) { ' '.code.toByte() }
    expectApi(HttpMethod.GET, "/personal_access_tokens/self")
      .andRespond(withSuccess(endless, MediaType.APPLICATION_JSON))

    assertThatThrownBy { provider.readToken(access) }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
        assertThat(it.detail).isEqualTo("The answer of GitLab is too large")
      }
  }

  @Test
  fun `a protected branch counts as protected only when the token cannot push to it`() {
    expect(HttpMethod.GET, "/repository/branches?per_page=100&page=1").andRespond(
      json(
        """[
          {"name":"main","protected":true,"can_push":false},
          {"name":"release","protected":true,"can_push":true},
          {"name":"develop","protected":false,"can_push":true}
        ]""",
      ),
    )
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"protected":true,"can_push":false}"""))

    assertThat(provider.listBranches(repo)).containsExactly(
      GitBranchInfo("main", true),
      GitBranchInfo("release", false),
      GitBranchInfo("develop", false),
    )
    assertThat(provider.isBranchProtected(repo, "main")).isTrue()
  }

  @Test
  fun `reads the tip of a branch whose name has a slash`() {
    expect(HttpMethod.GET, "/repository/branches/release%2F2.4").andRespond(json("""{"commit":{"id":"abc"}}"""))

    assertThat(provider.getBranchTip(repo, "release/2.4")).isEqualTo("abc")
  }

  @Test
  fun `a missing branch in a reachable project is a missing branch`() {
    expect(HttpMethod.GET, "/repository/branches/nope").andRespond(error(HttpStatus.NOT_FOUND, "404 Branch Not Found"))
    expect(HttpMethod.GET, "").andRespond(json("""{"id":501}"""))

    assertFails(Message.GIT_BRANCH_NOT_FOUND) { provider.getBranchTip(repo, "nope") }
  }

  @Test
  fun `a missing branch in a project the token does not reach is lost access`() {
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(error(HttpStatus.NOT_FOUND, "404 Project Not Found"))
    expect(HttpMethod.GET, "").andRespond(error(HttpStatus.NOT_FOUND, "404 Project Not Found"))

    assertFails(Message.GIT_PROVIDER_ACCESS_LOST) { provider.getBranchTip(repo, "main") }
  }

  @Test
  fun `a token that stopped working is lost access`() {
    expect(
      HttpMethod.GET,
      "/repository/commits/abc?stats=false",
    ).andRespond(error(HttpStatus.UNAUTHORIZED, "401 Unauthorized"))

    assertFails(Message.GIT_PROVIDER_ACCESS_LOST) { provider.getCommit(repo, "abc") }
  }

  @Test
  fun `a token that works and is not allowed to push fails with GitLab's reason`() {
    expect(HttpMethod.HEAD, "/repository/files/a.json?ref=target1").andRespond(withStatus(HttpStatus.NOT_FOUND))
    expect(HttpMethod.POST, "/repository/commits")
      .andRespond(error(HttpStatus.FORBIDDEN, "403 Forbidden - You are not allowed to push into this branch"))

    assertThatThrownBy { provider.pushCommit(repo, "tolgee/1/main", "target1", mapOf("a.json" to "{}"), "i18n", null) }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
        assertThat(it.detail).isEqualTo("403 Forbidden - You are not allowed to push into this branch")
      }
  }

  @Test
  fun `a failure without GitLab's message tells the status`() {
    expect(HttpMethod.GET, "/repository/commits/abc?stats=false")
      .andRespond(withStatus(HttpStatus.BAD_GATEWAY).contentType(MediaType.TEXT_HTML).body("<html>"))

    assertThatThrownBy { provider.getCommit(repo, "abc") }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
        assertThat(it.detail).isEqualTo("GitLab answered with status 502")
      }
  }

  @Test
  fun `reads the parents of a commit`() {
    expect(
      HttpMethod.GET,
      "/repository/commits/abc?stats=false",
    ).andRespond(json("""{"id":"abc","parent_ids":["p1"]}"""))

    assertThat(provider.getCommit(repo, "abc")).isEqualTo(GitCommitInfo("abc", listOf("p1")))
  }

  @Test
  fun `reads a file and tells a missing one`() {
    expect(HttpMethod.GET, "/repository/files/i18n%2Fen.json/raw?ref=abc")
      .andRespond(withSuccess("""{"hello":"Hi"}""", MediaType.TEXT_PLAIN))
    expect(HttpMethod.GET, "/repository/files/i18n%2Fde.json/raw?ref=abc")
      .andRespond(error(HttpStatus.NOT_FOUND, "404 File Not Found"))

    assertThat(provider.getFile(repo, "i18n/en.json", "abc")).isEqualTo("""{"hello":"Hi"}""")
    assertThat(provider.getFile(repo, "i18n/de.json", "abc")).isNull()
  }

  @Test
  fun `a path that would leave the repository is never asked for`() {
    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED) { provider.getFile(repo, "i18n/../../other", "abc") }
    server.verify()
  }

  @Test
  fun `a commit for a Tolgee branch starts from the parent and replaces the branch`() {
    expect(HttpMethod.HEAD, "/repository/files/i18n%2Fen.json?ref=target1").andRespond(lastCommit("c1"))
    expect(HttpMethod.HEAD, "/repository/files/i18n%2Fde.json?ref=target1").andRespond(withStatus(HttpStatus.NOT_FOUND))
    expect(HttpMethod.POST, "/repository/commits")
      .andExpect(
        content().json(
          """{
            "branch":"tolgee/1/main","commit_message":"i18n","start_sha":"target1","force":true,
            "actions":[
              {"action":"update","file_path":"i18n/en.json","content":"{}"},
              {"action":"create","file_path":"i18n/de.json","content":"{}"}
            ]
          }""",
          true,
        ),
      ).andRespond(json("""{"id":"new1","parent_ids":["target1"]}"""))

    val files = mapOf("i18n/en.json" to "{}", "i18n/de.json" to "{}")

    assertThat(
      provider.pushCommit(repo, "tolgee/1/main", "target1", files, "i18n", expectedTip = null),
    ).isEqualTo("new1")
    server.verify()
  }

  @Test
  fun `a Tolgee branch that someone moved is left alone`() {
    expect(HttpMethod.GET, "/repository/branches/tolgee%2F1%2Fmain").andRespond(json("""{"commit":{"id":"theirs"}}"""))

    val pushed = provider.pushCommit(repo, "tolgee/1/main", "target1", mapOf("a.json" to "{}"), "i18n", "ours")

    assertThat(pushed).isNull()
    server.verify()
  }

  @Test
  fun `a commit onto a branch names the last version of the file it replaces`() {
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"tip1"}}"""))
    expect(HttpMethod.HEAD, "/repository/files/i18n%2Fen.json?ref=tip1").andRespond(lastCommit("c1"))
    expect(HttpMethod.POST, "/repository/commits")
      .andExpect(
        content().json(
          """{
            "branch":"main","commit_message":"i18n",
            "actions":[{"action":"update","file_path":"i18n/en.json","content":"{}","last_commit_id":"c1"}]
          }""",
          true,
        ),
      ).andRespond(json("""{"id":"new1","parent_ids":["tip1"]}"""))

    val pushed = provider.pushCommit(repo, "main", "tip1", mapOf("i18n/en.json" to "{}"), "i18n", "tip1")

    assertThat(pushed).isEqualTo("new1")
    server.verify()
  }

  @Test
  fun `a commit GitLab refuses because someone pushed in between changes nothing`() {
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"tip1"}}"""))
    expect(HttpMethod.HEAD, "/repository/files/i18n%2Fen.json?ref=tip1").andRespond(lastCommit("c1"))
    expect(HttpMethod.POST, "/repository/commits")
      .andRespond(error(HttpStatus.BAD_REQUEST, "The file has changed since you started editing it"))
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"theirs"}}"""))

    val pushed = provider.pushCommit(repo, "main", "tip1", mapOf("i18n/en.json" to "{}"), "i18n", "tip1")

    assertThat(pushed).isNull()
  }

  @Test
  fun `a commit GitLab refuses for another reason fails with GitLab's words`() {
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"tip1"}}"""))
    expect(HttpMethod.HEAD, "/repository/files/a.json?ref=tip1").andRespond(withStatus(HttpStatus.NOT_FOUND))
    expect(HttpMethod.POST, "/repository/commits")
      .andRespond(error(HttpStatus.BAD_REQUEST, "You are not allowed to push into this branch"))
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"tip1"}}"""))

    assertThatThrownBy { provider.pushCommit(repo, "main", "tip1", mapOf("a.json" to "{}"), "i18n", "tip1") }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
        assertThat(it.detail).isEqualTo("You are not allowed to push into this branch")
      }
  }

  @Test
  fun `finds, opens, changes and closes a merge request`() {
    expect(HttpMethod.GET, "/merge_requests?state=opened&source_branch=tolgee%2F1%2Fmain&target_branch=main")
      .andRespond(json("[]"))
    expect(HttpMethod.POST, "/merge_requests")
      .andExpect(
        content().json(
          """{"source_branch":"tolgee/1/main","target_branch":"main","title":"i18n","description":"2 keys"}""",
          true,
        ),
      ).andRespond(json("""{"iid":7,"web_url":"https://gitlab.example.com/tolgee/app/-/merge_requests/7"}"""))
    expect(
      HttpMethod.PUT,
      "/merge_requests/7",
    ).andExpect(content().json("""{"description":"3 keys"}""", true)).andRespond(json("{}"))
    expect(
      HttpMethod.PUT,
      "/merge_requests/7",
    ).andExpect(content().json("""{"state_event":"close"}""", true)).andRespond(json("{}"))

    assertThat(provider.findOpenPullRequest(repo, "tolgee/1/main", "main")).isNull()
    val opened = provider.openPullRequest(repo, "tolgee/1/main", "main", "i18n", "2 keys")
    provider.updatePullRequestBody(repo, 7, "3 keys")
    provider.closePullRequest(repo, 7)

    assertThat(opened).isEqualTo(GitPullRequest(7, "https://gitlab.example.com/tolgee/app/-/merge_requests/7"))
    server.verify()
  }

  @Test
  fun `a merge request whose address is not a web address is refused`() {
    expect(HttpMethod.POST, "/merge_requests")
      .andRespond(json("""{"iid":7,"web_url":"javascript:alert(1)"}"""))

    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED) {
      provider.openPullRequest(repo, "tolgee/1/main", "main", "i18n", "2 keys")
    }
  }

  @Test
  fun `comments on a merge request`() {
    expect(HttpMethod.POST, "/merge_requests/7/notes")
      .andExpect(content().json("""{"body":"Updates are paused"}""", true))
      .andRespond(json("""{"id":1}"""))

    provider.commentOnPullRequest(repo, 7, "Updates are paused")
    server.verify()
  }

  @Test
  fun `a merge request from a fork with a branch of the same name is not Tolgee's`() {
    expect(HttpMethod.GET, "/merge_requests?state=opened&source_branch=tolgee%2F1%2Fmain&target_branch=main")
      .andRespond(
        json(
          """[
            {"iid":9,"web_url":"https://gitlab.example.com/tolgee/app/-/merge_requests/9",
             "source_project_id":777,"target_project_id":501},
            {"iid":7,"web_url":"https://gitlab.example.com/tolgee/app/-/merge_requests/7",
             "source_project_id":501,"target_project_id":501}
          ]""",
        ),
      )

    assertThat(provider.findOpenPullRequest(repo, "tolgee/1/main", "main"))
      .isEqualTo(GitPullRequest(7, "https://gitlab.example.com/tolgee/app/-/merge_requests/7"))
  }

  @Test
  fun `a merge request tells what keeps it from being merged, the pipeline first`() {
    val answers =
      listOf(
        """{"detailed_merge_status":"mergeable","head_pipeline":null}""",
        """{"detailed_merge_status":"mergeable","head_pipeline":{"status":"running"}}""",
        """{"detailed_merge_status":"mergeable","head_pipeline":{"status":"failed"}}""",
        """{"detailed_merge_status":"not_approved","head_pipeline":{"status":"success"}}""",
        """{"detailed_merge_status":"conflict"}""",
        """{"detailed_merge_status":"need_rebase"}""",
        """{"detailed_merge_status":"discussions_not_resolved"}""",
        """{"merge_status":"can_be_merged"}""",
      )
    answers.forEach { expect(HttpMethod.GET, "/merge_requests/7").andRespond(json(it)) }

    val blockers = answers.map { provider.findMergeBlocker(repo, 7) }

    assertThat(blockers).containsExactly(
      null,
      GitMergeBlocker.CHECKS_RUNNING,
      GitMergeBlocker.CHECKS_FAILED,
      GitMergeBlocker.NEEDS_APPROVAL,
      GitMergeBlocker.CONFLICT,
      GitMergeBlocker.BEHIND,
      GitMergeBlocker.OTHER,
      null,
    )
  }

  @Test
  fun `merges a merge request only at the expected commit`() {
    expect(HttpMethod.PUT, "/merge_requests/7/merge")
      .andExpect(content().json("""{"sha":"head1"}""", true))
      .andRespond(json("""{"state":"merged"}"""))

    provider.mergePullRequest(repo, 7, "head1")

    server.verify()
  }

  @Test
  fun `an open merge request is approved when a person approved it`() {
    expect(
      HttpMethod.GET,
      "/merge_requests/7",
    ).andRespond(json("""{"state":"opened","merged_at":null,"closed_at":null}"""))
    expect(HttpMethod.GET, "/merge_requests/7/approvals")
      .andRespond(json("""{"approved":true,"approved_by":[{"user":{"username":"jane"}}]}"""))
    expect(HttpMethod.GET, "/repository/branches/tolgee%2F1%2Fmain").andRespond(json("""{"commit":{"id":"head1"}}"""))
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"base1"}}"""))

    val status = provider.getPullRequestStatus(repo, 7, "tolgee/1/main", "main")

    assertThat(status).isEqualTo(
      GitPullRequestStatus(GitPullRequestStatus.State.OPEN, null, null, approved = true, "head1", "base1"),
    )
  }

  @Test
  fun `approval rules that ask for nobody do not make a merge request approved`() {
    expect(HttpMethod.GET, "/merge_requests/7").andRespond(json("""{"state":"opened"}"""))
    expect(HttpMethod.GET, "/merge_requests/7/approvals").andRespond(json("""{"approved":true,"approved_by":[]}"""))
    expect(HttpMethod.GET, "/repository/branches/tolgee%2F1%2Fmain").andRespond(json("""{"commit":{"id":"head1"}}"""))
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"base1"}}"""))

    assertThat(provider.getPullRequestStatus(repo, 7, "tolgee/1/main", "main").approved).isFalse()
  }

  @Test
  fun `a merged merge request tells when, also after its branch is gone`() {
    expect(HttpMethod.GET, "/merge_requests/7")
      .andRespond(json("""{"state":"merged","merged_at":"2026-12-01T10:00:00.000Z","closed_at":null}"""))
    expect(
      HttpMethod.GET,
      "/repository/branches/tolgee%2F1%2Fmain",
    ).andRespond(error(HttpStatus.NOT_FOUND, "404 Branch Not Found"))
    expect(HttpMethod.GET, "/repository/branches/main").andRespond(json("""{"commit":{"id":"base1"}}"""))

    val status = provider.getPullRequestStatus(repo, 7, "tolgee/1/main", "main")

    assertThat(status).isEqualTo(
      GitPullRequestStatus(GitPullRequestStatus.State.MERGED, Date(1_796_119_200_000), null, false, null, "base1"),
    )
    server.verify()
  }

  @Test
  fun `the changed paths of a comparison hold both names of a renamed file`() {
    expect(
      HttpMethod.GET,
      "/repository/merge_base?refs%5B%5D=base1&refs%5B%5D=head1",
    ).andRespond(json("""{"id":"base1"}"""))
    expect(HttpMethod.GET, "/repository/compare?from=base1&to=head1").andRespond(
      json(
        """{"compare_timeout":false,"diffs":[
          {"old_path":"i18n/en.json","new_path":"i18n/en.json"},
          {"old_path":"a.md","new_path":"b.md"}
        ]}""",
      ),
    )

    assertThat(provider.compare(repo, "base1", "head1"))
      .isEqualTo(GitComparison(true, listOf("i18n/en.json", "a.md", "b.md")))
  }

  @Test
  fun `the changed paths are unknown when the base is not an ancestor or is gone`() {
    expect(
      HttpMethod.GET,
      "/repository/merge_base?refs%5B%5D=base1&refs%5B%5D=head1",
    ).andRespond(json("""{"id":"older"}"""))
    expect(HttpMethod.GET, "/repository/merge_base?refs%5B%5D=gone&refs%5B%5D=head1")
      .andRespond(error(HttpStatus.BAD_REQUEST, "Could not find ref: gone"))

    assertThat(provider.compare(repo, "base1", "head1")).isEqualTo(GitComparison(false, null))
    assertThat(provider.compare(repo, "gone", "head1")).isEqualTo(GitComparison(false, null))
  }

  @Test
  fun `a comparison GitLab cut short has no changed paths`() {
    expect(
      HttpMethod.GET,
      "/repository/merge_base?refs%5B%5D=base1&refs%5B%5D=head1",
    ).andRespond(json("""{"id":"base1"}"""))
    expect(
      HttpMethod.GET,
      "/repository/compare?from=base1&to=head1",
    ).andRespond(json("""{"compare_timeout":true,"diffs":[]}"""))

    assertThat(provider.compare(repo, "base1", "head1")).isEqualTo(GitComparison(true, null))
  }

  @Test
  fun `lists the files of a commit over more pages, without folders`() {
    val firstPage = (1..100).joinToString(",") { """{"type":"blob","path":"src/f$it.txt"}""" }
    expect(
      HttpMethod.GET,
      "/repository/tree?ref=abc&recursive=true&per_page=100&page=1",
    ).andRespond(json("[$firstPage]"))
    expect(HttpMethod.GET, "/repository/tree?ref=abc&recursive=true&per_page=100&page=2")
      .andRespond(json("""[{"type":"tree","path":"i18n"},{"type":"blob","path":"i18n/en.json"}]"""))

    val listed = provider.listFiles(repo, "abc")

    assertThat(listed.truncated).isFalse()
    assertThat(listed.paths).hasSize(101).contains("i18n/en.json").doesNotContain("i18n")
  }

  @Test
  fun `deleting a branch that is gone is fine`() {
    expect(HttpMethod.DELETE, "/repository/branches/tolgee%2F1%2Fmain").andRespond(withStatus(HttpStatus.NO_CONTENT))
    expect(
      HttpMethod.DELETE,
      "/repository/branches/tolgee%2F1%2Fmain",
    ).andRespond(error(HttpStatus.NOT_FOUND, "404 Branch Not Found"))

    provider.deleteBranchIfExists(repo, "tolgee/1/main")
    provider.deleteBranchIfExists(repo, "tolgee/1/main")

    server.verify()
  }

  @Test
  fun `a printed repository does not show its token`() {
    assertThat(repo.toString()).contains("gitlab.example.com").doesNotContain("glpat-secret")
  }

  private fun expect(
    method: HttpMethod,
    pathAndQuery: String,
  ) = expectApi(method, "/projects/501$pathAndQuery")

  private fun expectApi(
    method: HttpMethod,
    pathAndQuery: String,
  ): ResponseActions {
    return server.expect(
      RequestMatcher { request ->
        assertThat(request.method).isEqualTo(method)
        assertThat(request.uri.toString()).isEqualTo("https://gitlab.example.com/api/v4$pathAndQuery")
        assertThat(request.headers.getFirst("PRIVATE-TOKEN")).isEqualTo("glpat-secret")
      },
    )
  }

  private fun json(body: String) = withSuccess(body, MediaType.APPLICATION_JSON)

  private fun lastCommit(sha: String): ResponseCreator {
    val headers = HttpHeaders()
    headers.set("X-Gitlab-Last-Commit-Id", sha)
    return withStatus(HttpStatus.OK).headers(headers)
  }

  private fun error(
    status: HttpStatus,
    message: String,
  ) = withStatus(status).contentType(MediaType.APPLICATION_JSON).body("""{"message":"$message"}""")

  private fun assertFails(
    message: Message,
    block: () -> Unit,
  ) {
    assertThatThrownBy { block() }
      .isInstanceOfSatisfying(GitProviderException::class.java) { assertThat(it.messageCode).isEqualTo(message) }
  }
}
