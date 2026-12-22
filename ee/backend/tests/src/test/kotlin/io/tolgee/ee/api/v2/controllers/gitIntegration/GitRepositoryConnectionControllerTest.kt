package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.SchedulingManager
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.ee.service.gitIntegration.GitRepositoryConnectionService
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.Project
import io.tolgee.model.enums.Scope
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.notifications.NotificationType
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.service.notification.NotificationService
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import jakarta.persistence.LockModeType
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions
import java.time.Duration
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@Import(InMemoryGitProviderConfiguration::class)
class GitRepositoryConnectionControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var connectionRepository: GitRepositoryConnectionRepository

  @Autowired
  private lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  private lateinit var provider: InMemoryGitProvider

  @Autowired
  private lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  private lateinit var connectionService: GitRepositoryConnectionService

  @Autowired
  private lateinit var notificationService: NotificationService

  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  private lateinit var changeListener: GitChangeListener

  lateinit var testData: GitIntegrationTestData

  private val appRepositoryId get() = testData.availableRepository.self.repositoryId
  private val webRepositoryId get() = testData.otherAvailableRepository.self.repositoryId

  private val existing get() = testData.connection.self
  private val existingBranch get() = testData.branchMapping.self
  private val pushUrl get() = "git-repositories/${existing.id}/branches/${existingBranch.id}/push"
  private val checkUrl = "git-repositories/check"
  private val headBranch get() = GitPushService.pushBranchName(testData.project.id, "main")
  private val previewUrl get() = "git-repositories/${existing.id}/branches/${existingBranch.id}/preview"

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    configureGitHubApp("set")
    provider.reset()
    provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "readme"))
    // A connected branch is due at once; the real checker must not push it behind the test's back.
    SchedulingManager.cancelAll()
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    configureGitHubApp(null)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `creates a connection for an available repository`() {
    var id = 0L
    create(repositoryId = webRepositoryId, gitBranch = "develop").andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ id = it.toLong() })
      node("provider").isEqualTo("GITHUB")
      node("repositoryFullName").isEqualTo("tolgee/web")
      node("format").isEqualTo("JSON")
      node("fileStructureTemplate").isEqualTo("locales/{languageTag}.json")
      node("structureDelimiter").isEqualTo(".")
      node("commitMessage").isEqualTo("chore: translations")
      node("branches").isArray.hasSize(1)
      node("branches[0].gitBranch").isEqualTo("develop")
      node("branches[0].tolgeeBranchName").isNull()
      node("branches[0].lastPushedAt").isNull()
      node("branches[0].pullRequestNumber").isNull()
      node("branches[0].lastError").isNull()
    }

    executeInNewTransaction(platformTransactionManager) {
      val connection = connectionRepository.findById(id).get()
      connection.provider.assert.isEqualTo(GitProvider.GITHUB)
      connection.installationId.assert.isEqualTo(GitIntegrationTestData.INSTALLATION_ID)
      connection.repositoryId.assert.isEqualTo(webRepositoryId)
      connection.supportArrays.assert.isTrue()
      connection.branches
        .single()
        .branch.assert
        .isNull()
    }
  }

  @Test
  fun `a user who never went to GitHub can connect a repository from the list`() {
    loginAsUser(testData.manager)
    performAuthPost(projectUrl("git-repositories"), request(repositoryId = webRepositoryId)).andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses a repository outside the organization's list`() {
    listOf(9999L, testData.foreignAvailableRepository.self.repositoryId).forEach {
      create(repositoryId = it).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
    }
    connectionRepository.findAllByProjectId(testData.project.id).assert.hasSize(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses a path that could leave its folder or has no language`() {
    listOf(
      "../x/{languageTag}.json",
      "i18n/../../{languageTag}.json",
      "/abs/{languageTag}.json",
      "a\\b/{languageTag}.json",
      "i18n/all.json",
      "cs/en.json",
      "i18n/{namespace}.json",
    ).forEach {
      create(path = it).andIsBadRequest.andHasErrorMessage(Message.GIT_FILE_PATH_INVALID)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `stores the pattern for the file of one language`() {
    create(repositoryId = webRepositoryId, path = "src/locales/cs.json").andIsOk.andAssertThatJson {
      node("fileStructureTemplate").isEqualTo("src/locales/{languageTag}.json")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `stores a file per language for a folder`() {
    create(repositoryId = webRepositoryId, path = "src/locales/").andIsOk.andAssertThatJson {
      node("fileStructureTemplate").isEqualTo("src/locales/{languageTag}.json")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses a format that cannot be pushed yet`() {
    create(format = "PO").andIsBadRequest.andHasErrorMessage(Message.GIT_FORMAT_NOT_SUPPORTED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connects Flutter ARB files`() {
    create(repositoryId = webRepositoryId, path = "lib/l10n/app_en.arb", format = "FLUTTER_ARB")
      .andIsOk
      .andAssertThatJson {
        node("format").isEqualTo("FLUTTER_ARB")
        node("path").isEqualTo("lib/l10n/app_en.arb")
        node("fileStructureTemplate").isEqualTo("lib/l10n/app_{snakeLanguageTag}.arb")
        node("structureDelimiter").isNull()
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a repository connected with commits gets its first commit after the quiet time`() {
    val now = Date()
    setForcedDate(now)
    performProjectAuthPost("git-repositories", request(repositoryId = webRepositoryId) + ("pushMethod" to "COMMIT"))
      .andIsOk
      .andAssertThatJson {
        node("branches[0].pushMethod").isEqualTo("COMMIT")
        node("branches[0].hasPendingChanges").isEqualTo(true)
        node("branches[0].nextPushAt").isEqualTo(now.time + Duration.ofMinutes(15).toMillis())
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a failing push by hand alerts the others who manage Git, not the person who clicked`() {
    provider.unreachableRepositories.add("tolgee/app")

    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("lastError").isEqualTo("git_provider_access_lost")
    }

    waitForNotThrowing(timeout = 10_000) {
      notificationService
        .getNotifications(testData.manager.id)
        .content
        .map { it.type }
        .assert
        .containsExactly(NotificationType.GIT_PUSH_FAILING)
    }
    notificationService
      .getNotifications(testData.user.id)
      .content.assert
      .isEmpty()

    loginAsUser(testData.manager.username)
    performAuthGet("/v2/notification").andIsOk.andAssertThatJson {
      node("_embedded.notificationModelList[0].gitRepository").isEqualTo("tolgee/app")
      node("_embedded.notificationModelList[0].gitBranch").isEqualTo("main")
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.GIT_PUSH])
  fun `a failing push with an API key alerts its owner too`() {
    provider.unreachableRepositories.add("tolgee/app")

    performProjectAuthPost("${testData.project.id}/$pushUrl", null).andIsOk

    waitForNotThrowing(timeout = 10_000) {
      notificationService
        .getNotifications(testData.user.id)
        .content.assert
        .hasSize(1)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the push method of the default branch can be switched, and a commit is linked`() {
    val url = "git-repositories/${existing.id}/branches/${existingBranch.id}"

    performProjectAuthPut(url, mapOf("gitBranch" to "main", "pushMethod" to "COMMIT")).andIsOk.andAssertThatJson {
      node("pushMethod").isEqualTo("COMMIT")
      node("hasPendingChanges").isEqualTo(true)
      node("commitUrl").isNull()
    }
    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("commitSha").isString
      node("commitUrl").asString().startsWith("https://github.com/tolgee/app/commit/")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `accepts the JSON formats`() {
    listOf("JSON", "JSON_TOLGEE", "JSON_I18NEXT").forEach { create(gitBranch = "branch-$it", format = it).andIsOk }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an empty structure delimiter gives flat files`() {
    var connectionId = 0L
    var branchId = 0L
    performProjectAuthPost(
      "git-repositories",
      request(repositoryId = webRepositoryId) + mapOf("structureDelimiter" to ""),
    ).andIsOk
      .andAssertThatJson {
        node("id").isNumber.satisfies({ connectionId = it.toLong() })
        node("branches[0].id").isNumber.satisfies({ branchId = it.toLong() })
        node("structureDelimiter").isNull()
      }
    provider.seedBranch("tolgee/web", "main", mapOf("README.md" to "readme"))

    performProjectAuthPost("git-repositories/$connectionId/branches/$branchId/push", null).andIsOk.andAssertThatJson {
      node("lastError").isNull()
    }

    provider
      .tip("tolgee/web", "tolgee/${testData.project.id}/main")!!
      .files["locales/en.json"]
      .assert
      .contains("\"cart.items\": \"Items\"")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connects with the default rhythm and schedules the first push`() {
    val now = Date()
    setForcedDate(now)
    var branchId = 0L
    create(repositoryId = webRepositoryId).andIsOk.andAssertThatJson {
      node("pushSchedule").isEqualTo("QUIET")
      node("branches[0].id").isNumber.satisfies({ branchId = it.toLong() })
    }

    executeInNewTransaction {
      val mapping = branchMappingRepository.findById(branchId).get()
      mapping.connection.pushSchedule.assert
        .isEqualTo(GitPushSchedule.QUIET)
      mapping.nextPushAt!!
        .time.assert
        .isEqualTo(now.time)
      mapping.pendingSince.assert.isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change made while Push now runs still waits afterwards`() {
    provider.beforeCommit = { thread { schedulingService.markChanged(testData.project.id) }.join() }

    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("lastError").isNull()
      node("hasPendingChanges").isEqualTo(true)
    }

    executeInNewTransaction {
      val mapping = branchMappingRepository.findById(existingBranch.id).get()
      mapping.pendingSince.assert.isNotNull()
      mapping.lastPushedAt.assert.isNotNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses the same files of a branch twice in one project`() {
    create(repositoryId = appRepositoryId, gitBranch = "main", path = "i18n/en.json")
      .andIsBadRequest
      .andHasErrorMessage(Message.GIT_FILES_ALREADY_CONNECTED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the same repository and branch connect again for other files`() {
    create(path = "locales/").andIsOk
    create(path = "emails/").andIsOk
    create(repositoryId = webRepositoryId).andIsOk

    executeInNewTransaction(platformTransactionManager) {
      connectionRepository
        .findAllByProjectId(testData.project.id)
        .map { Triple(it.repositoryFullName, it.fileStructureTemplate, it.headNumber) }
        .assert
        .containsExactlyInAnyOrder(
          Triple("tolgee/app", "i18n/{languageTag}.json", 0),
          Triple("tolgee/app", "locales/{languageTag}.json", 1),
          Triple("tolgee/app", "emails/{languageTag}.json", 2),
          Triple("tolgee/web", "locales/{languageTag}.json", 0),
        )
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a path written another way for the same files is refused`() {
    listOf(
      "i18n/{languageTag}.{extension}",
      "i18n//en.json",
      "./i18n/en.json",
      "i18n/{snakeLanguageTag}.json",
    ).forEach {
      create(path = it).andIsBadRequest.andHasErrorMessage(Message.GIT_FILES_ALREADY_CONNECTED)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a repository connected again gets the number that became free`() {
    var second = 0L
    create(path = "locales/").andIsOk.andAssertThatJson { node("id").isNumber.satisfies({ second = it.toLong() }) }
    create(path = "emails/").andIsOk
    performProjectAuthDelete("git-repositories/$second").andIsOk

    create(path = "docs/").andIsOk

    executeInNewTransaction(platformTransactionManager) {
      connectionRepository
        .findAllByProjectId(testData.project.id)
        .map { it.fileStructureTemplate to it.headNumber }
        .assert
        .containsExactlyInAnyOrder(
          "i18n/{languageTag}.json" to 0,
          "emails/{languageTag}.json" to 2,
          "docs/{languageTag}.json" to 1,
        )
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `each connection of a branch pushes to a Tolgee branch and a pull request of its own`() {
    var second = 0L
    var secondBranch = 0L
    create(path = "locales/").andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ second = it.toLong() })
      node("branches[0].id").isNumber.satisfies({ secondBranch = it.toLong() })
    }

    performProjectAuthPost(pushUrl, null).andIsOk
    performProjectAuthPost("git-repositories/$second/branches/$secondBranch/push", null).andIsOk

    provider.pullRequests.map { it.head }.assert.containsExactlyInAnyOrder(
      "tolgee/${testData.project.id}/main",
      "tolgee/${testData.project.id}-1/main",
    )
    provider
      .tip("tolgee/app", "tolgee/${testData.project.id}-1/main")!!
      .files.keys.assert
      .contains("locales/en.json")
      .doesNotContain("i18n/en.json")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an edit cannot take the files of another connection`() {
    var second = 0L
    create(path = "locales/").andIsOk.andAssertThatJson { node("id").isNumber.satisfies({ second = it.toLong() }) }

    performProjectAuthPut("git-repositories/$second", request(path = "i18n/en.json"))
      .andIsBadRequest
      .andHasErrorMessage(Message.GIT_FILES_ALREADY_CONNECTED)
    update(request(path = "i18n/en.json")).andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connects manually without scheduling`() {
    var branchId = 0L
    performProjectAuthPost(
      "git-repositories",
      request(repositoryId = webRepositoryId) + mapOf("pushSchedule" to "MANUAL"),
    ).andIsOk
      .andAssertThatJson { node("branches[0].id").isNumber.satisfies({ branchId = it.toLong() }) }

    executeInNewTransaction {
      val mapping = branchMappingRepository.findById(branchId).get()
      mapping.connection.pushSchedule.assert
        .isEqualTo(GitPushSchedule.MANUAL)
      mapping.nextPushAt.assert.isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a connection that was never pushed gets its first push when it leaves the manual rhythm`() {
    var id = 0L
    val manual = request(repositoryId = webRepositoryId) + mapOf("pushSchedule" to "MANUAL")
    performProjectAuthPost("git-repositories", manual).andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ id = it.toLong() })
    }

    performProjectAuthPut("git-repositories/$id", manual + mapOf("pushSchedule" to "DAILY")).andIsOk.andAssertThatJson {
      node("branches[0].nextPushAt").isNumber
      node("branches[0].hasPendingChanges").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `another setting does not plan a first push that was held`() {
    var id = 0L
    val hourly = request(repositoryId = webRepositoryId) + mapOf("pushSchedule" to "HOURLY")
    performProjectAuthPost("git-repositories", hourly).andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ id = it.toLong() })
    }
    executeInNewTransaction {
      val mapping =
        connectionRepository
          .findById(id)
          .get()
          .branches
          .single()
      mapping.nextPushAt = null
      branchMappingRepository.save(mapping)
    }

    performProjectAuthPut("git-repositories/$id", hourly + mapOf("commitMessage" to "i18n: new"))
      .andIsOk
      .andAssertThatJson { node("branches[0].nextPushAt").isNull() }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses an unknown rhythm`() {
    performProjectAuthPost(
      "git-repositories",
      request(repositoryId = webRepositoryId) + mapOf("pushSchedule" to "WEEKLY"),
    ).andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connecting waits while the project row is held`() {
    val held = CountDownLatch(1)
    val release = CountDownLatch(1)
    val holder =
      thread {
        executeInNewTransaction(platformTransactionManager) {
          entityManager.find(Project::class.java, testData.project.id, LockModeType.PESSIMISTIC_WRITE)
          held.countDown()
          release.await(20, TimeUnit.SECONDS)
        }
      }
    held.await(10, TimeUnit.SECONDS)
    var status = 0
    val connecting = thread { status = create(gitBranch = "develop").andReturn().response.status }

    connecting.join(1500)
    val waited = connecting.isAlive
    release.countDown()
    holder.join()
    connecting.join(10_000)

    waited.assert.isTrue()
    status.assert.isEqualTo(200)
  }

  @Test
  fun `moving the project also removes a connection that is being created`() {
    val otherOrganizationId = testData.otherOrganizationUserBuilder.defaultOrganizationBuilder.self.id
    val created = CountDownLatch(1)
    val release = CountDownLatch(1)
    val connecting =
      thread {
        executeInNewTransaction(platformTransactionManager) {
          connectionService.create(
            projectService.get(testData.project.id),
            connectionRequest(repositoryId = webRepositoryId),
          )
          created.countDown()
          release.await(20, TimeUnit.SECONDS)
        }
      }
    created.await(10, TimeUnit.SECONDS)
    val moving =
      thread {
        executeInNewTransaction(platformTransactionManager) {
          projectService.transferToOrganization(testData.project.id, otherOrganizationId)
        }
      }

    moving.join(1500)
    release.countDown()
    connecting.join()
    moving.join(10_000)

    connectionRepository.findAllByProjectId(testData.project.id).assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists connections with their branches`() {
    performProjectAuthGet("git-repositories").andIsOk.andAssertThatJson {
      node("_embedded.gitRepositoryConnections").isArray.hasSize(1)
      node("_embedded.gitRepositoryConnections[0]") {
        node("id").isEqualTo(existing.id)
        node("repositoryFullName").isEqualTo("tolgee/app")
        node("branches[0].id").isEqualTo(existingBranch.id)
        node("branches[0].gitBranch").isEqualTo("main")
        node("pushSchedule").isEqualTo("MANUAL")
        node("branches[0].nextPushAt").isNull()
        node("branches[0].hasPendingChanges").isEqualTo(false)
        node("branches[0].pullRequestChanges").isEqualTo(0)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `shows what waits and when it is pushed`() {
    val now = Date()
    setForcedDate(now)
    create(repositoryId = webRepositoryId).andIsOk
    schedulingService.markChanged(testData.project.id)

    performProjectAuthGet("git-repositories").andIsOk.andAssertThatJson {
      node("_embedded.gitRepositoryConnections[1].branches[0]") {
        node("hasPendingChanges").isEqualTo(true)
        node("nextPushAt").isEqualTo(now.time + Duration.ofMinutes(15).toMillis())
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deletes a connection with its branches`() {
    performProjectAuthDelete("git-repositories/${existing.id}").andIsOk

    connectionRepository.existsById(existing.id).assert.isFalse()
    branchMappingRepository.existsById(existingBranch.id).assert.isFalse()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `push returns the updated branch`() {
    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("id").isEqualTo(existingBranch.id)
      node("gitBranch").isEqualTo("main")
      node("pullRequestNumber").isEqualTo(1)
      node("pullRequestUrl").isEqualTo("https://git.example/pull/1")
      node("lastPushedAt").isNumber
      node("lastError").isNull()
      node("pullRequestState").isEqualTo("OPEN")
      node("pullRequestMergedAt").isNull()
    }
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a push without confirmation answers the approved state and moves nothing`() {
    performProjectAuthPost(pushUrl, null).andIsOk
    val tip = provider.tip("tolgee/app", headBranch)!!.sha
    provider.approve(1)

    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("pullRequestState").isEqualTo("APPROVED")
      node("lastError").isNull()
    }

    provider
      .tip("tolgee/app", headBranch)!!
      .sha.assert
      .isEqualTo(tip)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a check of the pull requests shows an approval without a push`() {
    performProjectAuthPost(pushUrl, null).andIsOk
    provider.approve(1)

    performProjectAuthPost(checkUrl, null).andIsOk

    performProjectAuthGet("git-repositories").andIsOk.andAssertThatJson {
      node("_embedded.gitRepositoryConnections[0].branches[0].pullRequestState").isEqualTo("APPROVED")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a confirmed push replaces a person's commit`() {
    performProjectAuthPost(pushUrl, null).andIsOk
    val theirs = provider.commitByPerson("tolgee/app", headBranch, mapOf("notes.txt" to "mine"))

    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("pullRequestState").isEqualTo("PAUSED")
    }
    performProjectAuthPost("$pushUrl?confirmed=APPROVED", null).andIsOk.andAssertThatJson {
      node("pullRequestState").isEqualTo("PAUSED")
    }
    provider
      .tip("tolgee/app", headBranch)!!
      .sha.assert
      .isEqualTo(theirs.sha)

    performProjectAuthPost("$pushUrl?confirmed=REPLACE_COMMITS", null).andIsOk.andAssertThatJson {
      node("pullRequestState").isEqualTo("OPEN")
    }
    provider
      .tip("tolgee/app", headBranch)!!
      .sha.assert
      .isNotEqualTo(theirs.sha)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an unknown confirmation is a bad request`() {
    performProjectAuthPost("$pushUrl?confirmed=ANYTHING", null).andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `push returns the stored cause`() {
    provider.seedBranch("tolgee/app", "main", mapOf("i18n/en.json" to "{"))

    performProjectAuthPost(pushUrl, null).andIsOk.andAssertThatJson {
      node("lastError").isEqualTo("git_repository_file_invalid")
      node("lastErrorDetail").isEqualTo("i18n/en.json")
      node("pullRequestNumber").isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `push of a branch of another connection is not found`() {
    performProjectAuthPost("git-repositories/${existing.id + 999}/branches/${existingBranch.id}/push", null).andExpect {
      it.response.status.assert
        .isEqualTo(404)
    }
  }

  @Test
  fun `pushing needs the push permission, connecting and disconnecting the manage permission`() {
    loginAsUser(testData.translator)
    performAuthGet(projectUrl("git-repositories")).andIsForbidden
    performAuthPost(projectUrl(pushUrl), null).andIsForbidden
    performAuthPost(projectUrl(checkUrl), null).andIsForbidden
    performAuthGet(projectUrl(previewUrl)).andIsForbidden
    performAuthPost(projectUrl("git-repositories"), request()).andIsForbidden
    performAuthDelete(projectUrl("git-repositories/${existing.id}"), null).andIsForbidden

    loginAsUser(testData.pusher)
    performAuthGet(projectUrl("git-repositories")).andIsOk
    performAuthPost(projectUrl(pushUrl), null).andIsOk
    performAuthPost(projectUrl(checkUrl), null).andIsOk
    performAuthGet(projectUrl(previewUrl)).andIsOk
    performAuthPost(projectUrl("git-repositories"), request()).andIsForbidden
    performAuthDelete(projectUrl("git-repositories/${existing.id}"), null).andIsForbidden
  }

  @Test
  fun `the notification settings of a project offer Git alerts to the people who manage Git`() {
    loginAsUser(testData.user)
    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableGroups").isArray.contains("GIT_INTEGRATION")
    }

    loginAsUser(testData.translator)
    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableGroups").isArray.doesNotContain("GIT_INTEGRATION")
    }
  }

  @Test
  fun `the preview needs the right to see the translations of every pushed language`() {
    loginAsUser(testData.pushOnly)
    performAuthPost(projectUrl(pushUrl), null).andIsOk
    performAuthGet(projectUrl(previewUrl)).andIsForbidden

    loginAsUser(testData.englishPusher)
    performAuthGet(projectUrl(previewUrl)).andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connecting and pushing need the feature, listing and disconnecting do not`() {
    enabledFeaturesProvider.forceEnabled = setOf()

    create().andIsBadRequest.andHasErrorMessage(Message.FEATURE_NOT_ENABLED)
    performProjectAuthPost(pushUrl, null).andIsBadRequest.andHasErrorMessage(Message.FEATURE_NOT_ENABLED)
    performProjectAuthPost(checkUrl, null).andIsBadRequest.andHasErrorMessage(Message.FEATURE_NOT_ENABLED)
    performProjectAuthGet(previewUrl).andIsBadRequest.andHasErrorMessage(Message.FEATURE_NOT_ENABLED)
    performProjectAuthGet("git-repositories").andIsOk
    performProjectAuthDelete("git-repositories/${existing.id}").andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `shows the files of a connection the way they are entered`() {
    performProjectAuthGet("git-repositories").andIsOk.andAssertThatJson {
      node("_embedded.gitRepositoryConnections[0]") {
        node("path").isEqualTo("i18n/en.json")
        node("languages").isNull()
        node("filterState").isArray.containsExactly("TRANSLATED", "REVIEWED")
        node("pushKeys").isEqualTo("ALL")
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connects with languages, states, tags and existing keys only`() {
    val settings =
      mapOf(
        "languages" to listOf("cs"),
        "filterState" to listOf("REVIEWED"),
        "filterTagIn" to listOf("release-*"),
        "filterTagNotIn" to listOf("draft"),
        "pushKeys" to "EXISTING",
      )

    performProjectAuthPost("git-repositories", request(repositoryId = webRepositoryId) + settings)
      .andIsOk
      .andAssertThatJson {
        node("languages").isArray.containsExactly("cs")
        node("filterState").isArray.containsExactly("REVIEWED")
        node("filterTagIn").isArray.containsExactly("release-*")
        node("filterTagNotIn").isArray.containsExactly("draft")
        node("pushKeys").isEqualTo("EXISTING")
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an edit changes the settings and waits for the next push`() {
    val edit = request(path = "locales/") + mapOf("pushSchedule" to "HOURLY", "languages" to listOf("en"))

    update(edit).andIsOk.andAssertThatJson {
      node("fileStructureTemplate").isEqualTo("locales/{languageTag}.json")
      node("path").isEqualTo("locales/en.json")
      node("pushSchedule").isEqualTo("HOURLY")
      node("languages").isArray.containsExactly("en")
      node("commitMessage").isEqualTo("chore: translations")
      node("branches[0].hasPendingChanges").isEqualTo(true)
      node("branches[0].nextPushAt").isNumber
    }
    provider.pushedCommits.assert.isEmpty()
    executeInNewTransaction(platformTransactionManager) {
      val stored = connectionRepository.findById(existing.id).get()
      stored.fileStructureTemplate.assert.isEqualTo("locales/{languageTag}.json")
      stored.languages.assert.containsExactly("en")
      stored.pushSchedule.assert.isEqualTo(GitPushSchedule.HOURLY)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an edit that changes no pushed file does not count as a change`() {
    var id = 0L
    create(repositoryId = webRepositoryId).andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ id = it.toLong() })
      node("branches[0].nextPushAt").isNumber
    }
    val sameFiles = request() + mapOf("pushSchedule" to "MANUAL", "commitMessage" to "i18n: new")

    performProjectAuthPut("git-repositories/$id", sameFiles).andIsOk.andAssertThatJson {
      node("pushSchedule").isEqualTo("MANUAL")
      node("commitMessage").isEqualTo("i18n: new")
      node("branches[0].hasPendingChanges").isEqualTo(false)
      node("branches[0].nextPushAt").isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an edit keeps the repository and the branch`() {
    update(request(repositoryId = webRepositoryId, gitBranch = "develop")).andIsOk.andAssertThatJson {
      node("repositoryFullName").isEqualTo("tolgee/app")
      node("branches[0].gitBranch").isEqualTo("main")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an edit with settings that cannot be used is refused`() {
    update(request(path = "i18n/all.json")).andIsBadRequest.andHasErrorMessage(Message.GIT_FILE_PATH_INVALID)
    update(request(format = "PO")).andIsBadRequest.andHasErrorMessage(Message.GIT_FORMAT_NOT_SUPPORTED)
    update(request() + mapOf("languages" to listOf("de")))
      .andIsBadRequest
      .andHasErrorMessage(Message.LANGUAGE_NOT_FROM_PROJECT)
    update(request() + mapOf("filterState" to emptyList<String>())).andIsBadRequest
    connectionRepository
      .findById(existing.id)
      .get()
      .fileStructureTemplate.assert
      .isEqualTo("i18n/{languageTag}.json")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an unknown connection cannot be edited`() {
    performProjectAuthPut("git-repositories/999999", request()).andIsNotFound
  }

  @Test
  fun `editing needs the manage permission`() {
    loginAsUser(testData.pusher)
    performAuthPut(projectUrl("git-repositories/${existing.id}"), request()).andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connecting, editing and disconnecting are written to the activity`() {
    create(gitBranch = "develop").andIsOk
    update(request()).andIsOk
    performProjectAuthDelete("git-repositories/${existing.id}").andIsOk

    val types =
      executeInNewTransaction(platformTransactionManager) {
        entityManager
          .createQuery(
            "select ar.type from ActivityRevision ar where ar.projectId = :projectId",
            ActivityType::class.java,
          ).setParameter("projectId", testData.project.id)
          .resultList
      }
    types.assert.contains(
      ActivityType.GIT_REPOSITORY_CONNECT,
      ActivityType.GIT_REPOSITORY_EDIT,
      ActivityType.GIT_REPOSITORY_DISCONNECT,
    )
  }

  private fun create(
    repositoryId: Long = appRepositoryId,
    gitBranch: String = "main",
    path: String = "locales/{languageTag}.json",
    format: String = "JSON",
  ): ResultActions = performProjectAuthPost("git-repositories", request(repositoryId, gitBranch, path, format))

  private fun update(body: Map<String, Any>) = performProjectAuthPut("git-repositories/${existing.id}", body)

  private fun request(
    repositoryId: Long = appRepositoryId,
    gitBranch: String = "main",
    path: String = "locales/{languageTag}.json",
    format: String = "JSON",
  ) = mapOf(
    "repositoryId" to repositoryId,
    "gitBranch" to gitBranch,
    "path" to path,
    "format" to format,
    "commitMessage" to "chore: translations",
  )

  private fun connectionRequest(repositoryId: Long) =
    GitRepositoryConnectionRequest().apply {
      this.repositoryId = repositoryId
      gitBranch = "main"
      path = "locales/{languageTag}.json"
      commitMessage = "chore: translations"
    }

  private fun projectUrl(path: String) = "/v2/projects/${testData.project.id}/$path"

  private fun configureGitHubApp(prefix: String?) {
    val github = tolgeeProperties.git.github
    github.appId = prefix?.let { "$it-app-id" }
    github.appSlug = prefix?.let { "$it-app-slug" }
    github.privateKey = prefix?.let { "$it-private-key" }
    github.clientId = prefix?.let { "$it-client-id" }
    github.clientSecret = prefix?.let { "$it-client-secret" }
  }
}
