package io.tolgee.service.document

import io.tolgee.batch.data.BatchJobDto
import org.springframework.stereotype.Service
import kotlin.coroutines.CoroutineContext

@Service
class DocumentAiTranslationServiceOssStub : DocumentAiTranslationService {
  override fun translateChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
    coroutineContext: CoroutineContext,
  ): DocumentAiTranslationService.ChunkResult = DocumentAiTranslationService.ChunkResult(emptySet())
}
