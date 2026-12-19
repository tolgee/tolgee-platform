package io.tolgee.repository.document

import io.tolgee.model.document.Document
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface DocumentRepository : JpaRepository<Document, Long> {
  fun findAllByProjectId(
    projectId: Long,
    pageable: Pageable,
  ): Page<Document>

  fun findByProjectIdAndId(
    projectId: Long,
    id: Long,
  ): Document?

  fun findByProjectIdAndName(
    projectId: Long,
    name: String,
  ): Document?
}
