package io.tolgee.ee.service.branching

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.BranchMergeBaselineTestData
import io.tolgee.development.testDataBuilder.data.BranchMergeTestData
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.dtos.request.branching.SetBranchMergeChangesExcludedRequest
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.dtos.request.key.UpdateNamespaceDto
import io.tolgee.ee.data.label.LabelRequest
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.repository.branching.KeySnapshotRepository
import io.tolgee.ee.service.LabelServiceImpl
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.Language
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.util.concurrent.CompletableFuture

@SpringBootTest
class BranchMergeBaselineTest : AbstractSpringTest() {
  @Autowired
  lateinit var branchService: BranchServiceImpl

  @Autowired
  lateinit var branchMergeService: BranchMergeService

  @Autowired
  lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  lateinit var labelService: LabelServiceImpl

  @Autowired
  lateinit var branchRepository: BranchRepository

  @Autowired
  lateinit var keyRepository: KeyRepository

  @Autowired
  lateinit var keySnapshotRepository: KeySnapshotRepository

  private lateinit var testData: BranchMergeBaselineTestData

  @BeforeEach
  fun setup() {
    saveTestData(BranchMergeBaselineTestData())
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `keys re-created on both branches keep the edits of both sides`() {
    val mainKey = recreate(testData.mainGermanKey, testData.mainBranch, german = "Main edit")
    recreate(testData.featureGermanKey, testData.featureBranch, english = "Feature edit")

    promote()

    mainKey.text(testData.englishLanguage).assert.isEqualTo("Feature edit")
    mainKey.text(testData.germanLanguage).assert.isEqualTo("Main edit")
  }

  @Test
  fun `a re-created key restored from the trash is not deleted again`() {
    softDelete(testData.featureGermanKey)
    val recreated = recreate(testData.mainGermanKey, testData.mainBranch)
    previewPromote()
      .changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.DELETE)

    promote()
    keyService.restoreKeys(listOf(recreated.id), testData.project.id)

    previewPromote().changes.assert.isEmpty()
  }

  @Test
  fun `a key deleted on both branches and created again is offered as new`() {
    softDelete(testData.mainGermanKey)
    softDelete(testData.featureGermanKey)
    promote()

    val created = createKey(BranchMergeBaselineTestData.GERMAN_KEY_NAME, testData.featureBranch)

    val change = previewPromote().changes.single()
    change.change.assert.isEqualTo(BranchKeyMergeChangeType.ADD)
    change.sourceKey!!
      .id.assert
      .isEqualTo(created.id)
  }

  @Test
  fun `a key deleted on both branches and created again before any merge is offered as new`() {
    softDelete(testData.mainGermanKey)
    softDelete(testData.featureGermanKey)
    val created = createKey(BranchMergeBaselineTestData.GERMAN_KEY_NAME, testData.featureBranch)

    val change = previewPromote().changes.single()
    change.change.assert.isEqualTo(BranchKeyMergeChangeType.ADD)
    change.sourceKey!!
      .id.assert
      .isEqualTo(created.id)
  }

  @Test
  fun `a trashed key of the origin gets no baseline next to the active key of the same name`() {
    softDelete(testData.mainGermanKey)
    val active = createKey(BranchMergeBaselineTestData.GERMAN_KEY_NAME, testData.mainBranch)

    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)

