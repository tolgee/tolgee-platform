package io.tolgee.ee.data.aiReview

enum class AiReviewSkipReason {
  ALREADY_HAS_RESULT,
  ALREADY_QUEUED,
  OVERRIDDEN,
  HUMAN_REVIEWED,
  NO_RULE,
  NEVER,
  OPEN_QA_ISSUES,
  OUTDATED,
  EMPTY,
  NO_PERMISSION,
}

data class AiReviewRunRequest(
  val ruleId: Long? = null,
  val keyIds: List<Long>? = null,
  val translationIds: List<Long>? = null,
  val languageIds: List<Long> = emptyList(),
  val reReview: Boolean = false,
  val failedOnly: Boolean = false,
)

data class AiReviewRunPreviewModel(
  val toReview: Long,
  val scoreOnlyRunCount: Long,
  val reusedScoreCount: Long,
  val skipped: Map<AiReviewSkipReason, Long>,
  val overriddenToReReview: Long,
)
