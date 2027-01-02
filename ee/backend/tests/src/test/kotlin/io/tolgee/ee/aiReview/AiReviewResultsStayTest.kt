package io.tolgee.ee.aiReview

import io.tolgee.batch.BatchJobService
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.NoOpRequest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.development.AiReviewTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.Project
import io.tolgee.model.aiReview.AiReviewRule
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.aiReview.AiReviewRuleMode
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@SpringBootTest
@AutoConfigureMockMvc
class AiReviewResultsStayTest : AbstractAiReviewTest() {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var batchJobService: BatchJobService

  lateinit var testData: AiReviewTestData

  private val projectUrl get() = "/v2/projects/${testData.project.id}"
  private val ruleUrl get() = "$projectUrl/ai-review-rules/${testData.rule.id}"

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.AI_REVIEW)
    testData = AiReviewTestData()
    approve(testData.deTranslationBuilder)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    userAccount = null
    enabledFeaturesProvider.forceEnabled = null
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  @Test
  fun `removing the tag from the key keeps the approval`() {
    save()
    val tagId =
      testData.key.keyMeta!!
        .tags
        .single { it.name == "ui" }
        .id

    performAuthDelete("$projectUrl/keys/${testData.key.id}/tags/$tagId").andIsOk

    assertApprovalUntouched(testData.deTranslation.id)
  }

  @Test
  fun `removing the tag from the rule keeps the approval`() {
    save()

    updateRule(threshold = 85, tagIn = listOf("other"))

    assertApprovalUntouched(testData.deTranslation.id)
  }

  @Test
  fun `adding a tag with a Never rule keeps the approval`() {
    testData.addRule {
      name = "Legal never"
      never = true
      tagIn = mutableListOf("legal")
    }
    save()

    performAuthPut("$projectUrl/keys/${testData.key.id}/tags", mapOf("name" to "legal")).andIsOk

    assertApprovalUntouched(testData.deTranslation.id)
  }

  @Test
  fun `moving the key to a namespace with a Never rule keeps the approval`() {
    testData.project.useNamespaces = true
    testData.addRule {
      name = "Legal namespace never"
      never = true
      namespaceIn = mutableListOf("legal-ns")
    }
    save()

    performAuthPut(
      "$projectUrl/keys/${testData.key.id}/complex-update",
      mapOf("name" to testData.key.name, "namespace" to "legal-ns"),
    ).andIsOk

    assertApprovalUntouched(testData.deTranslation.id)
  }

  @Test
  fun `a raised threshold keeps the approval`() {
    save()

    updateRule(threshold = 90)

    assertApprovalUntouched(testData.deTranslation.id)
  }

  @Test
  fun `renaming a branch so that a Never rule matches keeps the approval`() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.AI_REVIEW, Feature.BRANCHING)
    testData.project.useBranching = true
    testData.addRule {
      name = "Release never"
      never = true
      branchIn = mutableListOf("release*")
    }
    val devBranch = testData.addBranch("dev")
    val branchDe = testData.addKeyOnBranch(devBranch).de
    approve(branchDe)
    save()

    performAuthPost("$projectUrl/branches/${devBranch.id}", mapOf("name" to "release-1")).andIsOk

    assertApprovalUntouched(branchDe.self.id)
  }

  @Test
  fun `a lowered threshold does not approve on save`() {
    row(testData.frTranslationBuilder, AiReviewStatus.BELOW_THRESHOLD, 82)
    save()

    updateRule(threshold = 80)

    review(testData.frTranslation.id)!!.status.assert.isEqualTo(AiReviewStatus.BELOW_THRESHOLD)
    translation(testData.frTranslation.id).state.assert.isEqualTo(TranslationState.TRANSLATED)
  }

  @Test
  fun `deleting a rule keeps rows with a score and queued rows, and deletes failed and skipped ones`() {
    val confirmed = testData.addKeyWithTranslations("k1")
    val rejected = testData.addKeyWithTranslations("k2")
    val belowThreshold = testData.addKeyWithTranslations("k3")
    val scoreOnlyRun = testData.addKeyWithTranslations("k4")
    val failed = testData.addKeyWithTranslations("k5")
    val skipped = testData.addKeyWithTranslations("k6")
    val pending = testData.addKeyWithTranslations("k7")
    row(confirmed.de, AiReviewStatus.OVERRIDDEN, 95)
    row(rejected.de, AiReviewStatus.OVERRIDDEN, 40)
    row(belowThreshold.de, AiReviewStatus.BELOW_THRESHOLD, 50)
    row(scoreOnlyRun.de, AiReviewStatus.SCORE_ONLY_PASS, 90)
    row(failed.de, AiReviewStatus.FAILED, null)
    row(skipped.de, AiReviewStatus.SKIPPED_QA_ISSUES, null)
    row(pending.de, AiReviewStatus.PENDING, null)
    save()

    performAuthDelete(ruleUrl).andIsOk

    review(testData.deTranslation.id)!!.also {
      it.status.assert.isEqualTo(AiReviewStatus.APPROVED)
      it.rule.assert.isNull()
    }
    review(confirmed.de.self.id)!!.rule.assert.isNull()
    review(rejected.de.self.id)!!.rule.assert.isNull()
    review(belowThreshold.de.self.id)!!.rule.assert.isNull()
    review(scoreOnlyRun.de.self.id)!!.also {
      it.status.assert.isEqualTo(AiReviewStatus.SCORE_ONLY_PASS)
      it.rule.assert.isNull()
    }
    review(failed.de.self.id).assert.isNull()
    review(skipped.de.self.id).assert.isNull()
    review(pending.de.self.id)!!.status.assert.isEqualTo(AiReviewStatus.PENDING)
  }

  @Test
  fun `approvals of a deleted rule stay when another rule is edited later`() {
    val other = addOtherRule()
    save()
    performAuthDelete(ruleUrl).andIsOk

    editOtherRule(other)

    review(testData.deTranslation.id)!!.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    translation(testData.deTranslation.id).state.assert.isEqualTo(TranslationState.REVIEWED)
  }

  @Test
  fun `approvals of a disabled rule stay when another rule is edited later`() {
    val other = addOtherRule()
    save()
    performAuthPut("$ruleUrl/enabled", mapOf("enabled" to false)).andIsOk

    editOtherRule(other)

    review(testData.deTranslation.id)!!.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    translation(testData.deTranslation.id).state.assert.isEqualTo(TranslationState.REVIEWED)
  }

  @Test
  fun `an old demotion job finishes without touching the approval`() {
    save()
    executeInNewTransaction(platformTransactionManager) {
      entityManager.find(AiReviewRule::class.java, testData.rule.id).threshold = 95
    }

    executeInNewTransaction(platformTransactionManager) {
      batchJobService.startJob(
        request = NoOpRequest().apply { itemIds = listOf(testData.key.id) },
        project = entityManager.getReference(Project::class.java, testData.project.id),
        type = BatchJobType.AI_REVIEW_DEMOTION,
        isHidden = true,
      )
    }

    waitForNotThrowing(pollTime = 100, timeout = 30_000) {
      aiReviewJobs(testData.project.id, BatchJobType.AI_REVIEW_DEMOTION)
        .single()
        .status.assert
        .isEqualTo(BatchJobStatus.SUCCESS)
    }
    assertApproved(testData.deTranslation.id)
  }

  private fun assertApprovalUntouched(translationId: Long) {
    aiReviewJobs(testData.project.id, BatchJobType.AI_REVIEW_DEMOTION).assert.isEmpty()
    assertApproved(translationId)
  }

  private fun assertApproved(translationId: Long) {
    val row = review(translationId)!!
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.threshold.assert.isEqualTo(85)
    translation(translationId).state.assert.isEqualTo(TranslationState.REVIEWED)
  }

  private fun addOtherRule(): AiReviewRule =
    testData
      .addRule {
        name = "Other"
        mode = AiReviewRuleMode.ACTIVE
        threshold = 80
        tagIn = mutableListOf("other")
      }.self

  private fun editOtherRule(other: AiReviewRule) {
    performAuthPut(
      "$projectUrl/ai-review-rules/${other.id}",
      mapOf("name" to "Other", "mode" to "ACTIVE", "threshold" to 90, "tagIn" to listOf("other")),
    ).andIsOk
  }

  private fun approve(builder: TranslationBuilder) {
    builder.self.state = TranslationState.REVIEWED
    builder.self.auto = true
    testData.addReview(builder, AiReviewStatus.APPROVED, 88) {
      rule = testData.rule
      threshold = 85
    }
  }

  private fun row(
    builder: TranslationBuilder,
    status: AiReviewStatus,
    score: Int?,
  ) {
    testData.addReview(builder, status, score) {
      rule = testData.rule
    }
  }

  private fun updateRule(
    threshold: Int,
    tagIn: List<String> = listOf("ui"),
  ) {
    performAuthPut(
      ruleUrl,
      mapOf("name" to "UI", "mode" to "ACTIVE", "threshold" to threshold, "tagIn" to tagIn),
    ).andIsOk
  }

  private fun translation(id: Long) =
    executeInNewTransaction(platformTransactionManager) {
      translationService.get(id)
    }
}
