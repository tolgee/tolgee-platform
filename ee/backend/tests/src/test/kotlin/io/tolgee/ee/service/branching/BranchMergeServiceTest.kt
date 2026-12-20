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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.repository.findByIdOrNull

class BranchMergeServiceTest : AbstractBranchMergeServiceTest() {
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
    keySnapshotRepository
      .findAllByBranchId(testData.featureBranch.id)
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
  fun `apply merge - deletes the source branch by default`() {
    val merge = prepareMergeScenario()
    branchService.applyMerge(testData.project.id, merge.id)
    testData.featureBranch
      .refresh()
      ?.deletedAt.assert
      .isNotNull()
  }

  @Test
  fun `apply merge - keeps the source branch by default when a filter is set`() {
    updateFeatureKey()
    val merge = dryRunFeatureBranchMerge(BranchMergeFilters(existingKeysOnly = true))
    branchService.applyMerge(testData.project.id, merge.id)
    testData.featureBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
  }

  @Test
  fun `apply merge - moves tasks of a nested branch to its own origin`() {
    val sub = branchService.createBranch(testData.project.id, "sub", testData.featureBranch.id, testData.user)
    executeInNewTransaction { testData.featureFinishedTask.refresh().branch = sub.refresh() }
    val merge = branchService.dryRunMerge(sub.refresh()!!, testData.featureBranch.refresh()!!)
    branchService.applyMerge(testData.project.id, merge.id, true)
    executeInNewTransaction {
      testData.featureFinishedTask
        .refresh()
        .branch!!
        .id.assert
        .isEqualTo(testData.featureBranch.id)
    }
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
  fun `apply merge - keeps a source branch with child branches and completes the merge`() {
    branchService.createBranch(testData.project.id, "sub", testData.featureBranch.id, testData.user)
    updateFeatureKey()
    val merge = dryRunFeatureBranchMerge()
    branchService.applyMerge(testData.project.id, merge.id)
    testData.featureBranch
      .refresh()!!
      .deletedAt.assert
      .isNull()
    testData.mainKeyToUpdate
      .enTranslation()
      .assert
      .isEqualTo(updatedValue)
  }
}
