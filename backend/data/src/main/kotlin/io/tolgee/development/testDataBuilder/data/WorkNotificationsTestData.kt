package io.tolgee.development.testDataBuilder.data

import io.tolgee.batch.data.BatchJobType
import io.tolgee.development.testDataBuilder.builders.KeyBuilder
import io.tolgee.development.testDataBuilder.builders.LanguageBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationCommentBuilder
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.TranslationSuggestionState
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.model.enums.qa.QaIssueState
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.service.notification.SettingsSnapshot
import java.util.Date

class WorkNotificationsTestData : BaseTestData("anna@work.test", "work") {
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
  lateinit var mainKeyDe: TranslationBuilder
  lateinit var featureKeyDe: TranslationBuilder
  val anna get() = user
  val tom: UserAccountBuilder = root.addUserAccount { username = "tom@work.test" }
  val eva: UserAccountBuilder = root.addUserAccount { username = "eva@work.test" }
  val jana: UserAccountBuilder = root.addUserAccount { username = "jana@work.test" }
  val marek: UserAccountBuilder = root.addUserAccount { username = "marek@work.test" }
  val viewer: UserAccountBuilder = root.addUserAccount { username = "viewer@work.test" }

  init {
    listOf(userAccountBuilder, tom, eva, jana, marek, viewer).forEach {
      it.self.summaryFrequency = SummaryFrequency.DAILY
    }
    SettingsSnapshot.SUMMARY_GROUPS.forEach { summaryGroup ->
      userAccountBuilder.addNotificationSetting {
        group = summaryGroup
        channel = NotificationChannel.EMAIL
        enabled = true
      }
    }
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

  fun addWorkNotification(
    recipient: UserAccountBuilder,
    notificationType: NotificationType,
    started: Date,
    count: Int = 1,
    ended: Date? = null,
    reasons: Map<String, Int>? = null,
  ): Notification =
    recipient
      .addNotification {
        user = recipient.self
        project = this@WorkNotificationsTestData.project
        type = notificationType
        number = count
        startedAt = started
        endedAt = ended
        reasonCounts = reasons
      }.self

  fun addAccountNotification(
    recipient: UserAccountBuilder,
    isSeen: Boolean,
  ): Notification =
    recipient
      .addNotification {
        user = recipient.self
        type = NotificationType.PASSWORD_CHANGED
        seen = isSeen
      }.self

  fun addComment(
    translation: TranslationBuilder,
    commentText: String,
  ): TranslationCommentBuilder =
    translation.addComment {
      text = commentText
      author = anna
    }

  fun addKeys(count: Int): List<KeyBuilder> = (1..count).map { projectBuilder.addKey("bulk.key.$it") }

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

  fun addGermanCase(
    keyName: String,
    text: String?,
    state: TranslationState = TranslationState.TRANSLATED,
    outdated: Boolean = false,
    aiReviewStatus: AiReviewStatus? = null,
    openQaIssue: Boolean = false,
  ): TranslationBuilder {
    lateinit var translation: TranslationBuilder
    projectBuilder.addKey(keyName) {
      translation = addTranslation("de", text)
      translation.self.state = state
      translation.self.outdated = outdated
    }
    aiReviewStatus?.let { status -> translation.addAiReview { this.status = status } }
    if (openQaIssue) translation.addQaIssue { this.state = QaIssueState.OPEN }
    return translation
  }

  fun addBaseCase(
    keyName: String,
    text: String,
    openQaIssue: Boolean = false,
  ): TranslationBuilder {
    lateinit var translation: TranslationBuilder
    projectBuilder.addKey(keyName) { translation = addTranslation("en", text) }
    if (openQaIssue) translation.addQaIssue { this.state = QaIssueState.OPEN }
    return translation
  }

  fun addGermanSuggestion(suggestionState: TranslationSuggestionState): TranslationSuggestion =
    cartPay
      .addSuggestion {
        author = tom.self
        language = german.self
        translation = "Vorschlag"
        state = suggestionState
      }.self

  fun addOrganizationMember(): UserAccountBuilder {
    val olga = root.addUserAccount { username = "olga@work.test" }
    userAccountBuilder.defaultOrganizationBuilder.apply {
      self.basePermission.type = ProjectPermissionType.TRANSLATE
      addRole {
        user = olga.self
        type = OrganizationRoleType.MEMBER
      }
    }
    return olga
  }

  fun addReviewOnlyMember(): UserAccountBuilder {
    val rita = root.addUserAccount { username = "rita@work.test" }
    projectBuilder.addPermission {
      user = rita.self
      type = null
      scopes = arrayOf(Scope.TRANSLATIONS_VIEW, Scope.TRANSLATIONS_STATE_EDIT)
      stateChangeLanguages = mutableSetOf(german.self)
    }
    return rita
  }

  fun addDeletedAndDisabledEditors(): List<UserAccountBuilder> =
    listOf("deleted", "disabled").map { name ->
      val builder =
        root.addUserAccount {
          username = name
          if (name == "deleted") deletedAt = Date()
          if (name == "disabled") disabledAt = Date()
        }
      projectBuilder.addPermission {
        user = builder.self
        type = ProjectPermissionType.TRANSLATE
      }
      builder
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
    mainKeyDe = addGermanTranslationInBranch("main", isDefault = true, keyName = "main.key")
    featureKeyDe = addGermanTranslationInBranch("feature", isDefault = false, keyName = "feature.key")
    mainBranch = mainKeyDe.self.key.branch!!
    featureBranch = featureKeyDe.self.key.branch!!
  }

  private fun addGermanTranslationInBranch(
    branchName: String,
    isDefault: Boolean,
    keyName: String,
  ): TranslationBuilder {
    val branch =
      projectBuilder
        .addBranch {
          name = branchName
          project = this@WorkNotificationsTestData.project
          this.isDefault = isDefault
        }.self
    lateinit var translation: TranslationBuilder
    projectBuilder
      .addKey {
        name = keyName
        this.branch = branch
      }.build { translation = addTranslation("de", "Text") }
    return translation
  }

  fun chooseProjectLanguages(
    user: UserAccountBuilder,
    vararg languages: LanguageBuilder,
  ) = projectBuilder.addNotificationProjectSetting(user.self) { this.languages = languages.map { it.self } }
}
