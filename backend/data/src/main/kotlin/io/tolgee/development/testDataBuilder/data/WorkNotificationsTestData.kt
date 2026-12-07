package io.tolgee.development.testDataBuilder.data

import io.tolgee.batch.data.BatchJobType
import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.development.testDataBuilder.builders.LanguageBuilder
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.enums.ProjectPermissionType

class WorkNotificationsTestData : BaseTestData("anna", "work") {
  lateinit var german: LanguageBuilder
  lateinit var french: LanguageBuilder
  lateinit var cartTotal: KeyBuilder
  lateinit var cartEmpty: KeyBuilder
  lateinit var cartPay: KeyBuilder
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
          addTranslation("de", "Summe")
          addTranslation("fr", "Total")
        }
      cartEmpty = addKey("cart.empty") { addTranslation("de", "Leer") }
      cartPay = addKey("cart.pay") { addTranslation("de", "Bezahlen") }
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
}
