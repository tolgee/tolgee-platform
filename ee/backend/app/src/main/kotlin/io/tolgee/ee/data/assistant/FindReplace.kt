package io.tolgee.ee.data.assistant

import io.tolgee.dtos.FindReplaceMatch

data class FindReplaceApplyRequest(
  val languageTag: String,
  val find: String,
  val replace: String,
  val caseSensitive: Boolean = false,
  val excludedKeyIds: List<Long> = emptyList(),
)

data class FindReplaceMatchesModel(
  val matches: List<FindReplaceMatch>,
  val total: Long,
)

data class FindReplaceApplyModel(
  val replacedCount: Int,
)
