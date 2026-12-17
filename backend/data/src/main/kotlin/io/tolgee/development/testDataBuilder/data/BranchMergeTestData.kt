package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.development.testDataBuilder.builders.ProjectBuilder
import io.tolgee.model.Language
import io.tolgee.model.Screenshot
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TaskState
import io.tolgee.model.enums.TaskType
import io.tolgee.model.key.Key
import io.tolgee.model.key.Namespace
import io.tolgee.model.key.Tag
import io.tolgee.model.key.screenshotReference.KeyInScreenshotPosition
import io.tolgee.model.task.Task
import io.tolgee.model.translation.Label
import java.util.Date

class BranchMergeTestData : BaseTestData("branch_merge", "Project prepared for branch merge tests") {
  lateinit var mainBranch: Branch
  lateinit var featureBranch: Branch
  lateinit var conflictsBranch: Branch
  lateinit var mainKeyToUpdate: Key
  lateinit var featureKeyToUpdate: Key
  lateinit var mainKeyToDelete: Key
  lateinit var featureKeyToDelete: Key
  lateinit var mainStableKey: Key
  lateinit var featureStableKey: Key
  lateinit var mainConflictKey: Key
  lateinit var featureConflictKey: Key
  lateinit var conflictsBranchKey: Key
  lateinit var conflictBranchMerge: BranchMerge
  lateinit var mergedConflictBranchMerge: BranchMerge
  lateinit var featureBranchMerge: BranchMerge
  lateinit var tag1: Tag
  lateinit var tag2: Tag
  lateinit var tag3: Tag
  lateinit var label1: Label
  lateinit var label2: Label
  lateinit var label3: Label
  lateinit var label4: Label
  lateinit var mainTask: Task
  lateinit var featureOpenTask: Task
  lateinit var featureFinishedTask: Task
  lateinit var mergedFeatureTask: Task
  lateinit var conflictsBranchTask: Task
  lateinit var testNamespace: Namespace
  lateinit var mainNamespacedKey: Key
  lateinit var featureNamespacedKey: Key
  lateinit var germanLanguage: Language
  lateinit var mainGermanKey: Key
  lateinit var featureGermanKey: Key
  lateinit var mainShopKeyA: Key
  lateinit var featureShopKeyA: Key
  lateinit var mainShopKeyB: Key
  lateinit var featureShopKeyB: Key

  companion object {
    const val UPDATE_KEY_NAME = "shared-update-key"
    const val DELETE_KEY_NAME = "shared-delete-key"
    const val CONFLICT_KEY_NAME = "shared-conflict-key"
    const val STABLE_KEY_NAME = "stable-key"
    const val NAMESPACED_KEY_NAME = "namespaced-key"
    const val TEST_NAMESPACE_NAME = "test-namespace"
    const val GERMAN_KEY_NAME = "german-key"
    const val SHOP_NAMESPACE_NAME = "shop"
  }

  init {
    root.apply {
      projectBuilder.apply {
        self.useBranching = true
        addBranches()
        addLabels()
        addSharedKeys()
        addNamespacedKeys()
        createMergeWithConflicts()
        addTasks()
      }
    }
  }

  /** Plain keys without labels and metadata, so that a key created again with the same texts equals the old one. */
  fun addBaselineKeys() {
    projectBuilder.apply {
      germanLanguage = addGerman().self
      val shop = addNamespace { name = SHOP_NAMESPACE_NAME }.self
      mainGermanKey = addPlainKey(GERMAN_KEY_NAME, mainBranch, german = "Basis")
      featureGermanKey = addPlainKey(GERMAN_KEY_NAME, featureBranch, german = "Basis")
      mainShopKeyA = addPlainKey("a", mainBranch, shop)
      featureShopKeyA = addPlainKey("a", featureBranch, shop)
      mainShopKeyB = addPlainKey("b", mainBranch, shop)
      featureShopKeyB = addPlainKey("b", featureBranch, shop)
    }
  }

  private fun ProjectBuilder.addPlainKey(
    name: String,
    branch: Branch,
    namespace: Namespace? = null,
    german: String? = null,
  ): Key =
    addKey {
      this.name = name
      this.branch = branch
      this.namespace = namespace
    }.build {
      addTranslation("en", "Base")
      german?.let { addTranslation("de", it) }
    }.self

