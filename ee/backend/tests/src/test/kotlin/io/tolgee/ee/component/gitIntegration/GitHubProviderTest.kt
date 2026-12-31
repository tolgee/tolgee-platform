package io.tolgee.ee.component.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.RequestMatcher
import org.springframework.test.web.client.ResponseActions
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder
import tools.jackson.databind.json.JsonMapper
import java.net.URLDecoder
import java.time.Duration
import java.time.Instant
import java.util.Date

class GitHubProviderTest {
  private val restTemplate = RestTemplate()
  private val server = MockRestServiceServer.bindTo(restTemplate).build()
  private var now = Date(1_800_000_000_000)
  private val dateProvider = mock<CurrentDateProvider> { on { date } doAnswer { now } }
  private val properties =
    TolgeeProperties().apply {
      git.github.appId = "123456"
      git.github.appSlug = "tolgee-test"
      git.github.privateKey = RsaKeyTestUtil.pkcs1Pem(RsaKeyTestUtil.generate())
      git.github.clientId = "client-id"
      git.github.clientSecret = "client-secret"
    }
  private val http = GitHubHttp(restTemplate)
  private val auth = GitHubAppAuth(http, properties, dateProvider)
  private val provider = GitHubProvider(http, auth, properties)
  private val repo = GitRepositoryRef(77, "tolgee/app")
  private val oneCommitPerPage = mapOf("per_page" to "1")

  @Test
  fun `reads the tip of a branch with an installation token`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andExpect(header("Authorization", "Bearer installation-token"))
      .andExpect(header("Accept", "application/vnd.github+json"))
      .andRespond(json("""{"name":"main","commit":{"sha":"abc"}}"""))

