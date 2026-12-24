package io.tolgee.ee.unit.aiReview

import io.tolgee.ee.service.aiReview.matching.RuleDecision
import io.tolgee.ee.service.aiReview.matching.RuleSnapshot
import io.tolgee.ee.service.aiReview.matching.StrictestRuleSelector
import io.tolgee.model.enums.aiReview.AiReviewRuleMode
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class StrictestRuleSelectorTest {
  private fun decide(
    vararg rules: RuleSnapshot,
    languageId: Long = DE,
    activeOnly: Boolean = false,
  ) = StrictestRuleSelector.decide(rules.toList(), key(), languageId, branchingEnabled = true, activeOnly = activeOnly)

  private fun RuleDecision.review() = this as RuleDecision.Review

  @Test
  fun `no matching rule gives NoRule`() {
    decide(rule(tagIn = setOf("legal"))).assert.isEqualTo(RuleDecision.NoRule)
  }

  @Test
  fun `any Never gives Never even with a lower threshold elsewhere`() {
    decide(rule(id = 1, threshold = 50), rule(id = 2, never = true)).assert.isEqualTo(RuleDecision.Never)
  }

  @Test
  fun `among Active rules the highest threshold wins`() {
    decide(
      rule(id = 1, threshold = 85, mode = AiReviewRuleMode.ACTIVE),
      rule(id = 2, threshold = 92, mode = AiReviewRuleMode.ACTIVE),
    ).review()
      .rule.id.assert
      .isEqualTo(2)
  }

  @Test
  fun `Score only wins over an Active rule with a higher threshold`() {
    decide(
      rule(id = 1, threshold = 95, mode = AiReviewRuleMode.ACTIVE),
      rule(id = 2, threshold = 60, mode = AiReviewRuleMode.SCORE_ONLY),
    ).review()
      .rule.id.assert
      .isEqualTo(2)
  }

  @Test
  fun `Never wins over a Score only rule`() {
    decide(
      rule(id = 1, mode = AiReviewRuleMode.SCORE_ONLY),
      rule(id = 2, never = true),
    ).assert.isEqualTo(RuleDecision.Never)
  }

  @Test
  fun `of two Score only rules the lowest id wins, not the highest threshold`() {
    decide(
      rule(id = 7, threshold = 95, mode = AiReviewRuleMode.SCORE_ONLY),
      rule(id = 3, threshold = 60, mode = AiReviewRuleMode.SCORE_ONLY),
    ).review()
      .rule.id.assert
      .isEqualTo(3)
  }

  @Test
  fun `on a tie of two Active rules the lowest id wins`() {
    decide(rule(id = 7, threshold = 90), rule(id = 3, threshold = 90))
      .review()
      .rule.id.assert
      .isEqualTo(3)
  }

  @Test
  fun `review threshold is the effective value`() {
    decide(rule(threshold = 77))
      .review()
      .threshold.assert
      .isEqualTo(77)
  }

  @Test
  fun `activeOnly ignores a stricter Score only rule`() {
    val decision =
      decide(
        rule(id = 1, threshold = 85, mode = AiReviewRuleMode.ACTIVE),
        rule(id = 2, threshold = 95, mode = AiReviewRuleMode.SCORE_ONLY),
        activeOnly = true,
      )
    decision
      .review()
      .rule.id.assert
      .isEqualTo(1)
  }

  @Test
  fun `activeOnly with only Score only rules gives NoRule`() {
    decide(rule(mode = AiReviewRuleMode.SCORE_ONLY), activeOnly = true).assert.isEqualTo(RuleDecision.NoRule)
  }

  @Test
  fun `Never of a Score only rule blocks even with activeOnly`() {
    val decision =
      decide(
        rule(id = 1, threshold = 85, mode = AiReviewRuleMode.ACTIVE),
        rule(id = 2, never = true, mode = AiReviewRuleMode.SCORE_ONLY),
        activeOnly = true,
      )
    decision.assert.isEqualTo(RuleDecision.Never)
  }
}
