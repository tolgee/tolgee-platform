package io.tolgee.repository.translation

import io.tolgee.model.translation.Translation
import io.tolgee.model.translation.TranslationComment
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface TranslationCommentRepository : JpaRepository<TranslationComment, Long> {
  fun deleteAllByIdIn(ids: List<Long>)

  @Query("select tc from TranslationComment tc left join fetch tc.author where tc.translation = :translation")
  fun getPagedByTranslation(
    translation: Translation,
    pageable: Pageable,
  ): Page<TranslationComment>

  fun deleteByTranslationIdIn(ids: Collection<Long>)

  @Query(
    """
    select tc from TranslationComment tc
    join fetch tc.translation t
    join fetch t.key k
    left join fetch k.namespace
    left join fetch k.branch
    join fetch k.project
    join fetch t.language
    where tc.id in :ids
    """,
  )
  fun findAllForNotifications(ids: Collection<Long>): List<TranslationComment>

  @Query(
    "select tc.author.id, tc.text from TranslationComment tc where tc.translation.id = :translationId and tc.id < :commentId",
  )
  fun findEarlierAuthorsAndTexts(
    translationId: Long,
    commentId: Long,
  ): List<Array<Any>>

  @Query(
    """
    select tc from TranslationComment tc
    join tc.translation t
    join t.key k
    where k.project.id = :projectId
  """,
  )
  fun getAllByProjectId(projectId: Long): List<TranslationComment>

  @Query(
    """
    from TranslationComment tc
    left join fetch tc.author
    where tc.id = :commentId 
      and tc.translation.id = :translationId
      and tc.translation.key.project.id = :projectId
  """,
  )
  fun findWithFetchedAuthor(
    projectId: Long,
    translationId: Long,
    commentId: Long,
  ): TranslationComment?

  @Query(
    """
    from TranslationComment tc
    where tc.id = :commentId 
      and tc.translation.id = :translationId
      and tc.translation.key.project.id = :projectId
  """,
  )
  fun find(
    projectId: Long,
    translationId: Long,
    commentId: Long,
  ): TranslationComment?
}
