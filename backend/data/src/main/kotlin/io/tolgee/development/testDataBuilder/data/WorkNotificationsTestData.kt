package io.tolgee.development.testDataBuilder.data

import io.tolgee.batch.data.BatchJobType
import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.development.testDataBuilder.builders.LanguageBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.aiReview.AiReviewStatus

class WorkNotificationsTestData : BaseTestData("anna", "work") {
  lateinit var german: LanguageBuilder
  lateinit var french: LanguageBuilder
  lateinit var cartTotal: KeyBuilder
  lateinit var cartEmpty: KeyBuilder
  lateinit var cartPay: KeyBuilder
  lateinit var cartTotalDe: TranslationBuilder
  lateinit var cartTotalFr: TranslationBuilder
  lateinit var cartEmptyDe: TranslationBuilder
  lateinit var cartPayDe: TranslationBuilder
  lateinit var mainBranch: Branch
  lateinit var featureBranch: Branch
  val anna get() = user
  val tom: UserAccountBuilder = root.addUserAccount { username = "tom" }
  val eva: UserAccountBuilder = root.addUserAccount { username = "eva" }
  val jana: UserAccountBuilder = root.addUserAccount { username = "jana" }
  val marek: UserAccountBuilder = root.addUserAccount { username = "marek" }
  val viewer: UserAccountBuilder = root.addUserAccount { username = "viewer" }

  init {
    projectBuilder.apply {
      german =
        addLanguage {
          name = "German"
          tag = "de"
          originalName = "Deutsch"
        }
      french =
        addLanguage {
          name = "French"
          tag = "fr"
          originalName = "Français"
        }

      listOf(tom, eva).forEach { reviewer ->
        addPermission {
          user = reviewer.self
          type = ProjectPermissionType.REVIEW
          translateLanguages = mutableSetOf(german.self, french.self)
          stateChangeLanguages = mutableSetOf(german.self, french.self)
        }
      }
      addPermission {
        user = jana.self
        type = ProjectPermissionType.TRANSLATE
        translateLanguages = mutableSetOf(german.self)
      }
      addPermission {
        user = marek.self
        type = ProjectPermissionType.TRANSLATE
      }
      addPermission {
        user = viewer.self
        type = ProjectPermissionType.VIEW
      }

      cartTotal =
        addKey("cart.total") {
          addTranslation("en", "Total")
          cartTotalDe = addTranslation("de", "Summe")
          cartTotalFr = addTranslation("fr", "Total")
        }
      cartEmpty = addKey("cart.empty") { cartEmptyDe = addTranslation("de", "Leer") }
      cartPay = addKey("cart.pay") { cartPayDe = addTranslation("de", "Bezahlen") }
    }
  }

  fun addFailedHiddenJob(jobType: BatchJobType) {
    projectBuilder.addBatchJob {
      type = jobType
      status = BatchJobStatus.FAILED
      hidden = true
      author = null
    }
  }

  fun addJob(
    jobType: BatchJobType,
    jobStatus: BatchJobStatus = BatchJobStatus.RUNNING,
  ): BatchJob =
    projectBuilder
      .addBatchJob {
        type = jobType
        status = jobStatus
        hidden = true
        author = null
      }.self

  fun addPendingAiReview(translation: TranslationBuilder) {
    translation.addAiReview { status = AiReviewStatus.PENDING }
  }

  fun enableQa(qaOffLanguage: LanguageBuilder) {
    project.useQaChecks = true
    qaOffLanguage.setQaConfig { enabled = false }
  }

  fun enableSuggestions() {
    project.suggestionsMode = SuggestionsMode.ENABLED
  }

  fun addBranches() {
    project.useBranching = true
    mainBranch = addBranchWithKey("main", isDefault = true, keyName = "main.key")
    featureBranch = addBranchWithKey("feature", isDefault = false, keyName = "feature.key")
  }

  private fun addBranchWithKey(
    branchName: String,
    isDefault: Boolean,
    keyName: String,
  ): Branch {
    val branch =
      projectBuilder
        .addBranch {
          name = branchName
          project = this@WorkNotificationsTestData.project
          this.isDefault = isDefault
        }.self
    projectBuilder
      .addKey {
        name = keyName
        this.branch = branch
      }.build { addTranslation("de", "Text") }
    return branch
  }
}
