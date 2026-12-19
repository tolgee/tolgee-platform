package io.tolgee.model.document

import io.tolgee.model.Project
import io.tolgee.model.StandardAuditModel
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
  name = "document",
  uniqueConstraints = [UniqueConstraint(columnNames = ["project_id", "name"])],
)
class Document(
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  var project: Project,
  @Column(nullable = false)
  var name: String,
  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  var format: DocumentFormat,
  @Column(nullable = false)
  var version: Int = 1,
  @Column(nullable = false)
  var storedFileName: String,
) : StandardAuditModel()
