package io.tolgee.api.v2.controllers.translation

import io.tolgee.api.mcp.McpFacade
import io.tolgee.constants.Message
import io.tolgee.dtos.request.translation.GetTranslationsParams
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.enums.AssignableTranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.model.views.KeyWithTranslationsView
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.key.NamespaceService
import io.tolgee.service.key.TagService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationFindReplaceService
import io.tolgee.service.translation.TranslationService
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service

@Service
class TranslationFacade(
  private val projectHolder: ProjectHolder,
  private val languageService: LanguageService,
  private val securityService: SecurityService,
  private val translationService: TranslationService,
  private val tagService: TagService,
  private val namespaceService: NamespaceService,
  private val authenticationFacade: AuthenticationFacade,
  private val findReplaceService: TranslationFindReplaceService,
) : McpFacade {
  /** Returns the key's translations in the requested (or all) languages the caller may view. */
  fun getKeyTranslations(
    key: Key,
    languages: Set<String>?,
  ): List<Translation> {
    val requestedTags =
      languages?.takeIf { it.isNotEmpty() }
        ?: languageService.findAll(projectHolder.project.id).map { it.tag }.toSet()
    val permittedTags = securityService.filterViewPermissionByTag(projectHolder.project.id, requestedTags)
    if (permittedTags.isEmpty()) return emptyList()
    return translationService.findForKeyByLanguages(key, permittedTags)
  }

  /** Counts what `GET /v2/projects/{projectId}/assistant/find-replace/matches` would list. */
  fun countFindReplaceMatches(
    languageTag: String,
    find: String,
    caseSensitive: Boolean,
  ): Long {
    val projectId = projectHolder.project.id
    val language =
      languageService.findByTag(languageTag, projectId)
        ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
    securityService.checkLanguageViewPermission(projectId, listOf(language.id))
    return findReplaceService.countMatches(projectId, language.id, find, caseSensitive)
  }

  /** Names the languages, tags and namespaces of [params] the project does not have, or returns null. */
  fun findUnknownViewFilterValues(params: GetTranslationsParams): String? {
    val projectId = projectHolder.project.id
    val unknownLanguages =
      params.languages.orEmpty() - languageService.getProjectLanguages(projectId).map { it.tag }.toSet()
    if (unknownLanguages.isNotEmpty()) return "Languages not found: ${unknownLanguages.joinToString(", ")}"
    val unknownTags = params.filterTag.orEmpty() - tagService.getAllFromProject(projectId).map { it.name }.toSet()
    if (unknownTags.isNotEmpty()) return "Tags not found: ${unknownTags.joinToString(", ")}"
    val unknownNamespaces =
      params.filterNamespace.orEmpty().filter { it.isNotEmpty() && namespaceService.find(it, projectId) == null }
    if (unknownNamespaces.isNotEmpty()) return "Namespaces not found: ${unknownNamespaces.joinToString(", ")}"
    return null
  }

  /** The first [size] keys of the translations view query that `GET /v2/projects/{projectId}/translations` runs. */
  fun getViewData(
    params: GetTranslationsParams,
    size: Int,
  ): Page<KeyWithTranslationsView> {
    val projectId = projectHolder.project.id
    val languages =
      languageService.getLanguagesForTranslationsView(
        params.languages,
        projectId,
        authenticationFacade.authenticatedUserOrGuest.id,
      )
    return translationService.getViewData(
      projectId,
      PageRequest.of(0, size, Sort.by("keyName", "keyId")),
      params,
      languages,
    )
  }

  /** Does what `PUT /v2/projects/{projectId}/translations/{translationId}/set-state/{state}` does, for many keys. */
  fun setStates(
    keys: List<Key>,
    languageTags: List<String>,
    state: AssignableTranslationState,
  ): Int {
    val projectId = projectHolder.project.id
    val languages = languageService.findByTags(languageTags, projectId)
    if (languages.size != languageTags.toSet().size) throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
    securityService.checkLanguageStateChangePermission(projectId, languages.map { it.id })
    val translations =
      translationService
        .getTranslations(keys.map { it.id }, languages.map { it.id })
        .filter { !it.text.isNullOrEmpty() }
    translations.forEach { securityService.checkBranchModify(it) }
    translations.forEach { translationService.setStateBatch(it, state.translationState) }
    return translations.size
  }
}
