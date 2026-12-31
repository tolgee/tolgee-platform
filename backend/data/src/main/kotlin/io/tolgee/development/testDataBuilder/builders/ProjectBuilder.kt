package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.FT
import io.tolgee.development.testDataBuilder.builders.slack.SlackConfigBuilder
import io.tolgee.model.AiPlaygroundResult
import io.tolgee.model.ApiKey
import io.tolgee.model.AutoTranslationConfig
import io.tolgee.model.Language
import io.tolgee.model.Organization
import io.tolgee.model.Permission
import io.tolgee.model.Project
import io.tolgee.model.Prompt
import io.tolgee.model.Screenshot
import io.tolgee.model.UserAccount
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.aiReview.AiReviewRule
import io.tolgee.model.automations.Automation
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.contentDelivery.ContentDeliveryConfig
import io.tolgee.model.contentDelivery.ContentStorage
import io.tolgee.model.dataImport.Import
import io.tolgee.model.dataImport.ImportSettings
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.gitIntegration.GitAccessToken
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.model.key.Key
import io.tolgee.model.key.Namespace
import io.tolgee.model.key.Tag
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.model.keyBigMeta.KeysDistance
import io.tolgee.model.mtServiceConfig.MtServiceConfig
import io.tolgee.model.qa.ProjectQaConfig
import io.tolgee.model.slackIntegration.SlackConfig
import io.tolgee.model.task.Task
import io.tolgee.model.task.TaskKey
import io.tolgee.model.translation.Label
import io.tolgee.model.translation.Translation
import io.tolgee.model.translationAgency.TranslationAgency
import io.tolgee.model.translationMemory.TranslationMemory
import io.tolgee.model.translationMemory.TranslationMemoryType
import io.tolgee.model.webhook.WebhookConfig
import org.springframework.core.io.ClassPathResource
import java.util.Date

