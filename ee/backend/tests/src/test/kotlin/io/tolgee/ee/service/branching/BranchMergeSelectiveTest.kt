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

class BranchMergeSelectiveTest : AbstractBranchMergeServiceTest() {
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
    merge.offeredChanges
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
  fun `refresh keeps a change excluded when both of its keys were recreated`() {
    val merge = prepareMergeScenario()
    val update = merge.changes.single { it.change == BranchKeyMergeChangeType.UPDATE }
    excludeChanges(merge, listOf(update.id))
    val name = testData.featureKeyToUpdate.name
    executeInNewTransaction {
      keyService.softDeleteMultiple(listOf(testData.featureKeyToUpdate.id, testData.mainKeyToUpdate.id))
    }
    createKey(name, "Recreated in feature", testData.featureBranch)
    createKey(name, "Recreated in main", testData.mainBranch)
    branchService.refreshMerge(testData.project.id, merge.id)
    val refreshed = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!
    refreshed.changes
      .single { it.keySnapshot?.id == update.keySnapshot?.id }
      .excluded.assert
      .isTrue()
  }

  @Test
  fun `an excluded key hidden by a filter cannot be included and stays excluded`() {
    updateFeatureKey()
    val merge = dryRunFeatureBranchMerge()
    excludeChanges(merge, merge.changes.map { it.id })
    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters(reviewedOnly = true))
    val request = SetBranchMergeChangesExcludedRequest(excluded = false)
    branchMergeService.setChangesExcluded(testData.project.id, merge.id, request)

    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters())
    val change = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!.offeredChanges.single()
    change.excluded.assert.isTrue()
  }

  @Test
  fun `refresh with new filters keeps the merge and its exclusions`() {
    val merge = prepareMergeScenario()
    val deletion = merge.offeredChanges.single { it.change == BranchKeyMergeChangeType.DELETE }
    excludeChanges(merge, listOf(deletion.id))
    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters(existingKeysOnly = true))
    val refreshed = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!
    refreshed.offeredChanges
      .associate { it.change to it.excluded }
      .assert
      .isEqualTo(mapOf(BranchKeyMergeChangeType.UPDATE to false, BranchKeyMergeChangeType.DELETE to true))
  }

  @Test
  fun `changing a filter of a current preview keeps its changes and only hides them`() {
    val merge = prepareMergeScenario()
    val changeIds = merge.changes.map { it.id }.toSet()
    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters(existingKeysOnly = true))
    val refreshed = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!
    refreshed.changes
      .map { it.id }
      .toSet()
      .assert
      .isEqualTo(changeIds)
    refreshed.changes
      .filter { it.hiddenByFilters }
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.ADD)
  }

  @Test
  fun `a conflict hidden by a filter blocks nothing and keeps its resolution`() {
    updateFeatureKey()
    updateKeyTranslation(testData.mainKeyToUpdate, "Main branch updated text")
    val merge = dryRunFeatureBranchMerge()
    val conflict = merge.changes.single()
    branchService.resolveConflict(
      testData.project.id,
      merge.id,
      ResolveBranchMergeConflictRequest(conflict.id, BranchKeyMergeResolutionType.TARGET),
    )

    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters(reviewedOnly = true))
    val hidden = branchMergeService.getMergeView(testData.project.id, merge.id)
    hidden.keyResolvedConflictsCount.assert.isEqualTo(0)
    hidden.keyUnresolvedConflictsCount.assert.isEqualTo(0)

    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters())
    branchMergeService
      .findActiveMergeFull(testData.project.id, merge.id)!!
      .changes
      .single()
      .resolution.assert
      .isEqualTo(BranchKeyMergeResolutionType.TARGET)
  }

  @Test
  fun `resolving all conflicts leaves a conflict hidden by a filter unresolved`() {
    updateFeatureKey()
    updateKeyTranslation(testData.mainKeyToUpdate, "Main branch updated text")
    val merge = dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
    branchMergeService.resolveAllConflicts(testData.project.id, merge.id, BranchKeyMergeResolutionType.SOURCE)

    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters())
    val conflict = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!.offeredChanges.single()
    conflict.change.assert.isEqualTo(BranchKeyMergeChangeType.CONFLICT)
    conflict.resolution.assert.isNull()
  }

  @Test
  fun `dry-run with existingKeysOnly offers no additions`() {
    createFeatureOnlyKey()
    updateFeatureKey()
    val merge = dryRunFeatureBranchMerge(BranchMergeFilters(existingKeysOnly = true))
    merge.offeredChanges
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.UPDATE)
  }

  @Test
  fun `dry-run with reviewedOnly holds back a key whose changed translation is not reviewed`() {
    updateFeatureKey()
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true)).offeredChanges.assert.isEmpty()
    val translation = getTranslation(testData.featureKeyToUpdate, testData.englishLanguage)
    translationService.setStateBatch(mapOf(translation to TranslationState.REVIEWED))
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
      .offeredChanges
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.UPDATE)
  }

  @Test
  fun `dry-run with reviewedOnly lets a key through when no translation changed`() {
    addTagToKey(testData.featureKeyToUpdate, "release")
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true))
      .offeredChanges
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.UPDATE)
  }

  @Test
  fun `dry-run with reviewedOnly holds back a label added to an empty translation`() {
    listOf(testData.mainStableKey, testData.featureStableKey).forEach { updateKeyTranslation(it, "") }
    executeInNewTransaction { keySnapshotRepository.deleteAll() }
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    setLabels(getTranslation(testData.featureStableKey, testData.englishLanguage), testData.label1)
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true)).offeredChanges.assert.isEmpty()
    dryRunFeatureBranchMerge().changes.assert.hasSize(1)
  }

  @Test
  fun `dry-run with reviewedOnly holds back a key whose text was cleared`() {
    updateKeyTranslation(testData.featureKeyToUpdate, "")
    dryRunFeatureBranchMerge(BranchMergeFilters(reviewedOnly = true)).offeredChanges.assert.isEmpty()
    dryRunFeatureBranchMerge().changes.assert.hasSize(1)
  }

  @Test
  fun `a tag filter on a current preview hides the untagged changes and keeps their ids`() {
    updateFeatureKey()
    createFeatureOnlyKey()
    addTagToKey(testData.featureKeyToUpdate, "release")
    val merge = dryRunFeatureBranchMerge()
    val changeIds = merge.changes.map { it.id }.toSet()
    branchService.refreshMerge(testData.project.id, merge.id, BranchMergeFilters(tag = "release"))
    val refreshed = branchMergeService.findActiveMergeFull(testData.project.id, merge.id)!!
    refreshed.changes
      .map { it.id }
      .toSet()
      .assert
      .isEqualTo(changeIds)
    refreshed.offeredChanges
      .map { it.sourceKey!!.id }
      .assert
      .containsExactly(testData.featureKeyToUpdate.id)
  }

  @Test
  fun `dry-run with tag filters keeps or drops keys by tag`() {
    updateFeatureKey()
    createFeatureOnlyKey()
    addTagToKey(testData.featureKeyToUpdate, "release")
    dryRunFeatureBranchMerge(BranchMergeFilters(tag = "release"))
      .offeredChanges
      .map { it.sourceKey!!.id }
      .assert
      .containsExactly(testData.featureKeyToUpdate.id)
    dryRunFeatureBranchMerge(BranchMergeFilters(withoutTag = "release"))
      .offeredChanges
      .map { it.sourceKey!!.name }
      .assert
      .containsExactly(additionKeyName)
  }

  @Test
  fun `dry-run with existingKeysOnly and reviewedOnly still offers deletions`() {
    deleteFeatureKey()
    dryRunFeatureBranchMerge(BranchMergeFilters(existingKeysOnly = true, reviewedOnly = true))
      .offeredChanges
      .map { it.change }
      .assert
      .containsExactly(BranchKeyMergeChangeType.DELETE)
  }
}
