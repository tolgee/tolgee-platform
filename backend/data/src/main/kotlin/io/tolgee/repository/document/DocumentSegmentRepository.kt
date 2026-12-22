package io.tolgee.repository.document

import io.tolgee.model.document.DocumentSegment
import io.tolgee.model.enums.TranslationState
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

  interface SizeView {
    val documentId: Long
    val segmentCount: Long
    val wordCount: Number
  }

  interface StateCountView {
    val documentId: Long
    val languageTag: String
    val state: TranslationState
    val translationCount: Long
  }

  interface TranslationRevisionView {
    val translationCount: Long
    val lastUpdate: java.util.Date?
  }

  @Query("select s.position from DocumentSegment s where s.document.id = :documentId and s.key.id in :keyIds")
  fun getPositionsOfKeys(
    documentId: Long,
    keyIds: Collection<Long>,
  ): List<Int>

  @Query(
    """
    select s.document.id as documentId, count(s.id) as segmentCount, coalesce(sum(t.wordCount), 0) as wordCount
    from DocumentSegment s
    left join Translation t on t.key = s.key and t.language.id = :baseLanguageId
    where s.document.id in :documentIds
    group by s.document.id
    """,
  )
  fun getSizes(
    documentIds: Collection<Long>,
    baseLanguageId: Long,
  ): List<SizeView>

  @Query(
    """
    select s.document.id as documentId, t.language.tag as languageTag, t.state as state, count(t.id) as translationCount
    from DocumentSegment s
    join Translation t on t.key = s.key
    where s.document.id in :documentIds
      and t.state <> io.tolgee.model.enums.TranslationState.UNTRANSLATED
      and t.text is not null and t.text <> ''
    group by s.document.id, t.language.tag, t.state
    """,
  )
  fun getStateCounts(documentIds: Collection<Long>): List<StateCountView>

  @Query(
    """
    select count(t.id) as translationCount, max(t.updatedAt) as lastUpdate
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
  ): TranslationRevisionView
}
