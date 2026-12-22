package io.tolgee.service.document

import io.tolgee.batch.data.BatchJobDto
import kotlin.coroutines.CoroutineContext

interface DocumentAiTranslationService {
  data class ChunkResult(
    /** Keys left untranslated because the model gave no valid output for them. */
    val failedKeyIds: Set<Long>,
  )

  fun translateChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
    coroutineContext: CoroutineContext,
  ): ChunkResult
}
