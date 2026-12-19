package io.tolgee.dtos.cacheable

import io.tolgee.api.ISimpleProject
import io.tolgee.model.Project
import io.tolgee.model.document.ProjectType
import io.tolgee.model.enums.SourceChangeAction
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.TranslationProtection
import java.io.Serializable

data class ProjectDto(
  override val name: String,
  override val description: String?,
  override val slug: String?,
  override val id: Long,
  val organizationOwnerId: Long,
  var aiTranslatorPromptDescription: String?,
  override var avatarHash: String? = null,
  override var icuPlaceholders: Boolean,
  var useNamespaces: Boolean,
  var useBranching: Boolean,
  var useQaChecks: Boolean,
  var useAiReview: Boolean,
  var public: Boolean,
  var suggestionsMode: SuggestionsMode,
  var translationProtection: TranslationProtection,
  var aiApprovedSourceChangeAction: SourceChangeAction = SourceChangeAction.RETRANSLATE,
  var humanEditedSourceChangeAction: SourceChangeAction = SourceChangeAction.MARK_OUTDATED,
  var humanReviewedSourceChangeAction: SourceChangeAction = SourceChangeAction.MARK_OUTDATED,
  var type: ProjectType = ProjectType.STRINGS,
) : Serializable,
  ISimpleProject {
  companion object {
    fun fromEntity(entity: Project) =
      ProjectDto(
        name = entity.name,
        description = entity.description,
        slug = entity.slug,
        id = entity.id,
        organizationOwnerId = entity.organizationOwner.id,
        aiTranslatorPromptDescription = entity.aiTranslatorPromptDescription,
        avatarHash = entity.avatarHash,
        icuPlaceholders = entity.icuPlaceholders,
        useNamespaces = entity.useNamespaces,
        useBranching = entity.useBranching,
        useQaChecks = entity.useQaChecks,
        useAiReview = entity.useAiReview,
        public = entity.public,
        suggestionsMode = entity.suggestionsMode,
        translationProtection = entity.translationProtection,
        aiApprovedSourceChangeAction = entity.aiApprovedSourceChangeAction,
        humanEditedSourceChangeAction = entity.humanEditedSourceChangeAction,
        humanReviewedSourceChangeAction = entity.humanReviewedSourceChangeAction,
        type = entity.type,
      )
  }
}
