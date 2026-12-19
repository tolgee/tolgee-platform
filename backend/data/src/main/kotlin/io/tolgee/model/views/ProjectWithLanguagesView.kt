package io.tolgee.model.views

import io.tolgee.model.Organization
import io.tolgee.model.Permission
import io.tolgee.model.document.ProjectType
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.model.key.Namespace
import java.util.Date

open class ProjectWithLanguagesView(
  override val id: Long,
  override val name: String,
  override val description: String?,
  override val slug: String?,
  override val avatarHash: String?,
  override val useNamespaces: Boolean,
  override val useBranching: Boolean,
  override val useQaChecks: Boolean,
  override val useAiReview: Boolean,
  override val public: Boolean,
  override val defaultNamespace: Namespace?,
  override val organizationOwner: Organization,
  override val organizationRole: OrganizationRoleType?,
  override val directPermission: Permission?,
  override var icuPlaceholders: Boolean,
  override var suggestionsMode: SuggestionsMode,
  override var translationProtection: TranslationProtection,
  override val communityDescription: String?,
  override val communityGuidelines: String?,
  override val communityShared: Boolean,
  override val communityInContext: Boolean,
  override val communityAppUrl: String?,
  override val createdAt: Date?,
  override val type: ProjectType,
  val permittedLanguageIds: List<Long>?,
) : ProjectView {
  companion object {
    fun fromProjectView(
      view: ProjectView,
      permittedLanguageIds: List<Long>?,
    ): ProjectWithLanguagesView {
      return ProjectWithLanguagesView(
        id = view.id,
        name = view.name,
        description = view.description,
        slug = view.slug,
        avatarHash = view.avatarHash,
        useNamespaces = view.useNamespaces,
        useBranching = view.useBranching,
        useQaChecks = view.useQaChecks,
        useAiReview = view.useAiReview,
        public = view.public,
        defaultNamespace = view.defaultNamespace,
        organizationOwner = view.organizationOwner,
        organizationRole = view.organizationRole,
        directPermission = view.directPermission,
        permittedLanguageIds = permittedLanguageIds,
        icuPlaceholders = view.icuPlaceholders,
        suggestionsMode = view.suggestionsMode,
        translationProtection = view.translationProtection,
        communityDescription = view.communityDescription,
        communityGuidelines = view.communityGuidelines,
        communityShared = view.communityShared,
        communityInContext = view.communityInContext,
        communityAppUrl = view.communityAppUrl,
        createdAt = view.createdAt,
        type = view.type,
      )
    }
  }
}
