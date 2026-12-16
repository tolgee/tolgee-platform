package io.tolgee.ee.aiReview

import io.tolgee.batch.BatchJobService
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.dtos.PromptResult
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.llm.OpenaiApiService
import io.tolgee.ee.development.AiReviewTestData
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.aiReview.AiReviewIssue
import io.tolgee.model.aiReview.TranslationAiReview
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito.clearInvocations
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Duration
import java.util.Date

abstract class AbstractAiReviewScoreReuseTest : AbstractAiReviewTest() {
  @Autowired
  protected lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  protected lateinit var batchJobService: BatchJobService

  @Autowired
  @MockitoBean
  protected lateinit var openaiApiService: OpenaiApiService

  lateinit var testData: AiReviewTestData

  protected val projectUrl get() = "/v2/projects/${testData.project.id}"

  protected open val features = setOf(Feature.AI_REVIEW)

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = features
    llmProperties.enabled = true
    llmProperties.providers = mutableListOf(serverProvider(model = MODEL))
    machineTranslationProperties.freeCreditsAmount = -1
    clearInvocations(openaiApiService)
    whenever(openaiApiService.defaultAttempts()).thenReturn(listOf(30))
    whenever(openaiApiService.translate(any(), any(), any()))
      .thenReturn(PromptResult(response = """{"issues": []}""", usage = null))
    testData = AiReviewTestData()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    userAccount = null
    enabledFeaturesProvider.forceEnabled = null
    llmProperties.enabled = false
    llmProperties.providers = mutableListOf()
    llmProperties.fallbacks = mutableMapOf()
    machineTranslationProperties.freeCreditsAmount = -1
  }

  protected fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  protected fun scoredRow(
    builder: TranslationBuilder = testData.deTranslationBuilder,
    status: AiReviewStatus = AiReviewStatus.SCORE_ONLY_PASS,
    score: Int = STORED_SCORE,
    ft: TranslationAiReview.() -> Unit = {},
  ) {
    testData.addReview(builder, status, score) {
      rule = testData.rule
      providerName = PROVIDER
      model = MODEL
      reviewedAt = AFTER_SAVE
      issues = mutableListOf(AiReviewIssue(severity = "minor", message = STORED_ISSUE, points = 100 - score))
      ft(this)
    }
  }

  protected fun waitForJobs() {
    waitForNotThrowing(pollTime = 100, timeout = 30_000) {
      val statuses = aiReviewJobs(testData.project.id).map { it.status }
      statuses.assert.isNotEmpty()
      statuses.all { it == BatchJobStatus.SUCCESS }.assert.isTrue()
    }
  }

  protected fun settledRow(translationId: Long): TranslationAiReview {
    waitForJobs()
    return review(translationId)!!.also { it.reReviewRequested.assert.isFalse() }
  }

  protected fun assertFreshScore(translationId: Long): TranslationAiReview {
    val row = settledRow(translationId)
    verify(openaiApiService, times(1)).translate(any(), any(), any())
    row.score.assert.isEqualTo(100)
    row.issues.assert.isEmpty()
    return row
  }

  protected fun verifyNoLlmCall() {
    verify(openaiApiService, never()).translate(any(), any(), any())
  }

  protected fun serverProvider(model: String?) =
    LlmProperties.LlmProvider(
      name = PROVIDER,
      type = LlmProviderType.OPENAI,
      apiUrl = "http://test.com",
      model = model,
    )

  companion object {
    const val PROVIDER = "server-provider"
    const val MODEL = "gpt-test"
    const val STORED_SCORE = 90
    const val STORED_ISSUE = "Stored issue"
    private val AFTER_SAVE = Date(System.currentTimeMillis() + Duration.ofDays(1).toMillis())
  }
}