    assertThat(provider.getBranchTip(repo, "main")).isEqualTo("abc")
    server.verify()
  }

  @Test
  fun `reads a branch whose name has a slash`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/release/2.4").andRespond(json("""{"commit":{"sha":"abc"}}"""))

    assertThat(provider.getBranchTip(repo, "release/2.4")).isEqualTo("abc")
  }

  @Test
  fun `a missing branch in a reachable repository is a missing branch`() {
    expectInstallationToken()
    expect(
      HttpMethod.GET,
      "/repos/tolgee/app/branches/nope",
    ).andRespond(error(HttpStatus.NOT_FOUND, "Branch not found"))
    expect(HttpMethod.GET, "/repos/tolgee/app").andRespond(json("""{"full_name":"tolgee/app"}"""))

    assertFails(Message.GIT_BRANCH_NOT_FOUND, "nope") { provider.getBranchTip(repo, "nope") }
  }

  @Test
  fun `lists the branches and says which are protected`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches", mapOf("per_page" to "100", "page" to "1"))
      .andRespond(json("""[{"name":"develop"},{"name":"main","protected":true}]"""))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andRespond(json("""{"name":"main","protected":true,"commit":{"sha":"abc"}}"""))

    assertThat(provider.listBranches(repo))
      .containsExactly(GitBranchInfo("develop", false), GitBranchInfo("main", true))
    assertThat(provider.isBranchProtected(repo, "main")).isTrue()
    server.verify()
  }

  @Test
  fun `reads a file as UTF-8 text and returns null when it is missing`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/i18n/cs.json", mapOf("ref" to "abc"))
      .andExpect(header("Accept", "application/vnd.github.raw+json"))
      .andRespond(withSuccess("""{"a":"Položky"}""".toByteArray(), MediaType.APPLICATION_OCTET_STREAM))
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/i18n/de.json", mapOf("ref" to "abc"))
      .andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    assertThat(provider.getFile(repo, "i18n/cs.json", "abc")).isEqualTo("""{"a":"Položky"}""")
    assertThat(provider.getFile(repo, "i18n/de.json", "abc")).isNull()
  }

  @Test
  fun `reads files in groups and leaves out the ones that do not exist`() {
    val paths = (1..51).map { "i18n/$it.json" }
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql")
      .andExpect(jsonPath("$.variables.owner").value("tolgee"))
      .andExpect(jsonPath("$.variables.name").value("app"))
      .andExpect(jsonPath("$.variables.ref").value("abc"))
      .andExpect(jsonPath("$.variables.file0").value("i18n/1.json"))
      .andExpect(jsonPath("$.variables.file49").value("i18n/50.json"))
      .andRespond(json(filesAnswer((1..50).map { blob("""{"a":"Položky $it"}""") }, missing = setOf(1))))
    expect(HttpMethod.POST, "/graphql")
      .andExpect(jsonPath("$.variables.file0").value("i18n/51.json"))
      .andRespond(json(filesAnswer(listOf(blob("{}")))))

    val files = provider.getFiles(repo, paths, "abc")

    assertThat(files).hasSize(50).doesNotContainKey("i18n/2.json")
    assertThat(files["i18n/50.json"]).isEqualTo("""{"a":"Položky 50"}""")
    assertThat(files["i18n/51.json"]).isEqualTo("{}")
    server.verify()
  }

  @Test
  fun `a file GitHub does not send as it is stored is read alone`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(
      json(
        filesAnswer(
          listOf(
            blob("cut", sha = gitSha("cut off")),
            """{"mode":33188,"object":{"oid":"1","text":null}}""",
            blob("{}"),
          ),
        ),
      ),
    )
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/a.json", mapOf("ref" to "abc"))
      .andRespond(withSuccess("cut off", MediaType.APPLICATION_OCTET_STREAM))
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/b.strings", mapOf("ref" to "abc"))
      .andRespond(withSuccess("\"a\" = \"Položky\";".toByteArray(Charsets.UTF_16), MediaType.APPLICATION_OCTET_STREAM))

    val files = provider.getFiles(repo, listOf("a.json", "b.strings", "c.json"), "abc")

    assertThat(files)
      .containsExactlyInAnyOrderEntriesOf(
        mapOf("a.json" to "cut off", "b.strings" to "\"a\" = \"Položky\";", "c.json" to "{}"),
      )
    server.verify()
  }

  @Test
  fun `the content of a linked file is read and not the path the link holds`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(json(filesAnswer(listOf(blob("[shared]/en.json", mode = 40960)))))
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/i18n/en.json", mapOf("ref" to "abc"))
      .andRespond(withSuccess("{}", MediaType.APPLICATION_OCTET_STREAM))

    assertThat(provider.getFiles(repo, listOf("i18n/en.json"), "abc")).isEqualTo(mapOf("i18n/en.json" to "{}"))
    server.verify()
  }

  @Test
  fun `an empty file exists`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(json(filesAnswer(listOf(blob("")))))
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/en.json", mapOf("ref" to "abc"))
      .andRespond(withSuccess(ByteArray(0), MediaType.APPLICATION_OCTET_STREAM))

    assertThat(provider.getFiles(repo, listOf("en.json"), "abc")).isEqualTo(mapOf("en.json" to ""))
    assertThat(provider.getFile(repo, "en.json", "abc")).isEqualTo("")
    server.verify()
  }

  @Test
  fun `a file GitHub knows and does not give is not taken for a missing one`() {
    expectInstallationToken()
    expect(
      HttpMethod.POST,
      "/graphql",
    ).andRespond(json(filesAnswer(listOf("""{"mode":33188,"object":{"oid":"1","text":null}}"""))))
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/en.json", mapOf("ref" to "abc"))
      .andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    assertFails(Message.GIT_REPOSITORY_FILE_INVALID, "en.json") { provider.getFiles(repo, listOf("en.json"), "abc") }
  }

  @Test
  fun `a file GitHub does not call missing is read alone`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(json(filesAnswer(listOf("null", blob("{}")))))
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/a.json", mapOf("ref" to "abc"))
      .andRespond(withSuccess("""{"only":"in Git"}""", MediaType.APPLICATION_OCTET_STREAM))

    assertThat(provider.getFiles(repo, listOf("a.json", "b.json"), "abc"))
      .isEqualTo(mapOf("a.json" to """{"only":"in Git"}""", "b.json" to "{}"))
    server.verify()
  }

  @Test
  fun `a group that fails is read file by file`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql")
      .andRespond(
        json("""{"data":{"repository":{"object":{"file0":null}}},"errors":[{"message":"Something went wrong"}]}"""),
      )
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/a.json", mapOf("ref" to "abc"))
      .andRespond(withSuccess("{}", MediaType.APPLICATION_OCTET_STREAM))

    assertThat(provider.getFiles(repo, listOf("a.json"), "abc")).isEqualTo(mapOf("a.json" to "{}"))
    server.verify()
  }

  @Test
  fun `reads a file that starts with a UTF-16 byte order mark`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/en.lproj/Localizable.strings", mapOf("ref" to "abc"))
      .andRespond(withSuccess("\"a\" = \"Položky\";".toByteArray(Charsets.UTF_16), MediaType.APPLICATION_OCTET_STREAM))

    assertThat(provider.getFile(repo, "en.lproj/Localizable.strings", "abc")).isEqualTo("\"a\" = \"Položky\";")
  }

  @Test
  fun `refuses a file that is not UTF-8`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/contents/i18n/cs.json", mapOf("ref" to "abc"))
      .andRespond(
        withSuccess("""{"a":"café"}""".toByteArray(Charsets.ISO_8859_1), MediaType.APPLICATION_OCTET_STREAM),
      )

    assertFails(Message.GIT_REPOSITORY_FILE_INVALID, "i18n/cs.json") { provider.getFile(repo, "i18n/cs.json", "abc") }
  }

  @Test
  fun `a reached rate limit is a failed request and not lost access`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andRespond(error(HttpStatus.FORBIDDEN, "API rate limit exceeded").header("x-ratelimit-remaining", "0"))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/develop")
      .andRespond(error(HttpStatus.FORBIDDEN, "You have exceeded a secondary rate limit").header("retry-after", "60"))

    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED, "API rate limit exceeded") { provider.getBranchTip(repo, "main") }
    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED, "You have exceeded a secondary rate limit") {
      provider.getBranchTip(repo, "develop")
    }
  }

  @Test
  fun `closes a pull request`() {
    expectInstallationToken()
    expect(HttpMethod.PATCH, "/repos/tolgee/app/pulls/7")
      .andExpect(content().json("""{"state":"closed"}"""))
      .andRespond(json("""{"number":7,"html_url":"https://github.com/tolgee/app/pull/7"}"""))

    provider.closePullRequest(repo, 7)
    server.verify()
  }

  @Test
  fun `comments on a pull request`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/repos/tolgee/app/issues/7/comments")
      .andExpect(content().json("""{"body":"Updates are paused"}"""))
      .andRespond(json("""{"id":1}"""))

    assertThat(provider.commentOnPullRequest(repo, 7, "Updates are paused")).isEqualTo(1)
    server.verify()
  }

  @Test
  fun `updates a comment and tells when it is gone`() {
    expectInstallationToken()
    expect(HttpMethod.PATCH, "/repos/tolgee/app/issues/comments/5000000000")
      .andExpect(content().json("""{"body":"Not paused"}"""))
      .andRespond(json("""{"id":5000000000}"""))
    expect(HttpMethod.PATCH, "/repos/tolgee/app/issues/comments/2").andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    assertThat(provider.updateComment(repo, 7, 5_000_000_000, "Not paused")).isTrue()
    assertThat(provider.updateComment(repo, 7, 2, "Not paused")).isFalse()
    server.verify()
  }

  @Test
  fun `finds the tip of a branch and returns null when it is missing`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/tolgee/1/main")
      .andRespond(json("""{"commit":{"sha":"abc"}}"""))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/gone")
      .andRespond(error(HttpStatus.NOT_FOUND, "Branch not found"))

    assertThat(provider.findBranchTip(repo, "tolgee/1/main")).isEqualTo("abc")
    assertThat(provider.findBranchTip(repo, "gone")).isNull()
    server.verify()
  }

  @Test
  fun `reads the parents of a commit`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/git/commits/abc")
      .andRespond(json("""{"sha":"abc","tree":{"sha":"tree1"},"parents":[{"sha":"parent1"}]}"""))
    expect(HttpMethod.GET, "/repos/tolgee/app/git/commits/root")
      .andRespond(json("""{"sha":"root","tree":{"sha":"tree0"},"parents":[]}"""))

    assertThat(provider.getCommit(repo, "abc")).isEqualTo(GitCommitInfo("abc", listOf("parent1")))
    assertThat(provider.getCommit(repo, "root")).isEqualTo(GitCommitInfo("root", emptyList()))
  }

  @Test
  fun `a merge commit lists both parents`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/git/commits/merge")
      .andRespond(json("""{"sha":"merge","tree":{"sha":"tree2"},"parents":[{"sha":"ours"},{"sha":"theirs"}]}"""))

    assertThat(provider.getCommit(repo, "merge").parentShas).containsExactly("ours", "theirs")
  }

  @Test
  fun `reads the status of a pull request in one request`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql")
      .andExpect(jsonPath("$.variables.owner").value("tolgee"))
      .andExpect(jsonPath("$.variables.name").value("app"))
      .andExpect(jsonPath("$.variables.number").value(12))
      .andExpect(jsonPath("$.variables.head").value("refs/heads/tolgee/5/main"))
      .andExpect(jsonPath("$.variables.base").value("refs/heads/main"))
      .andRespond(
        json(
          statusAnswer(
            pullRequest =
              """{"state":"OPEN","mergedAt":null,"closedAt":null,
                "latestOpinionatedReviews":{"nodes":[
                  {"state":"CHANGES_REQUESTED","authorAssociation":"MEMBER"},
                  {"state":"APPROVED","authorAssociation":"COLLABORATOR"}]}}""",
            head = """{"target":{"oid":"head1"}}""",
          ),
        ),
      )

    val status = provider.getPullRequestStatus(repo, 12, "tolgee/5/main", "main")

    assertThat(status).isEqualTo(
      GitPullRequestStatus(GitPullRequestStatus.State.OPEN, null, null, true, "head1", "base1"),
    )
    server.verify()
  }

  @Test
  fun `a dismissed approval does not count and a missing head gives no tip`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(
      json(
        statusAnswer(
          pullRequest =
            """{"state":"OPEN","mergedAt":null,"closedAt":null,
              "latestOpinionatedReviews":{"nodes":[{"state":"DISMISSED","authorAssociation":"MEMBER"}]}}""",
          head = "null",
        ),
      ),
    )

    val status = provider.getPullRequestStatus(repo, 12, "tolgee/5/main", "main")

    assertThat(status.approved).isFalse()
    assertThat(status.headTip).isNull()
  }

  @Test
  fun `an approval from a stranger to the repository does not count`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(
      json(
        statusAnswer(
          pullRequest =
            """{"state":"OPEN","mergedAt":null,"closedAt":null,
              "latestOpinionatedReviews":{"nodes":[
                {"state":"APPROVED","authorAssociation":"NONE"},
                {"state":"APPROVED","authorAssociation":"CONTRIBUTOR"}]}}""",
          head = """{"target":{"oid":"head1"}}""",
        ),
      ),
    )

    assertThat(provider.getPullRequestStatus(repo, 12, "tolgee/5/main", "main").approved).isFalse()
  }

  @Test
  fun `a merged pull request gives its merge time`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(
      json(
        statusAnswer(
          pullRequest =
            """{"state":"MERGED","mergedAt":"2027-01-15T10:00:00Z","closedAt":"2027-01-15T10:00:00Z",
              "latestOpinionatedReviews":{"nodes":[]}}""",
          head = "null",
        ),
      ),
    )

    val status = provider.getPullRequestStatus(repo, 12, "tolgee/5/main", "main")

    assertThat(status.state).isEqualTo(GitPullRequestStatus.State.MERGED)
    assertThat(status.mergedAt).isEqualTo(Date.from(Instant.parse("2027-01-15T10:00:00Z")))
    assertThat(status.closedAt).isEqualTo(status.mergedAt)
  }

  @Test
  fun `a pull request GitHub does not know is a failed request`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(
      json(
        """{"data":{"repository":{"pullRequest":null}},"errors":[{"message":"Could not resolve to a PullRequest"}]}""",
      ),
    )

    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED, "Could not resolve to a PullRequest") {
      provider.getPullRequestStatus(repo, 99, "tolgee/5/main", "main")
    }
  }

  @Test
  fun `a missing target branch is a missing branch`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(
      json(
        """{"data":{"repository":{"pullRequest":{"state":"OPEN","mergedAt":null,"closedAt":null,
          "latestOpinionatedReviews":{"nodes":[]}},"head":{"target":{"oid":"head1"}},"base":null}}}""",
      ),
    )

    assertFails(Message.GIT_BRANCH_NOT_FOUND, "main") {
      provider.getPullRequestStatus(repo, 12, "tolgee/5/main", "main")
    }
  }

  @Test
  fun `moves a branch only from the tip it expects`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/graphql").andRespond(json("""{"data":{"repository":{"id":"R_1"}}}"""))
    expect(HttpMethod.POST, "/graphql")
      .andExpect(jsonPath("$.variables.input.repositoryId").value("R_1"))
      .andExpect(jsonPath("$.variables.input.refUpdates[0].name").value("refs/heads/tolgee/5/main"))
      .andExpect(jsonPath("$.variables.input.refUpdates[0].beforeOid").value("ours"))
      .andExpect(jsonPath("$.variables.input.refUpdates[0].afterOid").value("new"))
      .andExpect(jsonPath("$.variables.input.refUpdates[0].force").value(true))
      .andRespond(json("""{"data":{"updateRefs":{"clientMutationId":null}}}"""))

    assertThat(provider.moveBranchFrom(repo, "tolgee/5/main", "ours", "new")).isTrue()
    server.verify()
  }

  @Test
  fun `a refused move is a moved branch only when the tip is another one`() {
    expectInstallationToken()
    val refused = """{"errors":[{"message":"Something went wrong"}]}"""
    expect(HttpMethod.POST, "/graphql").andRespond(json("""{"data":{"repository":{"id":"R_1"}}}"""))
    expect(HttpMethod.POST, "/graphql").andRespond(json(refused))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/tolgee/5/main")
      .andRespond(json("""{"commit":{"sha":"theirs"}}"""))
    expect(HttpMethod.POST, "/graphql").andRespond(json("""{"data":{"repository":{"id":"R_1"}}}"""))
    expect(HttpMethod.POST, "/graphql").andRespond(json(refused))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/tolgee/5/main")
      .andRespond(json("""{"commit":{"sha":"ours"}}"""))

    assertThat(provider.moveBranchFrom(repo, "tolgee/5/main", "ours", "new")).isFalse()
    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED, "Something went wrong") {
      provider.moveBranchFrom(repo, "tolgee/5/main", "ours", "new")
    }
  }

  @Test
  fun `compare tells an ancestor and lists the changed paths`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/compare/old...new", oneCommitPerPage)
      .andRespond(json("""{"status":"ahead","files":[{"filename":"i18n/en.json"},{"filename":"README.md"}]}"""))

    assertThat(provider.compare(repo, "old", "new"))
      .isEqualTo(GitComparison(true, listOf("i18n/en.json", "README.md")))
  }

  @Test
  fun `compare lists a renamed file under both of its paths`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/compare/old...new", oneCommitPerPage)
      .andRespond(
        json("""{"status":"ahead","files":[{"filename":"locales/en.json","previous_filename":"i18n/en.json"}]}"""),
      )

    assertThat(provider.compare(repo, "old", "new"))
      .isEqualTo(GitComparison(true, listOf("locales/en.json", "i18n/en.json")))
  }

  @Test
  fun `the changed paths are unknown when the base is not an ancestor`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/compare/a...b", oneCommitPerPage)
      .andRespond(json("""{"status":"diverged","files":[{"filename":"README.md"}]}"""))
    expect(HttpMethod.GET, "/repos/tolgee/app/compare/gone...b", oneCommitPerPage)
      .andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    assertThat(provider.compare(repo, "a", "b")).isEqualTo(GitComparison(false, null))
    assertThat(provider.compare(repo, "gone", "b")).isEqualTo(GitComparison(false, null))
  }

  @Test
  fun `compare with 300 files does not know the paths`() {
    expectInstallationToken()
    val files = (1..300).joinToString(",") { """{"filename":"file$it"}""" }
    expect(HttpMethod.GET, "/repos/tolgee/app/compare/old...new", oneCommitPerPage)
      .andRespond(json("""{"status":"identical","files":[$files]}"""))

    val comparison = provider.compare(repo, "old", "new")

    assertThat(comparison.baseIsAncestor).isTrue()
    assertThat(comparison.changedPaths).isNull()
  }

  @Test
  fun `lists the files of a commit, without the folders`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/git/trees/abc", mapOf("recursive" to "1"))
      .andRespond(
        json(
          """{"truncated":false,"tree":[{"path":"i18n","type":"tree"},{"path":"i18n/en.json","type":"blob"},
            {"path":"README.md","type":"blob"}]}""",
        ),
      )

    assertThat(provider.listFiles(repo, "abc")).isEqualTo(GitFileList(listOf("i18n/en.json", "README.md"), false))
  }

  @Test
  fun `tells when GitHub cut the list of files`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/git/trees/abc", mapOf("recursive" to "1"))
      .andRespond(json("""{"truncated":true,"tree":[{"path":"a.json","type":"blob"}]}"""))

    assertThat(provider.listFiles(repo, "abc").truncated).isTrue()
  }

  @Test
  fun `deletes a branch and takes a missing one as done`() {
    expectInstallationToken()
    expect(
      HttpMethod.DELETE,
      "/repos/tolgee/app/git/refs/heads/tolgee/5/main",
    ).andRespond(withStatus(HttpStatus.NO_CONTENT))
    expect(HttpMethod.DELETE, "/repos/tolgee/app/git/refs/heads/gone")
      .andRespond(error(HttpStatus.UNPROCESSABLE_ENTITY, "Reference does not exist"))
    expect(HttpMethod.DELETE, "/repos/tolgee/app/git/refs/heads/gone-too")
      .andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    provider.deleteBranchIfExists(repo, "tolgee/5/main")
    provider.deleteBranchIfExists(repo, "gone")
    provider.deleteBranchIfExists(repo, "gone-too")

    server.verify()
  }

  @Test
  fun `a repository that cannot be reached is lost access`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andRespond(error(HttpStatus.NOT_FOUND, "Branch not found"))
    expect(HttpMethod.GET, "/repos/tolgee/app")
      .andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    assertFails(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found") { provider.getBranchTip(repo, "main") }
  }

  @Test
  fun `a redirect of a renamed repository is a failed request`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andRespond(error(HttpStatus.MOVED_PERMANENTLY, "Moved Permanently"))

    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED, "Moved Permanently") { provider.getBranchTip(repo, "main") }
  }

  @Test
  fun `commits files with one tree request and one parent`() {
    expectInstallationToken()
    expect(
      HttpMethod.GET,
      "/repos/tolgee/app/git/commits/parent-sha",
    ).andRespond(json("""{"tree":{"sha":"base-tree"}}"""))
    expect(HttpMethod.POST, "/repos/tolgee/app/git/trees")
      .andExpect(jsonPath("$.base_tree").value("base-tree"))
      .andExpect(jsonPath("$.tree.length()").value(2))
      .andExpect(jsonPath("$.tree[0].path").value("i18n/en.json"))
      .andExpect(jsonPath("$.tree[0].mode").value("100644"))
      .andExpect(jsonPath("$.tree[0].type").value("blob"))
      .andExpect(jsonPath("$.tree[0].content").value("""{"a":"A"}"""))
      .andRespond(json("""{"sha":"new-tree"}"""))
    expect(HttpMethod.POST, "/repos/tolgee/app/git/commits")
      .andExpect(jsonPath("$.message").value("i18n: update translations"))
      .andExpect(jsonPath("$.tree").value("new-tree"))
      .andExpect(jsonPath("$.parents.length()").value(1))
      .andExpect(jsonPath("$.parents[0]").value("parent-sha"))
      .andRespond(json("""{"sha":"new-commit"}"""))

    val files = linkedMapOf("i18n/en.json" to """{"a":"A"}""", "i18n/cs.json" to """{"a":"Á"}""")
    assertThat(provider.commitFiles(repo, "parent-sha", files, "i18n: update translations")).isEqualTo("new-commit")
    server.verify()
  }

  @Test
  fun `creates a branch`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/repos/tolgee/app/git/refs")
      .andExpect(jsonPath("$.ref").value("refs/heads/tolgee/1/main"))
      .andExpect(jsonPath("$.sha").value("abc"))
      .andRespond(json("""{"ref":"refs/heads/tolgee/1/main"}"""))

    provider.setBranch(repo, "tolgee/1/main", "abc")
    server.verify()
  }

  @Test
  fun `moves a branch that already exists by force`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/repos/tolgee/app/git/refs")
      .andRespond(error(HttpStatus.UNPROCESSABLE_ENTITY, "Reference already exists"))
    expect(HttpMethod.PATCH, "/repos/tolgee/app/git/refs/heads/tolgee/1/main")
      .andExpect(jsonPath("$.sha").value("abc"))
      .andExpect(jsonPath("$.force").value(true))
      .andRespond(json("""{"ref":"refs/heads/tolgee/1/main"}"""))

    provider.setBranch(repo, "tolgee/1/main", "abc")
    server.verify()
  }

  @Test
  fun `finds the open pull request of a branch`() {
    expectInstallationToken()
    val query = mapOf("head" to "tolgee:tolgee/1/main", "base" to "main", "state" to "open", "per_page" to "1")
    expect(HttpMethod.GET, "/repos/tolgee/app/pulls", query)
      .andRespond(json("""[{"number":7,"html_url":"https://github.com/tolgee/app/pull/7"}]"""))
    expect(HttpMethod.GET, "/repos/tolgee/app/pulls", query).andRespond(json("[]"))

    assertThat(provider.findOpenPullRequest(repo, "tolgee/1/main", "main"))
      .isEqualTo(GitPullRequest(7, "https://github.com/tolgee/app/pull/7"))
    assertThat(provider.findOpenPullRequest(repo, "tolgee/1/main", "main")).isNull()
  }

  @Test
  fun `finds the open pull request of a branch with a plus sign`() {
    expectInstallationToken()
    val query =
      mapOf(
        "head" to "tolgee:tolgee/1/release+web",
        "base" to "release+web",
        "state" to "open",
        "per_page" to "1",
      )
    expect(HttpMethod.GET, "/repos/tolgee/app/pulls", query)
      .andRespond(json("""[{"number":7,"html_url":"https://github.com/tolgee/app/pull/7"}]"""))

    assertThat(provider.findOpenPullRequest(repo, "tolgee/1/release+web", "release+web"))
      .isEqualTo(GitPullRequest(7, "https://github.com/tolgee/app/pull/7"))
  }

  @Test
  fun `opens a pull request and updates its description`() {
    expectInstallationToken()
    expect(HttpMethod.POST, "/repos/tolgee/app/pulls")
      .andExpect(jsonPath("$.title").value("i18n: update translations"))
      .andExpect(jsonPath("$.head").value("tolgee/1/main"))
      .andExpect(jsonPath("$.base").value("main"))
      .andExpect(jsonPath("$.body").value("what changed"))
      .andRespond(json("""{"number":8,"html_url":"https://github.com/tolgee/app/pull/8"}"""))
    expect(HttpMethod.PATCH, "/repos/tolgee/app/pulls/8")
      .andExpect(jsonPath("$.body").value("new text"))
      .andRespond(json("""{"number":8}"""))

    assertThat(provider.openPullRequest(repo, "tolgee/1/main", "main", "i18n: update translations", "what changed"))
      .isEqualTo(GitPullRequest(8, "https://github.com/tolgee/app/pull/8"))
    provider.updatePullRequestBody(repo, 8, "new text")
    server.verify()
  }

  @Test
  fun `a pull request GitHub calls clean can be merged, and a conflict or a moved target say so`() {
    expectInstallationToken()
    listOf("clean", "dirty", "behind").forEach { state ->
      expect(HttpMethod.GET, "/repos/tolgee/app/pulls/8").andRespond(json("""{"mergeable_state":"$state"}"""))
    }

    assertThat(provider.findMergeBlocker(repo, 8)).isNull()
    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.CONFLICT)
    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.BEHIND)
  }

  @Test
  fun `a state GitHub has not worked out yet is asked for once more`() {
    expectInstallationToken()
    provider.mergeableStateWait = Duration.ZERO
    listOf("unknown", "clean", "unknown", "unknown").forEach { state ->
      expect(HttpMethod.GET, "/repos/tolgee/app/pulls/8").andRespond(json("""{"mergeable_state":"$state"}"""))
    }

    assertThat(provider.findMergeBlocker(repo, 8)).isNull()
    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.CHECKS_RUNNING)
    server.verify()
  }

  @Test
  fun `a blocked pull request tells whether checks run, checks failed or an approval is missing`() {
    expectInstallationToken()
    val answers =
      listOf(
        """{"reviewDecision":null,"commits":{"nodes":[{"commit":{"statusCheckRollup":{"state":"PENDING"}}}]}}""",
        """{"reviewDecision":"REVIEW_REQUIRED","commits":{"nodes":[{"commit":{"statusCheckRollup":{"state":"FAILURE"}}}]}}""",
        """{"reviewDecision":"REVIEW_REQUIRED","commits":{"nodes":[{"commit":{"statusCheckRollup":null}}]}}""",
        """{"reviewDecision":null,"commits":{"nodes":[{"commit":{"statusCheckRollup":{"state":"SUCCESS"}}}]}}""",
      )
    answers.forEach { pullRequest ->
      expect(HttpMethod.GET, "/repos/tolgee/app/pulls/8").andRespond(json("""{"mergeable_state":"blocked"}"""))
      expect(HttpMethod.POST, "/graphql")
        .andRespond(json("""{"data":{"repository":{"pullRequest":$pullRequest}}}"""))
    }

    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.CHECKS_RUNNING)
    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.CHECKS_FAILED)
    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.NEEDS_APPROVAL)
    assertThat(provider.findMergeBlocker(repo, 8)).isEqualTo(GitMergeBlocker.OTHER)
  }

  @Test
  fun `merges with the first way the repository allows, only at the expected commit`() {
    expectInstallationToken()
    expect(HttpMethod.PUT, "/repos/tolgee/app/pulls/8/merge")
      .andExpect(jsonPath("$.merge_method").value("squash"))
      .andExpect(jsonPath("$.sha").value("head1"))
      .andRespond(error(HttpStatus.METHOD_NOT_ALLOWED, "Squash merges are not allowed on this repository."))
    expect(HttpMethod.PUT, "/repos/tolgee/app/pulls/8/merge")
      .andExpect(jsonPath("$.merge_method").value("merge"))
      .andRespond(json("""{"merged":true}"""))

    provider.mergePullRequest(repo, 8, "head1")

    server.verify()
  }

  @Test
  fun `a merge GitHub refuses fails with GitHub's words and tries no other way`() {
    expectInstallationToken()
    expect(HttpMethod.PUT, "/repos/tolgee/app/pulls/8/merge")
      .andRespond(error(HttpStatus.METHOD_NOT_ALLOWED, "Pull Request is not mergeable"))

    assertFails(Message.GIT_PROVIDER_REQUEST_FAILED, "Pull Request is not mergeable") {
      provider.mergePullRequest(repo, 8, "head1")
    }
    server.verify()
  }

  @Test
  fun `asks for an installation token once and again after it expires`() {
    expectInstallationToken(expiresAt = "2027-01-15T09:00:00Z")
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main").andRespond(json("""{"commit":{"sha":"a"}}"""))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main").andRespond(json("""{"commit":{"sha":"b"}}"""))
    expectInstallationToken(token = "second-token")
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andExpect(header("Authorization", "Bearer second-token"))
      .andRespond(json("""{"commit":{"sha":"c"}}"""))

    now = Date.from(Instant.parse("2027-01-15T08:00:00Z"))
    provider.getBranchTip(repo, "main")
    provider.getBranchTip(repo, "main")
    now = Date.from(Instant.parse("2027-01-15T08:59:30Z"))
    assertThat(provider.getBranchTip(repo, "main")).isEqualTo("c")
    server.verify()
  }

  @Test
  fun `lost access is reported as such`() {
    expectInstallationToken()
    expect(
      HttpMethod.GET,
      "/repos/tolgee/app/branches/main",
    ).andRespond(error(HttpStatus.UNAUTHORIZED, "Bad credentials"))
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andRespond(error(HttpStatus.FORBIDDEN, "Resource not accessible by integration"))

    assertFails(Message.GIT_PROVIDER_ACCESS_LOST, "Bad credentials") { provider.getBranchTip(repo, "main") }
    assertFails(Message.GIT_PROVIDER_ACCESS_LOST, "Resource not accessible by integration") {
      provider.getBranchTip(repo, "main")
    }
  }

  @Test
  fun `a removed installation is reported as lost access`() {
    expect(HttpMethod.POST, "/app/installations/77/access_tokens").andRespond(error(HttpStatus.NOT_FOUND, "Not Found"))

    assertFails(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found") { provider.getBranchTip(repo, "main") }
  }

  @Test
  fun `any other failure carries GitHub's message and no secret`() {
    expectInstallationToken()
    expect(HttpMethod.GET, "/repos/tolgee/app/branches/main")
      .andRespond(error(HttpStatus.INTERNAL_SERVER_ERROR, "Server Error"))

    assertThatThrownBy { provider.getBranchTip(repo, "main") }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
        assertThat(it.detail).isEqualTo("Server Error")
        assertThat(it.toString() + it.detail + it.cause).doesNotContain("installation-token")
      }
  }

  @Test
  fun `exchanges the code for a user token`() {
    server
      .expect { assertThat(it.uri.toString()).isEqualTo("https://github.com/login/oauth/access_token") }
      .andExpect { assertThat(it.method).isEqualTo(HttpMethod.POST) }
      .andExpect(header("Accept", "application/json"))
      .andExpect(jsonPath("$.client_id").value("client-id"))
      .andExpect(jsonPath("$.client_secret").value("client-secret"))
      .andExpect(jsonPath("$.code").value("the-code"))
      .andRespond(json("""{"access_token":"user-token","token_type":"bearer"}"""))

    assertThat(provider.exchangeCode("the-code")).isEqualTo("user-token")
  }

  @Test
  fun `a refused code fails without repeating the code or the secret`() {
    server
      .expect { assertThat(it.uri.toString()).isEqualTo("https://github.com/login/oauth/access_token") }
      .andRespond(
        json("""{"error":"bad_verification_code","error_description":"The code passed is incorrect or expired."}"""),
      )

    assertThatThrownBy { provider.exchangeCode("the-code") }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
        assertThat(it.detail).isEqualTo("The code passed is incorrect or expired.")
        assertThat(it.toString() + it.detail + it.cause).doesNotContain("the-code").doesNotContain("client-secret")
      }
  }

  @Test
  fun `lists only the repositories the user can push to, across installations`() {
    expect(HttpMethod.GET, "/user/installations", mapOf("per_page" to "100", "page" to "1"))
      .andExpect(header("Authorization", "Bearer user-token"))
      .andRespond(json("""{"installations":[{"id":77},{"id":78}]}"""))
    expect(HttpMethod.GET, "/user/installations/77/repositories", mapOf("per_page" to "100", "page" to "1"))
      .andExpect(header("Authorization", "Bearer user-token"))
      .andRespond(
        json(
          """{"repositories":[
            {"id":1,"full_name":"tolgee/app","default_branch":"main","permissions":{"push":true}},
            {"id":2,"full_name":"tolgee/docs","default_branch":"main","permissions":{"push":false}}]}""",
        ),
      )
    expect(HttpMethod.GET, "/user/installations/78/repositories", mapOf("per_page" to "100", "page" to "1"))
      .andRespond(
        json(
          """{"repositories":[{"id":3,"full_name":"me/site","default_branch":"trunk","permissions":{"push":true}}]}""",
        ),
      )

    assertThat(provider.listPushableRepositories("user-token"))
      .containsExactly(GitHubRepository(1, "tolgee/app", 77, "main"), GitHubRepository(3, "me/site", 78, "trunk"))
    server.verify()
  }

  @Test
  fun `reads further pages of repositories and stops at 500`() {
    expect(HttpMethod.GET, "/user/installations", mapOf("per_page" to "100", "page" to "1"))
      .andRespond(json("""{"installations":[{"id":77}]}"""))
    (1..5).forEach { page ->
      expect(HttpMethod.GET, "/user/installations/77/repositories", mapOf("per_page" to "100", "page" to "$page"))
        .andRespond(json(repositoriesPage(page)))
    }

    assertThat(provider.listPushableRepositories("user-token")).hasSize(500)
    server.verify()
  }

  private fun repositoriesPage(page: Int): String {
    val repositories =
      (1..100).joinToString(",") {
        val id = (page - 1) * 100 + it
        """{"id":$id,"full_name":"tolgee/r$id","default_branch":"main","permissions":{"push":true}}"""
      }
    return """{"repositories":[$repositories]}"""
  }

  private fun expectInstallationToken(
    token: String = "installation-token",
    expiresAt: String = "2099-01-01T00:00:00Z",
  ) {
    expect(HttpMethod.POST, "/app/installations/77/access_tokens")
      .andExpect { assertThat(it.headers.getFirst("Authorization")).startsWith("Bearer ey") }
      .andRespond(json("""{"token":"$token","expires_at":"$expiresAt"}"""))
  }

  private fun expect(
    method: HttpMethod,
    path: String,
    query: Map<String, String> = emptyMap(),
  ): ResponseActions {
    return server.expect(
      RequestMatcher { request ->
        assertThat(request.method).isEqualTo(method)
        assertThat(request.uri.host).isEqualTo("api.github.com")
        assertThat(request.uri.path).isEqualTo(path)
        val actualQuery =
          UriComponentsBuilder
            .fromUri(request.uri)
            .build()
            .queryParams
            .toSingleValueMap()
            .mapValues { URLDecoder.decode(it.value, Charsets.UTF_8) }
        assertThat(actualQuery).isEqualTo(query)
      },
    )
  }

  private fun json(body: String) = withSuccess(body, MediaType.APPLICATION_JSON)

  private fun blob(
    text: String,
    sha: String = gitSha(text),
    mode: Int = 33188,
  ) = JsonMapper().writeValueAsString(mapOf("mode" to mode, "object" to mapOf("oid" to sha, "text" to text)))

  private fun filesAnswer(
    files: List<String>,
    missing: Set<Int> = emptySet(),
  ): String {
    val fields =
      files.mapIndexed { index, file -> """"file$index":${file.takeUnless { index in missing }}""" }.joinToString(",")
    val errors = missing.joinToString(",") { """{"type":"NOT_FOUND","path":["repository","object","file$it"]}""" }
    return """{"data":{"repository":{"object":{$fields}}},"errors":[$errors]}"""
  }

  private fun statusAnswer(
    pullRequest: String,
    head: String,
  ): String {
    return """{"data":{"repository":{"pullRequest":$pullRequest,"head":$head,"base":{"target":{"oid":"base1"}}}}}"""
  }

  private fun error(
    status: HttpStatus,
    message: String,
  ) = withStatus(status).contentType(MediaType.APPLICATION_JSON).body("""{"message":"$message"}""")

  private fun assertFails(
    message: Message,
    detail: String,
    block: () -> Unit,
  ) {
    assertThatThrownBy { block() }
      .isInstanceOfSatisfying(GitProviderException::class.java) {
        assertThat(it.messageCode).isEqualTo(message)
        assertThat(it.detail).isEqualTo(detail)
      }
  }
}
