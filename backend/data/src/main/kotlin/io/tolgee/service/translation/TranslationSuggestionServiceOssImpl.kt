package io.tolgee.service.translation

import io.tolgee.dtos.request.suggestion.SuggestionFilters
import io.tolgee.model.Project
import io.tolgee.model.TranslationSuggestion
import io.tolgee.model.views.TranslationSuggestionView
import jakarta.persistence.EntityManager
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
open class TranslationSuggestionServiceOssImpl(
  protected val entityManager: EntityManager,
) : TranslationSuggestionService {
  override fun getKeysWithSuggestions(
    projectId: Long,
    keyIds: List<Long>,
    languageIds: List<Long>,
  ): Map<Pair<Long, String>, List<TranslationSuggestionView>> {
    return mutableMapOf()
  }

  override fun getSuggestionsPaged(
    pageable: Pageable,
    projectId: Long,
    languageId: Long,
    keyId: Long,
    filters: SuggestionFilters,
  ): Page<TranslationSuggestion> = Page.empty()

  override fun createSuggestion(
    project: Project,
    languageId: Long,
    keyId: Long,
    translation: String,
  ): TranslationSuggestion? = null

  override fun acceptSuggestion(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
    declineOther: Boolean,
  ): Pair<TranslationSuggestion, List<Long>>? = null

  override fun declineSuggestion(
    projectId: Long,
    languageId: Long,
    keyId: Long,
    suggestionId: Long,
  ): TranslationSuggestion? = null

  @Transactional
  override fun deleteAllByLanguage(id: Long) {
    entityManager
      .createQuery("delete from TranslationSuggestion ts where ts.language.id = :id")
      .setParameter("id", id)
      .executeUpdate()
  }

  @Transactional
  override fun deleteAllByProject(id: Long) {
    entityManager
      .createQuery("delete from TranslationSuggestion ts where ts.project.id = :id")
      .setParameter("id", id)
      .executeUpdate()
  }

  @Transactional
  override fun deleteAllByKeyIds(keyIds: Collection<Long>) {
    keyIds.chunked(IN_CLAUSE_BATCH_SIZE).forEach { chunk ->
      entityManager
        .createQuery("delete from TranslationSuggestion ts where ts.key.id in :keyIds")
        .setParameter("keyIds", chunk)
        .executeUpdate()
    }
  }

  companion object {
    // Keep the "in :keyIds" bind list well under PostgreSQL's 65535 prepared-statement parameter limit.
    private const val IN_CLAUSE_BATCH_SIZE = 30_000
  }
}
