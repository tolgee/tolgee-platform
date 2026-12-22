package io.tolgee.model.document

import io.tolgee.model.StandardAuditModel
import io.tolgee.model.key.Key
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(
  name = "document_segment",
  indexes = [
    Index(columnList = "document_id, position"),
    Index(columnList = "key_id"),
  ],
)
class DocumentSegment(
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  var document: Document,
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  var key: Key,
  @Column(nullable = false)
  var position: Int,
  @Column(nullable = false)
  var blockType: String,
) : StandardAuditModel()
