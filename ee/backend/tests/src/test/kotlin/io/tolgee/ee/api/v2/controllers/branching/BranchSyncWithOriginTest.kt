package io.tolgee.ee.api.v2.controllers.branching

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.BranchMergeTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.repository.LanguageRepository
import io.tolgee.service.branching.BranchService
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import java.util.Date

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
class BranchSyncWithOriginTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: BranchMergeTestData

  @Autowired
  lateinit var branchRepository: BranchRepository

  @Autowired
  lateinit var languageRepository: LanguageRepository

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var branchService: BranchService

  @BeforeEach
  fun setup() {
    testData = BranchMergeTestData()
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a new branch is up to date with its origin`() {
    createBranchFromMain()
    assertUpToDate(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the default branch is not reported as up to date`() {
    performProjectAuthGet("branches/find").andIsOk.andAssertThatJson {
      node("upToDateWithOrigin").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change on the origin makes the branch behind`() {
    createBranchFromMain()
    changeTranslationOnMain()
    assertUpToDate(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an empty update preview marks the branch up to date`() {
    val branchId = createBranchFromMain()
    executeInNewTransaction { branchRepository.incrementRevisions(listOf(testData.mainBranch.id)) }
    assertUpToDate(false)
    createUpdatePreview(branchId)
    assertUpToDate(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `applying a preview of a branch deleted meanwhile fails`() {
    val branchId = createBranchFromMain()
    changeTranslationOnMain()
    val mergeId = createUpdatePreview(branchId)
    executeInNewTransaction {
      val branch = branchRepository.findById(branchId).get()
      branch.deletedAt = Date()
      branchRepository.save(branch)
    }
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsNotFound
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `protecting a branch marks an open preview into it outdated`() {
    val branchId = createBranchFromMain()
    changeTranslationOnMain()
    val mergeId = createUpdatePreview(branchId)
    setProtected(branchId, true)
    performProjectAuthGet("branches/merge/$mergeId/preview").andIsOk.andAssertThatJson {
      node("outdated").isEqualTo(true)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `applying a whole update marks the branch up to date`() {
    val branchId = createBranchFromMain()
    changeTranslationOnMain()
    val mergeId = createUpdatePreview(branchId)
    assertUpToDate(false)
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    assertUpToDate(true)
    assertMergedIntoOrigin(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an update with an excluded change leaves the branch behind`() {
    val branchId = createBranchFromMain()
    changeTranslationOnMain()
    val mergeId = createUpdatePreview(branchId)
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("excluded" to true)).andIsOk
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    assertUpToDate(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a new branch has nothing to merge`() {
    createBranchFromMain()
    assertMergedIntoOrigin(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the default branch is not reported as merged`() {
    performProjectAuthGet("branches/find").andIsOk.andAssertThatJson {
      node("mergedIntoOrigin").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change on the branch gives it something to merge`() {
    createBranchFromMain()
    changeTranslationOn(BRANCH_NAME)
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an empty merge preview marks the branch merged`() {
    val branchId = createBranchFromMain()
    executeInNewTransaction { branchRepository.incrementRevisions(listOf(branchId)) }
    assertMergedIntoOrigin(false)
    createMergePreview(branchId)
    assertMergedIntoOrigin(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merging every change and keeping the branch marks it merged`() {
    val branchId = createBranchFromMain()
    changeTranslationOn(BRANCH_NAME)
    val mergeId = createMergePreview(branchId)
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to false)).andIsOk
    assertMergedIntoOrigin(true)
    assertUpToDate(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `renaming or protecting either branch keeps the branch in sync`() {
    val branchId = createBranchFromMain()
    renameBranch(branchId, "renamed")
    renameBranch(branchId, BRANCH_NAME)
    setProtected(branchId, true)
    setProtected(testData.mainBranch.id, true)
    assertUpToDate(true)
    assertMergedIntoOrigin(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a screenshot added on the branch gives it something to merge`() {
    createBranchFromMain()
    val key = keyService.find(testData.project.id, BranchMergeTestData.UPDATE_KEY_NAME, null, BRANCH_NAME)!!
    uploadScreenshot(key.id)
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a whole update keeps the branch's own unmerged work`() {
    val branchId = createBranchFromMain()
    changeTranslationOn(testData.mainBranch.name, BranchMergeTestData.UPDATE_KEY_NAME)
    changeTranslationOn(BRANCH_NAME, BranchMergeTestData.STABLE_KEY_NAME)
    performProjectAuthPost("branches/merge/${createUpdatePreview(branchId)}/apply").andIsOk
    assertUpToDate(true)
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a whole merge leaves the origin's other changes to take`() {
    val branchId = createBranchFromMain()
    changeTranslationOn(testData.mainBranch.name, BranchMergeTestData.STABLE_KEY_NAME)
    changeTranslationOn(BRANCH_NAME, BranchMergeTestData.UPDATE_KEY_NAME)
    val mergeId = createMergePreview(branchId)
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to false)).andIsOk
    assertMergedIntoOrigin(true)
    assertUpToDate(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a partial merge keeps the branch up to date with its origin`() {
    val branchId = createBranchFromMain()
    changeTranslationOn(BRANCH_NAME, BranchMergeTestData.UPDATE_KEY_NAME)
    changeTranslationOn(BRANCH_NAME, BranchMergeTestData.STABLE_KEY_NAME)
    val mergeId = createMergePreview(branchId)
    excludeChangeOfKey(mergeId, BranchMergeTestData.STABLE_KEY_NAME)
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to false)).andIsOk
    assertUpToDate(true)
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a partial update keeps a branch that had nothing to merge in that state`() {
    val branchId = createBranchFromMain()
    changeTranslationOn(testData.mainBranch.name, BranchMergeTestData.UPDATE_KEY_NAME)
    changeTranslationOn(testData.mainBranch.name, BranchMergeTestData.STABLE_KEY_NAME)
    val mergeId = createUpdatePreview(branchId)
    excludeChangeOfKey(mergeId, BranchMergeTestData.STABLE_KEY_NAME)
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    assertMergedIntoOrigin(true)
    assertUpToDate(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `applying a merge with nothing included leaves other branches up to date`() {
    createBranchFromMain()
    val otherId = createBranchFromMain("other")
    changeTranslationOn("other", BranchMergeTestData.UPDATE_KEY_NAME)
    val mergeId = createMergePreview(otherId)
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("excluded" to true)).andIsOk
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to false)).andIsOk
    assertUpToDate(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `removing a screenshot on the branch gives it something to merge`() {
    uploadScreenshot(testData.mainKeyToUpdate.id)
    createBranchFromMain()
    assertMergedIntoOrigin(true)
    val branchKey = keyService.find(testData.project.id, BranchMergeTestData.UPDATE_KEY_NAME, null, BRANCH_NAME)!!
    val screenshotId = firstScreenshotId(branchKey.id)
    performProjectAuthDelete("keys/${branchKey.id}/screenshots/$screenshotId").andIsOk
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `purging a key from the trash keeps the branches in sync`() {
    uploadScreenshot(testData.mainKeyToDelete.id)
    val branchId = createBranchFromMain()
    performProjectAuthDelete("keys/${testData.mainKeyToDelete.id}").andIsOk
    performProjectAuthPost("branches/merge/${createUpdatePreview(branchId)}/apply").andIsOk
    assertUpToDate(true)
    executeInNewTransaction { keyService.hardDeleteMultiple(listOf(testData.mainKeyToDelete.id)) }
    assertUpToDate(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a screenshot added by a resolvable key import gives the branch something to merge`() {
    createBranchFromMain()
    val imageId = uploadImage()
    performProjectAuthPost(
      "keys/import-resolvable?branch=$BRANCH_NAME",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to BranchMergeTestData.UPDATE_KEY_NAME,
              "translations" to mapOf("en" to mapOf("text" to "Original base text", "resolution" to "KEEP")),
              "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
            ),
          ),
      ),
    ).andIsOk
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a screenshot added by a single-step import gives the branch something to merge`() {
    createBranchFromMain()
    val imageId = uploadImage()
    performProjectAuthPost(
      "single-step-import-resolvable",
      mapOf(
        "branch" to BRANCH_NAME,
        "keys" to
          listOf(
            mapOf(
              "name" to BranchMergeTestData.UPDATE_KEY_NAME,
              "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
            ),
          ),
      ),
    ).andIsOk
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a screenshot added by a plain key import gives the branch something to merge`() {
    createBranchFromMain()
    val imageId = uploadImage()
    performProjectAuthPost(
      "keys/import?branch=$BRANCH_NAME",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to BranchMergeTestData.UPDATE_KEY_NAME,
              "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
            ),
          ),
      ),
    ).andIsOk
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a screenshot added by editing a branch key gives the branch something to merge`() {
    createBranchFromMain()
    val key = keyService.find(testData.project.id, BranchMergeTestData.UPDATE_KEY_NAME, null, BRANCH_NAME)!!
    val imageId = uploadImage()
    performProjectAuthPut(
      "keys/${key.id}/complex-update",
      mapOf("name" to key.name, "screenshotUploadedImageIds" to listOf(imageId), "branch" to BRANCH_NAME),
    ).andIsOk
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `renaming a branch keeps a revision raised meanwhile`() {
    val branchId = createBranchFromMain()
    val revisionBefore = branchRepository.findById(branchId).orElseThrow().revision
    executeInNewTransaction {
      branchService.renameBranch(testData.project.id, branchId, "renamed")
      executeInNewTransaction { branchRepository.incrementRevisions(listOf(branchId)) }
    }
    branchRepository
      .findById(branchId)
      .orElseThrow()
      .revision.assert
      .isEqualTo(revisionBefore + 1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change that a filter holds back leaves the branch behind`() {
    val branchId = createBranchFromMain()
    performProjectAuthPost(
      "keys/create",
      mapOf("name" to "new-on-main", "translations" to mapOf("en" to "New"), "branch" to testData.mainBranch.name),
    ).andIsCreated
    val mergeId = createUpdatePreview(branchId, filters = mapOf("existingKeysOnly" to true))
    assertUpToDate(false)
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    assertUpToDate(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a merge with an excluded change leaves the branch with something to merge`() {
    val branchId = createBranchFromMain()
    changeTranslationOn(BRANCH_NAME)
    val mergeId = createMergePreview(branchId)
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("excluded" to true)).andIsOk
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    assertMergedIntoOrigin(false)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deleting a language keeps the branches in sync`() {
    val languageId = createLanguage("fr")
    performProjectAuthPut(
      "translations",
      mapOf(
        "key" to BranchMergeTestData.UPDATE_KEY_NAME,
        "translations" to mapOf("fr" to "Texte"),
        "branch" to testData.mainBranch.name,
      ),
    ).andIsOk
    createBranchFromMain()
    performProjectAuthDelete("languages/$languageId").andIsOk
    waitForHardDelete(languageId)
    assertUpToDate(true)
    assertMergedIntoOrigin(true)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deleting a language marks an open preview outdated`() {
    val languageId = createLanguage("fr")
    val branchId = createBranchFromMain()
    performProjectAuthPut(
      "translations",
      mapOf(
        "key" to BranchMergeTestData.UPDATE_KEY_NAME,
        "translations" to mapOf("fr" to "Texte"),
        "branch" to BRANCH_NAME,
      ),
    ).andIsOk
    val mergeId = createMergePreview(branchId)
    performProjectAuthDelete("languages/$languageId").andIsOk
    waitForHardDelete(languageId)
    performProjectAuthGet("branches/merge/$mergeId/preview").andIsOk.andAssertThatJson {
      node("outdated").isEqualTo(true)
    }
  }

  private fun waitForHardDelete(languageId: Long) {
    waitForNotThrowing(timeout = 10000, pollTime = 200) {
      languageRepository.existsById(languageId).assert.isFalse()
    }
  }

  private fun createLanguage(tag: String): Long {
    val response =
      performProjectAuthPost("languages", mapOf("name" to tag, "originalName" to tag, "tag" to tag))
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  private fun createBranchFromMain(name: String = BRANCH_NAME): Long {
    val response =
      performProjectAuthPost(
        "branches",
        mapOf("name" to name, "originBranchId" to testData.mainBranch.id),
      ).andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  private fun changeTranslationOnMain() {
    changeTranslationOn(testData.mainBranch.name)
  }

  private fun changeTranslationOn(
    branchName: String,
    keyName: String = BranchMergeTestData.UPDATE_KEY_NAME,
  ) {
    performProjectAuthPut(
      "translations",
      mapOf(
        "key" to keyName,
        "translations" to mapOf("en" to "Changed on $branchName"),
        "branch" to branchName,
      ),
    ).andIsOk
  }

  private fun createUpdatePreview(
    branchId: Long,
    filters: Map<String, Any>? = null,
  ): Long {
    val response =
      performProjectAuthPost(
        "branches/merge/preview",
        mapOf("sourceBranchId" to testData.mainBranch.id, "targetBranchId" to branchId, "filters" to filters)
          .filterValues { it != null },
      ).andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  private fun renameBranch(
    branchId: Long,
    name: String,
  ) {
    performProjectAuthPost("branches/$branchId", mapOf("name" to name)).andIsOk
  }

  private fun setProtected(
    branchId: Long,
    isProtected: Boolean,
  ) {
    performProjectAuthPost("branches/$branchId/protected", mapOf("isProtected" to isProtected)).andIsOk
  }

  private fun createMergePreview(branchId: Long): Long {
    val response =
      performProjectAuthPost("branches/merge/preview", mapOf("sourceBranchId" to branchId))
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  @Suppress("UNCHECKED_CAST")
  private fun excludeChangeOfKey(
    mergeId: Long,
    keyName: String,
  ) {
    val changes =
      performProjectAuthGet("branches/merge/$mergeId/changes")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
        .let { (it["_embedded"] as Map<*, *>)["branchMergeChanges"] as List<Map<String, Any>> }
    val changeId = changes.single { (it["sourceKey"] as Map<*, *>)["keyName"] == keyName }["id"]
    performProjectAuthPut(
      "branches/merge/$mergeId/exclude",
      mapOf("changeIds" to listOf(changeId), "excluded" to true),
    ).andIsOk
  }

  private fun uploadScreenshot(keyId: Long) {
    performProjectAuthMultipart(
      "keys/$keyId/screenshots",
      listOf(
        MockMultipartFile("screenshot", "shot.png", "image/png", generateImage().inputStream.readAllBytes()),
        MockMultipartFile("info", "info", MediaType.APPLICATION_JSON_VALUE, "{}".toByteArray()),
      ),
    ).andIsCreated
  }

  private fun uploadImage(): Long {
    val response =
      performAuthMultipart(
        "/v2/image-upload",
        listOf(MockMultipartFile("image", "image.png", "image/png", generateImage().inputStream.readAllBytes())),
        mapOf(),
      ).andIsCreated
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  @Suppress("UNCHECKED_CAST")
  private fun firstScreenshotId(keyId: Long): Any? =
    performProjectAuthGet("keys/$keyId/screenshots")
      .andIsOk
      .andReturn()
      .mapResponseTo<Map<String, Any>>()
      .let { ((it["_embedded"] as Map<*, *>)["screenshots"] as List<Map<String, Any>>).first()["id"] }

  private fun assertMergedIntoOrigin(expected: Boolean) {
    performProjectAuthGet("branches/find?name=$BRANCH_NAME").andIsOk.andAssertThatJson {
      node("mergedIntoOrigin").isEqualTo(expected)
    }
  }

  private fun assertUpToDate(expected: Boolean) {
    performProjectAuthGet("branches/find?name=$BRANCH_NAME").andIsOk.andAssertThatJson {
      node("upToDateWithOrigin").isEqualTo(expected)
    }
  }

  companion object {
    private const val BRANCH_NAME = "fresh"
  }
}
