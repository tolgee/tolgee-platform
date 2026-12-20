package io.tolgee.ee.api.v2.controllers.branching

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.BranchTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.repository.branching.BranchMergeRepository
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.service.branching.BranchSnapshotService
import io.tolgee.ee.service.branching.DefaultBranchCreator
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.isValidId
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.Project
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.Scope
import io.tolgee.model.key.Key
import io.tolgee.service.branching.BranchService
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.repository.findByIdOrNull
import java.math.BigDecimal

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
class BranchControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: BranchTestData

  @Autowired
  lateinit var branchRepository: BranchRepository

  @Autowired
  lateinit var branchMergeRepository: BranchMergeRepository

  @Autowired
  lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  lateinit var branchService: BranchService

  @Autowired
  lateinit var defaultBranchCreator: DefaultBranchCreator

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  fun setup() {
    testData = BranchTestData(currentDateProvider)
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
  fun `returns list of all branches`() {
    performProjectAuthGet("branches").andIsOk.andAssertThatJson {
      node("page.totalElements").isNumber.isEqualTo(BigDecimal(3))
      node("_embedded.branches") {
        node("[0].name").isEqualTo("main")
        node("[0].active").isEqualTo(true)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `branch list exposes the origin branch id`() {
    val response = performProjectAuthGet("branches").andIsOk.andReturn().mapResponseTo<Map<String, Any>>()
    val branches = (response["_embedded"] as Map<*, *>)["branches"] as List<*>
    val feature = branches.filterIsInstance<Map<*, *>>().single { it["name"] == "feature-branch" }
    (feature["originBranchId"] as Number).toLong().assert.isEqualTo(testData.mainBranch.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns list of all branches sorted by created date`() {
    testData.projectBuilder.self = testData.secondProject
    createBranchesOneByObe(testData.secondProject)
    performProjectAuthGet("branches").andIsOk.andAssertThatJson {
      node("page.totalElements").isNumber.isEqualTo(BigDecimal(4))
      node("_embedded.branches") {
        node("[0].name").isEqualTo("main")
        node("[0].active").isEqualTo(true)
        node("[1].name").isEqualTo("third-branch")
        node("[1].active").isEqualTo(true)
        node("[2].name").isEqualTo("second-branch")
        node("[2].active").isEqualTo(true)
        node("[3].name").isEqualTo("first-branch")
        node("[3].active").isEqualTo(true)
      }
    }
  }

  @Test()
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `creates branch`() {
    performProjectAuthPost(
      "branches",
      mapOf(
        "name" to "new-branch",
        "originBranchId" to testData.mainBranch.id,
      ),
    ).andIsOk.andAssertThatJson {
      node("name").isEqualTo("new-branch")
      node("active").isEqualTo(true)
    }
    branchRepository.findActiveByProjectIdAndName(testData.project.id, "new-branch").assert.isNotNull()
  }

  @Test()
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `creates a protected branch`() {
    performProjectAuthPost(
      "branches",
      mapOf("name" to "release", "originBranchId" to testData.mainBranch.id, "isProtected" to true),
    ).andIsOk.andAssertThatJson {
      node("name").isEqualTo("release")
      node("isProtected").isEqualTo(true)
    }
    branchRepository
      .findActiveByProjectIdAndName(testData.project.id, "release")!!
      .isProtected.assert.isTrue
  }

  @Test()
  @ProjectApiKeyAuthTestMethod
  fun `unable to create branch without proper permission`() {
    performProjectAuthPost(
      "branches",
      mapOf(
        "name" to "new-branch",
        "originBranchId" to testData.mainBranch.id,
      ),
    ).andIsForbidden
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `unable to create branch with name of existing branch`() {
    performProjectAuthPost(
      "branches",
      mapOf(
        "name" to "feature-branch",
        "originBranchId" to testData.mainBranch.id,
      ),
    ).andIsBadRequest.andHasErrorMessage(Message.BRANCH_ALREADY_EXISTS)
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `renames branch`() {
    performProjectAuthPost(
      "branches/${testData.featureBranch.id}",
      mapOf("name" to "renamed-branch"),
    ).andIsOk.andAssertThatJson {
      node("name").isEqualTo("renamed-branch")
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod
  fun `unable to rename branch without proper permission`() {
    performProjectAuthPost(
      "branches/${testData.featureBranch.id}",
      mapOf("name" to "renamed-branch"),
    ).andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rename fails when name exists`() {
    performProjectAuthPost(
      "branches/${testData.featureBranch.id}",
      mapOf("name" to "main"),
    ).andIsBadRequest.andHasErrorMessage(Message.BRANCH_ALREADY_EXISTS)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rename fails when branch not found`() {
    performProjectAuthPost(
      "branches/0",
      mapOf("name" to "renamed-branch"),
    ).andIsNotFound.andHasErrorMessage(Message.BRANCH_NOT_FOUND)
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `sets branch protected flag`() {
    performProjectAuthPost(
      "branches/${testData.featureBranch.id}/protected",
      mapOf("isProtected" to true),
    ).andIsOk.andAssertThatJson {
      node("isProtected").isEqualTo(true)
    }

    testData.featureBranch
      .refresh()!!
      .isProtected.assert.isTrue
  }

  @Test
  @ProjectApiKeyAuthTestMethod
  fun `unable to set branch protected flag without proper permission`() {
    performProjectAuthPost(
      "branches/${testData.featureBranch.id}/protected",
      mapOf("isProtected" to true),
    ).andIsForbidden
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `unprotecting a branch requires the protected-modify scope`() {
    performProjectAuthPost(
      "branches/${testData.mainBranch.id}/protected",
      mapOf("isProtected" to false),
    ).andIsForbidden
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT, Scope.BRANCH_PROTECTED_MODIFY],
  )
  fun `unprotects a branch with the protected-modify scope`() {
    performProjectAuthPost(
      "branches/${testData.mainBranch.id}/protected",
      mapOf("isProtected" to false),
    ).andIsOk.andAssertThatJson {
      node("isProtected").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `set protected fails when branch not found`() {
    performProjectAuthPost(
      "branches/0/protected",
      mapOf("isProtected" to true),
    ).andIsNotFound.andHasErrorMessage(Message.BRANCH_NOT_FOUND)
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [Scope.BRANCH_MANAGEMENT],
  )
  fun `deletes branch`() {
    performProjectAuthDelete("branches/${testData.mergeBranch.id}").andIsOk
    waitForNotThrowing(timeout = 10000, pollTime = 100) {
      testData.mergeBranch
        .refresh()
        .assert
        .isNull()
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod
  fun `unable to delete branch without proper permission`() {
    performProjectAuthDelete("branches/${testData.mergeBranch.id}").andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `cannot delete default branch`() {
    performProjectAuthDelete("branches/${testData.mainBranch.id}").andIsForbidden
    testData.mainBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists branch merges`() {
    createConflictKeys()

    performProjectAuthGet("branches/merge")
      .andIsOk
      .andAssertThatJson {
        node("page.totalElements").isNumber.isEqualTo(BigDecimal(1))
        node("_embedded.branchMerges") {
          isArray.hasSize(1)
          node("[0]") {
            node("sourceBranchName").isEqualTo("merge-branch")
            node("targetBranchName").isEqualTo("main")
            node("keyAdditionsCount").isEqualTo(0)
            node("keyDeletionsCount").isEqualTo(0)
            node("keyModificationsCount").isEqualTo(0)
            node("keyUnresolvedConflictsCount").isEqualTo(0)
          }
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deletes branch merge`() {
    performProjectAuthDelete("branches/merge/${testData.mergedBranchMerge.id}").andIsOk

    branchMergeRepository.findActiveMerge(testData.project.id, testData.mergedBranchMerge.id).assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `dry-run merges feature branch into main`() {
    initConflicts()

    var mergeId: Int
    performProjectAuthPost(
      "branches/merge/preview",
      mapOf(
        "sourceBranchId" to testData.featureBranch.id,
      ),
    ).let {
      it.andIsOk.andAssertThatJson {
        node("id").isValidId
      }
      mergeId = it.andReturn().mapResponseTo<Map<String, Any>>()["id"]!! as Int
    }

    // test merge stats
    performProjectAuthGet(
      "branches/merge/$mergeId/preview",
    ).andIsOk.andAssertThatJson {
      node("keyModificationsCount").isEqualTo(0)
      node("keyAdditionsCount").isEqualTo(0)
      node("keyDeletionsCount").isEqualTo(0)
      node("keyUnresolvedConflictsCount").isEqualTo(1)
    }

    // test conflicted keys data
    performProjectAuthGet(
      "branches/merge/$mergeId/conflicts",
    ).andIsOk.andAssertThatJson {
      node("page.totalElements").isNumber.isEqualTo(BigDecimal(1))
      node("_embedded.branchMergeConflicts") {
        isArray.hasSize(1)
        node("[0]") {
          node("resolution").isNull()
          node("sourceKey") {
            node("keyName").isEqualTo("conflict-key")
            node("keyId").isValidId
            node("keyDescription").isEqualTo("conflict feature key description")
            node("translations.en.text").isEqualTo("new translation")
          }
          node("targetKey") {
            node("keyName").isEqualTo("conflict-key")
            node("keyId").isValidId
            node("keyDescription").isEqualTo("conflict key description")
            node("translations.en.text").isEqualTo("main translation")
          }
        }
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `gets single merge change`() {
    initConflicts()

    // Create merge
    val mergeResult =
      performProjectAuthPost(
        "branches/merge/preview",
        mapOf("sourceBranchId" to testData.featureBranch.id),
      ).andIsOk.andReturn().mapResponseTo<Map<String, Any>>()
    val mergeId = mergeResult["id"]!! as Int

    // Get all changes to find the change ID
    val changesResult =
      performProjectAuthGet("branches/merge/$mergeId/changes?type=CONFLICT")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()

    @Suppress("UNCHECKED_CAST")
    val changes =
      (changesResult["_embedded"] as Map<String, Any>)["branchMergeChanges"] as List<Map<String, Any>>
    val changeId = changes[0]["id"] as Int

    // Get single change
    performProjectAuthGet("branches/merge/$mergeId/changes/$changeId")
      .andIsOk
      .andAssertThatJson {
        node("id").isEqualTo(changeId)
        node("type").isEqualTo("CONFLICT")
        node("resolution").isNull()
        node("sourceKey") {
          node("keyName").isEqualTo("conflict-key")
        }
        node("targetKey") {
          node("keyName").isEqualTo("conflict-key")
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `gets single merge change after resolution`() {
    initConflicts()

    // Create merge
    val mergeResult =
      performProjectAuthPost(
        "branches/merge/preview",
        mapOf("sourceBranchId" to testData.featureBranch.id),
      ).andIsOk.andReturn().mapResponseTo<Map<String, Any>>()
    val mergeId = mergeResult["id"]!! as Int

    // Get all changes to find the change ID
    val changesResult =
      performProjectAuthGet("branches/merge/$mergeId/changes?type=CONFLICT")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()

    @Suppress("UNCHECKED_CAST")
    val changes =
      (changesResult["_embedded"] as Map<String, Any>)["branchMergeChanges"] as List<Map<String, Any>>
    val changeId = changes[0]["id"] as Int

    // Resolve the conflict
    performProjectAuthPut(
      "branches/merge/$mergeId/resolve",
      mapOf("changeId" to changeId, "resolve" to "SOURCE"),
    ).andIsOk

    // Get single change - should show resolution and merged key
    performProjectAuthGet("branches/merge/$mergeId/changes/$changeId")
      .andIsOk
      .andAssertThatJson {
        node("id").isEqualTo(changeId)
        node("type").isEqualTo("CONFLICT")
        node("resolution").isEqualTo("SOURCE")
        node("effectiveResolution").isEqualTo("SOURCE")
        node("mergedKey") {
          node("keyName").isEqualTo("conflict-key")
          node("translations.en.text").isEqualTo("new translation")
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns not found for non-existent change`() {
    initConflicts()

    // Create merge
    val mergeResult =
      performProjectAuthPost(
        "branches/merge/preview",
        mapOf("sourceBranchId" to testData.featureBranch.id),
      ).andIsOk.andReturn().mapResponseTo<Map<String, Any>>()
    val mergeId = mergeResult["id"]!! as Int

    performProjectAuthGet("branches/merge/$mergeId/changes/999999")
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)
  }

  @Test
  @ProjectApiKeyAuthTestMethod
  fun `finds branch by name`() {
    performProjectAuthGet("branches/find?name=feature-branch").andIsOk.andAssertThatJson {
      node("name").isEqualTo("feature-branch")
      node("isProtected").isEqualTo(false)
      node("isDefault").isEqualTo(false)
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod
  fun `find returns default branch when name not provided`() {
    performProjectAuthGet("branches/find").andIsOk.andAssertThatJson {
      node("name").isEqualTo("main")
      node("isDefault").isEqualTo(true)
      node("isProtected").isEqualTo(true)
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod
  fun `find returns 404 for non-existent branch`() {
    performProjectAuthGet("branches/find?name=non-existent")
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_NOT_FOUND)
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `accepts valid branch names`() {
    val validNames =
      listOf(
        "ab",
        "my-feature",
        "feature123",
        "my-feature-branch",
        "my_feature_branch",
        "my/branch",
        "my/sub/branch",
        ".hidden",
        "my-feature.",
        "v1.0.0",
        "my.feature.branch",
      )

    validNames.forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsOk
      // Delete branch to allow next creation
      val branch = branchRepository.findActiveByProjectIdAndName(testData.project.id, name)
      branch?.let { branchRepository.delete(it) }
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `rejects branch names with uppercase`() {
    listOf("Feature", "BRANCH", "myBranch").forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsBadRequest
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `rejects branch names with invalid start or end characters`() {
    listOf("-branch", "_branch", "/branch", "branch-", "branch_", "branch/").forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsBadRequest
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `rejects branch names with consecutive slashes or dots`() {
    listOf("feature//branch", "feature..branch").forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsBadRequest
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `rejects branch names with dot after slash`() {
    listOf("feature/.hidden", "a/.b").forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsBadRequest
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `rejects branch names ending with dot lock`() {
    listOf("branch.lock", "feature/branch.lock").forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsBadRequest
    }
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `rejects branch names with disallowed characters`() {
    listOf("feature branch", "feature@branch", "feature#branch").forEach { name ->
      performProjectAuthPost(
        "branches",
        mapOf(
          "name" to name,
          "originBranchId" to testData.mainBranch.id,
        ),
      ).andIsBadRequest
    }
  }

  private fun createConflictKeys(): Pair<Key, Key> {
    fun createKey(
      name: String,
      branch: Branch,
      translation: String,
      description: String,
    ) = testData.projectBuilder
      .addKey {
        this.name = name
        this.branch = branch
      }.build keyBuilder@{
        addTranslation("en", translation).build {
          this@keyBuilder.self.translations.add(self)
        }
        addMeta { this.description = description }
      }.self

    val conflictKeyMain =
      createKey(
        name = "conflict-key",
        branch = testData.mainBranch,
        translation = "old translation",
        description = "conflict key description",
      )

    val conflictKeyFeature =
      createKey(
        name = "conflict-key",
        branch = testData.featureBranch,
        translation = "old translation",
        description = "conflict feature key description",
      )

    keyService.save(conflictKeyMain)
    translationService.save(conflictKeyMain.translations.first { it.language.tag == "en" })
    keyService.save(conflictKeyFeature)
    translationService.save(conflictKeyFeature.translations.first { it.language.tag == "en" })

    return Pair(conflictKeyMain, conflictKeyFeature)
  }

  private fun updateKeyTranslation(
    key: Key,
    value: String,
  ) {
    val managedKey = keyService.get(key.id)
    val translation = translationService.getOrCreate(managedKey, testData.englishLanguage)
    translationService.setTranslationText(translation, value)
  }

  private fun createBranchesOneByObe(project: Project) {
    defaultBranchCreator.create(project)
    val refreshed = project.refresh()
    val defaultBranch = refreshed.getDefaultBranch()!!
    branchService.createBranch(refreshed.id, "first-branch", defaultBranch.id, testData.user)
    branchService.createBranch(refreshed.id, "second-branch", defaultBranch.id, testData.user)
    branchService.createBranch(refreshed.id, "third-branch", defaultBranch.id, testData.user)
  }

  private fun initConflicts(): Pair<Key, Key> {
    val keys = createConflictKeys()
    branchSnapshotService.createInitialSnapshot(
      testData.project.id,
      testData.mainBranch,
      testData.featureBranch,
    )
    updateKeyTranslation(keys.first, "main translation")
    updateKeyTranslation(keys.second, "new translation")
    return keys
  }

  private fun Branch.refresh(): Branch? {
    return branchRepository.findByIdOrNull(this.id)
  }

  private fun Project.refresh(): Project {
    return projectRepository.findWithBranches(this.id)!!
  }
}
