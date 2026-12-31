package io.tolgee.service.security

import io.tolgee.model.Language
import io.tolgee.model.Permission
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import org.springframework.context.ApplicationContext

/**
 * When a language is deleted, we have to adjust permissions,
 * so the user doesn't gain access to all languages when last
 * permitted language is deleted
 */
class LanguageDeletedPermissionUpdater(
  private val applicationContext: ApplicationContext,
  private val permission: Permission,
  private val language: Language,
) {
  operator fun invoke() {
    if (isLimitedByLanguages()) {
      lowerType()
      removeScopesStillLimitedToDeletedLanguage()
    }

    removeLangFromLanguages()
    saveOrDelete()
  }

  private fun isLimitedByLanguages() = !permission.scopes.contains(Scope.ADMIN)

  private fun lowerType() {
    lowerTypeIfLastLanguage(
      permission.stateChangeLanguages,
      ProjectPermissionType.REVIEW,
      ProjectPermissionType.TRANSLATE,
    )
    lowerTypeIfLastLanguage(permission.translateLanguages, ProjectPermissionType.TRANSLATE, ProjectPermissionType.VIEW)
    lowerTypeIfLastLanguage(permission.viewLanguages, ProjectPermissionType.VIEW, ProjectPermissionType.NONE)
  }

  private fun lowerTypeIfLastLanguage(
    languages: Set<Language>,
    from: ProjectPermissionType,
    to: ProjectPermissionType,
  ) {
    if (hasOnlyAccessToDeletedLanguage(languages) && permission.type == from) {
      permission.type = to
    }
  }

  private fun removeScopesStillLimitedToDeletedLanguage() {
    removeScopeAndAncestorsIfLastLanguage(permission.stateChangeLanguages, Scope.TRANSLATIONS_STATE_EDIT)
    removeScopeAndAncestorsIfLastLanguage(permission.suggestLanguages, Scope.TRANSLATIONS_SUGGEST)
    removeScopeAndAncestorsIfLastLanguage(permission.suggestManageLanguages, Scope.TRANSLATION_SUGGESTIONS_MANAGE)
    removeScopeAndAncestorsIfLastLanguage(permission.translateLanguages, Scope.TRANSLATIONS_EDIT)
    removeScopeAndAncestorsIfLastLanguage(permission.viewLanguages, Scope.TRANSLATIONS_VIEW)
  }

  private fun removeScopeAndAncestorsIfLastLanguage(
    languages: Set<Language>,
    scope: Scope,
  ) {
    val expandedScopes = Scope.expand(permission.scopes)
    if (hasOnlyAccessToDeletedLanguage(languages) && scope in expandedScopes) {
      val scopesGrantingScope = Scope.selfAndAncestors(scope)
      permission.scopes = expandedScopes.filter { it !in scopesGrantingScope }.toTypedArray()
    }
  }

  private fun removeLangFromLanguages() {
    arrayOf(
      permission.translateLanguages,
      permission.viewLanguages,
      permission.stateChangeLanguages,
      permission.suggestLanguages,
      permission.suggestManageLanguages,
    ).forEach { languages ->
      languages.removeIf { it.id == language.id }
    }
  }

  private fun saveOrDelete() {
    if (permission.type == null && permission.scopes.isEmpty()) {
      permissionService.delete(permission)
      return
    }
    permissionService.save(permission)
  }

  private fun hasOnlyAccessToDeletedLanguage(languages: Set<Language>) =
    languages.size == 1 &&
      languages.first().id == language.id

  private val permissionService: PermissionService
    get() = applicationContext.getBean(PermissionService::class.java)
}
