package io.tolgee.api.v2.controllers.translation

import io.tolgee.api.mcp.McpFacade
import io.tolgee.api.mcp.checkValid
import io.tolgee.constants.Message
import io.tolgee.dtos.request.translation.comment.TranslationCommentWithLangKeyDto
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.Language
import io.tolgee.model.enums.AssignableTranslationState
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.model.translation.TranslationComment
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationCommentService
import io.tolgee.service.translation.TranslationService
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TranslationFacade(
  private val projectHolder: ProjectHolder,
  private val languageService: LanguageService,
  private val securityService: SecurityService,
  private val translationService: TranslationService,
  private val translationCommentService: TranslationCommentService,
  private val authenticationFacade: AuthenticationFacade,
  private val validator: Validator,
) : McpFacade {
  /**
   * Returns the key's translation in each requested (or every) language the caller may view, null where the key is
   * not translated yet.
   */
  fun getKeyTranslations(
    key: Key,
    languages: Set<String>?,
  ): Map<String, Translation?> {
    val projectTags = languageService.findAll(projectHolder.project.id).map { it.tag }.sorted()
    val requestedTags = languages?.takeIf { it.isNotEmpty() } ?: projectTags.toSet()
    val unknownTags = requestedTags - projectTags.toSet()
    if (unknownTags.isNotEmpty()) throw NotFoundException(Message.LANGUAGE_NOT_FOUND, unknownTags.toList())
    val permittedTags = securityService.filterViewPermissionByTag(projectHolder.project.id, requestedTags)
    if (permittedTags.isEmpty()) return emptyMap()
    val translations = translationService.findForKeyByLanguages(key, permittedTags).associateBy { it.language.tag }
    return projectTags.filter { it in permittedTags }.associateWith { translations[it] }
  }

  @Transactional
  fun setState(
    key: Key,
    languageTag: String,
    state: AssignableTranslationState,
  ): Translation {
    val translation = getTranslation(key, languageTag)
    securityService.checkStateChangePermission(translation)
    securityService.checkBranchModify(translation)
    return translationService.setStateBatch(translation, state.translationState)
  }

  @Transactional
  fun setOutdated(
    key: Key,
    languageTag: String,
    outdated: Boolean,
  ): Translation {
    val translation = getTranslation(key, languageTag)
    securityService.checkStateChangePermission(translation)
    securityService.checkBranchModify(translation)
    translationService.setOutdated(translation, outdated)
    return translation
  }

  @Transactional
  fun addComment(
    key: Key,
    languageTag: String,
    text: String,
  ): TranslationComment {
    val language = getLanguage(languageTag)
    val dto =
      TranslationCommentWithLangKeyDto(
        keyId = key.id,
        languageId = language.id,
        text = text,
        state = TranslationCommentState.NEEDS_RESOLUTION,
      )
    validator.checkValid(dto)
    securityService.checkScopeOrAssignedToTask(Scope.TRANSLATIONS_COMMENTS_ADD, language.id, key.id)
    val translation = translationService.getOrCreate(projectHolder.project.id, key.id, language.id)
    translationService.save(translation)
    return translationCommentService.create(dto, translation, authenticationFacade.authenticatedUserEntity)
  }

  @Transactional(readOnly = true)
  fun getComments(
    key: Key,
    languageTag: String,
    pageable: Pageable,
  ): Page<TranslationComment> {
    val projectId = projectHolder.project.id
    if (securityService.filterViewPermissionByTag(projectId, setOf(languageTag)).isEmpty()) {
      throw PermissionException(Message.OPERATION_NOT_PERMITTED)
    }
    val translation = translationService.find(key, getLanguage(languageTag)).orElse(null) ?: return Page.empty()
    return translationCommentService.getPaged(translation, pageable)
  }

  @Transactional
  fun setCommentResolved(
    key: Key,
    languageTag: String,
    commentId: Long,
    resolved: Boolean,
  ): TranslationComment {
    val translation = getTranslation(key, languageTag)
    securityService.checkScopeOrAssignedToTask(Scope.TRANSLATIONS_COMMENTS_SET_STATE, translation.language.id, key.id)
    val comment = translationCommentService.getWithAuthorFetched(projectHolder.project.id, translation.id, commentId)
    val state =
      when (resolved) {
        true -> TranslationCommentState.RESOLVED
        false -> TranslationCommentState.NEEDS_RESOLUTION
      }
    translationCommentService.setState(comment, state)
    return comment
  }

  private fun getLanguage(languageTag: String): Language =
    languageService.findEntitiesByTags(setOf(languageTag), projectHolder.project.id).firstOrNull()
      ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)

  private fun getTranslation(
    key: Key,
    languageTag: String,
  ): Translation =
    translationService.find(key, getLanguage(languageTag)).orElse(null)
      ?: throw NotFoundException(Message.TRANSLATION_NOT_FOUND)
}
