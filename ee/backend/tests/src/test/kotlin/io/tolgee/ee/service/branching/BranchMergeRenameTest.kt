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

class BranchMergeRenameTest : AbstractBranchMergeServiceTest() {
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
    createKey(additionKeyName, additionValue, testData.featureBranch, maxCharLimit = 42)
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
}
