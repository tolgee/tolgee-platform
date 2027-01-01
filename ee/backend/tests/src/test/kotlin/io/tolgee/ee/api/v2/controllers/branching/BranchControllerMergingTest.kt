package io.tolgee.ee.api.v2.controllers.branching

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.BranchMergeBaselineTestData
import io.tolgee.development.testDataBuilder.data.BranchMergeTestData
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.repository.branching.BranchMergeChangeRepository
import io.tolgee.ee.repository.branching.BranchMergeRepository
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.service.branching.BranchServiceImpl
import io.tolgee.ee.service.branching.BranchSnapshotService
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.key.Key
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.domain.PageRequest
import org.springframework.data.repository.findByIdOrNull
import org.springframework.test.web.servlet.ResultActions

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
class BranchControllerMergingTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: BranchMergeBaselineTestData

  @Autowired
  lateinit var branchRepository: BranchRepository

  @Autowired
  lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  lateinit var branchMergeRepository: BranchMergeRepository

  @Autowired
  lateinit var branchMergeChangeRepository: BranchMergeChangeRepository

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var branchService: BranchServiceImpl

  @BeforeEach
  fun setup() {
    testData = BranchMergeBaselineTestData()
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
  fun `lastMerge resolves to the highest-id merge`() {
    val branch =
      branchRepository.findActiveWithLatestMerge(
        testData.projectBuilder.self.id,
        testData.conflictsBranch.id,
      )
    branch!!
      .lastMerge!!
      .id.assert
      .isEqualTo(testData.mergedConflictBranchMerge.id)
    branch.lastMerge!!
      .id.assert
      .isGreaterThan(testData.conflictBranchMerge.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `branch list resolves each branch's own latest merge`() {
    val branches = branchService.getBranches(testData.projectBuilder.self.id, PageRequest.of(0, 20), null)
    val conflicts = branches.content.first { it.id == testData.conflictsBranch.id }
    val feature = branches.content.first { it.id == testData.featureBranch.id }
    // featureBranchMerge owns the globally-highest merge id, so a query that filters to the single
    // global max would null out conflictsBranch's lastMerge — this assertion pins per-branch resolution.
    conflicts.lastMerge!!
      .id.assert
      .isEqualTo(testData.mergedConflictBranchMerge.id)
    feature.lastMerge!!
      .id.assert
      .isEqualTo(testData.featureBranchMerge.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `branch list resolves each branch's own latest update`() {
    val updateOfFeature = branchService.dryRunMerge(testData.mainBranch.refresh(), testData.featureBranch.refresh())
    val updateOfConflicts = branchService.dryRunMerge(testData.mainBranch.refresh(), testData.conflictsBranch.refresh())
    val branches = branchService.getBranches(testData.project.id, PageRequest.of(0, 20), null)
    branches.content
      .filter { it.lastUpdate != null }
      .associate { it.id to it.lastUpdate!!.id }
      .assert
      .isEqualTo(
        mapOf(
          testData.featureBranch.id to updateOfFeature.id,
          testData.conflictsBranch.id to updateOfConflicts.id,
        ),
      )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `resolves merge conflict`() {
    val keys = createConflictKeys()
    val change = createMergeWithConflict(keys.second, keys.first)
    val mergeId = change.branchMerge.id

    performProjectAuthGet("branches/merge/$mergeId/conflicts")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.branchMergeConflicts") {
          node("[0].id").isEqualTo(change.id)
          node("[0].resolution").isNull()
        }
      }

    performProjectAuthPut(
      "branches/merge/$mergeId/resolve",
      ResolveBranchMergeConflictRequest(
        changeId = change.id,
        resolve = BranchKeyMergeResolutionType.SOURCE,
      ),
    ).andIsOk

    performProjectAuthGet("branches/merge/$mergeId/conflicts")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.branchMergeConflicts") {
          node("[0].resolution").isEqualTo("SOURCE")
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merges resolved feature branch into main`() {
    val keys = initConflicts()
    // wait for revision numbers of branches to increase after conflict keys are created
    waitForNotThrowing(timeout = 10000, pollTime = 250) {
      testData.featureBranch
        .refresh()
        .revision.assert
        .isGreaterThan(0)
      testData.mainBranch
        .refresh()
        .revision.assert
        .isGreaterThan(0)
    }
    val change =
      createMergeWithConflict(
        keys.second,
        keys.first,
        BranchKeyMergeResolutionType.SOURCE,
      )
    val mergeId = change.branchMerge.id

    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    translationService
      .find(
        keys.first.translations
          .first()
          .id,
      )!!
      .text.assert
      .isEqualTo("new translation")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merge activity includes source and target branch names in params`() {
    val keys = initConflicts()
    waitForNotThrowing(timeout = 10000, pollTime = 250) {
      testData.featureBranch
        .refresh()
        .revision.assert
        .isGreaterThan(0)
      testData.mainBranch
        .refresh()
        .revision.assert
        .isGreaterThan(0)
    }
    val change =
      createMergeWithConflict(
        keys.second,
        keys.first,
        BranchKeyMergeResolutionType.SOURCE,
      )
    val mergeId = change.branchMerge.id

    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk

    waitForNotThrowing(timeout = 5000, pollTime = 250) {
      performProjectAuthGet("activity")
        .andIsOk
        .andAssertThatJson {
          node("_embedded.activities") {
            isArray.isNotEmpty
            node("[0].type").isEqualTo("BRANCH_MERGE")
            node("[0].params.source").isEqualTo("feature")
            node("[0].params.target").isEqualTo("main")
          }
        }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `applying an update records BRANCH_UPDATE with origin as source`() {
    applyUpdateFromOrigin()
    waitForNotThrowing(timeout = 5000, pollTime = 250) {
      performProjectAuthGet("activity").andIsOk.andAssertThatJson {
        node("_embedded.activities[0].type").isEqualTo("BRANCH_UPDATE")
        node("_embedded.activities[0].params.source").isEqualTo(testData.mainBranch.name)
        node("_embedded.activities[0].params.target").isEqualTo(testData.featureBranch.name)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `activity of a merge that swaps key names has the original names`() {
    createInitialSnapshot()
    val (keyA, keyB) = testData.featureShopKeyA to testData.featureShopKeyB
    renameInShop(keyA, "temporary")
    renameInShop(keyB, "a")
    renameInShop(keyA, "b")
    val mergeId = createMergePreview(testData.featureBranch.id)
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to false)).andIsOk

    waitForNotThrowing(timeout = 5000, pollTime = 250) {
      executeInNewTransaction {
        renamesInLastRevision().assert.isEqualTo(
          mapOf(
            testData.mainShopKeyA.id to ("a" to "b"),
            testData.mainShopKeyB.id to ("b" to "a"),
          ),
        )
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  @Suppress("UNCHECKED_CAST")
  fun `branch list shows the update on the child and not as the origin's merge`() {
    applyUpdateFromOrigin()
    val branches =
      performProjectAuthGet("branches")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
        .let { (it["_embedded"] as Map<*, *>)["branches"] as List<Map<String, Any?>> }
    val feature = branches.first { it["name"] == testData.featureBranch.name }
    val update = feature["update"] as Map<*, *>
    update["sourceBranchName"].assert.isEqualTo(testData.mainBranch.name)
    update["mergedAt"].assert.isNotNull
    branches.first { it["name"] == testData.mainBranch.name }["merge"].assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  @Suppress("UNCHECKED_CAST")
  fun `branch list shows a pending update on the child`() {
    val previewId = createMergePreview(testData.mainBranch.id, testData.featureBranch.id)
    val branches =
      performProjectAuthGet("branches")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
        .let { (it["_embedded"] as Map<*, *>)["branches"] as List<Map<String, Any?>> }
    val update = branches.first { it["name"] == testData.featureBranch.name }["update"] as Map<*, *>
    (update["id"] as Number).toLong().assert.isEqualTo(previewId)
    update["mergedAt"].assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refreshes merge preview without losing resolved conflicts`() {
    branchSnapshotService.createInitialSnapshot(
      testData.project.id,
      testData.mainBranch,
      testData.conflictsBranch,
    )
    // we have to modify the same keys to
    updateKeyTranslation(testData.mainConflictKey, "main translation")
    updateKeyTranslation(testData.conflictsBranchKey, "new translation")

    performProjectAuthGet("branches/merge/${testData.conflictBranchMerge.id}/preview")
      .andIsOk
      .andAssertThatJson {
        node("outdated").isEqualTo(true)
        node("keyResolvedConflictsCount").isEqualTo(1)
      }

    performProjectAuthPost("branches/merge/${testData.conflictBranchMerge.id}/refresh")
      .andIsOk
      .andAssertThatJson {
        node("outdated").isEqualTo(false)
        node("keyResolvedConflictsCount").isEqualTo(1)
        node("keyUnresolvedConflictsCount").isEqualTo(0)
      }

    performProjectAuthGet("branches/merge/${testData.conflictBranchMerge.id}/conflicts")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.branchMergeConflicts") {
          node("[0].resolution").isEqualTo("SOURCE")
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merge changes include merged key and changed translations`() {
    createInitialSnapshot()
    updateKeyTranslation(testData.featureKeyToUpdate, "Updated text")

    val mergeId = createMergePreview(testData.featureBranch.id)

    performProjectAuthGet("branches/merge/$mergeId/changes?type=UPDATE")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.branchMergeChanges") {
          isArray.hasSize(1)
          node("[0].sourceKey.keyName").isEqualTo(BranchMergeTestData.UPDATE_KEY_NAME)
          node("[0].mergedKey.translations.en.text").isEqualTo("Updated text")
          node("[0].changedTranslations").isArray.hasSize(1)
          node("[0].changedTranslations[0]").isEqualTo("en")
          node("[0].effectiveResolution").isEqualTo("SOURCE")
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merge changes show a rename in the merged key`() {
    createInitialSnapshot()
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    val mergeId = createMergePreview(testData.featureBranch.id)
    performProjectAuthGet("branches/merge/$mergeId/changes?type=UPDATE").andAssertThatJson {
      node("_embedded.branchMergeChanges[0].mergedKey.keyName").isEqualTo("renamed-key")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merged key of a re-created target key keeps the edits of the target`() {
    createInitialSnapshot()
    keyService.hardDelete(testData.mainGermanKey.id)
    val translations = mapOf("en" to "Base", "de" to "Main edit")
    val dto = CreateKeyDto(BranchMergeBaselineTestData.GERMAN_KEY_NAME, translations = translations, branch = "main")
    keyService.create(testData.project, dto)
    updateKeyTranslation(testData.featureGermanKey, "Feature edit")
    val mergeId = createMergePreview(testData.featureBranch.id)
    performProjectAuthGet("branches/merge/$mergeId/changes?type=UPDATE").andAssertThatJson {
      node("_embedded.branchMergeChanges[0].mergedKey.translations") {
        node("en.text").isEqualTo("Feature edit")
        node("de.text").isEqualTo("Main edit")
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merged key of a key created on both branches stays as the target when the target is kept`() {
    createInitialSnapshot()
    val (mainKey, featureKey) = createConflictKeys()
    val german = translationService.getOrCreate(keyService.get(featureKey.id), testData.germanLanguage)
    translationService.setTranslationText(german, "Only on feature")
    val mergeId = createMergePreview(testData.featureBranch.id)
    performProjectAuthPut("branches/merge/$mergeId/resolve-all", mapOf("resolve" to "TARGET")).andIsOk
    performProjectAuthGet("branches/merge/$mergeId/conflicts").andAssertThatJson {
      node("_embedded.branchMergeConflicts[0].mergedKey") {
        node("keyName").isEqualTo(mainKey.name)
        node("translations.de.text").isEqualTo(null)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `apply with an older preview version is rejected`() {
    val mergeId = createPreviewWithModifiedKey()
    val changesOfThePreview =
      listOf<() -> ResultActions>(
        { performProjectAuthPost("branches/merge/$mergeId/refresh", mapOf("filters" to mapOf("tag" to "none"))) },
        { performProjectAuthPost("branches/merge/$mergeId/refresh", mapOf("filters" to mapOf<String, Any>())) },
        { performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("excluded" to false)) },
      )
    changesOfThePreview.forEach { change ->
      val shownVersion = previewVersionOf(mergeId)
      change().andIsOk
      performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("previewVersion" to shownVersion))
        .andIsBadRequest
        .andHasErrorMessage(Message.BRANCH_MERGE_REVISION_NOT_VALID)
    }
    performProjectAuthPost(
      "branches/merge/$mergeId/apply",
      mapOf("previewVersion" to previewVersionOf(mergeId)),
    ).andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `exclude is not possible on an applied merge`() {
    val mergeId = testData.mergedConflictBranchMerge.id
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("excluded" to true))
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_NOT_FOUND)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `exclude request without the excluded flag is rejected`() {
    val mergeId = createMergePreview(testData.featureBranch.id)
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("type" to "ADD")).andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview rejects a tag filter longer than a tag can be`() {
    previewWithTagFilter("a".repeat(256)).andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview ignores an empty tag filter`() {
    createInitialSnapshot()
    updateKeyTranslation(testData.featureKeyToUpdate, "Updated text")
    val mergeId = previewWithTagFilter("").andIsOk.andReturn().mapResponseTo<Map<String, Any>>()["id"]
    performProjectAuthGet("branches/merge/$mergeId/preview").andAssertThatJson {
      node("keyModificationsCount").isEqualTo(1)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `conflicts expose merged key after resolve`() {
    initConflicts()
    val mergeId = createMergePreview(testData.featureBranch.id)
    val conflictId = getFirstConflictId(mergeId)

    performProjectAuthPut(
      "branches/merge/$mergeId/resolve",
      ResolveBranchMergeConflictRequest(
        changeId = conflictId,
        resolve = BranchKeyMergeResolutionType.SOURCE,
      ),
    ).andIsOk

    performProjectAuthGet("branches/merge/$mergeId/conflicts")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.branchMergeConflicts") {
          node("[0].resolution").isEqualTo("SOURCE")
          node("[0].effectiveResolution").isEqualTo("SOURCE")
          node("[0].mergedKey.translations.en.text").isEqualTo("new translation")
          node("[0].changedTranslations").isArray.hasSize(1)
          node("[0].changedTranslations[0]").isEqualTo("en")
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `identical values are not marked as changed`() {
    createInitialSnapshot()
    updateKeyTranslation(testData.mainKeyToUpdate, "Same text")
    updateKeyTranslation(testData.featureKeyToUpdate, "Same text")

    val mergeId = createMergePreview(testData.featureBranch.id)

    performProjectAuthGet("branches/merge/$mergeId/changes?type=UPDATE")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.branchMergeChanges") {
          isArray.hasSize(1)
          node("[0].sourceKey.keyName").isEqualTo(BranchMergeTestData.UPDATE_KEY_NAME)
          node("[0].changedTranslations").isArray.hasSize(0)
        }
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merged merge conflicts are not accessible`() {
    val mergeId = testData.mergedConflictBranchMerge.id

    performProjectAuthGet("branches/merge/$mergeId/conflicts")
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_NOT_FOUND)
    performProjectAuthGet("branches/merge/$mergeId/changes")
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_NOT_FOUND)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merged merge conflict resolution is not allowed`() {
    val mergeId = testData.mergedConflictBranchMerge.id
    val changeId = getConflictChangeId(mergeId)

    performProjectAuthPut(
      "branches/merge/$mergeId/resolve",
      ResolveBranchMergeConflictRequest(
        changeId = changeId,
        resolve = BranchKeyMergeResolutionType.SOURCE,
      ),
    ).andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)

    performProjectAuthPut(
      "branches/merge/$mergeId/resolve-all",
      ResolveAllBranchMergeConflictsRequest(
        resolve = BranchKeyMergeResolutionType.SOURCE,
      ),
    ).andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_NOT_FOUND)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `merged merge preview and apply are not allowed`() {
    val mergeId = testData.mergedConflictBranchMerge.id

    performProjectAuthPost("branches/merge/$mergeId/refresh")
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_NOT_FOUND)
    performProjectAuthPost("branches/merge/$mergeId/apply")
      .andIsNotFound
      .andHasErrorMessage(Message.BRANCH_MERGE_NOT_FOUND)
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT])
  fun `apply into protected branch requires protected-modify scope`() {
    val keys = createConflictKeys()
    val change = createMergeWithConflict(keys.second, keys.first, BranchKeyMergeResolutionType.SOURCE)
    performProjectAuthPost("branches/merge/${change.branchMerge.id}/apply").andIsForbidden
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BRANCH_MANAGEMENT, Scope.BRANCH_PROTECTED_MODIFY])
  fun `apply into protected branch passes with protected-modify scope`() {
    val keys = createConflictKeys()
    val change = createMergeWithConflict(keys.second, keys.first, BranchKeyMergeResolutionType.SOURCE)
    performProjectAuthPost("branches/merge/${change.branchMerge.id}/apply").andIsOk
    branchMergeRepository
      .findByIdOrNull(change.branchMerge.id)!!
      .mergedAt.assert
      .isNotNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview with target branch builds an update from origin`() {
    performProjectAuthPost(
      "branches/merge/preview",
      mapOf("sourceBranchId" to testData.mainBranch.id, "targetBranchId" to testData.featureBranch.id),
    ).andIsOk.andAssertThatJson { node("targetBranchName").isEqualTo("feature") }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview of an update is flagged as update, a promote is not`() {
    val updateId = createMergePreview(testData.mainBranch.id, targetBranchId = testData.featureBranch.id)
    performProjectAuthGet("branches/merge/$updateId/preview").andIsOk.andAssertThatJson {
      node("isUpdate").isEqualTo(true)
    }
    val promoteId = createMergePreview(testData.featureBranch.id)
    performProjectAuthGet("branches/merge/$promoteId/preview").andIsOk.andAssertThatJson {
      node("isUpdate").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview without target branch still merges into the origin`() {
    performProjectAuthPost("branches/merge/preview", mapOf("sourceBranchId" to testData.featureBranch.id))
      .andIsOk
      .andAssertThatJson { node("targetBranchName").isEqualTo("main") }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview rejects two branches that are not origin and child`() {
    performProjectAuthPost(
      "branches/merge/preview",
      mapOf("sourceBranchId" to testData.featureBranch.id, "targetBranchId" to testData.conflictsBranch.id),
    ).andIsBadRequest.andHasErrorMessage(Message.BRANCH_MERGE_BRANCHES_NOT_RELATED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  @Suppress("UNCHECKED_CAST")
  fun `exclude endpoint marks changes and the preview counts them`() {
    val mergeId = createPreviewWithModifiedKey()
    val updateId =
      performProjectAuthGet("branches/merge/$mergeId/changes?type=UPDATE")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
        .let { ((it["_embedded"] as Map<*, *>)["branchMergeChanges"] as List<Map<String, Any>>).first()["id"] }
    performProjectAuthPut(
      "branches/merge/$mergeId/exclude",
      mapOf("changeIds" to listOf(updateId), "excluded" to true),
    ).andIsOk
    performProjectAuthGet("branches/merge/$mergeId/changes?type=UPDATE").andIsOk.andAssertThatJson {
      node("_embedded.branchMergeChanges[0].excluded").isEqualTo(true)
    }
    performProjectAuthGet("branches/merge/$mergeId/preview").andIsOk.andAssertThatJson {
      node("keyExcludedCount").isEqualTo(1)
      node("keyExcludedModificationsCount").isEqualTo(1)
      node("keyExcludedAdditionsCount").isEqualTo(0)
      node("keyModificationsCount").isEqualTo(0)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `exclude endpoint without ids marks a whole type and null type means all`() {
    val mergeId = createPreviewWithModifiedKey()
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("type" to "UPDATE", "excluded" to true)).andIsOk
    performProjectAuthGet("branches/merge/$mergeId/preview").andIsOk.andAssertThatJson {
      node("keyModificationsCount").isEqualTo(0)
      node("keyExcludedCount").isEqualTo(1)
    }
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("excluded" to false)).andIsOk
    performProjectAuthGet("branches/merge/$mergeId/preview").andIsOk.andAssertThatJson {
      node("keyExcludedCount").isEqualTo(0)
      node("keyExcludedModificationsCount").isEqualTo(0)
      node("keyModificationsCount").isEqualTo(1)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview stores the filters and refresh keeps them`() {
    val mergeId =
      createMergePreview(
        testData.featureBranch.id,
        filters = mapOf("reviewedOnly" to true, "tag" to "release"),
      )
    performProjectAuthPost("branches/merge/$mergeId/refresh").andIsOk
    performProjectAuthGet("branches/merge/$mergeId/preview").andIsOk.andAssertThatJson {
      node("filters.reviewedOnly").isEqualTo(true)
      node("filters.existingKeysOnly").isEqualTo(false)
      node("filters.tag").isEqualTo("release")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `apply without deleteBranch keeps the source branch of a selective merge`() {
    val mergeId = createPreviewWithModifiedKey()
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("type" to "UPDATE", "excluded" to true)).andIsOk
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    testData.featureBranch
      .refresh()
      .deletedAt.assert
      .isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `apply with deleteBranch deletes the source branch of a selective merge`() {
    val mergeId = createPreviewWithModifiedKey()
    performProjectAuthPut("branches/merge/$mergeId/exclude", mapOf("type" to "UPDATE", "excluded" to true)).andIsOk
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to true)).andIsOk
    testData.featureBranch
      .refresh()
      .deletedAt.assert
      .isNotNull()
  }

  private fun previewWithTagFilter(tag: String) =
    performProjectAuthPost(
      "branches/merge/preview",
      mapOf("sourceBranchId" to testData.featureBranch.id, "filters" to mapOf("tag" to tag)),
    )

  private fun renameInShop(
    key: Key,
    name: String,
  ) {
    executeInNewTransaction {
      val current = keyService.get(key.id)
      keyService.edit(current, name, BranchMergeBaselineTestData.SHOP_NAMESPACE_NAME, current.branch!!.name)
    }
  }

  private fun renamesInLastRevision(): Map<Long, Pair<Any?, Any?>> =
    entityManager
      .createQuery(
        """
        from ActivityModifiedEntity e
        where e.entityClass = 'Key'
          and e.activityRevision.id = (select max(r.id) from ActivityRevision r where r.projectId = :projectId)
        """,
        ActivityModifiedEntity::class.java,
      ).setParameter("projectId", testData.project.id)
      .resultList
      .filter { "name" in it.modifications }
      .associate { it.entityId to it.modifications.getValue("name").let { name -> name.old to name.new } }

  private fun previewVersionOf(mergeId: Long): Long =
    (
      performProjectAuthGet("branches/merge/$mergeId/preview")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any?>>()["previewVersion"] as Number
    ).toLong()

  private fun createInitialSnapshot() {
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
  }

  private fun createPreviewWithModifiedKey(): Long {
    createInitialSnapshot()
    updateKeyTranslation(testData.featureKeyToUpdate, "Updated text")
    return createMergePreview(testData.featureBranch.id)
  }

  private fun createMergeWithConflict(
    sourceKey: Key,
    targetKey: Key,
    resolutionType: BranchKeyMergeResolutionType? = null,
  ): BranchMergeChange {
    lateinit var change: BranchMergeChange
    val sourceBranch = testData.featureBranch.refresh()
    val targetBranch = testData.mainBranch.refresh()
    val branchMerge =
      testData.projectBuilder
        .addBranchMerge {
          this.sourceBranch = sourceBranch
          this.targetBranch = targetBranch
          sourceRevision = sourceBranch.revision
          targetRevision = targetBranch.revision
        }.build {
          change =
            addChange {
              this.change = BranchKeyMergeChangeType.CONFLICT
              this.sourceKey = sourceKey
              this.targetKey = targetKey
              this.resolution = resolutionType
              branchMerge.changes.add(this)
            }.self
        }.self
    branchMergeRepository.save(branchMerge)
    branchMergeChangeRepository.save(change)
    return change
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

  private fun initConflicts(): Pair<Key, Key> {
    val keys = createConflictKeys()
    createInitialSnapshot()
    waitForNotThrowing(timeout = 10000, pollTime = 250) {
      testData.featureBranch
        .refresh()
        .pending.assert.isFalse
    }
    updateKeyTranslation(keys.first, "main translation")
    updateKeyTranslation(keys.second, "new translation")
    return keys
  }

  private fun Branch.refresh(): Branch {
    return branchRepository.findByIdOrNull(this.id)!!
  }

  private fun applyUpdateFromOrigin() {
    val mergeId = createMergePreview(testData.mainBranch.id, testData.featureBranch.id)
    performProjectAuthPut("branches/merge/$mergeId/resolve-all", mapOf("resolve" to "SOURCE")).andIsOk
    performProjectAuthPost("branches/merge/$mergeId/apply", mapOf("deleteBranch" to false)).andIsOk
  }

  private fun createMergePreview(
    sourceBranchId: Long,
    targetBranchId: Long? = null,
    filters: Map<String, Any>? = null,
  ): Long {
    val response =
      performProjectAuthPost(
        "branches/merge/preview",
        mapOf(
          "sourceBranchId" to sourceBranchId,
          "targetBranchId" to targetBranchId,
          "filters" to filters,
        ).filterValues { it != null },
      ).andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  @Suppress("UNCHECKED_CAST")
  private fun getFirstConflictId(mergeId: Long): Long {
    val response =
      performProjectAuthGet("branches/merge/$mergeId/conflicts")
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    val embedded = response["_embedded"] as Map<*, *>
    val conflicts = embedded["branchMergeConflicts"] as List<Map<String, Any>>
    return (conflicts.first()["id"] as Number).toLong()
  }

  private fun getConflictChangeId(mergeId: Long): Long {
    return branchMergeChangeRepository
      .findAll()
      .first { it.branchMerge.id == mergeId && it.change == BranchKeyMergeChangeType.CONFLICT }
      .id
  }
}
