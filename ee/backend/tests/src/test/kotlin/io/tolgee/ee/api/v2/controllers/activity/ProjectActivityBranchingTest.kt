package io.tolgee.ee.api.v2.controllers.activity

import io.tolgee.ActivityTestUtil
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.activity.ActivityService
import io.tolgee.batch.BatchJobService
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.BranchRevisionData
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.data.qa.QaCheckIssueIgnoreRequest
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.satisfies
import io.tolgee.fixtures.waitFor
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.qa.QaCheckType
import io.tolgee.model.enums.qa.QaIssueMessage
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.ResultActions

@SpringBootTest
@AutoConfigureMockMvc
class ProjectActivityBranchingTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: BranchRevisionData
  private lateinit var defaultBranch: Branch

  @Autowired
  private lateinit var activityTestUtil: ActivityTestUtil

  @Autowired
  private lateinit var batchJobService: BatchJobService

  @Autowired
  private lateinit var activityService: ActivityService

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  fun setup() {
    testData = BranchRevisionData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.project }
    defaultBranch = testData.defaultBranch
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING, Feature.QA_CHECKS)
  }

  @AfterEach
  fun cleanup() {
    enabledFeaturesProvider.forceEnabled = null
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters activity list by branch`() {
    performProjectAuthPost(
      "translations",
      mapOf("key" to "default_key", "translations" to mapOf("en" to "default text")),
    ).andIsOk
    val defaultRevisionId = waitForNewRevisionId()

    performProjectAuthPost(
      "translations",
      mapOf(
        "key" to testData.firstKey.name,
        "translations" to mapOf("en" to "updated"),
        "branch" to testData.devBranch.name,
      ),
    ).andIsOk
    val devRevisionId = waitForNewRevisionId(excluding = defaultRevisionId)

    waitForNotThrowing(timeout = 5000, pollTime = 500) {
      val devRevisions = getRevisionIds("activity?branch=${testData.devBranch.name}")
      devRevisions.assert.contains(devRevisionId)
      devRevisions.assert.doesNotContain(defaultRevisionId)
    }

    waitForNotThrowing(timeout = 5000, pollTime = 500) {
      val mainRevisions = getRevisionIds("activity?branch=${Branch.DEFAULT_BRANCH_NAME}")
      mainRevisions.assert.contains(defaultRevisionId)
      mainRevisions.assert.doesNotContain(devRevisionId)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters activity stream by branch`() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
    performProjectAuthPost("keys", CreateKeyDto(name = "default_key")).andIsCreated
    performProjectAuthPost(
      "translations",
      mapOf(
        "key" to testData.firstKey.name,
        "translations" to mapOf("en" to "updated"),
        "branch" to testData.devBranch.name,
      ),
    ).andIsOk

    val devRevisions = getRevisionIds("activity/stream?branch=${testData.devBranch.name}")
    val defaultRevisions = getRevisionIds("activity/stream")

    devRevisions.assert.hasSize(1).isEqualTo(getRevisionIds("activity?branch=${testData.devBranch.name}"))
    defaultRevisions.assert.hasSize(1).isEqualTo(getRevisionIds("activity"))
    defaultRevisions.assert.doesNotContainAnyElementsOf(devRevisions)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters modified entities by branch in detail`() {
    val defaultKeyId =
      performProjectAuthPost("keys", CreateKeyDto(name = "default_key"))
        .andIsCreated
        .andReturn()
        .mapResponseTo<Map<String, Any>>()["id"] as Int

    performProjectAuthPost(
      "start-batch-job/tag-keys",
      mapOf("keyIds" to listOf(testData.firstKey.id, defaultKeyId.toLong()), "tags" to listOf("tag_1")),
    ).andIsOk.waitForJobCompleted()

    val revisionId = activityTestUtil.getLastRevision()!!.id
    val defaultBranchId = getDefaultBranchId()

    val expectedDev = getModifiedEntities(revisionId, testData.devBranch.id)
    val expectedMain = getModifiedEntities(revisionId, defaultBranchId)

    val apiDev = getModifiedEntitiesFromApi(revisionId, testData.devBranch.name)
    val apiMain = getModifiedEntitiesFromApi(revisionId, Branch.DEFAULT_BRANCH_NAME)

    apiDev.assert.isNotEmpty
    apiMain.assert.isNotEmpty
    expectedDev.assert.containsAll(apiDev)
    expectedMain.assert.containsAll(apiMain)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import to a branch with a new namespace is listed only on the branch`() {
    performProjectAuthPost(
      "keys/import?branch=${testData.devBranch.name}",
      mapOf(
        "keys" to
          listOf(mapOf("name" to "imported", "namespace" to "new-ns", "translations" to mapOf("en" to "text"))),
      ),
    ).andIsOk

    val revisionId = waitForNewRevisionId()
    assertListedOnDevBranchAndNotOnDefault(revisionId)
    getModifiedEntitiesFromApi(revisionId, testData.devBranch.name)
      .map { it.substringBefore(":") }
      .assert
      .contains("Key", "Namespace", "Translation")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import to several non-default branches with a new namespace is not listed on the default branch`() {
    val texts = mapOf("en" to mapOf("text" to "text", "resolution" to "NEW"))
    val branches = listOf(testData.devBranch.name, testData.otherBranch.name)
    val keys =
      branches.map {
        mapOf("name" to "imported to $it", "namespace" to "new-ns", "branch" to it, "translations" to texts)
      }
    performProjectAuthPost("keys/import-resolvable", mapOf("keys" to keys)).andIsOk

    val revisionId = waitForNewRevisionId()
    assertListedOnDevBranchAndNotOnDefault(revisionId)
    branches.forEach {
      performProjectAuthGet("activity?branch=$it&sort=timestamp,desc").andIsOk.andAssertThatJson {
        node("_embedded.activities[0].revisionId").isEqualTo(revisionId)
        node("_embedded.activities[0].params").isEqualTo(mapOf("KeyCount" to 1, "TranslationCount" to 1))
      }
    }

    val viewOfAllBranches = activityService.findProjectActivity(revisionId)!!
    viewOfAllBranches.counts!!["Key"].assert.isEqualTo(2L)
    viewOfAllBranches.params.assert.isEqualTo(mapOf("KeyCount" to 2L, "TranslationCount" to 2L))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `comment on a branch is listed only on the branch`() {
    assertListedOnDevBranchAndNotOnDefault(commentOnDevBranch())
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `webhook activity contains the changes made on a non-default branch`() {
    val webhookView = activityService.findProjectActivity(commentOnDevBranch())!!
    webhookView.modifications!!
      .single { it.entityClass == "TranslationComment" }
      .modifications!!["text"]!!
      .new.assert
      .isEqualTo("comment")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `suggestion on a branch is listed only on the branch`() {
    performProjectAuthPost(
      "languages/${testData.english.id}/key/${testData.firstKey.id}/suggestion",
      mapOf("translation" to "suggested"),
    ).andIsOk
    assertListedOnDevBranchAndNotOnDefault(waitForNewRevisionId())
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ignored QA issue on a branch is listed only on the branch`() {
    performProjectAuthPost(
      "translations/${testData.translation.id}/qa-issues/suppressions",
      QaCheckIssueIgnoreRequest(
        type = QaCheckType.PUNCTUATION_MISMATCH,
        message = QaIssueMessage.QA_PUNCTUATION_ADD,
        replacement = null,
        positionStart = null,
        positionEnd = null,
      ),
    ).andIsOk
    assertListedOnDevBranchAndNotOnDefault(waitForNewRevisionId())
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `screenshot on a branch is listed only on the branch`() {
    performProjectAuthMultipart(
      url = "keys/${testData.firstKey.id}/screenshots",
      files =
        listOf(
          MockMultipartFile("screenshot", "shot.png", "image/png", generateImage().inputStream.readAllBytes()),
        ),
    ).andIsCreated
    assertListedOnDevBranchAndNotOnDefault(waitForNewRevisionId())
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `removing a screenshot still used by another key is listed with its key`() {
    performProjectAuthDelete("keys/${testData.firstKey.id}/screenshots/${testData.screenshot.id}").andIsOk
    val revisionId = waitForNewRevisionId()
    assertListedOnDevBranchAndNotOnDefault(revisionId)
    val removed = activityService.findProjectActivity(revisionId)!!.modifications!!.single()
    removed.entityClass.assert.isEqualTo("Screenshot")
    removed.describingRelations!!["key"]!!
      .data["name"]
      .assert
      .isEqualTo(testData.firstKey.name)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `screenshot from a resolvable import to a branch is shown only on the branch`() {
    assertScreenshotImportedOnlyToDevBranch(
      "keys/import-resolvable?branch=${testData.devBranch.name}",
      testData.firstKey.name,
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `screenshot of a key created by a single step import to a branch is shown only on the branch`() {
    assertScreenshotImportedOnlyToDevBranch("single-step-import-resolvable", "new key")
  }

  private fun assertScreenshotImportedOnlyToDevBranch(
    url: String,
    keyName: String,
  ) {
    val imageId = imageUploadService.store(generateImage(), userAccount!!, null).id
    val key =
      mapOf(
        "name" to keyName,
        "translations" to emptyMap<String, Any>(),
        "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
      )
    performProjectAuthPost(url, mapOf("branch" to testData.devBranch.name, "keys" to listOf(key))).andIsOk
    val revisionId = waitForNewRevisionId()
    assertListedOnDevBranchAndNotOnDefault(revisionId)
    performProjectAuthGet(
      "activity/revisions/$revisionId/modified-entities" +
        "?branch=${testData.devBranch.name}&filterEntityClass=Screenshot",
    ).andIsOk.andAssertThatJson {
      node("_embedded.modifiedEntities").isArray.hasSize(1)
      node("_embedded.modifiedEntities[0].relations.key.data.name").isEqualTo(keyName)
    }
  }

  private fun commentOnDevBranch(): Long {
    performProjectAuthPost(
      "translations/${testData.translation.id}/comments",
      mapOf("text" to "comment", "state" to "NEEDS_RESOLUTION"),
    ).andIsCreated
    return waitForNewRevisionId()
  }

  private fun assertListedOnDevBranchAndNotOnDefault(revisionId: Long) {
    getRevisionIds("activity?branch=${testData.devBranch.name}").assert.contains(revisionId)
    getRevisionIds("activity").assert.doesNotContain(revisionId)
  }

  @Suppress("UNCHECKED_CAST")
  private fun getRevisionIds(url: String): Set<Long> {
    val response = performProjectAuthGet(url).andIsOk.andReturn()
    val body = response.mapResponseTo<Map<String, Any?>>()
    val embedded = body["_embedded"] as? Map<*, *> ?: return emptySet()
    val activities = embedded["activities"] as? List<Map<String, Any?>> ?: return emptySet()
    return activities.mapNotNull { (it["revisionId"] as? Number)?.toLong() }.toSet()
  }

  private fun getModifiedEntities(
    revisionId: Long,
    branchId: Long,
  ): Set<String> {
    return entityManager
      .createQuery(
        """
        from ActivityModifiedEntity ame
        where ame.activityRevision.id = :revisionId
          and ame.branchId = :branchId
        """.trimIndent(),
        ActivityModifiedEntity::class.java,
      ).setParameter("revisionId", revisionId)
      .setParameter("branchId", branchId)
      .resultList
      .map { "${it.entityClass}:${it.entityId}" }
      .toSet()
  }

  @Suppress("UNCHECKED_CAST")
  private fun getModifiedEntitiesFromApi(
    revisionId: Long,
    branchName: String,
  ): Set<String> {
    val response =
      performProjectAuthGet("activity/revisions/$revisionId/modified-entities?branch=$branchName&size=50")
        .andIsOk
        .andReturn()
    val body = response.mapResponseTo<Map<String, Any?>>()
    val embedded = body["_embedded"] as? Map<*, *> ?: return emptySet()
    val modifiedEntities = embedded["modifiedEntities"] as? List<Map<String, Any?>> ?: return emptySet()
    return modifiedEntities
      .mapNotNull {
        val entityClass = it["entityClass"] as? String ?: return@mapNotNull null
        val entityId = (it["entityId"] as? Number)?.toLong() ?: return@mapNotNull null
        "$entityClass:$entityId"
      }.toSet()
  }

  private fun getDefaultBranchId(): Long {
    return defaultBranch.id
  }

  private fun ResultActions.waitForJobCompleted() =
    andAssertThatJson {
      node("id").isNumber.satisfies {
        waitFor(pollTime = 2000) {
          val job = batchJobService.findJobDto(it.toLong())
          job?.status?.completed == true
        }
      }
    }

  private fun waitForNewRevisionId(excluding: Long? = null): Long {
    var revisionId: Long? = null
    waitForNotThrowing(timeout = 5000, pollTime = 200) {
      val revision = activityTestUtil.getLastRevision() ?: throw AssertionError("No activity revision found")
      if (excluding != null && revision.id == excluding) {
        throw AssertionError("Activity revision didn't change yet")
      }
      revisionId = revision.id
    }
    return revisionId!!
  }
}
