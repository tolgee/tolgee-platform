package io.tolgee.ee.service.branching

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.BranchMergeTestData
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.dtos.request.branching.SetBranchMergeChangesExcludedRequest
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.ee.repository.EeSubscriptionRepository
import io.tolgee.ee.repository.TaskRepository
import io.tolgee.ee.repository.branching.BranchMergeRepository
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.repository.branching.KeySnapshotRepository
import io.tolgee.ee.service.LabelServiceImpl
import io.tolgee.ee.service.eeSubscription.EeSubscriptionServiceImpl
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.Language
import io.tolgee.model.Screenshot
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TaskState
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.key.KeyUsageContextItem
import io.tolgee.model.key.Tag
import io.tolgee.model.key.screenshotReference.KeyInScreenshotPosition
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.model.task.Task
import io.tolgee.model.translation.Label
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import io.tolgee.repository.KeyScreenshotReferenceRepository
import io.tolgee.repository.ScreenshotRepository
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.repository.findByIdOrNull
import java.time.Duration

@SpringBootTest
class BranchMergeServiceTest : AbstractSpringTest() {
  @Autowired
  lateinit var branchService: BranchServiceImpl

  @Autowired
  lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  lateinit var branchRepository: BranchRepository

  @Autowired
  lateinit var branchMergeRepository: BranchMergeRepository

  @Autowired
  lateinit var branchMergeService: BranchMergeService

  @Autowired
  lateinit var keyRepository: KeyRepository

  @Autowired
  lateinit var keySnapshotRepository: KeySnapshotRepository

  @Autowired
  lateinit var labelService: LabelServiceImpl

  @Autowired
  lateinit var taskRepository: TaskRepository

  @Autowired
  lateinit var screenshotRepository: ScreenshotRepository

  @Autowired
  lateinit var keyScreenshotReferenceRepository: KeyScreenshotReferenceRepository

  @Autowired
  lateinit var eeSubscriptionServiceImpl: EeSubscriptionServiceImpl

  @Autowired
  lateinit var eeSubscriptionRepository: EeSubscriptionRepository

  private lateinit var testData: BranchMergeTestData

  private val additionKeyName = "feature-only-key"
  private val additionValue = "Feature branch only value"
  private val updatedValue = "Feature branch updated text"

