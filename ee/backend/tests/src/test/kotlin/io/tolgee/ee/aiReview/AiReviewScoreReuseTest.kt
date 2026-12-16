package io.tolgee.ee.aiReview

import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.AiReviewRequest
import io.tolgee.ee.service.aiReview.AiReviewEligibility
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.Project
import io.tolgee.model.aiReview.TranslationAiReview
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.aiReview.AiReviewFailureReason
import io.tolgee.model.enums.aiReview.AiReviewRuleMode
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.Test
import org.mockito.Mockito.clearInvocations
import org.mockito.kotlin.any
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@SpringBootTest
@AutoConfigureMockMvc
class AiReviewScoreReuseTest : AbstractAiReviewScoreReuseTest() {
  private val deId get() = testData.deTranslation.id

  @Test
  fun `a Score only result is approved without an LLM call`() {
    scoredRow()
    save()

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.score.assert.isEqualTo(STORED_SCORE)
    row.issues
      .map { it.message }
      .assert
      .containsExactly(STORED_ISSUE)
    row.providerName.assert.isEqualTo(PROVIDER)
    row.model.assert.isEqualTo(MODEL)
    row.threshold.assert.isEqualTo(testData.rule.threshold)
    row.rule!!
      .id.assert
      .isEqualTo(testData.rule.id)
    translationState().assert.isEqualTo(TranslationState.REVIEWED)
    aiReviewerRevisions(testData.project.id).assert.isNotEmpty()
  }

