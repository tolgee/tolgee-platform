package io.tolgee.repository.document

import io.tolgee.model.document.Document
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface DocumentRepository : JpaRepository<Document, Long> {
  fun findAllByProjectId(
    projectId: Long,
    pageable: Pageable,
  ): Page<Document>

  fun countByProjectId(projectId: Long): Long

  fun findByProjectIdAndId(
    projectId: Long,
    id: Long,
  ): Document?

  fun findAllByProjectIdAndIdIn(
    projectId: Long,
    ids: Collection<Long>,
  ): List<Document>

  fun findByProjectIdAndName(
    projectId: Long,
    name: String,
  ): Document?

  @Query("select d.aiContext from Document d where d.id = :id")
  fun findAiContext(id: Long): String?

  @Modifying
  @Query("update document set ai_context = :context where id = :id", nativeQuery = true)
  fun updateAiContext(
    id: Long,
    context: String,
  )
}
