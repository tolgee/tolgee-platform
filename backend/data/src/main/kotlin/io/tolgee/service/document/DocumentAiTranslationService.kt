package io.tolgee.service.document

import io.tolgee.batch.data.BatchJobDto
import kotlin.coroutines.CoroutineContext

interface DocumentAiTranslationService {
  /** Translates the keys to the job's languages; returns keys left untranslated for an invalid output. */
  fun translateChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
    coroutineContext: CoroutineContext,
  ): Set<Long>
}