  private fun ProjectBuilder.addBranches() {
    mainBranch =
      addBranch {
        name = "main"
        isProtected = true
        isDefault = true
      }.build mainBranch@{
        featureBranch =
          addBranch {
            name = "feature"
            originBranch = this@mainBranch.self
            isDefault = false
            isProtected = false
          }.self
        conflictsBranch =
          addBranch {
            name = "conflicts"
            originBranch = this@mainBranch.self
            isDefault = false
            isProtected = false
          }.self
      }.self
  }

  private fun ProjectBuilder.addSharedKeys() {
    addMatchingKey(
      UPDATE_KEY_NAME,
      mainText = "Original base text",
      extended = true,
    ) { mainKey, featureKey ->
      mainKeyToUpdate = mainKey
      featureKeyToUpdate = featureKey
    }

    addMatchingKey(
      DELETE_KEY_NAME,
      mainText = "Text to delete",
    ) { mainKey, featureKey ->
      mainKeyToDelete = mainKey
      featureKeyToDelete = featureKey
    }

    addMatchingKey(
      name = STABLE_KEY_NAME,
      mainText = "Stable text",
      additionalLabels = setOf(label4),
      describedBy = addScreenshot { }.self,
    ) { mainKey, featureKey ->
      mainStableKey = mainKey
      featureStableKey = featureKey
    }

    addMatchingKey(
      name = CONFLICT_KEY_NAME,
      mainText = "Conflict base text",
    ) { mainKey, featureKey ->
      mainConflictKey = mainKey
      featureConflictKey = featureKey
    }
  }

  private fun ProjectBuilder.addNamespacedKeys() {
    testNamespace =
      addNamespace {
        name = TEST_NAMESPACE_NAME
      }.self

    mainNamespacedKey =
      addKey {
        this.name = NAMESPACED_KEY_NAME
        this.branch = mainBranch
        this.namespace = testNamespace
      }.build {
        addTranslation {
          language = englishLanguage
          text = "Namespaced key value"
        }
      }.self

    featureNamespacedKey =
      addKey {
        this.name = NAMESPACED_KEY_NAME
        this.branch = featureBranch
        this.namespace = testNamespace
      }.build {
        addTranslation {
          language = englishLanguage
          text = "Namespaced key value"
        }
      }.self
  }

  private fun ProjectBuilder.addTasks() {
    mainTask =
      addTask {
        number = 1
        name = "Main branch task"
        type = TaskType.TRANSLATE
        state = TaskState.NEW
        project = projectBuilder.self
        language = englishLanguage
        author = user
        branch = mainBranch
      }.self

    featureOpenTask =
      addTask {
        number = 2
        name = "Feature branch open task"
        type = TaskType.TRANSLATE
        state = TaskState.NEW
        project = projectBuilder.self
        language = englishLanguage
        author = user
        branch = featureBranch
      }.self

    addTaskKey {
      task = featureOpenTask
      key = featureKeyToUpdate
      done = false
    }

    featureFinishedTask =
      addTask {
        number = 3
        name = "Feature branch finished task"
        type = TaskType.TRANSLATE
        state = TaskState.FINISHED
        project = projectBuilder.self
        language = englishLanguage
        author = user
        branch = featureBranch
      }.self

    addTaskKey {
      task = featureFinishedTask
      key = featureKeyToDelete
      done = true
    }

    mergedFeatureTask =
      addTask {
        number = 4
        name = "Merged feature task"
        type = TaskType.REVIEW
        state = TaskState.FINISHED
        project = projectBuilder.self
        language = englishLanguage
        author = user
        branch = mainBranch
        originBranchName = featureBranch.name
      }.self

    addTaskKey {
      task = mergedFeatureTask
      key = mainKeyToUpdate
      done = true
    }

    conflictsBranchTask =
      addTask {
        number = 5
        name = "Conflicts branch finished task"
        type = TaskType.REVIEW
        state = TaskState.FINISHED
        project = projectBuilder.self
        language = englishLanguage
        author = user
        branch = conflictsBranch
      }.self

    addTaskKey {
      task = conflictsBranchTask
      key = conflictsBranchKey
      done = true
    }
  }

