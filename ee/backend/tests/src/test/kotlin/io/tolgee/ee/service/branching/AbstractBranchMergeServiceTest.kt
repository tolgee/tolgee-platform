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

@SpringBootTest
abstract class AbstractBranchMergeServiceTest : AbstractSpringTest() {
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

  protected lateinit var testData: BranchMergeTestData

  protected val additionKeyName = "feature-only-key"
  protected val additionValue = "Feature branch only value"
  protected val updatedValue = "Feature branch updated text"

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

  protected fun setLabels(
    translation: Translation,
    vararg labels: Label,
  ) {
    translation.labels.clear()
    labels.forEach { translation.addLabel(it) }
    translationService.save(translation)
  }

  protected fun prepareMergeScenarioWithConflict(): BranchMerge {
    updateKeyTranslation(testData.mainConflictKey, "Main side")
    updateKeyTranslation(testData.featureConflictKey, "Feature side")
    return prepareMergeScenario(expectedRevision = 5)
  }

  protected fun prepareMergeScenario(expectedRevision: Int = 4): BranchMerge {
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

  protected fun resolveOnlyConflict(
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

  protected fun excludeChanges(
    merge: BranchMerge,
    changeIds: List<Long>,
  ) {
    branchService.setChangesExcluded(
      testData.project.id,
      merge.id,
      SetBranchMergeChangesExcludedRequest(changeIds = changeIds, excluded = true),
    )
  }

  protected fun dryRunFeatureBranchMerge(filters: BranchMergeFilters = BranchMergeFilters()): BranchMerge {
    return branchService.dryRunMerge(
      testData.featureBranch.refresh()!!,
      testData.mainBranch.refresh()!!,
      filters,
    )
  }

  protected fun dryRunUpdateFromMain() =
    branchService.dryRunMerge(testData.mainBranch.refresh()!!, testData.featureBranch.refresh()!!)

  protected fun applyMerge(merge: BranchMerge) = branchService.applyMerge(testData.project.id, merge.id)

  protected fun dryRunAndMergeFeatureBranch() {
    val merge = dryRunFeatureBranchMerge()
    applyMerge(merge)
  }

  protected fun createFeatureOnlyKey() {
    createKey(additionKeyName, additionValue, testData.featureBranch)
  }

  protected fun createKey(
    name: String,
    enTranslation: String,
    branch: Branch,
    maxCharLimit: Int? = null,
  ): Key {
    val dto =
      CreateKeyDto(
        name = name,
        translations = mapOf("en" to enTranslation),
        branch = branch.name,
        maxCharLimit = maxCharLimit,
      )
    return keyService.create(testData.project, dto)
  }

  protected fun deleteFeatureKey() {
    keyService.hardDelete(testData.featureKeyToDelete.id)
  }

  protected fun updateFeatureKey() {
    updateKeyTranslation(testData.featureKeyToUpdate, updatedValue)
  }

  protected fun prepareFeatureKeyLanguageReplacement(
    tag: String,
    name: String,
    value: String,
  ) {
    val language = addProjectLanguage(tag, name)
    replaceTranslationLanguage(testData.featureKeyToUpdate, testData.englishLanguage, language, value)
  }

  protected fun addProjectLanguage(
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

  protected fun replaceTranslationLanguage(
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

  protected fun reAddFeatureDeletedKey() {
    keyService.hardDelete(testData.featureKeyToDelete.id)
    val dto =
      CreateKeyDto(
        name = BranchMergeTestData.DELETE_KEY_NAME,
        translations = mapOf("en" to "Re-added feature value"),
        branch = testData.featureBranch.name,
      )
    keyService.create(testData.project, dto)
  }

  protected fun removeTagFromKey(
    key: Key,
    tag: Tag,
  ) {
    tagService.removeKeyTag(key, tag.id)
  }

  protected fun addTagToKey(
    key: Key,
    tagName: String,
  ) {
    val key = keyService.getKeysWithTagsById(key.project.id, listOf(key.id)).singleOrNull() ?: throw NotFoundException()
    tagService.tagKey(key, tagName)
  }

  protected fun updateKeyTranslation(
    key: Key,
    value: String,
  ) {
    val managedKey = keyService.get(key.id)
    val translation = translationService.getOrCreate(managedKey, testData.englishLanguage)
    translationService.setTranslationText(translation, value)
  }

  protected fun changeFeatureStableKey(change: (Key) -> Unit) {
    executeInNewTransaction { change(keyService.get(testData.featureStableKey.id)) }
  }

  protected fun assertOnlyStableKeyUpdated() {
    val change = dryRunFeatureBranchMerge().changes.single()
    change.change.assert.isEqualTo(BranchKeyMergeChangeType.UPDATE)
    change.sourceKey!!
      .id.assert
      .isEqualTo(testData.featureStableKey.id)
    change.targetKey!!
      .id.assert
      .isEqualTo(testData.mainStableKey.id)
  }

  protected fun getTranslation(
    key: Key,
    language: Language,
  ): Translation = translationService.getTranslationsWithLabels(listOf(key.id), listOf(language.id)).single()

  protected fun getScreenshotReferences(keyId: Long): List<KeyScreenshotReference> =
    keyScreenshotReferenceRepository.getAllByKeyIdIn(listOf(keyId))

  protected fun addScreenshotReference(key: Key): Screenshot {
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

  protected fun Branch.findKey(name: String): Key? {
    return keyRepository.findAllByBranchId(this.id).firstOrNull { it.name == name && it.deletedAt == null }
  }

  protected fun Branch.refresh(): Branch? {
    return branchRepository.findById(this.id).orElse(null)
  }

  protected fun Key.refresh(): Key {
    return keyRepository.findOneWithTags(this.id)
  }

  protected fun Task.refresh(): Task {
    return taskRepository.findByIdOrNull(this.id) ?: throw IllegalStateException("Task not found")
  }

  protected fun Key.enTranslation(): String? {
    val key = keyService.find(this.id) ?: return null
    return translationService.find(key, testData.englishLanguage).orElse(null)?.text
  }

  protected fun deleteTargetKey() {
    keyService.hardDelete(testData.mainKeyToDelete.id)
  }

  protected fun reCreateTargetKeyWithSameName(): String {
    val originalName = testData.mainKeyToDelete.name
    keyService.hardDelete(testData.mainKeyToDelete.id)
    createKey(originalName, "Re-created in target", testData.mainBranch)
    return originalName
  }

  protected fun renameFeatureKey(newName: String) {
    val key = keyService.get(testData.featureKeyToUpdate.id)
    keyService.edit(
      key,
      newName,
      key.namespace?.name,
      null,
    )
  }

  protected fun moveFeatureKeyToNamespace(namespaceName: String) {
    namespaceService.create(namespaceName, testData.project.id)
    val key = keyService.get(testData.featureKeyToUpdate.id)
    keyService.edit(
      key,
      key.name,
      namespaceName,
      null,
    )
  }

  protected fun prepareNamespaceRecreation() {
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

  protected fun addDifferentTranslationsForNewLanguage(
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

  protected fun addScreenshotsToBothBranches() {
    addScreenshotReference(testData.mainKeyToUpdate)
    addScreenshotReference(testData.featureKeyToUpdate)
  }
}