class ProjectBuilder(
  organizationOwner: Organization? = null,
  val testDataBuilder: TestDataBuilder,
) : BaseEntityDataBuilder<Project, ProjectBuilder>() {
  override var self: Project =
    Project().apply {
      if (organizationOwner == null) {
        if (testDataBuilder.data.organizations.size > 0) {
          this.organizationOwner =
            testDataBuilder.data.organizations
              .first()
              .self
        }
        return@apply
      }
      this.organizationOwner = organizationOwner
    }

  /** A contribution is an activity_revision row, not a JPA entity of its own — see ContributionTestDataSaver. */
  class Contribution(
    val author: UserAccount,
    val at: Date?,
  )

  class DATA {
    val contributions = mutableListOf<Contribution>()
    val permissions = mutableListOf<PermissionBuilder>()
    val languages = mutableListOf<LanguageBuilder>()
    val imports = mutableListOf<ImportBuilder>()
    val keys = mutableListOf<KeyBuilder>()
    val translations = mutableListOf<TranslationBuilder>()
    val automations = mutableListOf<AutomationBuilder>()
    val apiKeys = mutableListOf<ApiKeyBuilder>()
    val translationServiceConfigs = mutableListOf<MtServiceConfigBuilder>()
    var autoTranslationConfigBuilders = mutableListOf<AutoTranslationConfigBuilder>()
    var avatarFile: ClassPathResource? = null
    var namespaces = mutableListOf<NamespaceBuilder>()
    var keyScreenshotReferences = mutableListOf<KeyScreenshotReferenceBuilder>()
    var screenshots = mutableListOf<ScreenshotBuilder>()
    var keyDistances = mutableListOf<KeysDistanceBuilder>()
    var contentStorages = mutableListOf<ContentStorageBuilder>()
    var contentDeliveryConfigs = mutableListOf<ContentDeliveryContentBuilder>()
    var webhookConfigs = mutableListOf<WebhookConfigBuilder>()
    var gitRepositoryConnections = mutableListOf<GitRepositoryConnectionBuilder>()
    var gitAccessTokens = mutableListOf<GitAccessTokenBuilder>()
    val importSettings = mutableListOf<ImportSettings>()
    var qaConfig: ProjectQaConfigBuilder? = null
    var slackConfigs = mutableListOf<SlackConfigBuilder>()
    val batchJobs: MutableList<BatchJobBuilder> = mutableListOf()
    val activityRevisions: MutableList<ActivityRevisionBuilder> = mutableListOf()
    val tasks = mutableListOf<TaskBuilder>()
    val taskKeys = mutableListOf<TaskKeyBuilder>()
    val prompts = mutableListOf<PromptBuilder>()
    val aiPlaygroundResults = mutableListOf<AiPlaygroundResultBuilder>()
    val labels = mutableListOf<LabelBuilder>()
    val suggestions = mutableListOf<SuggestionBuilder>()
    val branches = mutableListOf<BranchBuilder>()
    val branchMerges = mutableListOf<BranchMergeBuilder>()
    val branchMergeChanges = mutableListOf<BranchMergeChangeBuilder>()
    val keySnapshots = mutableListOf<KeySnapshotBuilder>()
    val tags = mutableListOf<TagBuilder>()
    val aiReviewRules = mutableListOf<AiReviewRuleBuilder>()
    val notificationProjectSettings = mutableListOf<NotificationProjectSettingBuilder>()
  }

  var data = DATA()

  fun addPermission(ft: FT<Permission>) = addOperation(data.permissions, ft)

  fun addApiKey(ft: FT<ApiKey>) = addOperation(data.apiKeys, ft)

  fun addImport(ft: FT<Import> = {}) = addOperation(data.imports, ImportBuilder(this), ft)

  fun addLanguage(ft: FT<Language>) = addOperation(data.languages, ft)

  fun addContribution(
    author: UserAccount,
    at: Date? = null,
  ) {
    data.contributions.add(Contribution(author, at))
  }

  fun addKey(ft: FT<Key>) = addOperation(data.keys, ft)

  fun addTask(ft: FT<Task>) = addOperation(data.tasks, ft)

  fun addTaskKey(ft: FT<TaskKey>) = addOperation(data.taskKeys, ft)

  fun addTag(ft: FT<Tag>) = addOperation(data.tags, ft)

  fun addLabel(ft: FT<Label>) = addOperation(data.labels, ft)

  fun addBranch(ft: FT<Branch>) = addOperation(data.branches, ft)

  fun addBranchMerge(ft: FT<BranchMerge>) = addOperation(data.branchMerges, ft)

  fun addKeySnapshot(ft: FT<KeySnapshot>) = addOperation(data.keySnapshots, ft)

  fun addBranchMergeChange(
    branchMergeBuilder: BranchMergeBuilder,
    ft: FT<BranchMergeChange>,
  ): BranchMergeChangeBuilder {
    val builder = BranchMergeChangeBuilder(branchMergeBuilder)
    return addOperation(data.branchMergeChanges, builder, ft)
  }

  fun inviteTranslationAgency(ft: FT<TranslationAgency>): InvitationBuilder {
    val agencyBuilder = TranslationAgencyBuilder()
    testDataBuilder.data.translationAgencies.add(agencyBuilder)
    ft(agencyBuilder.self)
    return inviteUser { self.agency = agencyBuilder.self }
  }

  fun inviteUser(buildPermission: PermissionBuilder.() -> Unit = {}): InvitationBuilder {
    val invitationBuilder = InvitationBuilder()
    testDataBuilder.data.invitations.add(invitationBuilder)
    addPermission {
      this.project = this@ProjectBuilder.self
      this.invitation = invitationBuilder.self
      this.type = ProjectPermissionType.MANAGE
      invitationBuilder.self.permission = this
      this.user = null
    }.build(buildPermission)
    return invitationBuilder
  }

  fun addKey(
    namespace: String? = null,
    keyName: String,
    ft: (KeyBuilder.() -> Unit)? = null,
  ): KeyBuilder {
    return addKey(keyName, ft).build { setNamespace(namespace) }
  }

  fun addKey(keyName: String): KeyBuilder {
    return addKey(keyName, null)
  }

  fun addKey(
    keyName: String,
    ft: (KeyBuilder.() -> Unit)?,
  ): KeyBuilder {
    return addKey {
      name = keyName
    }.apply {
      ft?.let {
        apply(it)
      }
    }
  }

  fun addTranslation(ft: FT<Translation>) = addOperation(data.translations, ft)

  fun addMtServiceConfig(ft: FT<MtServiceConfig>) = addOperation(data.translationServiceConfigs, ft)

  fun setAvatar(filePath: String) {
    data.avatarFile = ClassPathResource(filePath, this.javaClass.classLoader)
  }

  fun addAutoTranslationConfig(ft: FT<AutoTranslationConfig>) {
    addOperation(data.autoTranslationConfigBuilders, ft)
  }

  fun addNamespace(ft: FT<Namespace>) = addOperation(data.namespaces, ft)

  fun addScreenshotReference(ft: FT<KeyScreenshotReference>) = addOperation(data.keyScreenshotReferences, ft)

  fun addScreenshot(ft: FT<Screenshot>) = addOperation(data.screenshots, ft)

  fun addEnglish(): LanguageBuilder {
    return addLanguage {
      name = "English"
      tag = "en"
    }
  }

  fun addGerman(): LanguageBuilder {
    return addLanguage {
      name = "German"
      originalName = "Deutsch"
      tag = "de"
    }
  }

  fun addCzech(): LanguageBuilder {
    return addLanguage {
      name = "Czech"
      originalName = "Čeština"
      tag = "cs"
    }
  }

  fun addKhmer(): LanguageBuilder {
    return addLanguage {
      name = "Khmer"
      originalName = "ខ្មែរ"
      tag = "km"
    }
  }

  fun addFrench(): LanguageBuilder {
    return addLanguage {
      name = "French"
      originalName = "Français"
      tag = "fr"
    }
  }

  fun getLanguageByTag(tag: String): LanguageBuilder? {
    return data.languages.find { it.self.tag == tag }
  }

  fun addKeysDistance(
    key1: Key,
    key2: Key,
    ft: FT<KeysDistance>,
  ): KeysDistanceBuilder {
    val builder = KeysDistanceBuilder(this, key1, key2)
    ft(builder.self)
    data.keyDistances.add(builder)
    return builder
  }

  fun addAutomation(ft: FT<Automation>) = addOperation(data.automations, ft)

  fun addContentStorage(ft: FT<ContentStorage>) = addOperation(data.contentStorages, ft)

  fun addContentDeliveryConfig(ft: FT<ContentDeliveryConfig>) = addOperation(data.contentDeliveryConfigs, ft)

  fun addWebhookConfig(ft: FT<WebhookConfig>) = addOperation(data.webhookConfigs, ft)

  fun addGitRepositoryConnection(ft: FT<GitRepositoryConnection>) = addOperation(data.gitRepositoryConnections, ft)

  fun addGitAccessToken(ft: FT<GitAccessToken>) = addOperation(data.gitAccessTokens, ft)

  fun addSlackConfig(ft: FT<SlackConfig>) = addOperation(data.slackConfigs, ft)

  fun addBatchJob(ft: FT<BatchJob>) = addOperation(data.batchJobs, ft)

  fun addActivityRevision(ft: FT<ActivityRevision>) = addOperation(data.activityRevisions, ft)

  fun addImportSettings(ft: FT<ImportSettings>) {
    data.importSettings.add(ImportSettings(this.self).apply(ft))
  }

  fun setQaConfig(ft: FT<ProjectQaConfig> = {}): ProjectQaConfigBuilder {
    val builder = ProjectQaConfigBuilder(this).apply { ft(self) }
    data.qaConfig = builder
    return builder
  }

  fun addPrompt(ft: FT<Prompt>) = addOperation(data.prompts, ft)

  fun addAiPlaygroundResult(ft: FT<AiPlaygroundResult>) = addOperation(data.aiPlaygroundResults, ft)

  fun addAiReviewRule(ft: FT<AiReviewRule>) = addOperation(data.aiReviewRules, ft)

  fun addNotificationProjectSetting(
    user: UserAccount,
    ft: NotificationProjectSettingBuilder.() -> Unit,
  ) = NotificationProjectSettingBuilder(this, user).apply(ft).also { data.notificationProjectSettings.add(it) }

  val onlyUser
    get() =
      this.self.organizationOwner.memberRoles
        .singleOrNull()
        ?.user

  fun getTranslation(
    key: Key,
    languageTag: String,
  ): Translation? {
    return this.data.translations
      .find { it.self.key == key && it.self.language.tag == languageTag }
      ?.self
  }

  /**
   * Declares a PROJECT-type TM for this project on its parent organization. Mirrors what
   * `ProjectCreationService.createProject` does in production. The TM is added to the
   * organization's TM list and is persisted alongside any explicitly-declared shared TMs by
   * the regular TM persistence pass.
   */
  fun addProjectTm(ft: FT<TranslationMemory> = {}): TranslationMemoryBuilder {
    val org =
      testDataBuilder.data.organizations
        .firstOrNull { it.self === self.organizationOwner }
        ?: error("Project's organization owner is not part of the test data builder tree")
    val tmBuilder =
      org.addTranslationMemory {
        name = self.name
        sourceLanguageTag = self.baseLanguage?.tag ?: ""
        type = TranslationMemoryType.PROJECT
        ft(this)
      }
    tmBuilder.assignProject(self) { priority = 0 }
    return tmBuilder
  }

  /**
   * Idempotently ensures this project has a PROJECT-type TM declared. Called by
   * `TestDataService` during persistence so fixtures that don't explicitly add one still
   * satisfy the production invariant ("every project has a project TM").
   */
  internal fun ensureProjectTm() {
    val alreadyDeclared =
      testDataBuilder.data.organizations
        .asSequence()
        .flatMap { it.data.translationMemories.asSequence() }
        .any { tm ->
          tm.self.type == TranslationMemoryType.PROJECT &&
            tm.data.projectAssignments.any { it.self.project === self }
        }
    if (!alreadyDeclared) addProjectTm()
  }

  fun setDeletedAt(deletedAt: Date = Date()) {
    testDataBuilder.rawUpdateAfterSave("update project set deleted_at = :deletedAt where id = :id") {
      mapOf("deletedAt" to deletedAt, "id" to self.id)
    }
  }

  fun clearBaseLanguage() {
    testDataBuilder.rawUpdateAfterSave("update project set base_language_id = null where id = :id") {
      mapOf("id" to self.id)
    }
  }

  fun clearOrganizationOwner() {
    testDataBuilder.rawUpdateAfterSave("update project set organization_owner_id = null where id = :id") {
      mapOf("id" to self.id)
    }
  }
}