  private fun ProjectBuilder.addMatchingKey(
    name: String,
    mainText: String,
    featureText: String = mainText,
    extended: Boolean = false,
    additionalLabels: Set<Label> = emptySet(),
    describedBy: Screenshot? = null,
    callback: (main: Key, feature: Key) -> Unit = { _, _ -> },
  ) {
    val baseLabels =
      mutableSetOf(label1, label2, label3).apply {
        addAll(additionalLabels)
      }

    val mainKey =
      addKey {
        this.name = name
        this.branch = mainBranch
      }.build {
        addTranslation {
          language = englishLanguage
          text = mainText
          labels = baseLabels.toMutableSet()
        }
        if (extended) {
          tag1 = addTag("abc")
          tag2 = addTag("def")
          tag3 = addTag("ghi")
        }
        describedBy?.let { describe(it) }
      }.self

    val featureKey =
      addKey {
        this.name = name
        this.branch = featureBranch
      }.build {
        addTranslation {
          language = englishLanguage
          text = featureText
          labels = baseLabels.toMutableSet()
        }
        if (extended) {
          addTag("abc")
          addTag("def")
          addTag("ghi")
        }
        describedBy?.let { describe(it) }
      }.self

    callback(mainKey, featureKey)
  }

  private fun KeyBuilder.describe(screenshot: Screenshot) {
    self.maxCharLimit = 120
    setDescription("Shown on the checkout button")
    data.meta!!.self.custom =
      mutableMapOf(
        "priority" to 2,
        "ratio" to 0.5,
        "design" to mapOf("node" to "12:34", "frames" to listOf(1, 2)),
      )
    projectBuilder.addScreenshotReference {
      key = this@describe.self
      this.screenshot = screenshot
      positions = mutableListOf(KeyInScreenshotPosition(10, 20, 30, 40))
      originalText = "Stable text"
    }
  }

  private fun ProjectBuilder.createMergeWithConflicts() {
    conflictsBranchKey =
      addKey {
        name = CONFLICT_KEY_NAME
        branch = conflictsBranch
      }.build {
        addTranslation {
          language = englishLanguage
          text = "Conflict feature text"
        }
      }.self
    conflictBranchMerge =
      addBranchMerge {
        sourceBranch = conflictsBranch
        targetBranch = mainBranch
        sourceRevision = conflictsBranch.revision + 6
        targetRevision = mainBranch.revision + 4
      }.build {
        addChange {
          change = BranchKeyMergeChangeType.CONFLICT
          sourceKey = conflictsBranchKey
          targetKey = mainConflictKey
          resolution = BranchKeyMergeResolutionType.SOURCE
        }
      }.self
    mergedConflictBranchMerge =
      addBranchMerge {
        sourceBranch = conflictsBranch
        targetBranch = mainBranch
        sourceRevision = conflictsBranch.revision + 6
        targetRevision = mainBranch.revision + 4
        mergedAt = Date()
      }.build {
        addChange {
          change = BranchKeyMergeChangeType.CONFLICT
          sourceKey = conflictsBranchKey
          targetKey = mainConflictKey
          resolution = BranchKeyMergeResolutionType.SOURCE
        }
      }.self
    // A second branch with its own merge, created last so it owns the globally-highest merge id. This
    // makes lastMerge resolution discriminate per-branch: a query that selects the single global max
    // merge would return this row for conflictsBranch too (and null it out), which the tests catch.
    featureBranchMerge =
      addBranchMerge {
        sourceBranch = featureBranch
        targetBranch = mainBranch
        sourceRevision = featureBranch.revision + 1
        targetRevision = mainBranch.revision + 1
        mergedAt = Date()
      }.self
  }

  private fun ProjectBuilder.addLabels() {
    label1 =
      addLabel {
        name = "prod"
        color = "#FF0000"
        description = "Production label"
      }.self
    label2 =
      addLabel {
        name = "staging"
        color = "#00FF00"
        description = "Staging label"
      }.self
    label3 =
      addLabel {
        name = "dev"
        color = "#0000FF"
        description = "Development label"
      }.self
    label4 =
      addLabel {
        name = "test"
        color = "#FFFF00"
        description = "Test label"
      }.self
  }
}
