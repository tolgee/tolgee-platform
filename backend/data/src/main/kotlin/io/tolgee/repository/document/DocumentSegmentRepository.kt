package io.tolgee.repository.document

import io.tolgee.model.document.DocumentSegment
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface DocumentSegmentRepository : JpaRepository<DocumentSegment, Long> {
  @Query("from DocumentSegment s join fetch s.key where s.document.id = :documentId order by s.position")
  fun findAllByDocumentIdOrderByPosition(documentId: Long): List<DocumentSegment>

  fun findFirstByKeyId(keyId: Long): DocumentSegment?

  @Query(
    "from DocumentSegment s join fetch s.key where s.document.id = :documentId " +
      "and s.position between :from and :to order by s.position",
  )
  fun findAllByDocumentIdAndPositionBetween(
    documentId: Long,
    from: Int,
    to: Int,
  ): List<DocumentSegment>

  /** Rows of documentId, segment count, sum of word counts of the base translations. */
  @Query(
    """
    select s.document.id, count(s.id), coalesce(sum(t.wordCount), 0)
    from DocumentSegment s
    left join Translation t on t.key = s.key and t.language.id = :baseLanguageId
    where s.document.id in :documentIds
    group by s.document.id
    """,
  )
  fun getSizes(
    documentIds: Collection<Long>,
    baseLanguageId: Long,
  ): List<Array<Any>>

  /** Rows of documentId, language tag, translation state, count; untranslated translations are left out. */
  @Query(
    """
    select s.document.id, t.language.tag, t.state, count(t.id)
    from DocumentSegment s
    join Translation t on t.key = s.key
    where s.document.id in :documentIds
      and t.state <> io.tolgee.model.enums.TranslationState.UNTRANSLATED
      and t.text is not null and t.text <> ''
    group by s.document.id, t.language.tag, t.state
    """,
  )
  fun getStateCounts(documentIds: Collection<Long>): List<Array<Any>>

  /** One row of the count and the latest update time of the non-empty translations of the document's keys. */
  @Query(
    """
    select count(t.id), max(t.updatedAt)
    from DocumentSegment s
    join Translation t on t.key = s.key
    where s.document.id = :documentId
      and t.language.id = :languageId
      and t.text is not null and t.text <> ''
    """,
  )
  fun getTranslationRevision(
    documentId: Long,
    languageId: Long,
  ): List<Array<Any?>>
}
