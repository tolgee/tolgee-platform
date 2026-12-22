package io.tolgee.model.document

import io.tolgee.activity.annotation.ActivityDescribingProp
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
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
@ActivityLoggedEntity
@Table(
  name = "document",
  uniqueConstraints = [UniqueConstraint(columnNames = ["project_id", "name"])],
)
class Document(
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  var project: Project,
  @Column(nullable = false)
  @ActivityLoggedProp
  @ActivityDescribingProp
  var name: String,
  /** Format of the original upload: stays PDF when the converted DOCX of a PDF is replaced by a corrected DOCX. */
  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  @ActivityLoggedProp
  var format: DocumentFormat,
  @Column(nullable = false)
  @ActivityLoggedProp
  var version: Int = 1,
  /** The working DOCX: the upload itself, or the DOCX converted from an uploaded PDF. */
  @Column(nullable = false)
  var storedFileName: String,
  /** The uploaded PDF the working DOCX was converted from. */
  var sourceFileName: String? = null,
) : StandardAuditModel() {
  /** Written only by DocumentRepository.updateAiContext, so saving a stale loaded document never overwrites it. */
  @Column(columnDefinition = "text", insertable = false, updatable = false)
  var aiContext: String? = null
}
