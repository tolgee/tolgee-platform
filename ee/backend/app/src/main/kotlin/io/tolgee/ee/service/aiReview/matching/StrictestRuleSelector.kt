package io.tolgee.ee.service.aiReview.matching

import io.tolgee.model.enums.aiReview.AiReviewRuleMode

object StrictestRuleSelector {
  fun decide(
    rules: List<RuleSnapshot>,
    key: KeyScope,
    languageId: Long,
    branchingEnabled: Boolean,
    activeOnly: Boolean = false,
  ): RuleDecision {
    val matching = rules.filter { RuleScopeMatcher.matches(it, key, languageId, branchingEnabled) }
    if (matching.any { it.never }) return RuleDecision.Never

    val candidates = matching.filter { !activeOnly || it.mode == AiReviewRuleMode.ACTIVE }
    if (candidates.isEmpty()) return RuleDecision.NoRule

    val scoreOnly = candidates.filter { it.mode == AiReviewRuleMode.SCORE_ONLY }.minByOrNull { it.id }
    if (scoreOnly != null) return RuleDecision.Review(scoreOnly, scoreOnly.threshold)

    val winner = candidates.minWith(compareByDescending<RuleSnapshot> { it.threshold }.thenBy { it.id })
    return RuleDecision.Review(winner, winner.threshold)
  }
}