  @Test
  fun `a stored score below the threshold gives BELOW_THRESHOLD without an LLM call`() {
    scoredRow(status = AiReviewStatus.SCORE_ONLY_FAIL, score = 60)
    save()

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.BELOW_THRESHOLD)
    row.score.assert.isEqualTo(60)
    row.issues
      .map { it.message }
      .assert
      .containsExactly(STORED_ISSUE)
    translationState().assert.isEqualTo(TranslationState.TRANSLATED)
  }

  @Test
  fun `the threshold of the current winner decides about a stored score`() {
    val strict =
      testData
        .addRule {
          name = "Strict"
          mode = AiReviewRuleMode.ACTIVE
          threshold = 95
          tagIn = mutableListOf("ui")
        }.self
    scoredRow()
    save()

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.BELOW_THRESHOLD)
    row.threshold.assert.isEqualTo(95)
    row.rule!!
      .id.assert
      .isEqualTo(strict.id)
  }

  @Test
  fun `a provider without a model reuses a row without a model`() {
    llmProperties.providers = mutableListOf(serverProvider(model = null))
    scoredRow { model = null }
    save()

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
  }

  @Test
  fun `a row scored under the fallback provider is reused`() {
    llmProperties.fallbacks = mutableMapOf("old-provider" to PROVIDER)
    testData.reviewPrompt.providerName = "old-provider"
    testData.rule.prompt = testData.reviewPrompt
    scoredRow()
    save()
    updateRow {
      promptId = testData.reviewPrompt.id
      promptRevision = testData.reviewPrompt.revision
    }

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
  }

  @Test
  fun `a hidden job reuses the score of a row that a plain run queued`() {
    scoredRow()
    save()
    val runId = runOnFrenchAndWait(reReview = false)
    updateRow {
      reReviewRequested = true
      manualRunBatchJobId = runId
    }
    clearInvocations(openaiApiService)

    startHiddenJobOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.score.assert.isEqualTo(STORED_SCORE)
  }

  @Test
  fun `a hidden job calls the LLM for a row that a re-review run queued`() {
    scoredRow()
    save()
    val runId = runOnFrenchAndWait(reReview = true)
    updateRow {
      reReviewRequested = true
      manualRunBatchJobId = runId
    }
    clearInvocations(openaiApiService)

    startHiddenJobOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a row whose run is gone calls the LLM`() {
    scoredRow {
      reReviewRequested = true
      manualRunBatchJobId = 987_654_321
    }
    save()

    startHiddenJobOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a stored result stays when its rule is disabled before the job claims the row`() {
    testData.rule.enabled = false
    scoredRow { reReviewRequested = true }
    save()

    startHiddenJobOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.SCORE_ONLY_PASS)
    row.score.assert.isEqualTo(STORED_SCORE)
  }

  @Test
  fun `a model that only the high priority provider has calls the LLM`() {
    llmProperties.providers =
      mutableListOf(
        serverProvider(model = MODEL).apply { priority = LlmProviderPriority.LOW },
        serverProvider(model = "gpt-high").apply { priority = LlmProviderPriority.HIGH },
      )
    scoredRow { model = "gpt-high" }
    save()

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a score on another branch is not used when the Branching feature is off`() {
    testData.project.useBranching = true
    scoredRow(testData.addKeyOnBranch(testData.addBranch("dev")).de)
    save()

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a changed prompt revision calls the LLM`() {
    testData.rule.prompt = testData.reviewPrompt
    scoredRow()
    save()
    updateRow {
      promptId = testData.reviewPrompt.id
      promptRevision = testData.reviewPrompt.revision + 1
    }

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `another prompt with the same revision number calls the LLM`() {
    testData.rule.prompt = testData.reviewPrompt
    scoredRow()
    save()
    updateRow {
      promptId = testData.translatePrompt.id
      promptRevision = testData.reviewPrompt.revision
    }

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a row scored with a prompt calls the LLM when the rule has none`() {
    scoredRow()
    save()
    updateRow {
      promptId = testData.reviewPrompt.id
      promptRevision = testData.reviewPrompt.revision
    }

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a stored model the provider no longer has calls the LLM`() {
    scoredRow { model = "gpt-old" }
    save()

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `the same model under another provider name calls the LLM`() {
    scoredRow { providerName = "other-provider" }
    save()

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a row without a model calls the LLM when the provider has one`() {
    scoredRow { model = null }
    save()

    runOnGerman()

    assertFreshScore()
  }

  @Test
  fun `a re-review run calls the LLM`() {
    scoredRow()
    save()

    runOnGerman(reReview = true)

    assertFreshScore()
  }

  @Test
  fun `a retry of a failed row calls the LLM although an older score is valid`() {
    scoredRow { lastFailureReason = AiReviewFailureReason.PROVIDER_ERROR }
    save()

    performAuthPost(
      "$projectUrl/ai-review/run",
      mapOf("translationIds" to listOf(deId), "failedOnly" to true),
    ).andIsOk

    assertFreshScore()
  }

  @Test
  fun `a text change after queuing calls the LLM for the new text`() {
    scoredRow {
      textHash = "hash-of-an-older-text"
      reReviewRequested = true
    }
    save()

    startHiddenJobOnGerman()

    val row = assertFreshScore()
    row.textHash.assert.isEqualTo(AiReviewEligibility.currentTextHash(testData.deTranslation))
  }

  @Test
  fun `a new Active rule reuses the scores of a deleted Score only rule`() {
    testData.rule.mode = AiReviewRuleMode.SCORE_ONLY
    testData.addRule {
      name = "New"
      mode = AiReviewRuleMode.ACTIVE
      threshold = 80
      tagIn = mutableListOf("ui")
    }
    scoredRow()
    save()
    performAuthDelete("$projectUrl/ai-review-rules/${testData.rule.id}").andIsOk

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.score.assert.isEqualTo(STORED_SCORE)
    row.threshold.assert.isEqualTo(80)
  }

  @Test
  fun `a below-threshold result is approved by a plain run after the threshold drops`() {
    testData.rule.threshold = 80
    scoredRow(status = AiReviewStatus.BELOW_THRESHOLD, score = 82)
    save()

    runOnGerman()

    val row = settledRow()
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.score.assert.isEqualTo(82)
    row.threshold.assert.isEqualTo(80)
    translationState().assert.isEqualTo(TranslationState.REVIEWED)
  }

  @Test
  fun `a below-threshold result is skipped while its score does not pass`() {
    scoredRow(status = AiReviewStatus.BELOW_THRESHOLD, score = 82)
    save()

    previewOnGerman().andAssertThatJson {
      node("toReview").isEqualTo(0)
      node("reusedScoreCount").isEqualTo(0)
      node("skipped.ALREADY_HAS_RESULT").isEqualTo(1)
    }
  }

  @Test
  fun `a below-threshold result of a protected Reviewed translation is skipped after the threshold drops`() {
    testData.project.translationProtection = TranslationProtection.PROTECT_REVIEWED
    testData.deTranslation.state = TranslationState.REVIEWED
    testData.rule.threshold = 80
    scoredRow(status = AiReviewStatus.BELOW_THRESHOLD, score = 82)
    save()

    previewOnGerman().andAssertThatJson {
      node("toReview").isEqualTo(0)
      node("skipped.ALREADY_HAS_RESULT").isEqualTo(1)
    }
  }

  @Test
  fun `a below-threshold result from another prompt revision is skipped after the threshold drops`() {
    testData.rule.threshold = 80
    testData.rule.prompt = testData.reviewPrompt
    scoredRow(status = AiReviewStatus.BELOW_THRESHOLD, score = 82)
    save()
    updateRow {
      promptId = testData.reviewPrompt.id
      promptRevision = testData.reviewPrompt.revision + 1
    }

    previewOnGerman().andAssertThatJson {
      node("toReview").isEqualTo(0)
      node("reusedScoreCount").isEqualTo(0)
      node("skipped.ALREADY_HAS_RESULT").isEqualTo(1)
    }
    verifyNoLlmCall()
  }

  @Test
  fun `the preview counts only the scores that the run reuses`() {
    scoredRow()
    scoredRow(testData.frTranslationBuilder) { model = "gpt-old" }
    save()
    val body =
      mapOf(
        "keyIds" to listOf(testData.key.id),
        "languageIds" to listOf(testData.german.id, testData.french.id),
      )

    performAuthPost("$projectUrl/ai-review/run/preview", body).andIsOk.andAssertThatJson {
      node("toReview").isEqualTo(2)
      node("reusedScoreCount").isEqualTo(1)
    }
    performAuthPost("$projectUrl/ai-review/run", body).andIsOk

    settledRow().score.assert.isEqualTo(STORED_SCORE)
    verify(openaiApiService, times(1)).translate(any(), any(), any())
    review(testData.frTranslation.id)!!.score.assert.isEqualTo(100)
  }

  private fun updateRow(ft: TranslationAiReview.() -> Unit) {
    executeInNewTransaction(platformTransactionManager) {
      ft(translationAiReviewRepository.findByTranslationId(deId)!!)
    }
  }

  private fun runOnGerman(reReview: Boolean = false) {
    performAuthPost(
      "$projectUrl/ai-review/run",
      mapOf(
        "keyIds" to listOf(testData.key.id),
        "languageIds" to listOf(testData.german.id),
        "reReview" to reReview,
      ),
    ).andIsOk
  }

  private fun previewOnGerman() =
    performAuthPost(
      "$projectUrl/ai-review/run/preview",
      mapOf("keyIds" to listOf(testData.key.id), "languageIds" to listOf(testData.german.id)),
    ).andIsOk

  private fun runOnFrenchAndWait(reReview: Boolean): Long {
    performAuthPost(
      "$projectUrl/ai-review/run",
      mapOf(
        "keyIds" to listOf(testData.key.id),
        "languageIds" to listOf(testData.french.id),
        "reReview" to reReview,
      ),
    ).andIsOk
    waitForJobs()
    return aiReviewJobs(testData.project.id).single().id
  }

  private fun startHiddenJobOnGerman() {
    executeInNewTransaction(platformTransactionManager) {
      batchJobService.startJob(
        request = AiReviewRequest(translationIds = listOf(deId)),
        project = entityManager.getReference(Project::class.java, testData.project.id),
        type = BatchJobType.AI_REVIEW,
        isHidden = true,
      )
    }
  }

  private fun settledRow() = settledRow(deId)

  private fun assertFreshScore() = assertFreshScore(deId)

  private fun translationState(): TranslationState =
    executeInNewTransaction(platformTransactionManager) {
      translationService.get(deId).state
    }
}
