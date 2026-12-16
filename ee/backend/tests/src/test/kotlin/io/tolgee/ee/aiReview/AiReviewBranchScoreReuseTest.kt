package io.tolgee.ee.aiReview

import io.tolgee.constants.Feature
import io.tolgee.ee.development.AiReviewTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.aiReview.AiReviewRuleMode
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.model.key.Key
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import java.util.Date

@SpringBootTest
@AutoConfigureMockMvc
class AiReviewBranchScoreReuseTest : AbstractAiReviewScoreReuseTest() {
  override val features = setOf(Feature.AI_REVIEW, Feature.BRANCHING)

  @BeforeEach
  fun useBranching() {
    testData.project.useBranching = true
  }

  @Test
  fun `a translation reuses the score of the same key on another branch`() {
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    run(onDev.key)

    val row = settledRow(onDev.de.self.id)
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.score.assert.isEqualTo(STORED_SCORE)
    row.issues
      .map { it.message }
      .assert
      .containsExactly(STORED_ISSUE)
    row.providerName.assert.isEqualTo(PROVIDER)
    row.model.assert.isEqualTo(MODEL)
  }

  @Test
  fun `the winner of the reviewed translation decides about a branch sibling's score`() {
    testData.addRule {
      name = "Strict on dev"
      mode = AiReviewRuleMode.ACTIVE
      threshold = 95
      tagIn = mutableListOf("ui")
      branchIn = mutableListOf("dev")
    }
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    run(onDev.key)

    val row = settledRow(onDev.de.self.id)
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.BELOW_THRESHOLD)
    row.threshold.assert.isEqualTo(95)
  }

  @Test
  fun `the lowest score wins when several branch siblings have a valid score`() {
    scoredRow()
    val onRelease = testData.addKeyOnBranch(testData.addBranch("release"))
    scoredRow(onRelease.de, score = 80)
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    run(onDev.key)

    val row = settledRow(onDev.de.self.id)
    verifyNoLlmCall()
    row.score.assert.isEqualTo(80)
    row.status.assert.isEqualTo(AiReviewStatus.BELOW_THRESHOLD)
  }

  @Test
  fun `an automatic review after a text change reuses a branch sibling's score`() {
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"), deText = "Alter Text")
    save()

    performAuthPut(
      "$projectUrl/translations",
      mapOf("key" to testData.key.name, "branch" to "dev", "translations" to mapOf("de" to AiReviewTestData.DE_TEXT)),
    ).andIsOk

    val row = settledRow(onDev.de.self.id)
    verifyNoLlmCall()
    row.status.assert.isEqualTo(AiReviewStatus.APPROVED)
    row.score.assert.isEqualTo(STORED_SCORE)
  }

  @Test
  fun `the preview counts a score reused from a branch sibling`() {
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    performAuthPost("$projectUrl/ai-review/run/preview", runBody(onDev.key)).andIsOk.andAssertThatJson {
      node("toReview").isEqualTo(1)
      node("reusedScoreCount").isEqualTo(1)
    }
  }

  @Test
  fun `a different base text calls the LLM`() {
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"), enText = "Pay right now")
    save()

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  @Test
  fun `a score from before a source text change calls the LLM`() {
    testData.project.translationProtection = TranslationProtection.PROTECT_REVIEWED
    testData.deTranslation.state = TranslationState.REVIEWED
    scoredRow(status = AiReviewStatus.APPROVED)
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"), enText = "Cancel")
    save()
    executeInNewTransaction(platformTransactionManager) {
      translationAiReviewRepository.findByTranslationId(testData.deTranslation.id)!!.reviewedAt = Date()
    }
    performAuthPut(
      "$projectUrl/translations",
      mapOf("key" to testData.key.name, "translations" to mapOf("en" to "Cancel")),
    ).andIsOk
    performAuthPut("$projectUrl/translations/${testData.deTranslation.id}/set-outdated-flag/false", null).andIsOk
    review(testData.deTranslation.id)!!.status.assert.isEqualTo(AiReviewStatus.APPROVED)

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  @Test
  fun `a different translation text calls the LLM`() {
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"), deText = "Zahlen")
    save()

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  @Test
  fun `a score on a deleted branch calls the LLM`() {
    val onDeleted = testData.addKeyOnBranch(testData.addBranch("old", deleted = true))
    scoredRow(onDeleted.de)
    save()

    run(testData.key)

    assertFreshScore(testData.deTranslation.id)
  }

  @Test
  fun `a score on a key in the trash calls the LLM`() {
    val inTrash = testData.addKeyOnBranch(testData.addBranch("dev"))
    inTrash.key.deletedAt = Date()
    scoredRow(inTrash.de)
    save()

    run(testData.key)

    assertFreshScore(testData.deTranslation.id)
  }

  @Test
  fun `a branch sibling's score from another prompt calls the LLM`() {
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()
    executeInNewTransaction(platformTransactionManager) {
      translationAiReviewRepository.findByTranslationId(testData.deTranslation.id)!!.also {
        it.promptId = testData.reviewPrompt.id
        it.promptRevision = testData.reviewPrompt.revision
      }
    }

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  @Test
  fun `the same text in another language calls the LLM`() {
    testData.deTranslation.text = "Anderer Text"
    testData.frTranslation.text = AiReviewTestData.DE_TEXT
    scoredRow(testData.frTranslationBuilder)
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  @Test
  fun `the same key name in another namespace calls the LLM`() {
    testData.project.useNamespaces = true
    val inNamespace = testData.addKeyOnBranch(testData.addBranch("dev"), namespace = "other-ns")
    scoredRow(inNamespace.de)
    save()

    run(testData.key)

    assertFreshScore(testData.deTranslation.id)
  }

  @Test
  fun `a branch sibling's result that a human overrode calls the LLM`() {
    scoredRow(status = AiReviewStatus.OVERRIDDEN)
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  @Test
  fun `a score on an outdated branch sibling calls the LLM`() {
    testData.deTranslation.outdated = true
    scoredRow()
    val onDev = testData.addKeyOnBranch(testData.addBranch("dev"))
    save()

    run(onDev.key)

    assertFreshScore(onDev.de.self.id)
  }

  private fun run(key: Key) {
    performAuthPost("$projectUrl/ai-review/run", runBody(key)).andIsOk
  }

  private fun runBody(key: Key) = mapOf("keyIds" to listOf(key.id), "languageIds" to listOf(testData.german.id))
}