    keySnapshotRepository
      .findAllByBranchId(testData.featureBranch.id)
      .filter { it.branchKeyId == testData.featureGermanKey.id }
      .map { it.originalKeyId }
      .assert
      .containsExactly(active.id)
    previewUpdate().changes.assert.isEmpty()
  }

  @Test
  fun `reviewed-only compares a re-created key with its old baseline`() {
    val recreated = recreate(testData.featureGermanKey, testData.featureBranch, english = "Feature edit")
    review(recreated, testData.englishLanguage)

    previewPromote(BranchMergeFilters(reviewedOnly = true))
      .offeredChanges
      .map { it.sourceKey?.id }
      .assert
      .containsExactly(recreated.id)
  }

  @Test
  fun `reviewed-only holds back a key deleted on the target when an unchanged text is not reviewed`() {
    softDelete(testData.mainGermanKey)
    setText(testData.featureGermanKey, testData.englishLanguage, "Feature edit")
    review(testData.featureGermanKey, testData.englishLanguage)

    previewPromote()
      .changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.ADD)
    previewPromote(BranchMergeFilters(reviewedOnly = true)).offeredChanges.assert.isEmpty()
  }

  @Test
  fun `reviewed-only holds back a new key without any text`() {
    keyService.create(testData.project, CreateKeyDto(name = "empty-key", branch = testData.featureBranch.name))
    previewPromote().changes.assert.hasSize(1)
    previewPromote(BranchMergeFilters(reviewedOnly = true)).offeredChanges.assert.isEmpty()
  }

  @Test
  fun `reviewed-only ignores an empty translation row of a new key`() {
    val key = createKey("reviewed-key", testData.featureBranch, german = "")
    translationService.save(translationOf(key, testData.germanLanguage))
    review(key, testData.englishLanguage)

    previewPromote(BranchMergeFilters(reviewedOnly = true))
      .offeredChanges
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.ADD)
  }

  @Test
  fun `the last active key moves out of a namespace that a trashed key still uses`() {
    softDelete(testData.featureShopKeyA)
    rename(testData.featureShopKeyB, "b", "new-shop")

    promote()

    namespaceOf(testData.mainShopKeyB).assert.isEqualTo("new-shop")
  }

  @Test
  fun `a namespace conflict resolved as source moves the key to the default namespace`() {
    rename(testData.mainShopKeyB, "b", "main-shop")
    rename(testData.featureShopKeyB, "b", null)

    promote(BranchKeyMergeResolutionType.SOURCE)

    namespaceOf(testData.mainShopKeyB).assert.isNull()
    namespaceService.find("main-shop", testData.project.id).assert.isNull()
  }

  @Test
  fun `the default namespace of the project is kept when its last key moves out`() {
    replaceTestData(BranchMergeBaselineTestData(shopIsDefaultNamespace = true))
    rename(testData.featureShopKeyA, "a", "landing")
    rename(testData.featureShopKeyB, "b", "landing")

    promote()

    namespaceOf(testData.mainShopKeyA).assert.isEqualTo("landing")
    namespaceService.find(BranchMergeBaselineTestData.SHOP_NAMESPACE_NAME, testData.project.id).assert.isNotNull()
  }

  @Test
  fun `two keys ending at the same name are rejected with that name`() {
    rename(testData.featureShopKeyA, "temporary", "shop")
    rename(testData.featureShopKeyB, "a", "shop")
    rename(testData.featureShopKeyA, "b", "shop")
    rename(testData.featureGermanKey, "a", null)
    rename(testData.mainGermanKey, BranchMergeBaselineTestData.GERMAN_KEY_NAME, "shop")

    val exception = assertThrows<BadRequestException> { promote() }

    exception.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
    exception.params.assert.isEqualTo(listOf("a"))
  }

  @Test
  fun `labels of a translation in a newly added language are merged`() {
    setText(testData.featureKeyToUpdate, testData.germanLanguage, "Neu")
    executeInNewTransaction {
      val translation = translationOf(testData.featureKeyToUpdate, testData.germanLanguage)
      translation.addLabel(entityManager.merge(testData.label1))
    }

    promote()

    executeInNewTransaction {
      translationOf(testData.mainKeyToUpdate, testData.germanLanguage)
        .labels
        .map { it.name }
        .assert
        .containsExactly(testData.label1.name)
    }
    previewUpdate().changes.assert.isEmpty()
  }

  @Test
  fun `a tag on a key without metadata is merged`() {
    executeInNewTransaction { tagService.tagKey(keyService.get(testData.featureShopKeyA.id), "release") }

    promote()

    executeInNewTransaction {
      keyService
        .get(testData.mainShopKeyA.id)
        .keyMeta!!
        .tags
        .map { it.name }
        .assert
        .containsExactly("release")
    }
    previewPromote().changes.assert.isEmpty()
  }

  @Test
  fun `metadata missing on a re-created source key is removed from the target`() {
    executeInNewTransaction {
      tagService.tagKey(keyService.get(testData.mainShopKeyA.id), "release")
      tagService.tagKey(keyService.get(testData.featureShopKeyA.id), "release")
    }
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    softDelete(testData.featureShopKeyA)
    executeInNewTransaction {
      val key = Key(name = testData.featureShopKeyA.name)
      key.project = projectService.get(testData.project.id)
      key.branch = branchRepository.findById(testData.featureBranch.id).orElseThrow()
      key.namespace = namespaceService.get(testData.project.id, BranchMergeBaselineTestData.SHOP_NAMESPACE_NAME)
      keyRepository.save(key)
    }

    promote()

    executeInNewTransaction {
      keyService
        .get(testData.mainShopKeyA.id)
        .keyMeta!!
        .tags.assert
        .isEmpty()
    }
  }

  @Test
  fun `a source key re-created without changes can be renamed after a merge`() {
    val recreated = recreate(testData.featureGermanKey, testData.featureBranch)
    promote()
    rename(recreated, "renamed", null)

    previewPromote()
      .changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.UPDATE)
    promote()
    nameOf(testData.mainGermanKey).assert.isEqualTo("renamed")
  }

  @Test
  fun `accepting the source of a key created on both branches takes its empty values`() {
    val mainKey = createKey("title", testData.mainBranch, english = "Main", german = "Haupt", maxCharLimit = 10)
    val featureKey = createKey("title", testData.featureBranch, english = "Feature", german = "Neu")
    executeInNewTransaction {
      tagService.tagKey(keyService.get(mainKey.id), "main-tag")
      tagService.tagKey(keyService.get(featureKey.id), "feature-tag")
    }
    setText(featureKey, testData.germanLanguage, "")

    promote(BranchKeyMergeResolutionType.SOURCE)

    executeInNewTransaction {
      val merged = keyService.get(mainKey.id)
      merged.maxCharLimit.assert.isNull()
      merged.keyMeta!!
        .tags
        .map { it.name }
        .assert
        .containsExactlyInAnyOrder("main-tag", "feature-tag")
    }
    mainKey.text(testData.englishLanguage).assert.isEqualTo("Feature")
    mainKey
      .text(testData.germanLanguage)
      .orEmpty()
      .assert
      .isEmpty()
  }

  @Test
  fun `apply notices an edit made after the request had loaded the branches`() {
    setText(testData.featureGermanKey, testData.englishLanguage, "Feature edit")
    val merge = previewPromote()
    val exception =
      assertThrows<BadRequestException> {
        executeInNewTransaction {
          loadIntoThisSession(testData.mainBranch)
          CompletableFuture
            .runAsync { setText(testData.mainGermanKey, testData.englishLanguage, "Main edit") }
            .get()
          branchService.applyMerge(testData.project.id, merge.id, deleteBranch = false)
        }
      }
    exception.tolgeeMessage.assert.isEqualTo(Message.BRANCH_MERGE_REVISION_NOT_VALID)
  }

  @Test
  fun `excluding changes during an apply does not reopen the merge`() {
    setText(testData.featureGermanKey, testData.englishLanguage, "Feature edit")
    val merge = previewPromote()
    val excluding =
      executeInNewTransaction {
        branchService.applyMerge(testData.project.id, merge.id, deleteBranch = false)
        val request = SetBranchMergeChangesExcludedRequest(excluded = true)
        val excluding =
          CompletableFuture.supplyAsync {
            runCatching { branchMergeService.setChangesExcluded(testData.project.id, merge.id, request) }
          }
        Thread.sleep(1000)
        excluding
      }

    excluding
      .get()
      .exceptionOrNull()
      .assert
      .isInstanceOf(NotFoundException::class.java)
    branchMergeService
      .getMergeView(testData.project.id, merge.id)
      .mergedAt.assert
      .isNotNull()
  }

  @Test
  fun `deleting a language does not make its keys look changed`() {
    languageService.deleteLanguage(testData.germanLanguage.id)
    previewPromote().changes.assert.isEmpty()
  }

  @Test
  fun `the late hard delete of a language keeps the baseline of a new language with its tag`() {
    val oldGerman = languageService.getEntity(testData.germanLanguage.id)
    executeInNewTransaction {
      languageService.getEntity(oldGerman.id).deletedAt = currentDateProvider.date
    }
    val request = LanguageRequest(name = "New German", originalName = "Deutsch", tag = "de")
    val newGerman = languageService.createLanguage(request, testData.project)
    setText(testData.mainGermanKey, newGerman, "Neu")
    setText(testData.featureGermanKey, newGerman, "Neu")
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)

    languageService.hardDeleteLanguage(oldGerman)

    previewPromote().changes.assert.isEmpty()
  }

  @Test
  fun `changing the tag of a language does not make its keys look changed`() {
    val request = LanguageRequest(name = "German", originalName = "Deutsch", tag = "de-AT")
    languageService.editLanguage(testData.germanLanguage.id, testData.project.id, request)
    previewPromote().changes.assert.isEmpty()
  }

  @Test
  fun `renaming a namespace keeps a pending deletion and does not make its keys look changed`() {
    softDelete(testData.featureShopKeyA)
    executeInNewTransaction {
      val namespace = namespaceService.get(testData.project.id, BranchMergeBaselineTestData.SHOP_NAMESPACE_NAME)
      namespaceService.update(namespace, UpdateNamespaceDto("store"))
    }

    previewPromote()
      .changes
      .single()
      .change.assert
      .isEqualTo(BranchKeyMergeChangeType.DELETE)
    previewUpdate().changes.assert.isEmpty()
  }

  @Test
  fun `renaming or deleting a label does not make its keys look changed`() {
    val request = LabelRequest(name = "renamed", color = "#FF0000")
    labelService.updateLabel(testData.project.id, testData.label1.id, request)
    previewPromote().changes.assert.isEmpty()

    labelService.deleteLabel(testData.project.id, testData.label2.id)
    previewPromote().changes.assert.isEmpty()
  }

  @Test
  fun `two keys of one name swap their namespaces`() {
    rename(testData.featureShopKeyB, "a", "other")
    promote()
    rename(testData.featureShopKeyA, "a", "temporary")
    rename(testData.featureShopKeyB, "a", "shop")
    rename(testData.featureShopKeyA, "a", "other")

    promote()

    listOf(testData.mainShopKeyA, testData.mainShopKeyB).map { nameOf(it) to namespaceOf(it) }.assert.containsExactly(
      "a" to "other",
      "a" to "shop",
    )
  }

  @Test
  fun `a long chain of renames is applied`() {
    rename(testData.featureGermanKey, "c", "shop")
    rename(testData.featureShopKeyB, "d", "shop")
    rename(testData.featureShopKeyA, "b", "shop")
    rename(testData.featureGermanKey, "a", "shop")

    promote()

    nameOf(testData.mainShopKeyA).assert.isEqualTo("b")
    nameOf(testData.mainShopKeyB).assert.isEqualTo("d")
    nameOf(testData.mainGermanKey).assert.isEqualTo("a")
  }

  @Test
  fun `additions and deletions resolved as target are not applied and stay pending`() {
    softDelete(testData.featureShopKeyA)
    createKey("new-key", testData.featureBranch)
    val merge = previewPromote()
    merge.changes.assert.hasSize(2)
    merge.changes.forEach {
      val request = ResolveBranchMergeConflictRequest(it.id, BranchKeyMergeResolutionType.TARGET)
      branchService.resolveConflict(testData.project.id, merge.id, request)
    }

    branchService.refreshMerge(testData.project.id, merge.id)
    branchService.applyMerge(testData.project.id, merge.id, deleteBranch = false)

    previewPromote()
      .changes
      .map { it.change }
      .assert
      .containsExactlyInAnyOrder(BranchKeyMergeChangeType.ADD, BranchKeyMergeChangeType.DELETE)
  }

  @Test
  fun `an addition resolved as target counts as excluded and keeps the source branch`() {
    createKey("new-key", testData.featureBranch)
    val merge = previewPromote()
    val request = ResolveBranchMergeConflictRequest(merge.changes.single().id, BranchKeyMergeResolutionType.TARGET)
    branchService.resolveConflict(testData.project.id, merge.id, request)

    branchService
      .getBranchMergeView(testData.project.id, merge.id)
      .isSelective.assert
      .isTrue()
    branchService.applyMerge(testData.project.id, merge.id, deleteBranch = null)
    testData.featureBranch
      .refreshed()
      .deletedAt.assert
      .isNull()
  }

  @Test
  fun `baselines can exchange their keys in one transaction like the project import does`() {
    executeInNewTransaction {
      val (first, second) = keySnapshotRepository.findAllByBranchId(testData.featureBranch.id).take(2)
      val firstKeyId = first.branchKeyId
      first.branchKeyId = second.branchKeyId
      second.branchKeyId = firstKeyId
    }
  }

  private fun previewPromote(filters: BranchMergeFilters = BranchMergeFilters()): BranchMerge =
    branchService.dryRunMerge(testData.featureBranch.refreshed(), testData.mainBranch.refreshed(), filters)

  private fun previewUpdate(): BranchMerge =
    branchService.dryRunMerge(testData.mainBranch.refreshed(), testData.featureBranch.refreshed())

  private fun promote(conflictResolution: BranchKeyMergeResolutionType? = null) {
    val merge = previewPromote()
    conflictResolution?.let { resolution ->
      val conflict = merge.changes.single { it.change == BranchKeyMergeChangeType.CONFLICT }
      val request = ResolveBranchMergeConflictRequest(conflict.id, resolution)
      branchService.resolveConflict(testData.project.id, merge.id, request)
    }
    branchService.applyMerge(testData.project.id, merge.id, deleteBranch = false)
  }

  private fun Branch.refreshed() = branchRepository.findById(id).orElseThrow()

  private fun recreate(
    key: Key,
    branch: Branch,
    english: String = "Base",
    german: String = "Basis",
  ): Key {
    softDelete(key)
    return createKey(key.name, branch, english, german)
  }

  private fun createKey(
    name: String,
    branch: Branch,
    english: String = "Base",
    german: String = "Basis",
    maxCharLimit: Int? = null,
  ): Key {
    val translations = mapOf("en" to english, "de" to german)
    val dto = CreateKeyDto(name, translations = translations, branch = branch.name, maxCharLimit = maxCharLimit)
    return keyService.create(testData.project, dto)
  }

  private fun softDelete(key: Key) {
    executeInNewTransaction { keyService.softDeleteMultiple(listOf(key.id)) }
  }

  private fun rename(
    key: Key,
    name: String,
    namespace: String?,
  ) {
    executeInNewTransaction {
      val current = keyService.get(key.id)
      keyService.edit(current, name, namespace, current.branch!!.name)
    }
  }

  private fun namespaceOf(key: Key): String? =
    executeInNewTransaction {
      keyRepository
        .findById(key.id)
        .orElseThrow()
        .namespace
        ?.name
    }

  private fun nameOf(key: Key): String = keyRepository.findById(key.id).orElseThrow().name

  private fun translationOf(
    key: Key,
    language: Language,
  ): Translation = translationService.getOrCreate(keyService.get(key.id), language)

  private fun setText(
    key: Key,
    language: Language,
    text: String,
  ) {
    translationService.setTranslationText(translationOf(key, language), text)
  }

  private fun review(
    key: Key,
    language: Language,
  ) {
    executeInNewTransaction {
      translationService.setStateBatch(mapOf(translationOf(key, language) to TranslationState.REVIEWED))
    }
  }

  private fun Key.text(language: Language): String? = executeInNewTransaction { translationOf(this, language).text }

  private fun loadIntoThisSession(branch: Branch) {
    branch.refreshed().revision
  }

  private fun replaceTestData(data: BranchMergeBaselineTestData) {
    testDataService.cleanTestData(testData.root)
    saveTestData(data)
  }

  private fun saveTestData(data: BranchMergeBaselineTestData) {
    testData = data
    testDataService.saveTestData(testData.root)
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
  }
}
