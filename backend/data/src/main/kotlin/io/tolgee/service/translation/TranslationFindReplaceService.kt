package io.tolgee.service.translation

import io.tolgee.constants.Message
import io.tolgee.dtos.FindReplaceMatch
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.Language
import io.tolgee.model.translation.Translation
import io.tolgee.repository.TranslationRepository
import io.tolgee.service.security.SecurityService
import jakarta.persistence.EntityManager
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Keep the matching in sync with the webapp's `findReplaceSegments`. */
@Service
class TranslationFindReplaceService(
  private val translationRepository: TranslationRepository,
  private val translationService: TranslationService,
  private val entityManager: EntityManager,
  private val securityService: SecurityService,
) {
  fun findMatches(
    projectId: Long,
    languageId: Long,
    find: String,
    caseSensitive: Boolean,
    pageable: Pageable,
  ): Page<FindReplaceMatch> {
    validateFind(find)
    return translationRepository.findFindReplaceMatches(
      projectId,
      languageId,
      likePattern(find),
      caseSensitive,
      pageable,
    )
  }

  fun countMatches(
    projectId: Long,
    languageId: Long,
    find: String,
    caseSensitive: Boolean,
  ): Long {
    return findMatches(projectId, languageId, find, caseSensitive, PageRequest.of(0, 1)).totalElements
  }

  /** Returns how many translations changed. Callers check the caller's permissions for [language]. */
  @Transactional
  fun apply(
    projectId: Long,
    language: LanguageDto,
    find: String,
    replace: String,
    caseSensitive: Boolean,
    excludedKeyIds: Set<Long>,
  ): Int {
    validateFind(find)
    validateReplace(replace)
    if (excludedKeyIds.size > MAX_EXCLUDED) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("excludedKeyIds"))
    }
    // shortcut: replaces synchronously key by key in one request, move to a batch job if 2000 is too low
    val candidates =
      translationRepository
        .findFindReplaceTranslations(
          projectId,
          language.id,
          likePattern(find),
          caseSensitive,
          PageRequest.of(0, MAX_APPLIED + MAX_EXCLUDED + 1),
        ).filter { it.key.id !in excludedKeyIds }
    if (candidates.size > MAX_APPLIED) {
      throw BadRequestException(Message.FIND_REPLACE_TOO_MANY_MATCHES, listOf(MAX_APPLIED))
    }
    val languageEntity = entityManager.find(Language::class.java, language.id)
    val changed = candidates.filter { it.text?.contains(find, ignoreCase = !caseSensitive) == true }
    changed.distinctBy { it.key.branch?.id }.forEach { securityService.checkBranchModify(it) }
    changed.forEach { replaceIn(it, languageEntity, find, replace, caseSensitive) }
    return changed.size
  }

  private fun replaceIn(
    translation: Translation,
    language: Language,
    find: String,
    replace: String,
    caseSensitive: Boolean,
  ) {
    val text = translation.text ?: return
    val key = translation.key
    val normalized =
      translationService.validateAndNormalizePlurals(
        mapOf(language to text.replace(find, replace, ignoreCase = !caseSensitive)),
        key.isPlural,
        key.pluralArgName,
      )
    translationService.setForKey(key, normalized, mapOf(language to text))
  }

  private fun validateFind(find: String) {
    if (find.isBlank() || find.length > MAX_FIND_LENGTH) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("find"))
    }
  }

  private fun validateReplace(replace: String) {
    if (replace.length > MAX_REPLACE_LENGTH) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("replace"))
    }
  }

  private fun likePattern(find: String) = "%" + find.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

  companion object {
    const val MAX_FIND_LENGTH = 500
    const val MAX_REPLACE_LENGTH = 2000
    const val MAX_APPLIED = 2000
    const val MAX_EXCLUDED = 1000
  }
}
