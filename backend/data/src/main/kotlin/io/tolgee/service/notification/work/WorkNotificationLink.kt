package io.tolgee.service.notification.work

import io.tolgee.model.enums.qa.QaCheckType
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import tools.jackson.databind.json.JsonMapper
import java.net.URLEncoder
import java.util.Date

/** `filters` is `FiltersInternal` of the webapp's TranslationFilters/tools.ts: a renamed field there drops from old links. */
object WorkNotificationLink {
  private val jsonMapper = JsonMapper.builder().build()

  fun of(
    type: NotificationType,
    projectId: Long,
    notificationId: Long,
    languageTags: List<String>,
    reasons: Set<String>,
  ): String = build(type, projectId, languageTags, reasons, listOf("notification" to notificationId.toString()))

  fun ofSummary(
    type: NotificationType,
    projectId: Long,
    languageTags: List<String>,
    reasons: Set<String>,
    since: Date,
    until: Date,
  ): String =
    build(
      type,
      projectId,
      languageTags,
      reasons,
      listOf("summaryFrom" to since.time.toString(), "summaryTo" to until.time.toString()),
    )

  private fun build(
    type: NotificationType,
    projectId: Long,
    languageTags: List<String>,
    reasons: Set<String>,
    newKeysParams: List<Pair<String, String>>,
  ): String {
    val params = languageTags.map { "languages" to it } + typeParams(type, reasons, newKeysParams)
    val query = params.joinToString("&") { (name, value) -> "$name=${URLEncoder.encode(value, Charsets.UTF_8)}" }
    return "/projects/$projectId/translations?$query"
  }

  private fun typeParams(
    type: NotificationType,
    reasons: Set<String>,
    newKeysParams: List<Pair<String, String>>,
  ): List<Pair<String, String>> =
    when (type) {
      NotificationType.TRANSLATIONS_TO_CHECK ->
        listOf("filters" to jsonMapper.writeValueAsString(reasonFilters(reasons)))
      NotificationType.SUGGESTIONS ->
        listOf("filters" to jsonMapper.writeValueAsString(mapOf("filterHasSuggestions" to true)))
      NotificationType.NEW_KEYS -> newKeysParams
      NotificationType.COMMENT_ADDED ->
        listOf("filters" to jsonMapper.writeValueAsString(mapOf("filterHasComments" to true)))
      else -> throw IllegalArgumentException("$type is not a work notification type")
    }

  private fun reasonFilters(reasons: Set<String>): Map<String, Any> {
    val filters = linkedMapOf<String, Any>()
    val states =
      listOfNotNull(
        "OUTDATED".takeIf { WorkReason.OUTDATED.name in reasons },
        "TRANSLATED".takeIf { WorkReason.NOT_REVIEWED.name in reasons },
      )
    if (states.isNotEmpty()) filters["filterTranslationState"] = states
    if (WorkReason.QA_ISSUE.name in reasons) {
      filters["filterQaCheckTypes"] = QaCheckType.entries.map { it.name }
    }
    if (WorkReason.LOW_SCORE.name in reasons) {
      filters["filterAiReviewOutcomes"] = listOf("BELOW_THRESHOLD", "SCORE_ONLY_FAIL")
    }
    return filters
  }
}
