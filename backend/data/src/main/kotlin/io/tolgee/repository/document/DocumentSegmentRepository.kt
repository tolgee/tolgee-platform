package io.tolgee.repository.document

import io.tolgee.model.document.DocumentSegment
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface DocumentSegmentRepository : JpaRepository<DocumentSegment, Long> {
  fun findAllByDocumentIdOrderByPosition(documentId: Long): List<DocumentSegment>
}
