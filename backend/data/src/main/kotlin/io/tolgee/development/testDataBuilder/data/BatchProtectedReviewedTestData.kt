package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.Language
import io.tolgee.model.Permission
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key

class BatchProtectedReviewedTestData : BaseTestData() {
  val german: Language = projectBuilder.addGerman().self
  val czech: Language = projectBuilder.addCzech().self
  lateinit var germanOfAnotherProject: Language

  val translator = addMember("translator") { type = ProjectPermissionType.TRANSLATE }
  val batchTranslator = addMember("batch-translator") { setBatchTranslatorScopes() }
  val batchReviewer = addMember("batch-reviewer") { setBatchTranslatorScopes(Scope.TRANSLATIONS_STATE_EDIT) }
  val czechBatchReviewer =
    addMember("czech-batch-reviewer") {
      setBatchTranslatorScopes(Scope.TRANSLATIONS_STATE_EDIT)
      stateChangeLanguages = mutableSetOf(czech)
    }

  val reviewedKey = addKey("reviewed", "approved", TranslationState.REVIEWED)
  val translatedKey = addKey("translated", "draft", TranslationState.TRANSLATED)

  init {
    project.translationProtection = TranslationProtection.PROTECT_REVIEWED
    root
      .addProject {
        name = "Another project"
        organizationOwner = userAccountBuilder.defaultOrganizationBuilder.self
      }.build {
        germanOfAnotherProject = addGerman().self
      }
  }

  private fun Permission.setBatchTranslatorScopes(vararg additional: Scope) {
    type = null
    scopes =
      arrayOf(
        Scope.TRANSLATIONS_EDIT,
        Scope.BATCH_PRE_TRANSLATE_BY_TM,
        Scope.BATCH_MACHINE_TRANSLATE,
        *additional,
      )
  }

  private fun addMember(
    name: String,
    setPermission: Permission.() -> Unit,
  ): UserAccount {
    val member = root.addUserAccount { username = name }.self
    projectBuilder.addPermission {
      user = member
      setPermission()
    }
    return member
  }

  private fun addKey(
    keyName: String,
    germanText: String,
    targetState: TranslationState,
  ): Key =
    projectBuilder
      .addKey { name = keyName }
      .build {
        addTranslation {
          language = englishLanguage
          text = "en"
        }
        addTranslation {
          language = czech
          text = "czech"
          state = targetState
        }
        addTranslation {
          language = german
          text = germanText
          state = targetState
        }
      }.self
}
