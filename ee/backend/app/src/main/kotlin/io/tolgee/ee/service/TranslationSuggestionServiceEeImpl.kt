package io.tolgee.ee.service

import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.ComputedPermissionOrigin
import io.tolgee.constants.Message
import io.tolgee.dtos.request.suggestion.SuggestionFilters
import io.tolgee.ee.data.translationSuggestion.CreateTranslationSuggestionRequest
import io.tolgee.ee.repository.TranslationSuggestionRepository
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.DisabledFunctionalityException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.StringIsNotPluralException
import io.tolgee.formats.normalizePlurals
import io.tolgee.model.Project
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.TranslationSuggestionState
import io.tolgee.model.key.Key
import io.tolgee.model.views.TranslationSuggestionView
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.key.KeyService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.SetTranslationTextUtil
import io.tolgee.service.translation.TranslationService
import io.tolgee.service.translation.TranslationSuggestionServiceOssImpl
import jakarta.persistence.EntityManager
import org.springframework.context.annotation.Lazy
import org.springframework.context.annotation.Primary
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Primary
@Component
class TranslationSuggestionServiceEeImpl(
  private val translationSuggestionRepository: TranslationSuggestionRepository,
  private val keyService: KeyService,
  private val languageService: LanguageService,
  entityManager: EntityManager,
  private val authenticationFacade: AuthenticationFacade,
  private val translationService: TranslationService,
  private val tolgeeProperties: TolgeeProperties,
  private val permissionService: PermissionService,
  private val businessEventPublisher: BusinessEventPublisher,
  @Lazy
  private val securityService: SecurityService,
) : TranslationSuggestionServiceOssImpl(entityManager) {
  override fun getKeysWithSuggestions(
    projectId: Long,
    keyIds: List<Long>,
    languageIds: List<Long>,
  ): Map<Pair<Long, String>, List<TranslationSuggestionView>> {
    val data = translationSuggestionRepository.getByKeyId(projectId, languageIds, keyIds, MAX_DISPLAYED_SUGGESTIONS)
    val result = mutableMapOf<Pair<Long, String>, MutableList<TranslationSuggestionView>>()
    data.forEach {
      val pair = Pair(it.keyId, it.languageTag)
      val existing = result[pair] ?: mutableListOf()
      existing.add(it)
      result.set(pair, existing)
    }
    return result as Map<Pair<Long, String>, List<TranslationSuggestionView>>
  }

  @Transactional
  override fun createSuggestion(
    project: Project,
    languageId: Long,
    keyId: Long,
    translation: String,
  ): TranslationSuggestion =
    createSuggestion(project, languageId, keyId, CreateTranslationSuggestionRequest(translation))

  fun createSuggestion(
    project: Project,
    languageId: Long,
    keyId: Long,
    dto: CreateTranslationSuggestionRequest,
  ): TranslationSuggestion {
    if (project.suggestionsMode == SuggestionsMode.DISABLED) {
      throw DisabledFunctionalityException(Message.SUGGESTIONS_DISABLED)
    }
    val key = keyService.find(keyId) ?: throw NotFoundException(Message.KEY_NOT_FOUND)
    keyService.checkInProject(key, project.id)
    val language =
      languageService.findEntity(languageId, project.id) ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)

    val normalizedTranslation =
      try {
        if (key.isPlural) {
          normalizePlurals(mapOf("key" to dto.translation)).get("key") ?: ""
        } else {
          dto.translation
        }
      } catch (e: StringIsNotPluralException) {
        throw BadRequestException(Message.INVALID_PLURAL_FORM, e)
      }

    checkSuggestionValid(normalizedTranslation)

    val existingSuggestion =
      translationSuggestionRepository.findSuggestion(
        project.id,
        language.id,
        key.id,
        normalizedTranslation,
        key.isPlural,
      )

    if (existingSuggestion.isNotEmpty()) {
      throw BadRequestException(Message.DUPLICATE_SUGGESTION)
    }

    val author = authenticationFacade.authenticatedUserEntity
    val isAuthorsFirstSuggestionAnywhere = !translationSuggestionRepository.existsByAuthorId(author.id)
    val suggestion =
      TranslationSuggestion(
        project = project,
        language = language,
        author = author,
        translation = normalizedTranslation,
        isPlural = key.isPlural,
      )
    suggestion.key = key

    translationSuggestionRepository.save(suggestion)
    publishCommunityEvents(project, author, isAuthorsFirstSuggestionAnywhere)
    return suggestion
  }

  private fun publishCommunityEvents(
    project: Project,
    author: UserAccount,
    isAuthorsFirstSuggestionAnywhere: Boolean,
  ) {
    val origin = permissionService.getProjectPermissionData(project.id, author.id).computedPermissions.origin
    if (origin != ComputedPermissionOrigin.COMMUNITY) return

    fun report(eventName: String) =
      businessEventPublisher.publish(OnBusinessEventToCaptureEvent(eventName = eventName, projectId = project.id))
    report("COMMUNITY_SUGGESTION_NON_MEMBER")
    if (isAuthorsFirstSuggestionAnywhere) report("COMMUNITY_FIRST_SUGGESTION")
  }

  fun getSuggestion(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
  ): TranslationSuggestion {
    return translationSuggestionRepository.find(projectId, languageId, keyId, suggestionId)
      ?: throw NotFoundException(Message.SUGGESTION_NOT_FOUND)
  }

  override fun declineSuggestion(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
  ): TranslationSuggestion {
    val suggestion = getSuggestion(projectId, languageId, keyId, suggestionId)
    suggestion.state = TranslationSuggestionState.DECLINED
    translationSuggestionRepository.save(suggestion)
    return suggestion
  }

  fun suggestionSetActive(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
  ): TranslationSuggestion {
    val suggestion = getSuggestion(projectId, languageId, keyId, suggestionId)
    suggestion.state = TranslationSuggestionState.ACTIVE
    translationSuggestionRepository.save(suggestion)
    return suggestion
  }

  // No row lock / @Version / ACTIVE precondition here: two moderators accepting different suggestions
  // on the same key+language concurrently can both end ACCEPTED (last accept wins the live translation).
  // Do not assume an at-most-one-ACCEPTED invariant holds.
  @Transactional
  override fun acceptSuggestion(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
    declineOther: Boolean,
  ): Pair<TranslationSuggestion, List<Long>> {
    val language =
      languageService.findEntity(languageId, projectId) ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
    val key = keyService.find(keyId) ?: throw NotFoundException(Message.KEY_NOT_FOUND)
    val suggestion = getSuggestion(projectId, languageId, keyId, suggestionId)
    securityService.checkBranchModify(key)
    if (key.isPlural != suggestion.isPlural) {
      if (suggestion.isPlural) {
        throw BadRequestException(Message.SUGGESTION_CANT_BE_PLURAL)
      } else {
        throw BadRequestException(Message.SUGGESTION_MUST_BE_PLURAL)
      }
    }
    suggestion.state = TranslationSuggestionState.ACCEPTED
    val declined =
      if (declineOther) {
        declineOtherSuggestions(projectId, language.id, keyId, suggestionId)
      } else {
        emptyList()
      }
    translationSuggestionRepository.save(suggestion)
    translationService.setForKey(
      entityManager.getReference(Key::class.java, keyId),
      mapOf(language.tag to suggestion.translation),
      options = SetTranslationTextUtil.Companion.Options(keepState = true),
    )
    return Pair(suggestion, declined)
  }

  fun declineOtherSuggestions(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
  ): List<Long> {
    val toDecline =
      translationSuggestionRepository
        .getAllActive(projectId, languageId, keyId)
        .filter { it.id != suggestionId }
    toDecline.forEach { it.state = TranslationSuggestionState.DECLINED }
    translationSuggestionRepository.saveAll(toDecline)
    return toDecline.map { it.id }
  }

  override fun getSuggestionsPaged(
    pageable: Pageable,
    projectId: Long,
    languageId: Long,
    keyId: Long,
    filters: SuggestionFilters,
  ): Page<TranslationSuggestion> {
    return translationSuggestionRepository.getPaged(
      pageable,
      projectId,
      languageId,
      keyId,
      filters,
    )
  }

  fun deleteSuggestion(suggestion: TranslationSuggestion) {
    translationSuggestionRepository.delete(suggestion)
  }

  private fun checkSuggestionValid(text: String) {
    if (text.length > tolgeeProperties.maxTranslationTextLength) {
      throw BadRequestException(Message.TRANSLATION_TEXT_TOO_LONG, listOf(tolgeeProperties.maxTranslationTextLength))
    }
  }

  companion object {
    // Mirror of the frontend MAX_DISPLAYED_SUGGESTIONS (SuggestionsFirst.tsx) — both must change together.
    const val MAX_DISPLAYED_SUGGESTIONS = 3
  }
}