  @BeforeEach
  fun setup() {
    // Clear any existing subscription to avoid key limit issues from other tests
    executeInNewTransaction {
      eeSubscriptionRepository.deleteAll()
    }
    testData = BranchMergeTestData()
    testDataService.saveTestData(testData.root)
    branchSnapshotService.createInitialSnapshot(
      testData.project.id,
      testData.mainBranch,
      testData.featureBranch,
    )
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `dry-run update from origin offers the origin change as an update on the child`() {
    updateKeyTranslation(testData.mainKeyToUpdate, "Hotfix on main")
    val merge = dryRunUpdateFromMain()
    merge.isUpdate.assert.isTrue()
    val update = merge.changes.single { it.change == BranchKeyMergeChangeType.UPDATE }
    update.sourceKey!!
      .id.assert
      .isEqualTo(testData.mainKeyToUpdate.id)
    update.targetKey!!
      .id.assert
      .isEqualTo(testData.featureKeyToUpdate.id)
    merge.changes
      .filter { it.change != BranchKeyMergeChangeType.UPDATE }
      .assert
      .isEmpty()
  }

  @Test
  fun `dry-run update from origin leaves a child-only key alone`() {
    createFeatureOnlyKey()
    val merge = dryRunUpdateFromMain()
    merge.changes.assert.isEmpty()
  }

  @Test
  fun `dry-run update from origin does not resurrect a key deleted on the child`() {
    deleteFeatureKey()
    val merge = dryRunUpdateFromMain()
    merge.changes.assert.isEmpty()
  }

  @Test
  fun `dry-run detects additions, updates and deletions`() {
    val merge = prepareMergeScenario()

    val additions = merge.changes.filter { it.change == BranchKeyMergeChangeType.ADD }
    val deletions = merge.changes.filter { it.change == BranchKeyMergeChangeType.DELETE }
    val updates = merge.changes.filter { it.change == BranchKeyMergeChangeType.UPDATE }

    additions.assert.hasSize(1)
    additions
      .first()
      .sourceKey!!
      .name.assert
      .isEqualTo(additionKeyName)
    additions
      .first()
      .resolution.assert
      .isEqualTo(BranchKeyMergeResolutionType.SOURCE)

    deletions.assert.hasSize(1)
    deletions
      .first()
      .targetKey!!
      .name.assert
      .isEqualTo(BranchMergeTestData.DELETE_KEY_NAME)

    updates.assert.hasSize(1)
    updates
      .first()
      .sourceKey!!
      .name.assert
      .isEqualTo(BranchMergeTestData.UPDATE_KEY_NAME)
    updates
      .first()
      .resolution.assert
      .isEqualTo(BranchKeyMergeResolutionType.SOURCE)
  }

  @Test
  fun `dry-run marks key as conflict when translations are changed on both branches`() {
    val mainConflictValue = "Main side conflict change"
    val featureConflictValue = "Feature side conflict change"

    updateKeyTranslation(testData.mainConflictKey, mainConflictValue)
    updateKeyTranslation(testData.featureConflictKey, featureConflictValue)

    val merge =
      branchService.dryRunMerge(
        testData.featureBranch.refresh()!!,
        testData.mainBranch.refresh()!!,
      )

    val conflicts = merge.changes.filter { it.change == BranchKeyMergeChangeType.CONFLICT }
    conflicts.assert.hasSize(1)
    conflicts
      .first()
      .sourceKey!!
      .name.assert
      .isEqualTo(BranchMergeTestData.CONFLICT_KEY_NAME)
    conflicts
      .first()
      .targetKey!!
      .name.assert
      .isEqualTo(BranchMergeTestData.CONFLICT_KEY_NAME)
    conflicts
      .first()
      .resolution.assert
      .isNull()
  }

  @Test
  fun `dry-run detects language replacement even when translation count stays equal`() {
    prepareFeatureKeyLanguageReplacement("de", "German", "Neue Ubersetzung")

    val merge =
      branchService.dryRunMerge(
        testData.featureBranch.refresh()!!,
        testData.mainBranch.refresh()!!,
      )

    merge.changes
      .filter { it.change == BranchKeyMergeChangeType.UPDATE }
      .mapNotNull { it.sourceKey?.name }
      .assert
      .contains(BranchMergeTestData.UPDATE_KEY_NAME)
  }

  @Test
  fun `dry-run treats deleted and re-added key as update`() {
    reAddFeatureDeletedKey()

    val merge =
      branchService.dryRunMerge(
        testData.featureBranch.refresh()!!,
        testData.mainBranch.refresh()!!,
      )

    merge.changes
      .filter { it.change == BranchKeyMergeChangeType.ADD }
      .mapNotNull { it.sourceKey?.name }
      .assert
      .doesNotContain(BranchMergeTestData.DELETE_KEY_NAME)

    merge.changes
      .filter { it.change == BranchKeyMergeChangeType.UPDATE }
      .mapNotNull { it.sourceKey?.name }
      .assert
      .contains(BranchMergeTestData.DELETE_KEY_NAME)
  }

  @Test
  fun `apply merge - propagates additions, updates and deletions`() {
    val merge = prepareMergeScenario()
    applyMerge(merge)

    testData.mainBranch.findKey(additionKeyName).let {
      it.assert.isNotNull()
      it!!.enTranslation().assert.isEqualTo(additionValue)
    }

    testData.mainKeyToUpdate
      .enTranslation()
      .assert
      .isEqualTo(updatedValue)

    testData.mainBranch
      .findKey(testData.mainKeyToDelete.name)
      .assert
      .isNull()

    executeInNewTransaction {
      val finalized = branchMergeRepository.findByIdOrNull(merge.id)!!
      finalized.mergedAt.assert.isNotNull()
      finalized.changes.assert.hasSize(0)
    }
  }

  @Test
  fun `apply merge - keeps branch and resets snapshot`() {
    val merge = prepareMergeScenario()
    branchService.applyMerge(testData.project.id, merge.id, false)

    val refreshedBranch = testData.featureBranch.refresh()!!
    refreshedBranch.deletedAt.assert.isNull()
    refreshedBranch.deletedAt.assert.isNull()
    testData.featureOpenTask
      .refresh()
      .state.assert
      .isEqualTo(TaskState.NEW)
    testData.featureFinishedTask
      .refresh()
      .state.assert
      .isEqualTo(TaskState.FINISHED)

    // dry-run again and validate no changes are present
    val newMerge = dryRunFeatureBranchMerge()
    newMerge.changes.size.assert
      .isEqualTo(0)
  }

  @Test
  fun `apply merge - soft-deletes the target key so it can be restored`() {
    val merge = prepareMergeScenario()
    applyMerge(merge)
    val deleted = keyRepository.findById(testData.mainKeyToDelete.id).orElseThrow()
    deleted.deletedAt.assert.isNotNull()
    testData.mainBranch
      .findKey(testData.mainKeyToDelete.name)
      .assert
      .isNull()
  }

  @Test
  fun `apply merge - a restored key is not deleted again by the next merge`() {
    branchService.applyMerge(testData.project.id, prepareMergeScenario().id, false)
    keyService.restoreKeys(listOf(testData.mainKeyToDelete.id), testData.project.id)
    val next = dryRunFeatureBranchMerge()
    next.changes
      .filter { it.change == BranchKeyMergeChangeType.DELETE }
      .assert
      .isEmpty()
  }

  @Test
  fun `apply merge - never deletes a protected source branch`() {
    val merge = prepareMergeScenario()
    branchService.setProtected(testData.project.id, testData.featureBranch.id, true)
    branchService.refreshMerge(testData.project.id, merge.id)
    branchService.applyMerge(testData.project.id, merge.id, true)
    testData.featureBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
  }

  @Test
  fun `apply merge - update from origin never deletes a branch`() {
    updateKeyTranslation(testData.mainKeyToUpdate, "Hotfix on main")
    val merge = dryRunUpdateFromMain()
    branchService.applyMerge(testData.project.id, merge.id, true)
    testData.mainBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
    testData.featureBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
    testData.featureKeyToUpdate
      .refresh()
      .enTranslation()
      .assert
      .isEqualTo("Hotfix on main")
  }

  @Test
  fun `apply merge - update from origin advances the child snapshot`() {
    updateKeyTranslation(testData.mainKeyToUpdate, "Hotfix on main")
    val merge = dryRunUpdateFromMain()
    branchService.applyMerge(testData.project.id, merge.id, false)
    dryRunUpdateFromMain().changes.assert.isEmpty()
  }

  @Test
  fun `update from origin then promote reports no change`() {
    updateKeyTranslation(testData.mainKeyToUpdate, "Hotfix on main")
    val update = dryRunUpdateFromMain()
    update.changes.assert.hasSize(1)
    branchService.applyMerge(testData.project.id, update.id, false)
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `conflict resolved as keep target is not offered again`() {
    updateKeyTranslation(testData.mainConflictKey, "Main side")
    updateKeyTranslation(testData.featureConflictKey, "Feature side")
    val merge = dryRunFeatureBranchMerge()
    val conflict = merge.changes.single { it.change == BranchKeyMergeChangeType.CONFLICT }
    branchService.resolveConflict(
      testData.project.id,
      merge.id,
      ResolveBranchMergeConflictRequest(conflict.id, BranchKeyMergeResolutionType.TARGET),
    )
    branchService.applyMerge(testData.project.id, merge.id, false)
    testData.mainConflictKey
      .refresh()
      .enTranslation()
      .assert
      .isEqualTo("Main side")
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `key deleted on child survives an update and is offered as deletion by the next promote`() {
    deleteFeatureKey()
    val update = dryRunUpdateFromMain()
    branchService.applyMerge(testData.project.id, update.id, false)
    branchSnapshotService
      .getSnapshotKeys(testData.featureBranch.id)
      .map { it.name }
      .assert
      .contains(BranchMergeTestData.DELETE_KEY_NAME)
    val promote = dryRunFeatureBranchMerge()
    promote.changes
      .single { it.change == BranchKeyMergeChangeType.DELETE }
      .targetKey!!
      .name.assert
      .isEqualTo(BranchMergeTestData.DELETE_KEY_NAME)
  }

  @Test
  fun `update from origin deletes a key deleted on origin and the next promote reports no change`() {
    keyService.hardDelete(testData.mainKeyToDelete.id)
    val update = dryRunUpdateFromMain()
    update.changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.DELETE)
    branchService.applyMerge(testData.project.id, update.id, false)
    keyRepository
      .findById(testData.featureKeyToDelete.id)
      .orElseThrow()
      .deletedAt.assert
      .isNotNull()
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - update of a nested branch never deletes its non-default origin`() {
    val sub = branchService.createBranch(testData.project.id, "sub", testData.featureBranch.id, testData.user)
    updateKeyTranslation(testData.featureKeyToUpdate, "Feature hotfix")
    val merge = branchService.dryRunMerge(testData.featureBranch.refresh()!!, sub.refresh()!!)
    branchService.applyMerge(testData.project.id, merge.id, true)
    testData.featureBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
    sub
      .refresh()!!
      .deletedAt.assert
      .isNull()
    sub
      .findKey(testData.featureKeyToUpdate.name)!!
      .enTranslation()
      .assert
      .isEqualTo("Feature hotfix")
  }

  @Test
  fun `apply merge - moves finished and cancels unfinished tasks when deleting branch`() {
    val merge = prepareMergeScenario()
    branchService.applyMerge(testData.project.id, merge.id, true)

    waitForNotThrowing(timeout = 10000, pollTime = 100) {
      branchRepository.findByIdOrNull(testData.featureBranch.id).assert.isNull()
    }

    testData.featureOpenTask
      .refresh()
      .let { task ->
        task.state.assert.isEqualTo(TaskState.CANCELED)
        task.branch!!
          .id.assert
          .isEqualTo(testData.mainBranch.id)
        task.originBranchName.assert
          .isEqualTo(testData.featureBranch.name)
      }
    testData.featureFinishedTask
      .refresh()
      .let { task ->
        task.state.assert.isEqualTo(TaskState.FINISHED)
        task.branch!!
          .id.assert
          .isEqualTo(testData.mainBranch.id)
        task.originBranchName.assert
          .isEqualTo(testData.featureBranch.name)
      }
  }

  @Test
  fun `merge view reports uncompleted task count`() {
    val merge = prepareMergeScenario()

    branchService
      .getBranchMergeView(testData.project.id, merge.id)
      .uncompletedTasksCount
      .assert
      .isEqualTo(1)
  }

  @Test
  fun `apply merge - tags merge correctly`() {
    val mainRevisionBefore = testData.mainBranch.refresh()!!.revision
    val featureRevisionBefore = testData.featureBranch.refresh()!!.revision

    // remove one tag from each key
    removeTagFromKey(testData.mainKeyToUpdate, testData.tag1)
    removeTagFromKey(testData.featureKeyToUpdate, testData.tag2)
    // add one to the feature key
    addTagToKey(testData.featureKeyToUpdate, "xyz")

    // Wait for async branch revision updates to complete
    waitForNotThrowing(timeout = 10000, pollTime = 100) {
      testData.mainBranch
        .refresh()!!
        .revision.assert
        .isGreaterThan(mainRevisionBefore)
      testData.featureBranch
        .refresh()!!
        .revision.assert
        .isGreaterThan(featureRevisionBefore)
    }

    dryRunAndMergeFeatureBranch()

    // the main key should have one tag
    val key =
      testData.mainKeyToUpdate
        .refresh()
    // only tag3 and xyz remains after merge
    key
      .keyMeta!!
      .tags
      .let { tags ->
        tags.assert.hasSize(2)
        tags.map { it.name }.assert.containsExactlyInAnyOrder("ghi", "xyz")
      }
  }

  @Test
  fun `apply merge - labels merge correctly`() {
    val mainTranslation = getTranslation(testData.mainKeyToUpdate, testData.englishLanguage)
    val featureTranslation = getTranslation(testData.featureKeyToUpdate, testData.englishLanguage)

    val mainRevisionBefore = testData.mainBranch.refresh()!!.revision
    val featureRevisionBefore = testData.featureBranch.refresh()!!.revision

    setLabels(mainTranslation, testData.label2, testData.label3)
    setLabels(featureTranslation, testData.label1, testData.label3, testData.label4)

    // Wait for async branch revision updates to complete
    waitForNotThrowing(timeout = 10000, pollTime = 100) {
      testData.mainBranch
        .refresh()!!
        .revision.assert
        .isGreaterThan(mainRevisionBefore)
      testData.featureBranch
        .refresh()!!
        .revision.assert
        .isGreaterThan(featureRevisionBefore)
    }

    dryRunAndMergeFeatureBranch()

    val mergedTranslation =
      getTranslation(testData.mainKeyToUpdate.refresh(), testData.englishLanguage)
    mergedTranslation.labels
      .let { labels ->
        labels.assert.hasSize(2)
        labels.assert.containsExactlyInAnyOrder(testData.label3, testData.label4)
        labels
          .map { it.name }
          .assert
          .containsExactlyInAnyOrder("dev", "test")
      }
  }

  @Test
  fun `apply merge - screenshots merge correctly`() {
    val mainScreenshot = addScreenshotReference(testData.mainKeyToUpdate)
    val featureScreenshot = addScreenshotReference(testData.featureKeyToUpdate)

    dryRunAndMergeFeatureBranch()

    val mergedReferences = getScreenshotReferences(testData.mainKeyToUpdate.id)
    mergedReferences.assert.hasSize(2)
    mergedReferences
      .map { it.screenshot }
      .assert
      .containsExactlyInAnyOrder(mainScreenshot, featureScreenshot)
  }

  @Test
  fun `dry-run does not re-add key when target deleted but source unchanged`() {
    deleteTargetKey()

    val merge = dryRunFeatureBranchMerge()

    merge.changes
      .filter { it.change == BranchKeyMergeChangeType.ADD }
      .mapNotNull { it.sourceKey?.name }
      .assert
      .doesNotContain(BranchMergeTestData.DELETE_KEY_NAME)
  }

  @Test
  fun `dry-run reports no changes when target key is deleted and source unchanged`() {
    deleteTargetKey()

    val merge = dryRunFeatureBranchMerge()

    merge.changes.assert.isEmpty()
  }

  @Test
  fun `dry-run handles target key deleted and re-created with same name`() {
    val originalName = reCreateTargetKeyWithSameName()

    val merge = dryRunFeatureBranchMerge()

    val changes =
      merge.changes.filter {
        it.sourceKey?.name == originalName || it.targetKey?.name == originalName
      }
    changes.assert.isNotEmpty()
  }

  @Test
  fun `dry-run detects key rename in source branch`() {
    renameFeatureKey("renamed-key")

    val merge = dryRunFeatureBranchMerge()

    val updates = merge.changes.filter { it.change == BranchKeyMergeChangeType.UPDATE }
    updates.assert.isNotEmpty()
  }

  @Test
  fun `dry-run detects key moved to different namespace`() {
    moveFeatureKeyToNamespace("new-namespace")

    val merge = dryRunFeatureBranchMerge()

    val changes =
      merge.changes.filter {
        it.sourceKey?.id == testData.featureKeyToUpdate.id
      }
    changes.assert.isNotEmpty()
  }

  @Test
  fun `dry-run handles namespace deleted and re-created with same name`() {
    prepareNamespaceRecreation()

    val merge = dryRunFeatureBranchMerge()

    merge.changes.assert.isNotEmpty()
  }

  @Test
  fun `dry-run detects conflict when both branches add translations for new language`() {
    addDifferentTranslationsForNewLanguage("fr", "French", "Main French text", "Feature French text")

    val merge = dryRunFeatureBranchMerge()

    val changes =
      merge.changes.filter {
        it.sourceKey?.name == BranchMergeTestData.UPDATE_KEY_NAME
      }
    changes.assert.isNotEmpty()
  }

  @Test
  fun `dry-run detects conflict when both branches create same key name`() {
    val sharedName = "same-name-new-key"
    createKey(sharedName, "Main value", testData.mainBranch)
    createKey(sharedName, "Feature value", testData.featureBranch)

    val merge = dryRunFeatureBranchMerge()

    val conflicts = merge.changes.filter { it.change == BranchKeyMergeChangeType.CONFLICT }
    conflicts.assert.hasSize(1)
    conflicts
      .first()
      .sourceKey!!
      .name.assert
      .isEqualTo(sharedName)
    conflicts
      .first()
      .targetKey!!
      .name.assert
      .isEqualTo(sharedName)
    conflicts
      .first()
      .resolution.assert
      .isNull()
  }

  @Test
  fun `dry-run detects conflict when both branches change screenshot references`() {
    addScreenshotsToBothBranches()

    val merge = dryRunFeatureBranchMerge()

    val changes =
      merge.changes.filter {
        it.sourceKey?.name == BranchMergeTestData.UPDATE_KEY_NAME
      }

    changes.assert.isNotEmpty()
  }

  @Test
  fun `dry-run shows no changes when both branches have identical key with namespace`() {
    val merge = dryRunFeatureBranchMerge()

    // Should have no changes for the namespaced key since both branches have identical key
    val namespacedKeyChanges =
      merge.changes.filter {
        it.sourceKey?.name == BranchMergeTestData.NAMESPACED_KEY_NAME ||
          it.targetKey?.name == BranchMergeTestData.NAMESPACED_KEY_NAME
      }
    namespacedKeyChanges.assert.isEmpty()
  }

  @Test
  fun `dry-run reports no change for an untouched key with description, custom values and screenshot`() {
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `dry-run detects a changed key description`() {
    changeFeatureStableKey { it.keyMeta!!.description = "Shown on the payment button" }
    assertOnlyStableKeyUpdated()
  }

  @Test
  fun `dry-run detects a changed nested custom value`() {
    changeFeatureStableKey {
      it.keyMeta!!.custom =
        mutableMapOf(
          "priority" to 2,
          "ratio" to 0.5,
          "design" to mapOf("node" to "12:34", "frames" to listOf(1, 3)),
        )
    }
    assertOnlyStableKeyUpdated()
  }

  @Test
  fun `dry-run detects a changed usage context`() {
    changeFeatureStableKey { it.keyMeta!!.usageContext = listOf(KeyUsageContextItem("Checkout", "Payment step")) }
    assertOnlyStableKeyUpdated()
  }

  @Test
  fun `merge carries usage context to the target branch and a new branch copies it`() {
    val usageContext = listOf(KeyUsageContextItem("Checkout", "Payment step"))
    changeFeatureStableKey { it.keyMeta!!.usageContext = usageContext }

    dryRunAndMergeFeatureBranch()

    executeInNewTransaction {
      keyService
        .get(testData.mainStableKey.id)
        .keyMeta!!
        .usageContext.assert
        .isEqualTo(usageContext)
    }

    val copy =
      branchService.createBranch(testData.project.id, "usage-context-copy", testData.mainBranch.id, testData.user)
    executeInNewTransaction {
      copy
        .findKey(testData.mainStableKey.name)!!
        .keyMeta!!
        .usageContext.assert
        .isEqualTo(usageContext)
    }
  }

  @Test
  fun `dry-run detects a changed max char limit`() {
    changeFeatureStableKey { it.maxCharLimit = 60 }
    assertOnlyStableKeyUpdated()
  }

  @Test
  fun `dry-run detects a moved screenshot position`() {
    executeInNewTransaction {
      getScreenshotReferences(testData.featureStableKey.id).single().positions =
        mutableListOf(KeyInScreenshotPosition(11, 20, 30, 40))
    }
    assertOnlyStableKeyUpdated()
  }

  @Test
  fun `apply merge - adds translation when source has language that target does not have`() {
    val featureRevisionBefore = testData.featureBranch.refresh()!!.revision

    val germanLanguage = addProjectLanguage("de", "German")
    val germanValue = "Deutsche Übersetzung"

    // Add German translation only to feature branch key
    val featureKey = keyService.get(testData.featureKeyToUpdate.id)
    val featureTranslation = translationService.getOrCreate(featureKey, germanLanguage)
    translationService.setTranslationText(featureTranslation, germanValue)

    // Main branch key should not have the German translation
    translationService
      .find(testData.mainKeyToUpdate, germanLanguage)
      .orElse(null)
      .assert
      .isNull()

    // Wait for async branch revision updates to complete
    waitForNotThrowing(timeout = 10000, pollTime = 100) {
      testData.featureBranch
        .refresh()!!
        .revision.assert
        .isGreaterThan(featureRevisionBefore)
    }

    dryRunAndMergeFeatureBranch()

    // After merge, main branch key should have the German translation
    val mergedTranslation =
      translationService
        .find(testData.mainKeyToUpdate.refresh(), germanLanguage)
        .orElse(null)
    mergedTranslation.assert.isNotNull()
    mergedTranslation!!.text.assert.isEqualTo(germanValue)
  }

  @Test
  fun `apply merge - renames the target key when the source key was renamed`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.UPDATE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    testData.mainKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo("renamed-key")
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `dry-run marks a key renamed differently on both sides as conflict`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "feature-name", null, testData.featureBranch.name)
    keyService.edit(keyService.get(testData.mainKeyToUpdate.id), "main-name", null, testData.mainBranch.name)
    dryRunFeatureBranchMerge()
      .changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.CONFLICT)
  }

  @Test
  fun `apply merge - rename onto an existing target name fails and rolls back`() {
    val clashingName = "rename-clash-name"
    createKey(clashingName, "x", testData.mainBranch)
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), clashingName, null, testData.featureBranch.name)
    deleteFeatureKey()
    val merge = dryRunFeatureBranchMerge()
    assertThrows<BadRequestException> {
      branchService.applyMerge(testData.project.id, merge.id, false)
    }.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
    keyRepository
      .findById(testData.mainKeyToDelete.id)
      .orElseThrow()
      .deletedAt.assert
      .isNull()
    testData.mainKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo(BranchMergeTestData.UPDATE_KEY_NAME)
  }

  @Test
  fun `apply merge - copies maxCharLimit of an added key and leaves no phantom change`() {
    val featureKey = createKey(additionKeyName, additionValue, testData.featureBranch)
    featureKey.maxCharLimit = 42
    keyRepository.save(featureKey)
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    testData.mainBranch
      .findKey(additionKeyName)!!
      .maxCharLimit.assert
      .isEqualTo(42)
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - same-name key added on both branches resolved as source takes the source value`() {
    val mainKey = createKey("same-name-new-key", "Main value", testData.mainBranch)
    createKey("same-name-new-key", "Feature value", testData.featureBranch)
    val merge = dryRunFeatureBranchMerge()
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.SOURCE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    mainKey.enTranslation().assert.isEqualTo("Feature value")
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - same-name key added on both branches resolved as target keeps the target value`() {
    val mainKey = createKey("same-name-new-key", "Main value", testData.mainBranch)
    val featureKey = createKey("same-name-new-key", "Feature value", testData.featureBranch)
    addTagToKey(featureKey, "feature-only-tag")
    val merge = dryRunFeatureBranchMerge()
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.TARGET)
    branchService.applyMerge(testData.project.id, merge.id, false)
    mainKey.enTranslation().assert.isEqualTo("Main value")
    val mainTags = mainKey.refresh().keyMeta?.tags
    mainTags.orEmpty().assert.isEmpty()
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - updates a target key that was deleted and re-created with the same name`() {
    keyService.hardDelete(testData.mainKeyToDelete.id)
    val recreated = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.mainBranch)
    updateKeyTranslation(testData.featureKeyToDelete, updatedValue)
    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.UPDATE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    recreated.enTranslation().assert.isEqualTo(updatedValue)
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - deletes a key before renaming another key to its name`() {
    deleteFeatureKey()
    keyService.edit(
      keyService.get(testData.featureKeyToUpdate.id),
      BranchMergeTestData.DELETE_KEY_NAME,
      null,
      testData.featureBranch.name,
    )
    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .map { it.change }
      .assert
      .containsExactlyInAnyOrder(BranchKeyMergeChangeType.DELETE, BranchKeyMergeChangeType.UPDATE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    testData.mainBranch
      .findKey(BranchMergeTestData.DELETE_KEY_NAME)!!
      .id.assert
      .isEqualTo(testData.mainKeyToUpdate.id)
    keyRepository
      .findById(testData.mainKeyToDelete.id)
      .orElseThrow()
      .deletedAt.assert
      .isNotNull()
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `dry-run offers a new key that reuses the old name of a renamed key as addition`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    createKey(BranchMergeTestData.UPDATE_KEY_NAME, "Reused name", testData.featureBranch)
    dryRunFeatureBranchMerge()
      .changes
      .map { it.change }
      .assert
      .containsExactlyInAnyOrder(BranchKeyMergeChangeType.UPDATE, BranchKeyMergeChangeType.ADD)
  }

  @Test
  fun `dry-run does not pair a key deleted on the target with another target key renamed to its name`() {
    deleteTargetKey()
    keyService.edit(
      keyService.get(testData.mainKeyToUpdate.id),
      BranchMergeTestData.DELETE_KEY_NAME,
      null,
      testData.mainBranch.name,
    )
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - update from origin renames the child key`() {
    keyService.edit(keyService.get(testData.mainKeyToUpdate.id), "renamed-on-main", null, testData.mainBranch.name)
    val merge = dryRunUpdateFromMain()
    merge.changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.UPDATE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    testData.featureKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo("renamed-on-main")
    dryRunUpdateFromMain().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - moves the target key to the namespace of the source key`() {
    moveFeatureKeyToNamespace("ns")
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    executeInNewTransaction {
      keyRepository
        .findByIdOrNull(testData.mainKeyToUpdate.id)!!
        .namespace
        ?.name.assert
        .isEqualTo("ns")
    }
  }

  @Test
  fun `apply merge - adds a new key that reuses the old name of a renamed key`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    createKey(BranchMergeTestData.UPDATE_KEY_NAME, "Reused name", testData.featureBranch)
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    testData.mainKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo("renamed-key")
    testData.mainBranch
      .findKey(BranchMergeTestData.UPDATE_KEY_NAME)!!
      .enTranslation()
      .assert
      .isEqualTo("Reused name")
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - a changed usage context leaves no phantom change`() {
    changeFeatureStableKey { it.keyMeta!!.usageContext = listOf(KeyUsageContextItem("Checkout", "Payment step")) }
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - keeps the edits of both sides when both branches re-created the key`() {
    val german = addProjectLanguage("de", "German")
    setGermanTranslation(testData.mainKeyToDelete, german, "Basis")
    setGermanTranslation(testData.featureKeyToDelete, german, "Basis")
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)

    keyService.hardDelete(testData.mainKeyToDelete.id)
    val mainKey = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.mainBranch)
    setGermanTranslation(mainKey, german, "Main edit")
    deleteFeatureKey()
    val featureKey = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Feature edit", testData.featureBranch)
    setGermanTranslation(featureKey, german, "Basis")

    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.UPDATE)
    branchService.applyMerge(testData.project.id, merge.id, false)

    mainKey.enTranslation().assert.isEqualTo("Feature edit")
    translationService
      .find(mainKey.refresh(), german)
      .orElseThrow()
      .text.assert
      .isEqualTo("Main edit")
  }

  @Test
  fun `apply merge - renames a re-created target key and adds the new key that took its old name`() {
    keyService.edit(keyService.get(testData.featureKeyToDelete.id), "renamed-key", null, testData.featureBranch.name)
    createKey(BranchMergeTestData.DELETE_KEY_NAME, "Reused name", testData.featureBranch)
    keyService.hardDelete(testData.mainKeyToDelete.id)
    val recreated = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.mainBranch)

    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .map { it.change }
      .assert
      .containsExactlyInAnyOrder(BranchKeyMergeChangeType.UPDATE, BranchKeyMergeChangeType.ADD)
    branchService.applyMerge(testData.project.id, merge.id, false)

    recreated
      .refresh()
      .name.assert
      .isEqualTo("renamed-key")
    testData.mainBranch
      .findKey(BranchMergeTestData.DELETE_KEY_NAME)!!
      .enTranslation()
      .assert
      .isEqualTo("Reused name")
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - a restored re-created key is not deleted again by the next merge`() {
    setLabels(getTranslation(testData.featureKeyToDelete, testData.englishLanguage))
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    deleteFeatureKey()
    keyService.hardDelete(testData.mainKeyToDelete.id)
    val recreated = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.mainBranch)
    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.DELETE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    keyService.restoreKeys(listOf(recreated.id), testData.project.id)
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `update from origin does not delete a child key whose name is also in the origin trash`() {
    executeInNewTransaction { keyService.softDeleteMultiple(listOf(testData.mainKeyToDelete.id)) }
    val active = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.mainBranch)
    setLabels(getTranslation(testData.featureKeyToDelete, testData.englishLanguage))
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    branchSnapshotService
      .getSnapshotKeys(testData.featureBranch.id)
      .filter { it.branchKeyId == testData.featureKeyToDelete.id }
      .map { it.originalKeyId }
      .assert
      .containsExactly(active.id)
    dryRunUpdateFromMain().changes.assert.isEmpty()
  }

  @Test
  fun `a second snapshot row pointing to a trashed origin key is ignored`() {
    executeInNewTransaction {
      val row =
        keySnapshotRepository
          .findAllByBranchId(testData.featureBranch.id)
          .single { it.branchKeyId == testData.featureKeyToDelete.id }
      keySnapshotRepository.save(
        KeySnapshot(name = row.name, originalKeyId = -1, branchKeyId = row.branchKeyId).apply {
          project = row.project
          branch = row.branch
        },
      )
    }
    dryRunUpdateFromMain().changes.assert.isEmpty()
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - moves the last active key out of a namespace that a deleted key still uses`() {
    listOf(testData.mainKeyToDelete, testData.mainKeyToUpdate).forEach {
      keyService.edit(keyService.get(it.id), it.name, "old-ns", testData.mainBranch.name)
    }
    listOf(testData.featureKeyToDelete, testData.featureKeyToUpdate).forEach {
      keyService.edit(keyService.get(it.id), it.name, "old-ns", testData.featureBranch.name)
    }
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    deleteFeatureKey()
    keyService.edit(
      keyService.get(testData.featureKeyToUpdate.id),
      BranchMergeTestData.UPDATE_KEY_NAME,
      "new-ns",
      testData.featureBranch.name,
    )
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    executeInNewTransaction {
      keyRepository
        .findByIdOrNull(testData.mainKeyToUpdate.id)!!
        .namespace
        ?.name.assert
        .isEqualTo("new-ns")
    }
  }

  @Test
  fun `apply merge - swaps the names of two keys`() {
    val branch = testData.featureBranch.name
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "temporary", null, branch)
    keyService.edit(keyService.get(testData.featureKeyToDelete.id), BranchMergeTestData.UPDATE_KEY_NAME, null, branch)
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), BranchMergeTestData.DELETE_KEY_NAME, null, branch)
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    testData.mainKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo(BranchMergeTestData.DELETE_KEY_NAME)
    testData.mainKeyToDelete
      .refresh()
      .name.assert
      .isEqualTo(BranchMergeTestData.UPDATE_KEY_NAME)
    dryRunFeatureBranchMerge().changes.assert.isEmpty()
  }

  @Test
  fun `apply merge - renames a chain of keys in either order`() {
    val branch = testData.featureBranch.name
    keyService.edit(keyService.get(testData.featureKeyToDelete.id), "chain-end", null, branch)
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), BranchMergeTestData.DELETE_KEY_NAME, null, branch)
    keyService.edit(keyService.get(testData.featureStableKey.id), BranchMergeTestData.UPDATE_KEY_NAME, null, branch)
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    listOf(testData.mainKeyToDelete, testData.mainKeyToUpdate, testData.mainStableKey)
      .map { it.refresh().name }
      .assert
      .containsExactly("chain-end", BranchMergeTestData.DELETE_KEY_NAME, BranchMergeTestData.UPDATE_KEY_NAME)
  }

  @Test
  fun `apply merge - a namespace conflict resolved as source moves the key to the default namespace`() {
    val name = BranchMergeTestData.UPDATE_KEY_NAME
    keyService.edit(keyService.get(testData.mainKeyToUpdate.id), name, "base-ns", testData.mainBranch.name)
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), name, "base-ns", testData.featureBranch.name)
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    keyService.edit(keyService.get(testData.mainKeyToUpdate.id), name, "main-ns", testData.mainBranch.name)
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), name, null, testData.featureBranch.name)
    val merge = dryRunFeatureBranchMerge()
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.SOURCE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    executeInNewTransaction {
      keyRepository
        .findByIdOrNull(testData.mainKeyToUpdate.id)!!
        .namespace.assert
        .isNull()
    }
  }

  @Test
  fun `a key deleted on both branches and later created again is offered`() {
    setLabels(getTranslation(testData.featureKeyToDelete, testData.englishLanguage))
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    deleteTargetKey()
    deleteFeatureKey()
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    val created = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.featureBranch)
    val change = dryRunFeatureBranchMerge().changes.single()
    change.change.assert.isEqualTo(BranchKeyMergeChangeType.ADD)
    change.sourceKey!!
      .id.assert
      .isEqualTo(created.id)
  }

  @Test
  fun `apply merge - fails when two renames end at the same name`() {
    fun edit(
      key: Key,
      name: String,
      namespace: String?,
      branch: Branch,
    ) = keyService.edit(keyService.get(key.id), name, namespace, branch.name)

    edit(testData.mainKeyToDelete, "a", "second", testData.mainBranch)
    edit(testData.featureKeyToDelete, "a", "second", testData.featureBranch)
    edit(testData.mainKeyToUpdate, "b", "second", testData.mainBranch)
    edit(testData.featureKeyToUpdate, "b", "second", testData.featureBranch)
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    edit(testData.featureKeyToDelete, "temporary", "second", testData.featureBranch)
    edit(testData.featureKeyToUpdate, "a", "second", testData.featureBranch)
    edit(testData.featureKeyToDelete, "b", "second", testData.featureBranch)
    edit(testData.featureStableKey, "a", null, testData.featureBranch)
    edit(testData.mainStableKey, BranchMergeTestData.STABLE_KEY_NAME, "second", testData.mainBranch)

    val merge = dryRunFeatureBranchMerge()
    assertTimeoutPreemptively<Unit>(Duration.ofSeconds(30)) {
      assertThrows<RuntimeException> { branchService.applyMerge(testData.project.id, merge.id, false) }
    }
  }

  @Test
  fun `applying a merge invalidates other open merges of the branch`() {
    updateKeyTranslation(testData.mainKeyToUpdate, "Main")
    updateKeyTranslation(testData.featureKeyToUpdate, "Feature")
    val promote = dryRunFeatureBranchMerge()
    resolveOnlyConflict(promote, BranchKeyMergeResolutionType.TARGET)
    val update = dryRunUpdateFromMain()
    resolveOnlyConflict(update, BranchKeyMergeResolutionType.TARGET)
    branchService.applyMerge(testData.project.id, update.id, false)
    assertThrows<BadRequestException> {
      branchService.applyMerge(testData.project.id, promote.id, false)
    }.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_REVISION_NOT_VALID)
    testData.mainKeyToUpdate
      .enTranslation()
      .assert
      .isEqualTo("Main")
  }

  @Test
  fun `apply merge - carries the labels of a translation in a newly added language`() {
    val german = addProjectLanguage("de", "German")
    setGermanTranslation(testData.featureKeyToUpdate, german, "Neu")
    setLabels(getTranslation(testData.featureKeyToUpdate, german), testData.label1)
    branchService.applyMerge(testData.project.id, dryRunFeatureBranchMerge().id, false)
    getTranslation(testData.mainKeyToUpdate, german)
      .labels
      .map { it.name }
      .assert
      .containsExactly(testData.label1.name)
    dryRunUpdateFromMain().changes.assert.isEmpty()
  }

  private fun setGermanTranslation(
    key: Key,
    german: Language,
    value: String,
  ) {
    translationService.setTranslationText(translationService.getOrCreate(keyService.get(key.id), german), value)
  }

  @Test
  fun `apply merge - an excluded update is not applied and is offered again by the next merge`() {
    val merge = prepareMergeScenarioWithConflict()
    val update = merge.changes.single { it.change == BranchKeyMergeChangeType.UPDATE }
    val before = getTranslation(testData.mainKeyToUpdate, testData.englishLanguage).text
    excludeChanges(merge, listOf(update.id))
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.SOURCE)
    branchService.applyMerge(testData.project.id, merge.id, false)
    getTranslation(testData.mainKeyToUpdate, testData.englishLanguage).text.assert.isEqualTo(before)
    val next = dryRunFeatureBranchMerge()
    next.changes
      .filter { it.change == BranchKeyMergeChangeType.UPDATE }
      .map { it.sourceKey!!.id }
      .assert
      .containsExactly(testData.featureKeyToUpdate.id)
  }

  @Test
  fun `apply merge - an excluded unresolved conflict does not block the merge and is offered again`() {
    val merge = prepareMergeScenarioWithConflict()
    val conflict = merge.changes.single { it.change == BranchKeyMergeChangeType.CONFLICT }
    val before = getTranslation(testData.mainConflictKey, testData.englishLanguage).text
    excludeChanges(merge, listOf(conflict.id))
    branchService.applyMerge(testData.project.id, merge.id, false)
    branchMergeRepository
      .findById(merge.id)
      .get()
      .mergedAt.assert
      .isNotNull()
    getTranslation(testData.mainConflictKey, testData.englishLanguage).text.assert.isEqualTo(before)
    dryRunFeatureBranchMerge()
      .changes
      .filter { it.change == BranchKeyMergeChangeType.CONFLICT }
      .assert
      .hasSize(1)
  }

  @Test
  fun `apply merge - rejects an included addition reusing the name of an excluded rename`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    createKey(BranchMergeTestData.UPDATE_KEY_NAME, "Reused name", testData.featureBranch)
    val merge = dryRunFeatureBranchMerge()
    val rename = merge.changes.single { it.change == BranchKeyMergeChangeType.UPDATE }
    excludeChanges(merge, listOf(rename.id))
    assertThrows<BadRequestException> {
      branchService.applyMerge(testData.project.id, merge.id, false)
    }.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
    testData.mainKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo(BranchMergeTestData.UPDATE_KEY_NAME)
    testData.mainBranch
      .findKey(BranchMergeTestData.UPDATE_KEY_NAME)!!
      .id.assert
      .isEqualTo(testData.mainKeyToUpdate.id)
  }

  @Test
  fun `apply merge - rejects an addition reusing the name of a rename dropped by a filter`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    addTagToKey(testData.featureKeyToUpdate, "hold")
    createKey(BranchMergeTestData.UPDATE_KEY_NAME, "Reused name", testData.featureBranch)
    val merge = dryRunFeatureBranchMerge(BranchMergeFilters(withoutTag = "hold"))
    merge.changes
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.ADD)
    assertThrows<BadRequestException> {
      branchService.applyMerge(testData.project.id, merge.id, false)
    }.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
  }

  @Test
  fun `apply merge - rejects an addition reusing the name a conflict resolved as target keeps`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "feature-name", null, testData.featureBranch.name)
    keyService.edit(keyService.get(testData.mainKeyToUpdate.id), "main-name", null, testData.mainBranch.name)
    createKey("main-name", "Reused name", testData.featureBranch)
    val merge = dryRunFeatureBranchMerge()
    merge.changes
      .map { it.change }
      .assert
      .containsExactlyInAnyOrder(BranchKeyMergeChangeType.CONFLICT, BranchKeyMergeChangeType.ADD)
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.TARGET)
    assertThrows<BadRequestException> {
      branchService.applyMerge(testData.project.id, merge.id, false)
    }.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
  }

  @Test
  fun `apply merge - a conflict resolved as target still frees a name only the source changed`() {
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "renamed-key", null, testData.featureBranch.name)
    updateKeyTranslation(testData.featureKeyToUpdate, "Feature edit")
    updateKeyTranslation(testData.mainKeyToUpdate, "Main edit")
    createKey(BranchMergeTestData.UPDATE_KEY_NAME, "Reused name", testData.featureBranch)
    val merge = dryRunFeatureBranchMerge()
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.TARGET)
    branchService.applyMerge(testData.project.id, merge.id, false)
    testData.mainKeyToUpdate
      .refresh()
      .name.assert
      .isEqualTo("renamed-key")
    testData.mainKeyToUpdate
      .enTranslation()
      .assert
      .isEqualTo("Main edit")
    testData.mainBranch
      .findKey(BranchMergeTestData.UPDATE_KEY_NAME)!!
      .enTranslation()
      .assert
      .isEqualTo("Reused name")
  }

  @Test
  fun `apply merge - rejects a rename onto a live name in a conflict resolved as target`() {
    createKey("taken-name", "Taken", testData.mainBranch)
    keyService.edit(keyService.get(testData.featureKeyToUpdate.id), "taken-name", null, testData.featureBranch.name)
    updateKeyTranslation(testData.featureKeyToUpdate, "Feature edit")
    updateKeyTranslation(testData.mainKeyToUpdate, "Main edit")
    val merge = dryRunFeatureBranchMerge()
    resolveOnlyConflict(merge, BranchKeyMergeResolutionType.TARGET)
    assertThrows<BadRequestException> {
      branchService.applyMerge(testData.project.id, merge.id, false)
    }.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
  }

  @Test
  fun `excluding an empty list of changes changes nothing`() {
    val merge = prepareMergeScenario()
    excludeChanges(merge, emptyList())
    branchMergeService
      .findActiveMergeFull(testData.project.id, merge.id)!!
      .changes
      .map { it.excluded }
      .assert
      .containsOnly(false)
  }

  @Test
  fun `excluding a change of an older preview fails instead of doing nothing`() {
    val merge = prepareMergeScenario()
    val oldIds = merge.changes.map { it.id }
    branchService.refreshMerge(testData.project.id, merge.id)
    assertThrows<NotFoundException> { excludeChanges(merge, oldIds) }
      .msg.assert
      .isEqualTo(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)
    val request =
      SetBranchMergeChangesExcludedRequest(oldIds, type = BranchKeyMergeChangeType.UPDATE, excluded = true)
    assertThrows<NotFoundException> { branchService.setChangesExcluded(testData.project.id, merge.id, request) }
  }

  @Test
  fun `refresh keeps the excluded flag for the same key pair`() {
    val merge = prepareMergeScenario()
    val update = merge.changes.single { it.change == BranchKeyMergeChangeType.UPDATE }
    excludeChanges(merge, listOf(update.id))
    updateKeyTranslation(testData.featureKeyToUpdate, "edited again")
    branchService.refreshMerge(testData.project.id, merge.id)
    val refreshed = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!
    refreshed.changes
      .single { it.change == BranchKeyMergeChangeType.UPDATE }
      .excluded.assert
      .isTrue()
  }

  @Test
  fun `refresh keeps a key excluded when its change became a deletion`() {
    val merge = prepareMergeScenario()
    val update = merge.changes.single { it.change == BranchKeyMergeChangeType.UPDATE }
    excludeChanges(merge, listOf(update.id))
    executeInNewTransaction { keyService.softDeleteMultiple(listOf(testData.featureKeyToUpdate.id)) }
    branchService.refreshMerge(testData.project.id, merge.id)
    val refreshed = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!
    refreshed.changes
      .single { it.targetKey?.id == testData.mainKeyToUpdate.id }
      .let { it.change to it.excluded }
      .assert
      .isEqualTo(BranchKeyMergeChangeType.DELETE to true)
  }

  @Test
  fun `refresh keeps an excluded key even when the filters would hide it`() {
    updateFeatureKey()
    val reviewed = getTranslation(testData.featureKeyToUpdate, testData.englishLanguage)
    translationService.setStateBatch(mapOf(reviewed to TranslationState.REVIEWED))
    val merge = dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
    excludeChanges(merge, merge.changes.map { it.id })
    updateKeyTranslation(testData.featureKeyToUpdate, "Edited again")
    branchService.refreshMerge(testData.project.id, merge.id)
    val editedAgain = getTranslation(testData.featureKeyToUpdate, testData.englishLanguage)
    translationService.setStateBatch(mapOf(editedAgain to TranslationState.REVIEWED))
    branchService.refreshMerge(testData.project.id, merge.id)
    branchMergeService
      .findActiveMergeFull(testData.project.id, merge.id)!!
      .changes
      .single()
      .excluded.assert
      .isTrue()
  }

  @Test
  fun `dry-run with existingKeysOnly offers no additions`() {
    createFeatureOnlyKey()
    updateFeatureKey()
    val merge = dryRunFeatureBranchMerge(BranchMergeFilters(existingKeysOnly = true))
    merge.changes
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.UPDATE)
  }

  @Test
  fun `dry-run with reviewedOnly holds back a key whose changed translation is not reviewed`() {
    updateFeatureKey()
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true)).changes.assert.isEmpty()
    val translation = getTranslation(testData.featureKeyToUpdate, testData.englishLanguage)
    translationService.setStateBatch(mapOf(translation to TranslationState.REVIEWED))
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
      .changes
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.UPDATE)
  }

  @Test
  fun `dry-run with reviewedOnly lets a key through when no translation changed`() {
    addTagToKey(testData.featureKeyToUpdate, "release")
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
      .changes
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.UPDATE)
  }

  @Test
  fun `dry-run with reviewedOnly ignores an empty translation row`() {
    val key = createKey(additionKeyName, additionValue, testData.featureBranch)
    val english = getTranslation(key, testData.englishLanguage)
    translationService.setStateBatch(mapOf(english to TranslationState.REVIEWED))
    val german = addProjectLanguage("de", "German")
    translationService.save(translationService.getOrCreate(testData.project.id, key.id, german.id))
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
      .changes
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.ADD)
  }

  @Test
  fun `dry-run with reviewedOnly holds back a key whose text was cleared`() {
    updateKeyTranslation(testData.featureKeyToUpdate, "")
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true)).changes.assert.isEmpty()
    dryRunFeatureBranchMerge().changes.assert.hasSize(1)
  }

  @Test
  fun `dry-run with reviewedOnly compares a re-created key with its old baseline`() {
    val german = addProjectLanguage("de", "German")
    setLabels(getTranslation(testData.featureKeyToDelete, testData.englishLanguage))
    setGermanTranslation(testData.mainKeyToDelete, german, "Basis")
    setGermanTranslation(testData.featureKeyToDelete, german, "Basis")
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    deleteTargetKey()
    deleteFeatureKey()
    val recreated = createKey(BranchMergeTestData.DELETE_KEY_NAME, "Text to delete", testData.featureBranch)
    setGermanTranslation(recreated, german, "Reviewed")
    translationService.setStateBatch(mapOf(getTranslation(recreated, german) to TranslationState.REVIEWED))
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
      .changes
      .map { it.sourceKey?.id }
      .assert
      .containsExactly(recreated.id)
  }

  @Test
  fun `dry-run with tag filters keeps or drops keys by tag`() {
    updateFeatureKey()
    createFeatureOnlyKey()
    addTagToKey(testData.featureKeyToUpdate, "release")
    dryRunFeatureBranchMerge(BranchMergeFilters(tag = "release"))
      .changes
      .map { it.sourceKey!!.id }
      .assert
      .containsExactly(testData.featureKeyToUpdate.id)
    dryRunFeatureBranchMerge(BranchMergeFilters(withoutTag = "release"))
      .changes
      .map { it.sourceKey!!.name }
      .assert
      .containsExactly(additionKeyName)
  }

  @Test
  fun `dry-run filters never drop deletions`() {
    deleteFeatureKey()
    dryRunFeatureBranchMerge(BranchMergeFilters(existingKeysOnly = true, reviewedOnly = true))
      .changes
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.DELETE)
  }

  private fun setLabels(
    translation: Translation,
    vararg labels: Label,
  ) {
    translation.labels.clear()
    labels.forEach { translation.addLabel(it) }
    translationService.save(translation)
  }

  private fun prepareMergeScenarioWithConflict(): BranchMerge {
    updateKeyTranslation(testData.mainConflictKey, "Main side")
    updateKeyTranslation(testData.featureConflictKey, "Feature side")
    return prepareMergeScenario(expectedRevision = 5)
  }

  private fun prepareMergeScenario(expectedRevision: Int = 4): BranchMerge {
    createFeatureOnlyKey()
    deleteFeatureKey()
    updateFeatureKey()
    waitForNotThrowing(timeout = 5000, pollTime = 100) {
      testData.featureBranch
        .refresh()!!
        .revision.assert
        .isEqualTo(expectedRevision)
    }
    return dryRunFeatureBranchMerge()
  }

  private fun resolveOnlyConflict(
    merge: BranchMerge,
    resolution: BranchKeyMergeResolutionType,
  ) {
    val conflict = merge.changes.single { it.change == BranchKeyMergeChangeType.CONFLICT }
    branchService.resolveConflict(
      testData.project.id,
      merge.id,
      ResolveBranchMergeConflictRequest(conflict.id, resolution),
    )
  }

  private fun excludeChanges(
    merge: BranchMerge,
    changeIds: List<Long>,
  ) {
    branchService.setChangesExcluded(
      testData.project.id,
      merge.id,
      SetBranchMergeChangesExcludedRequest(changeIds = changeIds, excluded = true),
    )
  }

  private fun dryRunFeatureBranchMerge(filters: BranchMergeFilters = BranchMergeFilters()): BranchMerge {
    return branchService.dryRunMerge(
      testData.featureBranch.refresh()!!,
      testData.mainBranch.refresh()!!,
      filters,
    )
  }

  private fun dryRunUpdateFromMain() =
    branchService.dryRunMerge(testData.mainBranch.refresh()!!, testData.featureBranch.refresh()!!)

  private fun applyMerge(merge: BranchMerge) = branchService.applyMerge(testData.project.id, merge.id)

  private fun dryRunAndMergeFeatureBranch() {
    val merge = dryRunFeatureBranchMerge()
    applyMerge(merge)
  }

  private fun createFeatureOnlyKey() {
    createKey(additionKeyName, additionValue, testData.featureBranch)
  }

  private fun createKey(
    name: String,
    enTranslation: String,
    branch: Branch,
  ): Key {
    val dto =
      CreateKeyDto(
        name = name,
        translations = mapOf("en" to enTranslation),
        branch = branch.name,
      )
    return keyService.create(testData.project, dto)
  }

  private fun deleteFeatureKey() {
    keyService.hardDelete(testData.featureKeyToDelete.id)
  }

  private fun updateFeatureKey() {
    updateKeyTranslation(testData.featureKeyToUpdate, updatedValue)
  }

  private fun prepareFeatureKeyLanguageReplacement(
    tag: String,
    name: String,
    value: String,
  ) {
    val language = addProjectLanguage(tag, name)
    replaceTranslationLanguage(testData.featureKeyToUpdate, testData.englishLanguage, language, value)
  }

  private fun addProjectLanguage(
    tag: String,
    name: String,
  ): Language {
    return languageService.createLanguage(
      LanguageRequest(
        name = name,
        originalName = name,
        tag = tag,
      ),
      testData.project,
    )
  }

  private fun replaceTranslationLanguage(
    key: Key,
    fromLanguage: Language,
    toLanguage: Language,
    value: String,
  ) {
    val managedKey = keyService.get(key.id)
    translationService
      .find(managedKey, fromLanguage)
      .orElse(null)
      ?.let { translationService.deleteByIdIn(listOf(it.id)) }
    val translation = translationService.getOrCreate(managedKey, toLanguage)
    translationService.setTranslationText(translation, value)
  }

  private fun reAddFeatureDeletedKey() {
    keyService.hardDelete(testData.featureKeyToDelete.id)
    val dto =
      CreateKeyDto(
        name = BranchMergeTestData.DELETE_KEY_NAME,
        translations = mapOf("en" to "Re-added feature value"),
        branch = testData.featureBranch.name,
      )
    keyService.create(testData.project, dto)
  }

  private fun removeTagFromKey(
    key: Key,
    tag: Tag,
  ) {
    tagService.removeKeyTag(key, tag.id)
  }

  private fun addTagToKey(
    key: Key,
    tagName: String,
  ) {
    val key = keyService.getKeysWithTagsById(key.project.id, listOf(key.id)).singleOrNull() ?: throw NotFoundException()
    tagService.tagKey(key, tagName)
  }

  private fun updateKeyTranslation(
    key: Key,
    value: String,
  ) {
    val managedKey = keyService.get(key.id)
    val translation = translationService.getOrCreate(managedKey, testData.englishLanguage)
    translationService.setTranslationText(translation, value)
  }

  private fun changeFeatureStableKey(change: (Key) -> Unit) {
    executeInNewTransaction { change(keyService.get(testData.featureStableKey.id)) }
  }

  private fun assertOnlyStableKeyUpdated() {
    val change = dryRunFeatureBranchMerge().changes.single()
    change.change.assert.isEqualTo(BranchKeyMergeChangeType.UPDATE)
    change.sourceKey!!
      .id.assert
      .isEqualTo(testData.featureStableKey.id)
    change.targetKey!!
      .id.assert
      .isEqualTo(testData.mainStableKey.id)
  }

  private fun getTranslation(
    key: Key,
    language: Language,
  ): Translation = translationService.getTranslationsWithLabels(listOf(key.id), listOf(language.id)).single()

  private fun getScreenshotReferences(keyId: Long): List<KeyScreenshotReference> =
    keyScreenshotReferenceRepository.getAllByKeyIdIn(listOf(keyId))

  private fun addScreenshotReference(key: Key): Screenshot {
    val screenshot = screenshotRepository.save(Screenshot())
    val reference =
      KeyScreenshotReference().apply {
        this.key = keyService.get(key.id)
        this.screenshot = screenshot
        positions = mutableListOf()
        originalText = "Screenshot text"
      }
    keyScreenshotReferenceRepository.save(reference)
    return screenshot
  }

  private fun Branch.findKey(name: String): Key? {
    return keyRepository.findAllByBranchId(this.id).firstOrNull { it.name == name && it.deletedAt == null }
  }

  private fun Branch.refresh(): Branch? {
    return branchRepository.findById(this.id).orElse(null)
  }

  private fun Key.refresh(): Key {
    return keyRepository.findOneWithTags(this.id)
  }

  private fun Task.refresh(): Task {
    return taskRepository.findByIdOrNull(this.id) ?: throw IllegalStateException("Task not found")
  }

  private fun Key.enTranslation(): String? {
    val key = keyService.find(this.id) ?: return null
    return translationService.find(key, testData.englishLanguage).orElse(null)?.text
  }

  private fun deleteTargetKey() {
    keyService.hardDelete(testData.mainKeyToDelete.id)
  }

  private fun reCreateTargetKeyWithSameName(): String {
    val originalName = testData.mainKeyToDelete.name
    keyService.hardDelete(testData.mainKeyToDelete.id)
    createKey(originalName, "Re-created in target", testData.mainBranch)
    return originalName
  }

  private fun renameFeatureKey(newName: String) {
    val key = keyService.get(testData.featureKeyToUpdate.id)
    keyService.edit(
      key,
      newName,
      key.namespace?.name,
      null,
    )
  }

  private fun moveFeatureKeyToNamespace(namespaceName: String) {
    namespaceService.create(namespaceName, testData.project.id)
    val key = keyService.get(testData.featureKeyToUpdate.id)
    keyService.edit(
      key,
      key.name,
      namespaceName,
      null,
    )
  }

  private fun prepareNamespaceRecreation() {
    val namespaceName = "temp-namespace"
    val namespace1 = namespaceService.create(namespaceName, testData.project.id)!!

    createKey("namespace-test-key", "Test value", testData.featureBranch)

    branchSnapshotService.createInitialSnapshot(
      testData.project.id,
      testData.mainBranch,
      testData.featureBranch,
    )

    namespaceService.delete(namespace1)
    namespaceService.create(namespaceName, testData.project.id)
  }

  private fun addDifferentTranslationsForNewLanguage(
    tag: String,
    name: String,
    mainValue: String,
    featureValue: String,
  ) {
    val newLanguage = addProjectLanguage(tag, name)

    val mainKey = keyService.get(testData.mainKeyToUpdate.id)
    val mainTranslation = translationService.getOrCreate(mainKey, newLanguage)
    translationService.setTranslationText(mainTranslation, mainValue)

    val featureKey = keyService.get(testData.featureKeyToUpdate.id)
    val featureTranslation = translationService.getOrCreate(featureKey, newLanguage)
    translationService.setTranslationText(featureTranslation, featureValue)
  }

  private fun addScreenshotsToBothBranches() {
    addScreenshotReference(testData.mainKeyToUpdate)
    addScreenshotReference(testData.featureKeyToUpdate)
  }
}
