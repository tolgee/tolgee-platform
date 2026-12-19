package io.tolgee.ee.api.v2.hateoas.assemblers.document

import io.tolgee.ee.api.v2.controllers.document.DocumentController
import io.tolgee.ee.api.v2.hateoas.model.document.DocumentModel
import io.tolgee.ee.service.document.DocumentService
import io.tolgee.model.document.Document
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

@Component
class DocumentModelAssembler :
  RepresentationModelAssemblerSupport<Pair<Document, DocumentService.Stats?>, DocumentModel>(
    DocumentController::class.java,
    DocumentModel::class.java,
  ) {
  override fun toModel(entity: Pair<Document, DocumentService.Stats?>): DocumentModel {
    val (document, stats) = entity
    return DocumentModel(
      id = document.id,
      name = document.name,
      format = document.format,
      version = document.version,
      segmentCount = stats?.segmentCount ?: 0,
      wordCount = stats?.wordCount ?: 0,
      stateCounts = stats?.stateCounts ?: emptyMap(),
      createdAt = document.createdAt,
      updatedAt = document.updatedAt,
    )
  }
}
