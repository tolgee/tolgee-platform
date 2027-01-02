package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.model.Screenshot
import io.tolgee.model.branching.Branch
import io.tolgee.model.key.Key
import org.springframework.core.io.ClassPathResource

class ScreenshotDeletionTestData : BaseTestData("screenshot_deletion", "Project with screenshots") {
  val mainBranch: Branch
  val featureBranch: Branch
  val mainKey: Key
  val featureKey: Key
  val keyWithoutBranch: Key
  val featureScreenshot: Screenshot
  val screenshotSharedWithMain: Screenshot
  val screenshotSharedWithKeyWithoutBranch: Screenshot

  init {
    projectBuilder.self.useBranching = true
    mainBranch =
      projectBuilder
        .addBranch {
          name = "main"
          isDefault = true
        }.self
    featureBranch =
      projectBuilder
        .addBranch {
          name = "feature"
          originBranch = mainBranch
        }.self
    mainKey = addKey("key", mainBranch).self
    val featureKeyBuilder = addKey("key", featureBranch)
    featureKey = featureKeyBuilder.self
    keyWithoutBranch = addKey("key without branch", null).self

    featureScreenshot = featureKeyBuilder.addScreenshotWithFiles()
    screenshotSharedWithMain = featureKeyBuilder.addScreenshotWithFiles()
    addReference(mainKey, screenshotSharedWithMain)
    screenshotSharedWithKeyWithoutBranch = featureKeyBuilder.addScreenshotWithFiles()
    addReference(keyWithoutBranch, screenshotSharedWithKeyWithoutBranch)
  }

  private fun addKey(
    name: String,
    branch: Branch?,
  ) = projectBuilder.addKey {
    this.name = name
    this.branch = branch
  }

  private fun KeyBuilder.addScreenshotWithFiles() =
    addScreenshot(ClassPathResource("development/testScreenshot.png", this::class.java.classLoader)) {}.self

  private fun addReference(
    key: Key,
    screenshot: Screenshot,
  ) {
    projectBuilder.addScreenshotReference {
      this.key = key
      this.screenshot = screenshot
    }
  }
}
