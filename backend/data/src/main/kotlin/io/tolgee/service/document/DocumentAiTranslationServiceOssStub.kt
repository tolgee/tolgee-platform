package io.tolgee.service.document

import io.tolgee.batch.data.BatchJobDto
import org.springframework.stereotype.Service

@Service
class DocumentAiTranslationServiceOssStub : DocumentAiTranslationService {
  override fun translateChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
  ): Set<Long> = emptySet()
}
